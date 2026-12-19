package com.bookstore.backend.repository;

import com.bookstore.backend.entity.Order;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface OrderRepository
        extends JpaRepository<Order, Long> {

    List<Order> findAllByUserEmailOrderByCreatedAtDesc(
            String email);

    Optional<Order> findByIdAndUserEmail(
            Long id, String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findOrderByIdAndUserEmail(
            Long id, String email);
}