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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Pageable;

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

        when(bookRepository.findAll(any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(book)));

        // Act
        var result = bookService.getAllBooks(PageRequest.of(0, 20), null);

        // Assert
        assertEquals(1, result.getContent().size());
        assertEquals(1L, result.getContent().get(0).id());
        assertEquals("Clean Code", result.getContent().get(0).title());
        assertEquals("Robert C. Martin", result.getContent().get(0).author());
        assertEquals(new BigDecimal("599.00"),
                result.getContent().get(0).price());
        assertEquals(20, result.getContent().get(0).stockQuantity());
    }

    @Test
    void shouldReturnEmptyListWhenNoBooksExist() {

        // Arrange
        when(bookRepository.findAll(any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of()));

        // Act
        var result = bookService.getAllBooks(PageRequest.of(0, 20), null);

        // Assert
        assertTrue(result.isEmpty());
    }

    @Test
    void capsRequestedPageSizeAtOneHundredAndAddsStableIdSort() {
        when(bookRepository.findAll(any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of()));

        bookService.getAllBooks(PageRequest.of(2, 500), null);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(bookRepository).findAll(captor.capture());
        assertEquals(100, captor.getValue().getPageSize());
        assertTrue(captor.getValue().getSort().stream()
                .anyMatch(order -> order.getProperty().equals("id")));
    }

    @Test
    void trimsAndAppliesOptionalSearchBeforeReturningPage() {
        when(bookRepository.searchByTitleOrAuthor(eq("JAVA"), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of()));

        var result = bookService.getAllBooks(PageRequest.of(0, 10), "  JAVA  ");

        assertTrue(result.isEmpty());
        verify(bookRepository).searchByTitleOrAuthor(eq("JAVA"), any(PageRequest.class));
        verify(bookRepository, never()).findAll(any(PageRequest.class));
    }
}
