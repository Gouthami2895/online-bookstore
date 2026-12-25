package com.bookstore.backend.dto;

import java.math.BigDecimal;

public record CartItemResponse(
        Long bookId,
        String title,
        BigDecimal price,
        int stockQuantity,
        int quantity,
        BigDecimal subtotal
) {
}
