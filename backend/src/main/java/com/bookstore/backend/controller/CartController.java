package com.bookstore.backend.controller;

import com.bookstore.backend.dto.AddToCartRequest;
import com.bookstore.backend.dto.CartResponse;
import com.bookstore.backend.dto.UpdateCartRequest;
import com.bookstore.backend.service.CartService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addItem(
            Authentication authentication,
            @Valid @RequestBody AddToCartRequest request) {

        cartService.addItem(
                authentication.getName(), request);
    }

    @GetMapping
    public CartResponse getCart(
            Authentication authentication) {

        return cartService.getCart(
                authentication.getName());
    }

    @PutMapping("/items/{bookId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateItem(
            Authentication authentication,
            @PathVariable("bookId") Long bookId,
            @Valid @RequestBody UpdateCartRequest request) {

        cartService.updateItem(
                authentication.getName(), bookId, request);
    }

    @DeleteMapping("/items/{bookId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeItem(
            Authentication authentication,
            @PathVariable("bookId") Long bookId) {

        cartService.removeItem(
                authentication.getName(), bookId);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clearCart(
            Authentication authentication) {

        cartService.clearCart(authentication.getName());
    }
}