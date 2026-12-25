package com.bookstore.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CheckoutConfirmationRequest(
        @NotBlank
        @Size(max = 64)
        String cartVersion
) {
}
