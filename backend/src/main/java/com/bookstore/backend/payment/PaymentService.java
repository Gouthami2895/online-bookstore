package com.bookstore.backend.payment;

import com.bookstore.backend.entity.Payment;
import com.bookstore.backend.entity.PaymentMethod;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class PaymentService {
    private final Map<PaymentMethod, PaymentStrategy> strategies;

    public PaymentService(List<PaymentStrategy> strategies) {
        this.strategies = strategies.stream().collect(
                Collectors.toUnmodifiableMap(PaymentStrategy::method, Function.identity()));
    }

    public Payment pay(PaymentMethod method, BigDecimal amount) {
        PaymentStrategy strategy = strategies.get(method);
        if (strategy == null) {
            throw new IllegalArgumentException("Unsupported payment method");
        }
        return strategy.pay(amount);
    }
}
