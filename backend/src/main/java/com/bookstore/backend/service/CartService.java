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

import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional
public class CartService {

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

        Book book = bookRepository.findById(request.bookId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Book not found"));

        CartItem item = cartItemRepository
                .findByUser_EmailAndBook_Id(
                        email, request.bookId())
                .orElseGet(() -> new CartItem(user, book, 0));

        int newQuantity = item.getQuantity()
                + request.quantity();

        validateQuantity(newQuantity);
        validateStock(book, newQuantity);

        item.setQuantity(newQuantity);

        cartItemRepository.save(item);
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(String email) {

        List<CartItemResponse> items =
                cartItemRepository.findAllByUserEmail(email)
                        .stream()
                        .map(this::toResponse)
                        .toList();

        int totalQuantity = items.stream()
                .mapToInt(CartItemResponse::quantity)
                .sum();

        BigDecimal totalPrice = items.stream()
                .map(CartItemResponse::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new CartResponse(
                items, totalQuantity, totalPrice);
    }

    public void updateItem(
            String email,
            Long bookId,
            UpdateCartRequest request) {

        validateQuantity(request.quantity());

        lockUser(email);

        CartItem item = findCartItem(email, bookId);

        validateStock(item.getBook(), request.quantity());

        item.setQuantity(request.quantity());

        cartItemRepository.save(item);
    }

    public void removeItem(String email, Long bookId) {

        lockUser(email);

        CartItem item = findCartItem(email, bookId);

        cartItemRepository.delete(item);
    }

    public void clearCart(String email) {

        lockUser(email);

        cartItemRepository.deleteAllByUser_Email(email);
    }

    private User lockUser(String email) {

        return userRepository.findUserByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));
    }

    private void validateStock(Book book, int quantity) {

        if (!book.hasEnoughStock(quantity)) {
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
                item.getQuantity(),
                subtotal
        );
    }
}