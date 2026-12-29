package com.bookstore.backend.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "payments")
public class Payment {
    @Id
    private UUID transactionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentMethod method;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private Instant paidAt;

    protected Payment() {
    }

    public Payment(PaymentMethod method, BigDecimal amount) {
        this.transactionId = UUID.randomUUID();
        this.method = Objects.requireNonNull(method);
        this.status = PaymentStatus.SUCCESS;
        this.amount = Objects.requireNonNull(amount);
        this.paidAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public UUID getTransactionId() {
        return transactionId;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Instant getPaidAt() {
        return paidAt;
    }
}
