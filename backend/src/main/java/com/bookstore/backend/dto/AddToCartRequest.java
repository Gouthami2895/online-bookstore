package com.bookstore.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AddToCartRequest(

        @NotNull
        @Positive
        Long bookId,

        @Min(1)
        @Max(99)
        int quantity
) {
}