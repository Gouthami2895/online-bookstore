package com.bookstore.backend.dto;

import com.bookstore.backend.entity.Payment;
import com.bookstore.backend.entity.PaymentMethod;
import com.bookstore.backend.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentResponse(
        UUID transactionId,
        PaymentMethod method,
        PaymentStatus status,
        BigDecimal amount,
        Instant paidAt
) {
    public static PaymentResponse from(Payment payment) {
        return payment == null ? null : new PaymentResponse(
                payment.getTransactionId(), payment.getMethod(), payment.getStatus(),
                payment.getAmount(), payment.getPaidAt());
    }
}
