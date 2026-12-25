package com.bookstore.backend.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PaginationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void rejectsUnsupportedBookSortPropertyAsBadRequest() throws Exception {
        mockMvc.perform(get("/api/books?sort=unknown,asc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsUnsupportedOrderSortPropertyAsBadRequest() throws Exception {
        mockMvc.perform(get("/api/orders?sort=unknown,asc").with(user("reader@example.com")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsInvalidBookPageNumberAsBadRequest() throws Exception {
        mockMvc.perform(get("/api/books?page=-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsNonPositivePageSizeAsBadRequest() throws Exception {
        mockMvc.perform(get("/api/books?size=0"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsInvalidOrderPageNumberAsBadRequest() throws Exception {
        mockMvc.perform(get("/api/orders?page=-1").with(user("reader@example.com")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void acceptsSupportedBookAndOrderSortProperties() throws Exception {
        mockMvc.perform(get("/api/books?sort=price,desc"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/orders?sort=createdAt,desc").with(user("reader@example.com")))
                .andExpect(status().isOk());
    }
}
