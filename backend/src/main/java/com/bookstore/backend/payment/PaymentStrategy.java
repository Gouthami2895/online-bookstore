package com.bookstore.backend.payment;

import com.bookstore.backend.entity.Payment;
import com.bookstore.backend.entity.PaymentMethod;

import java.math.BigDecimal;

public interface PaymentStrategy {
    PaymentMethod method();

    default Payment pay(BigDecimal amount) {
        return new Payment(method(), amount);
    }
}
