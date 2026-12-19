package com.bookstore.backend.service;

import com.bookstore.backend.dto.BookResponse;
import com.bookstore.backend.entity.Book;
import com.bookstore.backend.repository.BookRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookServiceTest {

    @Mock
    private BookRepository bookRepository;

    @InjectMocks
    private BookService bookService;

    @Test
    void shouldReturnAllAvailableBooks() {

        // Arrange
        Book book = new Book(
                1L,
                "Clean Code",
                "Robert C. Martin",
                new BigDecimal("599.00")
        );

        book.setStockQuantity(20);

        when(bookRepository.findAll())
                .thenReturn(List.of(book));

        // Act
        List<BookResponse> result = bookService.getAllBooks();

        // Assert
        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).id());
        assertEquals("Clean Code", result.get(0).title());
        assertEquals("Robert C. Martin", result.get(0).author());
        assertEquals(new BigDecimal("599.00"),
                result.get(0).price());
        assertEquals(20, result.get(0).stockQuantity());
    }

    @Test
    void shouldReturnEmptyListWhenNoBooksExist() {

        // Arrange
        when(bookRepository.findAll())
                .thenReturn(List.of());

        // Act
        List<BookResponse> result = bookService.getAllBooks();

        // Assert
        assertTrue(result.isEmpty());
    }
}