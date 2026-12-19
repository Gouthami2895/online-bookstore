package com.bookstore.backend.repository;

import com.bookstore.backend.entity.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CartItemRepository
        extends JpaRepository<CartItem, Long> {

    List<CartItem> findAllByUser_Email(String email);

    Optional<CartItem> findByUser_EmailAndBook_Id(
            String email, Long bookId);

    void deleteAllByUser_Email(String email);
}