package com.bookstore.backend.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Sql("/data.sql")
class BookSearchIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void searchesTitleCaseInsensitivelyAndReturnsFilteredTotal() throws Exception {
        mockMvc.perform(get("/api/books?page=0&size=8&search=clean"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Clean Code"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));

        mockMvc.perform(get("/api/books?page=0&size=8&search=CLEAN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Clean Code"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void searchesAuthorCaseInsensitively() throws Exception {
        mockMvc.perform(get("/api/books?page=0&size=8&search=Robert"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].author").value("Robert C. Martin"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void matchesMixedCaseInsideAuthorName() throws Exception {
        mockMvc.perform(get("/api/books?page=0&size=8&search=oBeR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Clean Code"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void unmatchedSearchReturnsNoBooks() throws Exception {
        mockMvc.perform(get("/api/books?page=0&size=8&search=no-such-book-title"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    @Test
    void emptySearchReturnsAllBooks() throws Exception {
        mockMvc.perform(get("/api/books?page=0&size=8&search="))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(8))
                .andExpect(jsonPath("$.totalElements").value(8));
    }

    @Test
    void filtersBeforePaginationAndReportsFilteredCount() throws Exception {
        mockMvc.perform(get("/api/books?page=1&size=1&search=Design"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Head First Design Patterns"))
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));
    }
}
