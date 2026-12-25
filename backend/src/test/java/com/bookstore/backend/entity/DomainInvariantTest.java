package com.bookstore.backend.entity;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class DomainInvariantTest {

    private final User user = new User("Reader", "reader@example.com", "encoded");
    private final Book book = new Book(1L, "Book", "Author", new BigDecimal("12.50"));

    @Test
    void cartItemRejectsQuantityOutsideOneToNinetyNine() {
        assertThrows(IllegalArgumentException.class, () -> new CartItem(user, book, 0));
        assertThrows(IllegalArgumentException.class, () -> new CartItem(user, book, 100));
        CartItem item = new CartItem(user, book, 1);
        assertThrows(IllegalArgumentException.class, () -> item.setQuantity(-1));
        assertThrows(IllegalArgumentException.class, () -> item.setQuantity(100));
    }

    @Test
    void orderItemRejectsQuantityOutsideOneToNinetyNine() {
        Order order = new Order(user);
        assertThrows(IllegalArgumentException.class, () -> new OrderItem(order, book, 0));
        assertThrows(IllegalArgumentException.class, () -> new OrderItem(order, book, 100));
    }

    @Test
    void bookCannotHaveNegativeStock() {
        assertThrows(IllegalArgumentException.class, () -> book.setStockQuantity(-1));
        book.setStockQuantity(2);
        assertThrows(IllegalArgumentException.class, () -> book.reduceStock(3));
        assertEquals(2, book.getStockQuantity());
    }

    @Test
    void placedOrderCanOnlyTransitionToCancelledOnce() {
        Order order = new Order(user);
        order.cancel();
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertThrows(IllegalStateException.class, order::cancel);
        assertEquals(2, OrderStatus.values().length);
    }
}
