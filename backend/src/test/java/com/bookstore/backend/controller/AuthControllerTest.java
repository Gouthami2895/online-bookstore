package com.bookstore.backend.controller;

import com.bookstore.backend.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.bookstore.backend.config.SecurityConfig;
import org.springframework.context.annotation.Import;
import com.bookstore.backend.dto.LoginRequest;
import org.springframework.security.authentication.BadCredentialsException;
import java.util.List;
import org.springframework.security.authentication
        .UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority
        .SimpleGrantedAuthority;

@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    private static final String VALID_REQUEST = """
            {
                "name": "Test User",
                "email": "test@example.com",
                "password": "Password@123"
            }
            """;

    @Test
    void shouldRegisterUserSuccessfully() throws Exception {

        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isCreated());

        verify(authService).register(any());
    }

    @Test
    void shouldReturnConflictWhenEmailAlreadyExists()
            throws Exception {

        doThrow(new IllegalArgumentException(
                "Email already registered"))
                .when(authService).register(any());

        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldRejectInvalidRegistrationRequest()
            throws Exception {

        String invalidRequest = """
                {
                    "name": "",
                    "email": "invalid-email",
                    "password": ""
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);
    }

    @Test
    void shouldLoginSuccessfullyWithValidCredentials() throws Exception {

        when(authService.login(any(LoginRequest.class)))
                .thenReturn(new UsernamePasswordAuthenticationToken(
                        "gouthami@example.com",
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_USER"))
                ));
        mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                {
                    "email": "gouthami@example.com",
                    "password": "Password@123"
                }
                """))
                .andExpect(status().isOk());
        verify(authService).login(any(LoginRequest.class));
    }

    @Test
    void shouldRejectInvalidLoginCredentials() throws Exception {

        doThrow(new BadCredentialsException("Invalid credentials"))
                .when(authService).login(any(LoginRequest.class));

        mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                {
                    "email": "gouthami@example.com",
                    "password": "WrongPassword"
                }
                """))

                .andExpect(status().isUnauthorized());
        verify(authService).login(any(LoginRequest.class));
    }
}