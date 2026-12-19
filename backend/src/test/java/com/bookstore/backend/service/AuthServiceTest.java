package com.bookstore.backend.service;

import com.bookstore.backend.dto.LoginRequest;
import com.bookstore.backend.dto.RegisterRequest;
import com.bookstore.backend.entity.User;
import com.bookstore.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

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

        authService.register(request);

        verify(userRepository).save(argThat(user ->
                "encoded-password".equals(user.getPassword())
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

        assertThrows(IllegalArgumentException.class,
                () -> authService.register(request));

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldLoginSuccessfully() {

        LoginRequest request = new LoginRequest(
                "test@example.com",
                "Password@123"
        );

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        request.email(),
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_USER"))
                );

        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenReturn(authentication);

        Authentication result = authService.login(request);

        assertTrue(result.isAuthenticated());
        assertEquals(request.email(), result.getName());

        verify(authenticationManager).authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.email(),
                        request.password()
                )
        );
    }

    @Test
    void shouldRejectInvalidCredentials() {

        LoginRequest request = new LoginRequest(
                "test@example.com",
                "WrongPassword"
        );

        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenThrow(new BadCredentialsException(
                        "Invalid credentials"));

        assertThrows(BadCredentialsException.class,
                () -> authService.login(request));
    }
}