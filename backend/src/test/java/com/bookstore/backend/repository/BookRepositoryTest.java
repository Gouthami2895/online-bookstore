package com.bookstore.backend.repository;

import com.bookstore.backend.entity.Book;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class BookRepositoryTest {

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void shouldSaveAndRetrieveBook() {

        // Arrange
        Book book = new Book(
                null,
                "Clean Code",
                "Robert C. Martin",
                new BigDecimal("599.00")
        );

        book.setStockQuantity(20);
        Book savedBook = bookRepository.saveAndFlush(book);
        entityManager.clear();

        // Act
        List<Book> books = bookRepository.findAll();

        // Assert
        assertNotNull(savedBook.getId());
        assertEquals(1, books.size());

        Book retrievedBook = books.get(0);

        assertEquals(savedBook.getId(), retrievedBook.getId());
        assertEquals("Clean Code", retrievedBook.getTitle());
        assertEquals("Robert C. Martin", retrievedBook.getAuthor());
        assertEquals(new BigDecimal("599.00"),
                retrievedBook.getPrice());
        assertEquals(20, retrievedBook.getStockQuantity());
    }

    @Test
    void shouldReturnEmptyListWhenNoBooksExist() {

        // Act
        List<Book> books = bookRepository.findAll();

        // Assert
        assertTrue(books.isEmpty());
    }

    @Test
    void searchMatchesTitleOrAuthorCaseInsensitivelyBeforePagination() {
        saveBook("A Unrelated", "Writer One");
        saveBook("B Match title", "Writer Two");
        saveBook("C Other", "mAtCh author");

        var page = bookRepository.searchByTitleOrAuthor("match",
                PageRequest.of(1, 1, Sort.by("title").ascending()));

        assertEquals(2, page.getTotalElements());
        assertEquals(2, page.getTotalPages());
        assertEquals("C Other", page.getContent().get(0).getTitle());
    }

    private void saveBook(String title, String author) {
        Book book = new Book(null, title, author, new BigDecimal("10.00"));
        book.setStockQuantity(2);
        bookRepository.save(book);
    }
}
