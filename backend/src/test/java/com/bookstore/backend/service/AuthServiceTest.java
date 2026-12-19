package com.bookstore.backend.service;

import com.bookstore.backend.dto.RegisterRequest;
import com.bookstore.backend.entity.User;
import com.bookstore.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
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
    void shouldRegisterUserWithEncodedPassword() {

        // Arrange
        RegisterRequest request = new RegisterRequest(
                "Gouthami",
                "gouthami@example.com",
                "Password@123"
        );

        when(userRepository.existsByEmail(request.email()))
                .thenReturn(false);

        when(passwordEncoder.encode(request.password()))
                .thenReturn("encoded-password");

        // Act
        authService.register(request);

        // Assert
        verify(userRepository).save(argThat(user ->
                request.name().equals(user.getName())
                        && request.email().equals(user.getEmail())
                        && "encoded-password".equals(user.getPassword())
        ));
    }

    @Test
    void shouldRejectRegistrationWhenEmailAlreadyExists() {

        // Arrange
        RegisterRequest request = new RegisterRequest(
                "Gouthami",
                "gouthami@example.com",
                "Password@123"
        );

        when(userRepository.existsByEmail(request.email()))
                .thenReturn(true);

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
                () -> authService.register(request));

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordEncoder);
    }
}