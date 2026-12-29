package com.bookstore.backend.controller;

import jakarta.persistence.PersistenceException;
import com.bookstore.backend.entity.PaymentMethod;
import com.bookstore.backend.service.OrderService;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.support.TransactionTemplate;
import com.bookstore.backend.entity.Book;
import com.bookstore.backend.entity.CartItem;
import com.bookstore.backend.entity.User;
import com.bookstore.backend.repository.BookRepository;
import com.bookstore.backend.repository.CartItemRepository;
import com.bookstore.backend.repository.UserRepository;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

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
import static org.junit.jupiter.api.Assertions.assertNotEquals;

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

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private OrderService orders;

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

        Book book = new Book(null, "Java", "Author", new BigDecimal("500.00"));
        book.setStockQuantity(20);
        testBook = bookRepository.saveAndFlush(book);
    }

    private void addBookToCart() {

        cartItemRepository.save(
                new CartItem(testUser, testBook, 2));
    }

    private Long placeOrder() throws Exception {

        addBookToCart();
        MvcResult result = checkout(UUID.randomUUID().toString(), cartVersion());
        assertEquals(201, result.getResponse().getStatus());

        Number id = JsonPath.read(
                result.getResponse().getContentAsString(),
                "$.id");

        return id.longValue();
    }

    private String cartVersion() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/cart").with(user(email)))
                .andExpect(status().isOk()).andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.cartVersion");
    }

    private MvcResult checkout(String key, String version) throws Exception {
        return mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", key)
                        .contentType("application/json")
                        .content("{\"paymentMethod\":\"UPI\",\"cartVersion\":\"%s\"}".formatted(version))
                        .with(user(email)).with(csrf()))
                .andReturn();
    }

    private long count(String entity) {
        return entityManager.createQuery("select count(e) from " + entity + " e", Long.class)
                .getSingleResult();
    }

    @Test
    void requiresSupportedMethod() throws Exception {
        addBookToCart();
        String version = cartVersion();
        for (String method : new String[]{"", ",\"paymentMethod\":\"CASH\"", ",\"paymentMethod\":0"}) {
            mockMvc.perform(post("/api/orders").with(user(email)).with(csrf())
                            .header("Idempotency-Key", "invalid")
                            .contentType("application/json")
                            .content("{\"cartVersion\":\"" + version + "\"" + method + "}"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void paymentSurvivesReplayHistoryAndCancellation() throws Exception {
        long before = count("Payment");
        addBookToCart();
        String version = cartVersion();
        String body = checkout("original", version).getResponse().getContentAsString();
        String transaction = JsonPath.read(body, "$.payment.transactionId");
        UUID.fromString(transaction);
        Number id = JsonPath.read(body, "$.id");
        entityManager.flush();
        entityManager.clear();
        String replay = checkout("original", version).getResponse().getContentAsString();
        assertEquals(transaction, (String) JsonPath.read(replay, "$.payment.transactionId"));
        assertEquals(before + 1, count("Payment"));
        mockMvc.perform(post("/api/orders").with(user(email)).with(csrf())
                        .header("Idempotency-Key", "original")
                        .contentType("application/json")
                        .content("{\"cartVersion\":\"%s\",\"paymentMethod\":\"DEBIT_CARD\"}".formatted(version)))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/orders/{id}", id).with(user(email)))
                .andExpect(jsonPath("$.payment.transactionId").value(transaction))
                .andExpect(jsonPath("$.payment.amount").value(1000))
                .andExpect(jsonPath("$.payment.paidAt").isNotEmpty());
        mockMvc.perform(patch("/api/orders/{id}/cancel", id).with(user(email)).with(csrf()))
                .andExpect(jsonPath("$.payment.transactionId").value(transaction));
        mockMvc.perform(get("/api/orders").with(user(email)))
                .andExpect(jsonPath("$.content[0].payment.transactionId").value(transaction))
                .andExpect(jsonPath("$.content[0].payment.status").value("SUCCESS"));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void persistenceFailureRollsBackCheckout() throws Exception {
        addBookToCart();
        String version = cartVersion();
        long payments = count("Payment");
        long placed = count("Order");
        assertThrows(PersistenceException.class, () ->
                transactions.executeWithoutResult(status -> {
                    var order = orders.placeOrder(email, PaymentMethod.UPI, "rollback", version);
                    entityManager.flush();
                    // Force a duplicate primary key after the whole checkout has been flushed.
                    entityManager.createNativeQuery("""
                            insert into payments select * from payments where transaction_id = :id
                            """)
                            .setParameter("id", order.payment().transactionId())
                            .executeUpdate();
                }));
        assertEquals(payments, count("Payment"));
        assertEquals(placed, count("Order"));
        assertEquals(20, bookRepository.findById(testBook.getId()).orElseThrow().getStockQuantity());
        assertEquals(version, cartVersion());
    }

    @ParameterizedTest
    @EnumSource(PaymentMethod.class)
    void shouldPlaceOrderAndClearCart(PaymentMethod method) throws Exception {

        addBookToCart();

        mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType("application/json")
                        .content("{\"paymentMethod\":\"%s\",\"cartVersion\":\"%s\"}".formatted(method, cartVersion()))
                        .with(user(email))
                        .with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.totalAmount").value(1000))
                .andExpect(jsonPath("$.payment.method").value(method.name()))
                .andExpect(jsonPath("$.payment.status").value("SUCCESS"))
                .andExpect(jsonPath("$.payment.amount").value(1000))
                .andExpect(jsonPath("$.items[0].quantity").value(2));

        assertTrue(cartItemRepository
                .findAllByUserEmail(email).isEmpty());
    }

    @Test
    void shouldRejectEmptyCart() throws Exception {

        mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType("application/json")
                        .content("{\"paymentMethod\":\"UPI\",\"cartVersion\":\"%s\"}".formatted(cartVersion()))
                        .with(user(email))
                        .with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message")
                        .value("Cart is empty"))
                .andExpect(jsonPath("$.path")
                        .value("/api/orders"));
    }

    @Test
    void shouldRejectMissingCartVersionInCheckoutBody() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType("application/json")
                        .content("{\"paymentMethod\":\"UPI\",\"cartVersion\":\"\"}")
                        .with(user(email)).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.validationErrors.cartVersion").exists());
    }

    @Test
    void shouldReturnOrderHistory() throws Exception {

        placeOrder();

        mockMvc.perform(get("/api/orders")
                        .with(user(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].payment.method").value("UPI"))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].status").value("PLACED"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void orderHistoryPaginationIncludesMetadataAndOnlyCurrentUsersOrders() throws Exception {
        placeOrder();
        String anotherEmail = UUID.randomUUID() + "@test.com";
        userRepository.save(new User("Another User", anotherEmail, "password"));

        mockMvc.perform(get("/api/orders?page=0&size=1").with(user(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/orders").with(user(anotherEmail)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void checkoutRejectsChangedPriceUntilCartIsRefreshed() throws Exception {
        addBookToCart();
        long payments = count("Payment");
        long placed = count("Order");
        String displayedVersion = cartVersion();
        entityManager.createNativeQuery("UPDATE books SET price = 600.00 WHERE id = :id")
                .setParameter("id", testBook.getId()).executeUpdate();
        entityManager.clear();
        String currentVersion = cartVersion();
        assertNotEquals(displayedVersion, currentVersion);

        mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType("application/json")
                        .content("{\"paymentMethod\":\"UPI\",\"cartVersion\":\"%s\"}".formatted(displayedVersion))
                        .with(user(email)).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Cart prices or quantities changed. Refresh the cart and confirm checkout again."));
        assertEquals(payments, count("Payment"));
        assertEquals(placed, count("Order"));
        assertEquals(20, bookRepository.findById(testBook.getId()).orElseThrow().getStockQuantity());
        assertEquals(1, cartItemRepository.findAllByUserEmail(email).size());
    }

    @Test
    void checkoutUsesCurrentServerPriceAfterCartRefresh() throws Exception {
        addBookToCart();
        entityManager.createNativeQuery("UPDATE books SET price = 600.00 WHERE id = :id")
                .setParameter("id", testBook.getId()).executeUpdate();
        entityManager.clear();

        mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType("application/json")
                        .content("{\"paymentMethod\":\"UPI\",\"cartVersion\":\"%s\"}".formatted(cartVersion()))
                        .with(user(email)).with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(1200))
                .andExpect(jsonPath("$.items[0].unitPrice").value(600));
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
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.payment").doesNotExist());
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
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Invalid or missing CSRF token"));
    }

    @Test
    void shouldReduceStockAfterCheckout() throws Exception {

        placeOrder();

        entityManager.flush();
        entityManager.clear();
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

        entityManager.flush();
        entityManager.clear();
        Book updatedBook = bookRepository
                .findById(testBook.getId())
                .orElseThrow();

        assertEquals(20, updatedBook.getStockQuantity());
    }

    @Test
    void shouldRejectCheckoutWhenStockIsInsufficient()
            throws Exception {

        addBookToCart();

        long payments = count("Payment");
        long placed = count("Order");
        testBook.setStockQuantity(1);
        bookRepository.saveAndFlush(testBook);

        mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType("application/json")
                        .content("{\"paymentMethod\":\"UPI\",\"cartVersion\":\"%s\"}".formatted(cartVersion()))
                        .with(user(email))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Insufficient stock for Java"));
        assertEquals(payments, count("Payment"));
        assertEquals(placed, count("Order"));

        assertFalse(cartItemRepository
                .findAllByUserEmail(email).isEmpty());

        assertEquals(1, testBook.getStockQuantity());
    }
}
