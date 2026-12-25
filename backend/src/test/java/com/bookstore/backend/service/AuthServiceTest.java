package com.bookstore.backend.service;

import com.bookstore.backend.dto.RegisterRequest;
import com.bookstore.backend.entity.User;
import com.bookstore.backend.exception.DuplicateEmailException;
import com.bookstore.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;


import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthService authService;

    @Test
    void shouldRegisterUserSuccessfully() {

        RegisterRequest request = new RegisterRequest(
                "Test User",
                "test@example.com",
                "Password@123"
        );

        when(userRepository.existsByEmail(request.email()))
                .thenReturn(false);

        when(passwordEncoder.encode(request.password()))
                .thenReturn("encoded-password");
        when(userRepository.saveAndFlush(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        authService.register(request);

        verify(userRepository).saveAndFlush(argThat(user ->
                "encoded-password".equals(user.getPassword())
                        && request.email().equals(user.getEmail())
                        && request.name().equals(user.getName())
        ));
    }

    @Test
    void shouldRejectDuplicateEmail() {

        RegisterRequest request = new RegisterRequest(
                "Test User",
                "test@example.com",
                "Password@123"
        );

        when(userRepository.existsByEmail(request.email()))
                .thenReturn(true);

        assertThrows(DuplicateEmailException.class,
                () -> authService.register(request));

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldRejectRegistrationWhenDatabaseDetectsConcurrentDuplicate() {
        RegisterRequest request = new RegisterRequest("Test User", "test@example.com", "Password@123");
        when(userRepository.existsByEmail(request.email())).thenReturn(false);
        when(passwordEncoder.encode(request.password())).thenReturn("encoded-password");
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("duplicate"));
        assertThrows(DuplicateEmailException.class, () -> authService.register(request));
        verify(userRepository, times(1)).existsByEmail(request.email());
    }

    @Test
    void shouldRejectPasswordExceedingBcryptByteLimit() {
        RegisterRequest request = new RegisterRequest(
                "Test User", "test@example.com", "é".repeat(37));
        when(userRepository.existsByEmail(request.email())).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> authService.register(request));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verifyNoInteractions(passwordEncoder);
        verify(userRepository, never()).saveAndFlush(any(User.class));
    }
}
