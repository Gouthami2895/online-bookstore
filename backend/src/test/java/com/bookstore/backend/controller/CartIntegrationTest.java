package com.bookstore.backend.controller;

import com.bookstore.backend.repository.BookRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request
        .SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request
        .MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result
        .MockMvcResultMatchers.*;
import com.bookstore.backend.entity.Book;
import java.math.BigDecimal;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CartIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookRepository bookRepository;

    private MockHttpSession session;
    private Long bookId;

    @BeforeEach
    void setUp() throws Exception {

        Book book = new Book(
                null,
                "Java Basics",
                "Test Author",
                new BigDecimal("500.00")
        );

        book.setStockQuantity(20);

        bookId = bookRepository.saveAndFlush(book).getId();

        session = registerAndLogin("cart@example.com");
    }

    private MockHttpSession registerAndLogin(String email)
            throws Exception {

        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Cart User",
                                    "email": "%s",
                                    "password": "Password@123"
                                }
                                """.formatted(email)))
                .andExpect(status().isCreated());

        MvcResult result = mockMvc.perform(
                        post("/api/auth/login")
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                                .param("email", email)
                                .param("password", "Password@123"))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession loginSession =
                (MockHttpSession) result.getRequest()
                        .getSession(false);

        assertNotNull(loginSession);

        return loginSession;
    }

    private void addBook(int quantity) throws Exception {

        mockMvc.perform(post("/api/cart/items")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "bookId": %d,
                                    "quantity": %d
                                }
                                """.formatted(bookId, quantity)))
                .andExpect(status().isNoContent());
    }

    @Test
    void shouldAddBookAndRetrieveCart() throws Exception {

        addBook(2);

        mockMvc.perform(get("/api/cart")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].bookId").value(bookId))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].stockQuantity").value(20))
                .andExpect(jsonPath("$.totalQuantity").value(2));
    }

    @Test
    void shouldIncreaseQuantityWhenSameBookAdded()
            throws Exception {

        addBook(2);
        addBook(3);

        mockMvc.perform(get("/api/cart")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.totalQuantity").value(5));
    }

    @Test
    void shouldUpdateCartQuantity() throws Exception {

        addBook(2);

        mockMvc.perform(put("/api/cart/items/{bookId}", bookId)
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantity": 5}
                                """))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/cart")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(5));
    }

    @Test
    void shouldRemoveBook() throws Exception {

        addBook(2);

        mockMvc.perform(delete("/api/cart/items/{bookId}", bookId)
                        .session(session)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/cart")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void shouldClearCart() throws Exception {

        addBook(2);

        mockMvc.perform(delete("/api/cart")
                        .session(session)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/cart")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(0));
    }

    @Test
    void shouldRejectUnauthenticatedRequest() throws Exception {

        mockMvc.perform(get("/api/cart"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectInvalidQuantity() throws Exception {

        mockMvc.perform(post("/api/cart/items")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "bookId": %d,
                                    "quantity": 0
                                }
                                """.formatted(bookId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.validationErrors.quantity").exists());
    }

    @Test
    void shouldKeepUserCartsSeparate() throws Exception {

        addBook(2);

        MockHttpSession anotherSession =
                registerAndLogin("another@example.com");

        mockMvc.perform(get("/api/cart")
                        .session(anotherSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));

        mockMvc.perform(
                        delete("/api/cart/items/{bookId}", bookId)
                                .session(anotherSession)
                                .with(csrf()))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/cart")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(2));
    }

    @Test
    void shouldRejectStockConflictWithoutChangingCart() throws Exception {
        addBook(3);
        mockMvc.perform(post("/api/cart/items").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bookId":%d,"quantity":18}
                                """.formatted(bookId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Insufficient stock for Java Basics"));

        mockMvc.perform(get("/api/cart").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(3))
                .andExpect(jsonPath("$.totalPrice").value(1500));
    }

    @Test
    void shouldAllowQuantityReductionWhenAvailableStockFalls() throws Exception {
        addBook(5);
        Book book = bookRepository.findById(bookId).orElseThrow();
        book.setStockQuantity(3);
        bookRepository.saveAndFlush(book);

        mockMvc.perform(put("/api/cart/items/{bookId}", bookId).session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":3}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(put("/api/cart/items/{bookId}", bookId).session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":4}"))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/cart").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.items[0].stockQuantity").value(3));
    }
}
