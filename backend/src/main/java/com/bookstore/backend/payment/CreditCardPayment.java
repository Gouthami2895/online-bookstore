package com.bookstore.backend.payment;

import com.bookstore.backend.entity.PaymentMethod;
import org.springframework.stereotype.Component;

@Component
public class CreditCardPayment implements PaymentStrategy {
    @Override
    public PaymentMethod method() {
        return PaymentMethod.CREDIT_CARD;
    }
}
