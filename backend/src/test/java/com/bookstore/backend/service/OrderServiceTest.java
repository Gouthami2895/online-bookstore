package com.bookstore.backend.service;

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

        OrderResponse response = orderService.placeOrder(email);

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
                () -> orderService.placeOrder(email));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void shouldReturnOrderHistory() {

        Order order = new Order(user);
        order.addItem(book, 2);

        when(orderRepository.findAllByUserEmailOrderByCreatedAtDesc(email))
                .thenReturn(List.of(order));

        List<OrderResponse> response =
                orderService.getOrders(email);

        assertEquals(1, response.size());
        assertEquals(new BigDecimal("1000.00"),
                response.get(0).totalAmount());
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

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.placeOrder(email));

        assertEquals(HttpStatus.CONFLICT,
                exception.getStatusCode());

        assertEquals(1, book.getStockQuantity());

        verify(orderRepository, never()).save(any());

        verify(cartItemRepository, never()).deleteAll(anyList());
    }
}