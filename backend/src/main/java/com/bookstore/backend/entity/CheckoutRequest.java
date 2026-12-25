package com.bookstore.backend.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "checkout_requests", uniqueConstraints =
        @UniqueConstraint(name = "uk_checkout_user_key", columnNames = {"user_id", "idempotency_key"}))
public class CheckoutRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "cart_fingerprint", nullable = false, length = 2048)
    private String cartFingerprint;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    private Order order;

    protected CheckoutRequest() {
    }

    public CheckoutRequest(User user, String idempotencyKey, String cartFingerprint, Order order) {
        this.user = user;
        this.idempotencyKey = idempotencyKey;
        this.cartFingerprint = cartFingerprint;
        this.order = order;
    }

    public String getCartFingerprint() {
        return cartFingerprint;
    }

    public Order getOrder() {
        return order;
    }
}
