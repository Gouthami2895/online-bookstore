package com.bookstore.backend.service;

import com.bookstore.backend.entity.PaymentMethod;
import com.bookstore.backend.entity.Payment;
import com.bookstore.backend.payment.PaymentService;
import com.bookstore.backend.dto.OrderResponse;
import com.bookstore.backend.entity.*;
import com.bookstore.backend.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;
import org.springframework.http.HttpStatus;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private BookRepository bookRepository;

    @Mock
    private CheckoutRequestRepository checkoutRequestRepository;

    @Mock
    private EntityManager entityManager;

    @Mock
    private PaymentService paymentService;

    @InjectMocks
    private OrderService orderService;

    private final String email = "user@test.com";

    private final User user =
            new User("Test User", email, "password");

    private final Book book =
            new Book(1L, "Java", "Author",
                    new BigDecimal("500.00"));

    @BeforeEach
    void setUp() {
        book.setStockQuantity(20);
    }

    @Test
    void shouldPlaceOrderSuccessfully() {

        CartItem cartItem = new CartItem(user, book, 2);

        when(userRepository.findUserByEmail(email))
                .thenReturn(Optional.of(user));

        when(cartItemRepository.findAllByUserEmail(email))
                .thenReturn(List.of(cartItem));

        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(bookRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(book));
        when(bookRepository.deductStockIfAvailable(1L, 2))
                .thenReturn(1);
        doAnswer(invocation -> {
            book.setStockQuantity(18);
            return null;
        }).when(entityManager).refresh(book);

        when(paymentService.pay(PaymentMethod.UPI, new BigDecimal("1000.00")))
                .thenReturn(new Payment(PaymentMethod.UPI, new BigDecimal("1000.00")));

        OrderResponse response = orderService.placeOrder(
                email, PaymentMethod.UPI, "key-1", CartVersion.from(List.of(cartItem)));

        assertEquals(OrderStatus.PLACED, response.status());
        assertEquals(new BigDecimal("1000.00"),
                response.totalAmount());
        assertEquals(1, response.items().size());
        assertEquals(2, response.items().get(0).quantity());

        verify(orderRepository).save(any(Order.class));
        verify(cartItemRepository).deleteAll(List.of(cartItem));

        assertEquals(18, book.getStockQuantity());
    }

    @Test
    void shouldRejectOrderWhenCartIsEmpty() {

        when(userRepository.findUserByEmail(email))
                .thenReturn(Optional.of(user));

        when(cartItemRepository.findAllByUserEmail(email))
                .thenReturn(List.of());

        assertThrows(ResponseStatusException.class,
                () -> orderService.placeOrder(email, PaymentMethod.UPI, "key-empty", CartVersion.from(List.of())));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void shouldReturnOrderHistory() {

        Order order = new Order(user);
        order.addItem(book, 2);

        when(orderRepository.findAllByUserEmail(eq(email), any()))
                .thenReturn(new PageImpl<>(List.of(order)));

        var response = orderService.getOrders(email, PageRequest.of(0, 20));

        assertEquals(1, response.getContent().size());
        assertEquals(new BigDecimal("1000.00"),
                response.getContent().get(0).totalAmount());
    }

    @Test
    void orderHistoryCapsPageSizeAndAddsStableTieBreaker() {
        when(orderRepository.findAllByUserEmail(eq(email), any()))
                .thenReturn(new PageImpl<>(List.of()));

        orderService.getOrders(email, PageRequest.of(0, 500));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(orderRepository).findAllByUserEmail(eq(email), captor.capture());
        assertEquals(100, captor.getValue().getPageSize());
        assertTrue(captor.getValue().getSort().stream()
                .anyMatch(order -> order.getProperty().equals("id")));
    }

    @Test
    void shouldReturnOrderById() {

        Order order = new Order(user);
        order.addItem(book, 1);

        when(orderRepository.findByIdAndUserEmail(1L, email))
                .thenReturn(Optional.of(order));

        OrderResponse response =
                orderService.getOrder(email, 1L);

        assertEquals(OrderStatus.PLACED, response.status());
    }

    @Test
    void shouldRejectAccessToUnavailableOrder() {

        when(orderRepository.findByIdAndUserEmail(1L, email))
                .thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class,
                () -> orderService.getOrder(email, 1L));
    }

    @Test
    void shouldCancelOrder() {

        Order order = new Order(user);
        order.addItem(book, 1);

        when(orderRepository.findOrderByIdAndUserEmail(1L, email))
                .thenReturn(Optional.of(order));

        when(bookRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(book));
        OrderResponse response =
                orderService.cancelOrder(email, 1L);

        assertEquals(OrderStatus.CANCELLED, response.status());
        assertEquals(21, book.getStockQuantity());
    }

    @Test
    void shouldRejectAlreadyCancelledOrder() {

        Order order = new Order(user);
        order.cancel();

        when(orderRepository.findOrderByIdAndUserEmail(1L, email))
                .thenReturn(Optional.of(order));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.cancelOrder(email, 1L));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void shouldRejectOrderWhenStockIsInsufficient() {

        book.setStockQuantity(1);

        CartItem cartItem = new CartItem(user, book, 2);

        when(userRepository.findUserByEmail(email))
                .thenReturn(Optional.of(user));

        when(cartItemRepository.findAllByUserEmail(email))
                .thenReturn(List.of(cartItem));

        when(bookRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(book));
        when(bookRepository.deductStockIfAvailable(1L, 2))
                .thenReturn(0);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.placeOrder(
                        email, PaymentMethod.UPI, "key-insufficient", CartVersion.from(List.of(cartItem))));

        assertEquals(HttpStatus.CONFLICT,
                exception.getStatusCode());

        assertEquals(1, book.getStockQuantity());

        verify(orderRepository, never()).save(any());

        verify(cartItemRepository, never()).deleteAll(anyList());
    }

    @Test
    void rejectsPriceChangedBetweenCartReadAndLockedInventoryRead() {
        CartItem cartItem = new CartItem(user, book, 2);
        Book lockedBook = new Book(1L, "Java", "Author", new BigDecimal("600.00"));
        lockedBook.setStockQuantity(20);
        when(userRepository.findUserByEmail(email)).thenReturn(Optional.of(user));
        when(cartItemRepository.findAllByUserEmail(email)).thenReturn(List.of(cartItem));
        when(bookRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(lockedBook));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> orderService.placeOrder(email, PaymentMethod.UPI, "price-key", CartVersion.from(List.of(cartItem))));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(bookRepository, never()).deductStockIfAvailable(anyLong(), anyInt());
        verify(orderRepository, never()).save(any());
        verify(cartItemRepository, never()).deleteAll(anyList());
    }
}
