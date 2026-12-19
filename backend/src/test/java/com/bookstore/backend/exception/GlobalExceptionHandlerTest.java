package com.bookstore.backend.exception;

import com.bookstore.backend.dto.ErrorResponse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;

    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {

        handler = new GlobalExceptionHandler();

        request = new MockHttpServletRequest();

        request.setRequestURI("/api/orders");
    }

    @Test
    void shouldHandleBadRequest() {

        ResponseStatusException exception =
                new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Cart is empty");

        ResponseEntity<ErrorResponse> response =
                handler.handleResponseStatusException(
                        exception, request);

        assertEquals(HttpStatus.BAD_REQUEST,
                response.getStatusCode());

        assertNotNull(response.getBody());

        assertEquals("Cart is empty",
                response.getBody().message());

        assertEquals("/api/orders",
                response.getBody().path());

        assertNotNull(response.getBody().timestamp());
    }

    @Test
    void shouldHandleNotFound() {

        ResponseStatusException exception =
                new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found");

        ResponseEntity<ErrorResponse> response =
                handler.handleResponseStatusException(
                        exception, request);

        assertEquals(HttpStatus.NOT_FOUND,
                response.getStatusCode());

        assertEquals("Order not found",
                response.getBody().message());
    }

    @Test
    void shouldHandleInsufficientStock() {

        ResponseStatusException exception =
                new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Insufficient stock");

        ResponseEntity<ErrorResponse> response =
                handler.handleResponseStatusException(
                        exception, request);

        assertEquals(HttpStatus.CONFLICT,
                response.getStatusCode());

        assertEquals("Insufficient stock",
                response.getBody().message());
    }

    @Test
    void shouldHandleDuplicateEmail() {

        ResponseEntity<ErrorResponse> response =
                handler.handleDuplicateEmail(
                        new DuplicateEmailException(
                                "Email already registered"),
                        request);

        assertEquals(HttpStatus.CONFLICT,
                response.getStatusCode());

        assertEquals("Email already registered",
                response.getBody().message());
    }

    @Test
    void shouldHandleInvalidCredentials() {

        ResponseEntity<ErrorResponse> response =
                handler.handleBadCredentials(
                        new BadCredentialsException(
                                "Bad credentials"),
                        request);

        assertEquals(HttpStatus.UNAUTHORIZED,
                response.getStatusCode());

        assertEquals("Invalid email or password",
                response.getBody().message());
    }

    @Test
    void shouldNotExposeInternalExceptionDetails() {

        ResponseEntity<ErrorResponse> response =
                handler.handleUnexpectedException(
                        new RuntimeException(
                                "Internal database details"),
                        request);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR,
                response.getStatusCode());

        assertEquals("An unexpected error occurred",
                response.getBody().message());

        assertFalse(response.getBody().message()
                .contains("database"));
    }
}