package com.bookstore.backend.payment;

import com.bookstore.backend.entity.PaymentMethod;
import com.bookstore.backend.entity.PaymentStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PaymentServiceTest {
    @Test
    void selectsEachStrategyAndCreatesUniquePayments() {
        var service = new PaymentService(List.of(
                new CreditCardPayment(), new DebitCardPayment(), new UpiPayment()));
        var ids = new HashSet<UUID>();
        for (PaymentMethod method : PaymentMethod.values()) {
            var payment = service.pay(method, BigDecimal.TEN);
            assertEquals(method, payment.getMethod());
            assertEquals(PaymentStatus.SUCCESS, payment.getStatus());
            assertEquals(BigDecimal.TEN, payment.getAmount());
            assertTrue(ids.add(payment.getTransactionId()));
        }
    }
}
