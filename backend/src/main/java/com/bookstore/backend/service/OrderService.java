package com.bookstore.backend.service;

import com.bookstore.backend.dto.OrderItemResponse;
import com.bookstore.backend.dto.OrderResponse;
import com.bookstore.backend.entity.CartItem;
import com.bookstore.backend.entity.Order;
import com.bookstore.backend.entity.User;
import com.bookstore.backend.repository.BookRepository;
import com.bookstore.backend.repository.CartItemRepository;
import com.bookstore.backend.repository.OrderRepository;
import com.bookstore.backend.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.bookstore.backend.entity.Book;
import com.bookstore.backend.entity.OrderItem;
import java.util.Comparator;

import java.util.List;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartItemRepository cartItemRepository;
    private final UserRepository userRepository;
    private final BookRepository bookRepository;

    public OrderService(
            OrderRepository orderRepository,
            CartItemRepository cartItemRepository,
            UserRepository userRepository,
            BookRepository bookRepository) {

        this.orderRepository = orderRepository;
        this.cartItemRepository = cartItemRepository;
        this.userRepository = userRepository;
        this.bookRepository = bookRepository;
    }

    @Transactional
    public OrderResponse placeOrder(String email) {

        User user = userRepository.findUserByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));

        List<CartItem> cartItems =
                cartItemRepository.findAllByUserEmail(email);

        if (cartItems.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Cart is empty");
        }

        Order order = new Order(user);

        List<CartItem> sortedItems = cartItems.stream()
                .sorted(Comparator.comparing(
                        item -> item.getBook().getId()))
                .toList();

        for (CartItem cartItem : sortedItems) {

            Book book = bookRepository
                    .findByIdForUpdate(cartItem.getBook().getId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Book not found"));

            int quantity = cartItem.getQuantity();

            if (!book.hasEnoughStock(quantity)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Insufficient stock for " + book.getTitle());
            }

            book.reduceStock(quantity);

            order.addItem(book, quantity);
        }

        Order savedOrder = orderRepository.save(order);

        cartItemRepository.deleteAll(cartItems);

        return toOrderResponse(savedOrder);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrders(String email) {

        return orderRepository
                .findAllByUserEmailOrderByCreatedAtDesc(email)
                .stream()
                .map(this::toOrderResponse)
                .toList();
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
                items
        );
    }
}