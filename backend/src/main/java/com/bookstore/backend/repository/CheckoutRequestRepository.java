package com.bookstore.backend.repository;

import com.bookstore.backend.entity.CheckoutRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CheckoutRequestRepository extends JpaRepository<CheckoutRequest, Long> {

    Optional<CheckoutRequest> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);
}
