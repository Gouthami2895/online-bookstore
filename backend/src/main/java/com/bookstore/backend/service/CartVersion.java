package com.bookstore.backend.service;

import com.bookstore.backend.entity.CartItem;
import com.bookstore.backend.entity.Book;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;

final class CartVersion {

    private CartVersion() {
    }

    static String from(List<CartItem> cartItems) {
        return fromItems(cartItems.stream()
                .map(item -> new Item(item.getBook(), item.getQuantity()))
                .toList());
    }

    static String fromItems(List<Item> items) {
        String cart = items.stream()
                .sorted(Comparator.comparing(item -> item.book().getId()))
                .map(item -> item.book().getId() + ":" + item.quantity()
                        + ":" + item.book().getPrice().toPlainString())
                .collect(Collectors.joining(";"));
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256")
                            .digest(cart.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    record Item(Book book, int quantity) { }
}
