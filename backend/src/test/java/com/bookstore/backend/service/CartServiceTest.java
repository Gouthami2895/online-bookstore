package com.bookstore.backend.service;

import com.bookstore.backend.dto.*;
import com.bookstore.backend.entity.Book;
import com.bookstore.backend.entity.CartItem;
import com.bookstore.backend.entity.User;
import com.bookstore.backend.repository.BookRepository;
import com.bookstore.backend.repository.CartItemRepository;
import com.bookstore.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private BookRepository bookRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CartService cartService;

    private User user;
    private Book book;

    private static final String EMAIL = "test@example.com";

    @BeforeEach
    void setUp() {
        user = new User("Test User", EMAIL, "encoded-password");
        book = new Book(1L, "Java Basics", "Test Author", new BigDecimal("500.00"));
        book.setStockQuantity(50);
    }

    @Test
    void shouldAddBookToCart() {

        when(userRepository.findUserByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        when(bookRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(book));

        when(cartItemRepository
                .findByUser_EmailAndBook_Id(EMAIL, 1L))
                .thenReturn(Optional.empty());


        cartService.addItem(
                EMAIL, new AddToCartRequest(1L, 2));

        verify(cartItemRepository).save(argThat(item ->
                item.getQuantity() == 2
                        && item.getBook() == book
                        && item.getUser() == user));
    }

    @Test
    void shouldIncreaseQuantityForExistingBook() {

        CartItem item = new CartItem(user, book, 2);

        when(userRepository.findUserByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        when(bookRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(book));

        when(cartItemRepository
                .findByUser_EmailAndBook_Id(EMAIL, 1L))
                .thenReturn(Optional.of(item));


        cartService.addItem(
                EMAIL, new AddToCartRequest(1L, 3));

        assertEquals(5, item.getQuantity());
        verify(cartItemRepository).save(item);
    }

    @Test
    void shouldReturnCartWithTotalPrice() {


        CartItem item = new CartItem(user, book, 2);

        when(cartItemRepository.findAllByUserEmail(EMAIL))
                .thenReturn(List.of(item));

        CartResponse response = cartService.getCart(EMAIL);

        assertEquals(1, response.items().size());
        assertEquals(2, response.totalQuantity());
        assertEquals(50, response.items().get(0).stockQuantity());
        assertEquals(new BigDecimal("1000.00"),
                response.totalPrice());
        assertEquals(64, response.cartVersion().length());
    }

    @Test
    void shouldUpdateQuantity() {

        CartItem item = new CartItem(user, book, 2);

        when(userRepository.findUserByEmail(EMAIL))
                .thenReturn(Optional.of(user));
        when(bookRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(book));
        when(cartItemRepository
                .findByUser_EmailAndBook_Id(EMAIL, 1L))
                .thenReturn(Optional.of(item));

        cartService.updateItem(
                EMAIL, 1L, new UpdateCartRequest(4));

        assertEquals(4, item.getQuantity());
        verify(cartItemRepository).save(item);
    }

    @Test
    void shouldRemoveBookFromCart() {

        CartItem item = new CartItem(user, book, 2);

        when(userRepository.findUserByEmail(EMAIL))
                .thenReturn(Optional.of(user));
        when(cartItemRepository
                .findByUser_EmailAndBook_Id(EMAIL, 1L))
                .thenReturn(Optional.of(item));

        cartService.removeItem(EMAIL, 1L);

        verify(cartItemRepository).delete(item);
    }

    @Test
    void shouldClearCart() {

        when(userRepository.findUserByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        cartService.clearCart(EMAIL);

        verify(cartItemRepository)
                .deleteAllByUser_Email(EMAIL);
    }

    @Test
    void shouldRejectNonExistingBook() {

        when(userRepository.findUserByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        when(bookRepository.findByIdForUpdate(99L))
                .thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class,
                () -> cartService.addItem(
                        EMAIL, new AddToCartRequest(99L, 1)));

        verify(cartItemRepository, never()).save(any());
    }

    @Test
    void shouldRejectUpdateForMissingCartItem() {

        when(userRepository.findUserByEmail(EMAIL))
                .thenReturn(Optional.of(user));
        when(cartItemRepository
                .findByUser_EmailAndBook_Id(EMAIL, 99L))
                .thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class,
                () -> cartService.updateItem(
                        EMAIL, 99L, new UpdateCartRequest(2)));
    }

    @Test
    void shouldReturnEmptyCart() {

        when(cartItemRepository.findAllByUserEmail(EMAIL))
                .thenReturn(List.of());

        CartResponse response = cartService.getCart(EMAIL);

        assertTrue(response.items().isEmpty());
        assertEquals(0, response.totalQuantity());
        assertEquals(BigDecimal.ZERO, response.totalPrice());
    }

    @Test
    void shouldRejectAddingMoreThanAvailableStock() {

        book.setStockQuantity(2);

        when(userRepository.findUserByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        when(bookRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(book));

        when(cartItemRepository
                .findByUser_EmailAndBook_Id(EMAIL, 1L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cartService.addItem(
                        EMAIL, new AddToCartRequest(1L, 3)));

        assertEquals(HttpStatus.CONFLICT,
                exception.getStatusCode());

        verify(cartItemRepository, never()).save(any());
    }

    @Test
    void shouldRejectUpdatingBeyondAvailableStock() {

        book.setStockQuantity(2);

        CartItem item = new CartItem(user, book, 1);

        when(userRepository.findUserByEmail(EMAIL))
                .thenReturn(Optional.of(user));
        when(bookRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(book));

        when(cartItemRepository
                .findByUser_EmailAndBook_Id(EMAIL, 1L))
                .thenReturn(Optional.of(item));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cartService.updateItem(
                        EMAIL, 1L, new UpdateCartRequest(3)));

        assertEquals(HttpStatus.CONFLICT,
                exception.getStatusCode());

        assertEquals(1, item.getQuantity());

        verify(cartItemRepository, never()).save(any());
    }

    @Test
    void shouldAllowReducingQuantityBelowAvailableStock() {
        book.setStockQuantity(3);
        CartItem item = new CartItem(user, book, 5);
        when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(cartItemRepository.findByUser_EmailAndBook_Id(EMAIL, 1L))
                .thenReturn(Optional.of(item));
        when(bookRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(book));

        cartService.updateItem(EMAIL, 1L, new UpdateCartRequest(3));

        assertEquals(3, item.getQuantity());
        verify(cartItemRepository).save(item);
    }
}
