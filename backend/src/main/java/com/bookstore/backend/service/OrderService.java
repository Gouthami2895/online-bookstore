package com.bookstore.backend.service;

import com.bookstore.backend.dto.PaymentResponse;
import com.bookstore.backend.entity.PaymentMethod;
import com.bookstore.backend.payment.PaymentService;
import com.bookstore.backend.dto.OrderItemResponse;
import com.bookstore.backend.dto.OrderResponse;
import com.bookstore.backend.entity.CartItem;
import com.bookstore.backend.entity.Order;
import com.bookstore.backend.entity.CheckoutRequest;
import com.bookstore.backend.entity.User;
import com.bookstore.backend.repository.BookRepository;
import com.bookstore.backend.repository.CartItemRepository;
import com.bookstore.backend.repository.CheckoutRequestRepository;
import com.bookstore.backend.repository.OrderRepository;
import com.bookstore.backend.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.bookstore.backend.entity.Book;
import com.bookstore.backend.entity.OrderItem;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Service
public class OrderService {

    private static final Set<String> SORT_FIELDS =
            Set.of("id", "createdAt", "status", "totalAmount");

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final CartItemRepository cartItemRepository;
    private final UserRepository userRepository;
    private final BookRepository bookRepository;
    private final CheckoutRequestRepository checkoutRequestRepository;
    private final PaymentService paymentService;
    private final EntityManager entityManager;

    public OrderService(
            OrderRepository orderRepository,
            CartItemRepository cartItemRepository,
            UserRepository userRepository,
            BookRepository bookRepository,
            CheckoutRequestRepository checkoutRequestRepository,
            PaymentService paymentService,
            EntityManager entityManager) {

        this.orderRepository = orderRepository;
        this.cartItemRepository = cartItemRepository;
        this.userRepository = userRepository;
        this.bookRepository = bookRepository;
        this.checkoutRequestRepository = checkoutRequestRepository;
        this.paymentService = paymentService;
        this.entityManager = entityManager;
    }

    @Transactional
    public OrderResponse placeOrder(
            String email, PaymentMethod paymentMethod, String idempotencyKey, String expectedCartVersion) {

        if (paymentMethod == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment method is required");
        }
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 128) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Idempotency-Key must contain 1 to 128 characters");
        }
        if (expectedCartVersion == null || !expectedCartVersion.matches("[a-f0-9]{64}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "cartVersion must be a valid cart version");
        }

        User user = userRepository.findUserByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));

        // Lock order: user first, then cart rows, then books by ascending ID.
        // Every cart mutation acquires the same user lock before touching cart rows.
        var existingRequest = checkoutRequestRepository
                .findByUserIdAndIdempotencyKey(user.getId(), idempotencyKey);
        if (existingRequest.isPresent()) {
            if (!existingRequest.get().getCartFingerprint().equals(expectedCartVersion)
                    || existingRequest.get().getOrder().getPayment().getMethod() != paymentMethod) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Idempotency-Key was already used for a different checkout request");
            }
            // Replay does not load, process, or clear a cart populated after the first checkout.
            BusinessEvents.afterCommit(() -> log.info(
                    "checkout.idempotent_retry userId={} orderId={}",
                    user.getId(), existingRequest.get().getOrder().getId()));
            return toOrderResponse(existingRequest.get().getOrder());
        }

        List<CartItem> cartItems = cartItemRepository.findAllByUserEmail(email);
        if (cartItems.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Cart is empty");
        }

        List<ReservedItem> reservedItems = reserveInventory(cartItems, expectedCartVersion);
        Order order = buildOrder(user, reservedItems);
        order.recordPayment(paymentService.pay(paymentMethod, order.getTotalAmount()));
        Order savedOrder = persistOrder(user, order, idempotencyKey, expectedCartVersion);
        clearCart(cartItems);
        BusinessEvents.afterCommit(() -> {
            log.info("checkout.completed userId={} orderId={} itemCount={}",
                    user.getId(), savedOrder.getId(), reservedItems.size());
            reservedItems.forEach(item -> log.info(
                    "inventory.deducted orderId={} bookId={} quantity={}",
                    savedOrder.getId(), item.book().getId(), item.quantity()));
        });
        return toOrderResponse(savedOrder);
    }

    private List<ReservedItem> reserveInventory(
            List<CartItem> cartItems, String expectedCartVersion) {
        List<ReservedItem> lockedItems = cartItems.stream()
                .sorted(Comparator.comparing(
                        item -> item.getBook().getId()))
                .map(cartItem -> {
                    Book book = bookRepository
                            .findByIdForUpdate(cartItem.getBook().getId())
                            .orElseThrow(() -> new ResponseStatusException(
                                    HttpStatus.NOT_FOUND, "Book not found"));
                    int quantity = cartItem.getQuantity();
                    return new ReservedItem(book, quantity);
                })
                .toList();

        String lockedCartVersion = CartVersion.fromItems(lockedItems.stream()
                .map(item -> new CartVersion.Item(item.book(), item.quantity()))
                .toList());
        if (!lockedCartVersion.equals(expectedCartVersion)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cart prices or quantities changed. Refresh the cart and confirm checkout again.");
        }

        for (ReservedItem item : lockedItems) {
            if (bookRepository.deductStockIfAvailable(
                    item.book().getId(), item.quantity()) != 1) {
                log.warn("checkout.stock_unavailable bookId={} quantity={}",
                        item.book().getId(), item.quantity());
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Insufficient stock for " + item.book().getTitle());
            }
            // Bulk updates bypass JPA dirty checking; refresh the locked entity.
            entityManager.refresh(item.book());
        }
        return lockedItems;
    }

    private Order buildOrder(User user, List<ReservedItem> reservedItems) {
        Order order = new Order(user);
        reservedItems.forEach(item -> order.addItem(item.book(), item.quantity()));
        return order;
    }

    private Order persistOrder(
            User user, Order order, String idempotencyKey, String cartVersion) {
        Order savedOrder = orderRepository.save(order);
        checkoutRequestRepository.save(new CheckoutRequest(
                user, idempotencyKey, cartVersion, savedOrder));
        return savedOrder;
    }

    private void clearCart(List<CartItem> cartItems) {
        cartItemRepository.deleteAll(cartItems);
    }

    private record ReservedItem(Book book, int quantity) { }

    @Transactional(readOnly = true)
    public Page<OrderResponse> getOrders(String email, Pageable pageable) {
        if (pageable.getPageNumber() < 0 || pageable.getPageSize() < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be positive");
        }
        Sort sort = pageable.getSort().isSorted()
                ? pageable.getSort() : Sort.by("createdAt").descending();
        if (sort.stream().anyMatch(order -> !SORT_FIELDS.contains(order.getProperty()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unsupported order sort property");
        }
        if (sort.stream().noneMatch(order -> order.getProperty().equals("id"))) {
            sort = sort.and(Sort.by("id").descending());
        }
        Pageable bounded = PageRequest.of(pageable.getPageNumber(),
                Math.max(1, Math.min(pageable.getPageSize(), 100)), sort);
        return orderRepository.findAllByUserEmail(email, bounded)
                .map(this::toOrderResponse);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(String email, Long orderId) {

        return toOrderResponse(findOrder(email, orderId));
    }

    @Transactional
    public OrderResponse cancelOrder(String email, Long orderId) {

        Order order = orderRepository
                .findOrderByIdAndUserEmail(orderId, email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found"));

        if (!order.canCancel()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Order cannot be cancelled");
        }

        List<OrderItem> sortedItems = order.getItems().stream()
                .sorted(Comparator.comparing(
                        item -> item.getBook().getId()))
                .toList();

        for (OrderItem item : sortedItems) {

            Book book = bookRepository
                    .findByIdForUpdate(item.getBook().getId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Book not found"));

            book.restoreStock(item.getQuantity());
        }

        order.cancel();

        BusinessEvents.afterCommit(() -> {
            log.info("order.cancelled userId={} orderId={}",
                    order.getUser().getId(), order.getId());
            sortedItems.forEach(item -> log.info(
                    "inventory.restored orderId={} bookId={} quantity={}",
                    order.getId(), item.getBook().getId(), item.getQuantity()));
        });

        return toOrderResponse(order);
    }

    private Order findOrder(String email, Long orderId) {

        return orderRepository
                .findByIdAndUserEmail(orderId, email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found"));
    }

    private OrderResponse toOrderResponse(Order order) {

        List<OrderItemResponse> items = order.getItems()
                .stream()
                .map(item -> new OrderItemResponse(
                        item.getBook().getId(),
                        item.getBookTitle(),
                        item.getQuantity(),
                        item.getUnitPrice(),
                        item.getSubtotal()
                ))
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getCreatedAt(),
                items,
                PaymentResponse.from(order.getPayment())
        );
    }
}
