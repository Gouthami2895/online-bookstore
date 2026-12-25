package com.bookstore.backend.controller;

import com.bookstore.backend.dto.BookResponse;
import com.bookstore.backend.service.BookService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BookController.class)
@AutoConfigureMockMvc(addFilters = false)
class BookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookService bookService;

    @Test
    void shouldReturnAllBooks() throws Exception {

        // Arrange
        BookResponse book = new BookResponse(
                1L,
                "Clean Code",
                "Robert C. Martin",
                new BigDecimal("599.00"),
                20
        );

        when(bookService.getAllBooks(any(), any()))
                .thenReturn(new PageImpl<>(List.of(book),
                        PageRequest.of(0, 20, Sort.by("title", "id")), 1));

        // Act and Assert
        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(content()
                        .contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Clean Code"))
                .andExpect(jsonPath("$.content[0].author").value("Robert C. Martin"))
                .andExpect(jsonPath("$.content[0].price").value(599.00))
                .andExpect(jsonPath("$.content[0].stockQuantity").value(20))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void shouldReturnEmptyCatalog() throws Exception {

        // Arrange
        when(bookService.getAllBooks(any(), any()))
                .thenReturn(new PageImpl<>(List.of()));

        // Act and Assert
        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void shouldForwardOptionalSearchQuery() throws Exception {
        when(bookService.getAllBooks(any(), org.mockito.ArgumentMatchers.eq("JAVA")))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        mockMvc.perform(get("/api/books?search=JAVA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());

        org.mockito.Mockito.verify(bookService).getAllBooks(any(),
                org.mockito.ArgumentMatchers.eq("JAVA"));
    }
}
