package com.bookstore.backend.dto;

import com.bookstore.backend.entity.PaymentMethod;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CheckoutConfirmationRequest(
        @NotBlank
        @Size(max = 64)
        String cartVersion,
        @NotNull PaymentMethod paymentMethod
) {
}
