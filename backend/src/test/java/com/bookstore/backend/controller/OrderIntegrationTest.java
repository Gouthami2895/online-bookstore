package com.bookstore.backend.controller;

import com.bookstore.backend.entity.Book;
import com.bookstore.backend.entity.CartItem;
import com.bookstore.backend.entity.User;
import com.bookstore.backend.repository.BookRepository;
import com.bookstore.backend.repository.CartItemRepository;
import com.bookstore.backend.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@WebAppConfiguration
@Transactional
class OrderIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private CartItemRepository cartItemRepository;

    private MockMvc mockMvc;

    private String email;
    private User testUser;
    private Book testBook;

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        email = UUID.randomUUID() + "@test.com";

        testUser = userRepository.save(
                new User("Test User", email, "password"));

        testBook = bookRepository.save(
                new Book(null, "Java", "Author",
                        new BigDecimal("500.00")));
        testBook.setStockQuantity(20);
    }

    private void addBookToCart() {

        cartItemRepository.save(
                new CartItem(testUser, testBook, 2));
    }

    private Long placeOrder() throws Exception {

        addBookToCart();

        MvcResult result = mockMvc.perform(
                        post("/api/orders")
                                .with(user(email))
                                .with(csrf()))
                .andExpect(status().isCreated())
                .andReturn();

        Number id = JsonPath.read(
                result.getResponse().getContentAsString(),
                "$.id");

        return id.longValue();
    }

    @Test
    void shouldPlaceOrderAndClearCart() throws Exception {

        addBookToCart();

        mockMvc.perform(post("/api/orders")
                        .with(user(email))
                        .with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.totalAmount").value(1000))
                .andExpect(jsonPath("$.items[0].quantity").value(2));

        assertTrue(cartItemRepository
                .findAllByUserEmail(email).isEmpty());
    }

    @Test
    void shouldRejectEmptyCart() throws Exception {

        mockMvc.perform(post("/api/orders")
                        .with(user(email))
                        .with(csrf()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnOrderHistory() throws Exception {

        placeOrder();

        mockMvc.perform(get("/api/orders")
                        .with(user(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("PLACED"));
    }

    @Test
    void shouldReturnOrderDetails() throws Exception {

        Long orderId = placeOrder();

        mockMvc.perform(get("/api/orders/{id}", orderId)
                        .with(user(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orderId))
                .andExpect(jsonPath("$.totalAmount").value(1000));
    }

    @Test
    void shouldNotAccessAnotherUsersOrder() throws Exception {

        Long orderId = placeOrder();

        mockMvc.perform(get("/api/orders/{id}", orderId)
                        .with(user("another@test.com")))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldCancelOrder() throws Exception {

        Long orderId = placeOrder();

        mockMvc.perform(
                        patch("/api/orders/{id}/cancel", orderId)
                                .with(user(email))
                                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void shouldRejectCancellingAnotherUsersOrder()
            throws Exception {

        Long orderId = placeOrder();

        mockMvc.perform(
                        patch("/api/orders/{id}/cancel", orderId)
                                .with(user("another@test.com"))
                                .with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectCancellingOrderTwice() throws Exception {

        Long orderId = placeOrder();

        mockMvc.perform(
                        patch("/api/orders/{id}/cancel", orderId)
                                .with(user(email))
                                .with(csrf()))
                .andExpect(status().isOk());

        mockMvc.perform(
                        patch("/api/orders/{id}/cancel", orderId)
                                .with(user(email))
                                .with(csrf()))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldRejectUnauthenticatedUser() throws Exception {

        mockMvc.perform(get("/api/orders"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectCheckoutWithoutCsrfToken()
            throws Exception {

        mockMvc.perform(post("/api/orders")
                        .with(user(email)))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldReduceStockAfterCheckout() throws Exception {

        placeOrder();

        Book updatedBook = bookRepository
                .findById(testBook.getId())
                .orElseThrow();

        assertEquals(18, updatedBook.getStockQuantity());
    }

    @Test
    void shouldRestoreStockAfterCancellation() throws Exception {

        Long orderId = placeOrder();

        mockMvc.perform(
                        patch("/api/orders/{id}/cancel", orderId)
                                .with(user(email))
                                .with(csrf()))
                .andExpect(status().isOk());

        Book updatedBook = bookRepository
                .findById(testBook.getId())
                .orElseThrow();

        assertEquals(20, updatedBook.getStockQuantity());
    }

    @Test
    void shouldRejectCheckoutWhenStockIsInsufficient()
            throws Exception {

        addBookToCart();

        testBook.setStockQuantity(1);
        bookRepository.saveAndFlush(testBook);

        mockMvc.perform(post("/api/orders")
                        .with(user(email))
                        .with(csrf()))
                .andExpect(status().isConflict());

        assertFalse(cartItemRepository
                .findAllByUserEmail(email).isEmpty());

        assertEquals(1, testBook.getStockQuantity());
    }
}