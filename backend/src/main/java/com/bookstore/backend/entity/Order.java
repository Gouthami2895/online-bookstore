package com.bookstore.backend.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders", indexes = {
        @Index(name = "idx_orders_user_created", columnList = "user_id, created_at")
})
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @OneToOne(cascade = CascadeType.ALL)
    @JoinColumn(name = "payment_id", unique = true)
    private Payment payment;

    @OneToMany(
            mappedBy = "order",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<OrderItem> items = new ArrayList<>();

    protected Order() {
    }

    public Order(User user) {
        this.user = user;
        this.status = OrderStatus.PLACED;
        this.totalAmount = BigDecimal.ZERO;
        this.createdAt = Instant.now();
    }

    public void addItem(Book book, int quantity) {

        if (payment != null) {
            throw new IllegalStateException("Cannot change a paid order");
        }
        OrderItem item = new OrderItem(this, book, quantity);

        items.add(item);

        totalAmount = totalAmount.add(item.getSubtotal());
    }

    public void recordPayment(Payment payment) {
        if (this.payment != null || status != OrderStatus.PLACED) {
            throw new IllegalStateException("Order cannot accept payment");
        }
        if (totalAmount.compareTo(payment.getAmount()) != 0) {
            throw new IllegalArgumentException("Payment must match the order total");
        }
        this.payment = payment;
    }

    public Payment getPayment() {
        return payment;
    }

    public boolean canCancel() {
        return status == OrderStatus.PLACED;
    }

    public void cancel() {

        if (!canCancel()) {
            throw new IllegalStateException(
                    "Order cannot be cancelled");
        }

        this.status = OrderStatus.CANCELLED;
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<OrderItem> getItems() {
        return List.copyOf(items);
    }
}
