package com.bookstore.backend.controller;

import com.bookstore.backend.entity.Book;
import com.bookstore.backend.entity.CartItem;
import com.bookstore.backend.entity.User;
import com.bookstore.backend.repository.BookRepository;
import com.bookstore.backend.repository.CartItemRepository;
import com.bookstore.backend.repository.OrderRepository;
import com.bookstore.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.http.MediaType;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@SpringBootTest
@AutoConfigureMockMvc
class CommerceConcurrencyIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private BookRepository bookRepository;
    @Autowired private CartItemRepository cartItemRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private PlatformTransactionManager transactionManager;

    private String email;
    private User user;
    private Book book;

    @Test
    void concurrentRegistrationWithSameEmailCreatesOneUserAndReturnsConflict() throws Exception {
        String registeredEmail = UUID.randomUUID() + "@test.com";
        List<MvcResult> results = concurrently(
                () -> register(registeredEmail),
                () -> register(registeredEmail));

        assertEquals(1, results.stream()
                .filter(result -> result.getResponse().getStatus() == 201).count());
        assertEquals(1, results.stream()
                .filter(result -> result.getResponse().getStatus() == 409).count());
        assertTrue(userRepository.findByEmail(registeredEmail).isPresent());
    }

    @BeforeEach
    void setUp() {
        email = UUID.randomUUID() + "@test.com";
        user = userRepository.saveAndFlush(new User("Test User", email, "password"));
        book = new Book(null, "Concurrency", "Author", new BigDecimal("10.00"));
        book.setStockQuantity(10);
        book = bookRepository.saveAndFlush(book);
    }

    @Test
    void concurrentCheckoutRetriesWithSameKeyReturnOneOrderAndDeductStockOnce() throws Exception {
        addCartItem(email, user, book, 2);

        String key = "checkout-" + UUID.randomUUID();
        String version = cartVersion(email);
        List<MvcResult> results = concurrently(
                () -> checkout(email, key, version),
                () -> checkout(email, key, version));

        assertEquals(2, results.size());
        assertEquals(201, results.get(0).getResponse().getStatus());
        assertEquals(201, results.get(1).getResponse().getStatus());
        Number firstId = com.jayway.jsonpath.JsonPath.read(
                results.get(0).getResponse().getContentAsString(), "$.id");
        Number retryId = com.jayway.jsonpath.JsonPath.read(
                results.get(1).getResponse().getContentAsString(), "$.id");
        assertEquals(firstId.longValue(), retryId.longValue());
        assertEquals(1, orderCount(email));
        assertEquals(8, stock(book.getId()));
    }

    @Test
    void concurrentPurchasesCannotOversellInventory() throws Exception {
        String otherEmail = UUID.randomUUID() + "@test.com";
        User otherUser = userRepository.saveAndFlush(new User("Other User", otherEmail, "password"));
        book.setStockQuantity(3);
        bookRepository.saveAndFlush(book);
        addCartItem(email, user, book, 2);
        addCartItem(otherEmail, otherUser, book, 2);
        String userVersion = cartVersion(email);
        String otherVersion = cartVersion(otherEmail);

        List<MvcResult> results = concurrently(
                () -> checkout(email, UUID.randomUUID().toString(), userVersion),
                () -> checkout(otherEmail, UUID.randomUUID().toString(), otherVersion));

        assertEquals(1, results.stream().filter(r -> r.getResponse().getStatus() == 201).count());
        assertEquals(1, results.stream().filter(r -> r.getResponse().getStatus() == 409).count());
        assertEquals(1, orderCount(email) + orderCount(otherEmail));
        assertEquals(1, stock(book.getId()));
    }

    @Test
    void concurrentCancellationRestoresStockOnlyOnce() throws Exception {
        addCartItem(email, user, book, 2);
        MvcResult checkout = checkout(email, UUID.randomUUID().toString());
        Number id = com.jayway.jsonpath.JsonPath.read(
                checkout.getResponse().getContentAsString(), "$.id");
        long orderId = id.longValue();

        List<MvcResult> results = concurrently(
                () -> cancel(email, orderId),
                () -> cancel(email, orderId));

        assertEquals(1, results.stream().filter(r -> r.getResponse().getStatus() == 200).count());
        assertEquals(1, results.stream().filter(r -> r.getResponse().getStatus() == 409).count());
        assertEquals(10, stock(book.getId()));
    }

    @Test
    void cancellationAndCompetingCheckoutLeaveInventoryConsistent() throws Exception {
        String otherEmail = UUID.randomUUID() + "@test.com";
        User otherUser = userRepository.saveAndFlush(new User("Other User", otherEmail, "password"));
        book.setStockQuantity(2);
        bookRepository.saveAndFlush(book);
        addCartItem(email, user, book, 2);
        addCartItem(otherEmail, otherUser, book, 2);
        Number id = com.jayway.jsonpath.JsonPath.read(
                checkout(email, UUID.randomUUID().toString(), cartVersion(email))
                        .getResponse().getContentAsString(), "$.id");
        long orderId = id.longValue();
        String otherVersion = cartVersion(otherEmail);

        List<MvcResult> results = concurrently(
                () -> cancel(email, orderId),
                () -> checkout(otherEmail, UUID.randomUUID().toString(), otherVersion));

        assertEquals(200, results.get(0).getResponse().getStatus());
        int purchaseStatus = results.get(1).getResponse().getStatus();
        assertTrue(purchaseStatus == 201 || purchaseStatus == 409,
                results.get(1).getResponse().getContentAsString());
        assertEquals(purchaseStatus == 201 ? 0 : 2, stock(book.getId()));
        assertEquals(purchaseStatus == 201 ? 2 : 1,
                orderCount(email) + orderCount(otherEmail));
    }

    @Test
    void checkoutOverlappingCartAddIsSerialized() throws Exception {
        addCartItem(email, user, book, 2);
        String version = cartVersion(email);
        List<MvcResult> results = concurrently(
                () -> checkout(email, UUID.randomUUID().toString(), version),
                () -> addToCart(email, book.getId(), 1));

        assertEquals(204, results.get(1).getResponse().getStatus());
        int checkoutStatus = results.get(0).getResponse().getStatus();
        assertTrue(checkoutStatus == 201 || checkoutStatus == 409);
        assertEquals(checkoutStatus == 201 ? 2 : 0, orderedQuantity(email));
        assertEquals(checkoutStatus == 201 ? 8 : 10, stock(book.getId()));
        assertEquals(checkoutStatus == 201 ? 1 : 3, cartQuantity(email, book.getId()));
    }

    @Test
    void checkoutOverlappingCartUpdateIsSerialized() throws Exception {
        addCartItem(email, user, book, 2);
        String version = cartVersion(email);
        List<MvcResult> results = concurrently(
                () -> checkout(email, UUID.randomUUID().toString(), version),
                () -> updateCart(email, book.getId(), 3));

        assertTrue(results.get(1).getResponse().getStatus() == 204
                || results.get(1).getResponse().getStatus() == 404);
        int checkoutStatus = results.get(0).getResponse().getStatus();
        assertTrue(checkoutStatus == 201 || checkoutStatus == 409);
        assertEquals(checkoutStatus == 201 ? 2 : 0, orderedQuantity(email));
        assertEquals(checkoutStatus == 201 ? 8 : 10, stock(book.getId()));
        assertEquals(checkoutStatus == 201 ? 0 : 3, cartQuantity(email, book.getId()));
    }

    @Test
    void checkoutOverlappingCartRemoveIsSerialized() throws Exception {
        addCartItem(email, user, book, 2);
        String version = cartVersion(email);
        List<MvcResult> results = concurrently(
                () -> checkout(email, UUID.randomUUID().toString(), version),
                () -> removeFromCart(email, book.getId()));

        boolean checkoutSucceeded = results.get(0).getResponse().getStatus() == 201;
        assertTrue(checkoutSucceeded
                || results.get(0).getResponse().getStatus() == 400);
        assertEquals(checkoutSucceeded ? 404 : 204,
                results.get(1).getResponse().getStatus());
        assertEquals(checkoutSucceeded ? 8 : 10, stock(book.getId()));
        assertEquals(0, cartQuantity(email, book.getId()));
    }

    @Test
    void checkoutOverlappingCartClearIsSerialized() throws Exception {
        addCartItem(email, user, book, 2);
        String version = cartVersion(email);
        List<MvcResult> results = concurrently(
                () -> checkout(email, UUID.randomUUID().toString(), version),
                () -> clearCart(email));

        boolean checkoutSucceeded = results.get(0).getResponse().getStatus() == 201;
        assertTrue(checkoutSucceeded || results.get(0).getResponse().getStatus() == 400);
        assertEquals(204, results.get(1).getResponse().getStatus());
        assertEquals(checkoutSucceeded ? 8 : 10, stock(book.getId()));
        assertEquals(0, cartQuantity(email, book.getId()));
    }

    @Test
    void reusingCheckoutKeyForChangedCartIsRejected() throws Exception {
        addCartItem(email, user, book, 2);
        String key = UUID.randomUUID().toString();
        String originalVersion = cartVersion(email);
        MvcResult first = checkout(email, key, originalVersion);
        assertEquals(201, first.getResponse().getStatus());

        addCartItem(email, user, book, 1);
        MvcResult retry = checkout(email, key, cartVersion(email));

        assertEquals(409, retry.getResponse().getStatus());
        assertEquals(1, orderCount(email));
        assertEquals(8, stock(book.getId()));
        assertEquals(1, cartQuantity(email, book.getId()));
    }

    @Test
    void retryAfterSuccessfulCheckoutReturnsExistingOrder() throws Exception {
        addCartItem(email, user, book, 2);
        String key = UUID.randomUUID().toString();
        String version = cartVersion(email);
        MvcResult first = checkout(email, key, version);
        MvcResult retry = checkout(email, key, version);

        assertEquals(201, first.getResponse().getStatus());
        assertEquals(201, retry.getResponse().getStatus());
        Number firstId = com.jayway.jsonpath.JsonPath.read(
                first.getResponse().getContentAsString(), "$.id");
        Number retryId = com.jayway.jsonpath.JsonPath.read(
                retry.getResponse().getContentAsString(), "$.id");
        assertEquals(firstId.longValue(), retryId.longValue());
        assertEquals(1, orderCount(email));
        assertEquals(8, stock(book.getId()));
    }

    @Test
    void replayDoesNotProcessOrClearCartPopulatedAfterOriginalCheckout() throws Exception {
        addCartItem(email, user, book, 2);
        String key = UUID.randomUUID().toString();
        String originalVersion = cartVersion(email);
        assertEquals(201, checkout(email, key, originalVersion).getResponse().getStatus());
        addCartItem(email, user, book, 1);

        MvcResult retry = checkout(email, key, originalVersion);

        assertEquals(201, retry.getResponse().getStatus());
        assertEquals(1, orderCount(email));
        assertEquals(8, stock(book.getId()));
        assertEquals(1, cartQuantity(email, book.getId()));
    }

    @Test
    void sameIdempotencyKeyCanBeUsedByDifferentUsers() throws Exception {
        String otherEmail = UUID.randomUUID() + "@test.com";
        User otherUser = userRepository.saveAndFlush(new User("Other User", otherEmail, "password"));
        addCartItem(email, user, book, 1);
        addCartItem(otherEmail, otherUser, book, 1);
        String key = UUID.randomUUID().toString();

        MvcResult first = checkout(email, key, cartVersion(email));
        MvcResult second = checkout(otherEmail, key, cartVersion(otherEmail));

        assertEquals(201, first.getResponse().getStatus());
        assertEquals(201, second.getResponse().getStatus());
        assertEquals(1, orderCount(email));
        assertEquals(1, orderCount(otherEmail));
        assertEquals(8, stock(book.getId()));
    }

    @Test
    void differentUsersCanAddSameAvailableStockToCartWithoutReservation() throws Exception {
        String otherEmail = UUID.randomUUID() + "@test.com";
        userRepository.saveAndFlush(new User("Other User", otherEmail, "password"));
        book.setStockQuantity(1);
        bookRepository.saveAndFlush(book);

        List<MvcResult> results = concurrently(
                () -> addToCart(email, book.getId(), 1),
                () -> addToCart(otherEmail, book.getId(), 1));

        assertEquals(2, results.stream().filter(r -> r.getResponse().getStatus() == 204).count());
        assertEquals(1, cartQuantity(email, book.getId()));
        assertEquals(1, cartQuantity(otherEmail, book.getId()));
        assertEquals(1, stock(book.getId()));
    }

    private MvcResult checkout(String principal, String key) throws Exception {
        return checkout(principal, key, cartVersion(principal));
    }

    private MvcResult register(String registeredEmail) throws Exception {
        return mockMvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Test User","email":"%s","password":"TestPassword123!"}
                                """.formatted(registeredEmail)))
                .andReturn();
    }

    private MvcResult checkout(String principal, String key, String version) throws Exception {
        return mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", key)
                        .contentType("application/json")
                        .content("{\"paymentMethod\":\"UPI\",\"cartVersion\":\"%s\"}".formatted(version))
                        .with(user(principal)).with(csrf()))
                .andReturn();
    }

    private String cartVersion(String principal) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/cart").with(user(principal))).andReturn();
        return com.jayway.jsonpath.JsonPath.read(
                result.getResponse().getContentAsString(), "$.cartVersion");
    }

    private MvcResult cancel(String principal, long orderId) throws Exception {
        return mockMvc.perform(patch("/api/orders/{id}/cancel", orderId)
                        .with(user(principal)).with(csrf()))
                .andReturn();
    }

    private MvcResult addToCart(String principal, Long bookId, int quantity) throws Exception {
        return mockMvc.perform(post("/api/cart/items").with(user(principal)).with(csrf())
                        .contentType("application/json")
                        .content("{\"bookId\":%d,\"quantity\":%d}".formatted(bookId, quantity)))
                .andReturn();
    }

    private MvcResult updateCart(String principal, Long bookId, int quantity) throws Exception {
        return mockMvc.perform(put("/api/cart/items/{bookId}", bookId).with(user(principal)).with(csrf())
                        .contentType("application/json")
                        .content("{\"quantity\":%d}".formatted(quantity)))
                .andReturn();
    }

    private MvcResult removeFromCart(String principal, Long bookId) throws Exception {
        return mockMvc.perform(delete("/api/cart/items/{bookId}", bookId)
                        .with(user(principal)).with(csrf()))
                .andReturn();
    }

    private MvcResult clearCart(String principal) throws Exception {
        return mockMvc.perform(delete("/api/cart").with(user(principal)).with(csrf()))
                .andReturn();
    }

    private List<MvcResult> concurrently(CheckedRequest... requests) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(requests.length);
        CountDownLatch ready = new CountDownLatch(requests.length);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<MvcResult>> futures = java.util.Arrays.stream(requests)
                    .map(request -> executor.submit(() -> {
                        ready.countDown();
                        start.await();
                        return request.run();
                    })).toList();
            ready.await();
            start.countDown();
            return futures.stream().map(future -> {
                try { return future.get(); }
                catch (Exception e) { throw new RuntimeException(e); }
            }).toList();
        } finally {
            executor.shutdownNow();
        }
    }

    private void addCartItem(String ownerEmail, User owner, Book targetBook, int quantity) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status ->
                cartItemRepository.save(new CartItem(owner, targetBook, quantity)));
    }

    private long orderCount(String ownerEmail) {
        return new TransactionTemplate(transactionManager).execute(status ->
                orderRepository.findAllByUserEmailOrderByCreatedAtDesc(ownerEmail).size());
    }

    private int stock(Long bookId) {
        return new TransactionTemplate(transactionManager).execute(status ->
                bookRepository.findById(bookId).orElseThrow().getStockQuantity());
    }

    private int cartQuantity(String ownerEmail, Long bookId) {
        return new TransactionTemplate(transactionManager).execute(status ->
                cartItemRepository.findByUser_EmailAndBook_Id(ownerEmail, bookId)
                        .map(CartItem::getQuantity).orElse(0));
    }

    private int orderedQuantity(String ownerEmail) {
        return new TransactionTemplate(transactionManager).execute(status ->
                orderRepository.findAllByUserEmailOrderByCreatedAtDesc(ownerEmail).stream()
                        .flatMap(order -> order.getItems().stream())
                        .mapToInt(item -> item.getQuantity()).sum());
    }

    @FunctionalInterface
    private interface CheckedRequest { MvcResult run() throws Exception; }
}
