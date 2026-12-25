package com.bookstore.backend.service;

import com.bookstore.backend.dto.*;
import com.bookstore.backend.entity.Book;
import com.bookstore.backend.entity.CartItem;
import com.bookstore.backend.entity.User;
import com.bookstore.backend.repository.BookRepository;
import com.bookstore.backend.repository.CartItemRepository;
import com.bookstore.backend.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional
public class CartService {

    private static final Logger log = LoggerFactory.getLogger(CartService.class);

    private final CartItemRepository cartItemRepository;
    private final BookRepository bookRepository;
    private final UserRepository userRepository;

    public CartService(
            CartItemRepository cartItemRepository,
            BookRepository bookRepository,
            UserRepository userRepository) {

        this.cartItemRepository = cartItemRepository;
        this.bookRepository = bookRepository;
        this.userRepository = userRepository;
    }

    public void addItem(String email, AddToCartRequest request) {

        User user = lockUser(email);

        var existing = cartItemRepository
                .findByUser_EmailAndBook_Id(
                        email, request.bookId());

        int newQuantity = existing.map(CartItem::getQuantity).orElse(0)
                + request.quantity();

        validateQuantity(newQuantity);
        Book book = bookRepository.findByIdForUpdate(request.bookId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Book not found"));
        // Cart stock checks are advisory; cart contents do not reserve inventory.
        validateStock(book, newQuantity, user.getId());

        CartItem item = existing.orElseGet(() -> new CartItem(user, book, newQuantity));
        if (existing.isPresent()) {
            item.setQuantity(newQuantity);
        }
        cartItemRepository.save(item);
        BusinessEvents.afterCommit(() -> log.info(
                "cart.item.added userId={} bookId={} quantity={}",
                user.getId(), book.getId(), newQuantity));
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(String email) {

        List<CartItem> cartItems = cartItemRepository.findAllByUserEmail(email);
        List<CartItemResponse> items = cartItems.stream()
                        .map(this::toResponse)
                        .toList();

        int totalQuantity = items.stream()
                .mapToInt(CartItemResponse::quantity)
                .sum();

        BigDecimal totalPrice = items.stream()
                .map(CartItemResponse::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new CartResponse(items, totalQuantity, totalPrice,
                CartVersion.from(cartItems));
    }

    public void updateItem(
            String email,
            Long bookId,
            UpdateCartRequest request) {

        validateQuantity(request.quantity());

        User user = lockUser(email);

        CartItem item = findCartItem(email, bookId);

        Book book = bookRepository.findByIdForUpdate(bookId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Book not found"));
        if (request.quantity() > item.getQuantity()) {
            validateStock(book, request.quantity(), user.getId());
        }

        item.setQuantity(request.quantity());

        cartItemRepository.save(item);
        BusinessEvents.afterCommit(() -> log.info(
                "cart.item.updated userId={} bookId={} quantity={}",
                user.getId(), bookId, request.quantity()));
    }

    public void removeItem(String email, Long bookId) {

        User user = lockUser(email);

        CartItem item = findCartItem(email, bookId);

        cartItemRepository.delete(item);
        BusinessEvents.afterCommit(() -> log.info(
                "cart.item.removed userId={} bookId={}", user.getId(), bookId));
    }

    public void clearCart(String email) {

        User user = lockUser(email);

        cartItemRepository.deleteAllByUser_Email(email);
        BusinessEvents.afterCommit(() -> log.info(
                "cart.cleared userId={}", user.getId()));
    }

    private User lockUser(String email) {

        return userRepository.findUserByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));
    }

    private void validateStock(Book book, int quantity, Long userId) {

        if (!book.hasEnoughStock(quantity)) {
            log.warn("cart.stock_check.failed userId={} bookId={} quantity={}",
                    userId, book.getId(), quantity);
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Insufficient stock for " + book.getTitle());
        }
    }

    private CartItem findCartItem(
            String email, Long bookId) {

        return cartItemRepository
                .findByUser_EmailAndBook_Id(email, bookId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Cart item not found"));
    }

    private void validateQuantity(int quantity) {

        if (quantity < 1 || quantity > 99) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Quantity must be between 1 and 99");
        }
    }

    private CartItemResponse toResponse(CartItem item) {

        Book book = item.getBook();

        BigDecimal subtotal = book.getPrice()
                .multiply(BigDecimal.valueOf(item.getQuantity()));

        return new CartItemResponse(
                book.getId(),
                book.getTitle(),
                book.getPrice(),
                book.getStockQuantity(),
                item.getQuantity(),
                subtotal
        );
    }
}
