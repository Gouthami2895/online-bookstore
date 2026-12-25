package com.bookstore.backend.repository;

import com.bookstore.backend.entity.Book;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface BookRepository
        extends JpaRepository<Book, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Book b WHERE b.id = :id")
    Optional<Book> findByIdForUpdate(@Param("id") Long id);

    @Modifying
    @Query("UPDATE Book b SET b.stockQuantity = b.stockQuantity - :quantity "
            + "WHERE b.id = :id AND b.stockQuantity >= :quantity")
    int deductStockIfAvailable(@Param("id") Long id, @Param("quantity") int quantity);

    @Query("SELECT b FROM Book b WHERE "
            + "LOWER(b.title) LIKE LOWER(CONCAT('%', :search, '%')) "
            + "OR LOWER(b.author) LIKE LOWER(CONCAT('%', :search, '%'))")
    Page<Book> searchByTitleOrAuthor(
            @Param("search") String search, Pageable pageable);
}
