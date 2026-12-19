package com.bookstore.backend.controller;

import org.junit.jupiter.api.Test;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request
        .SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response
        .SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request
        .MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result
        .MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldRejectUnauthenticatedUser() throws Exception {

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldAuthenticateUsingRealCsrfTokenAndRotateSession() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        MvcResult initial = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) initial.getRequest().getSession(false);
        assertNotNull(session);
        String oldSessionId = session.getId();
        String token = JsonPath.read(initial.getResponse().getContentAsString(), "$.token");

        mockMvc.perform(post("/api/auth/register").session(session)
                        .header("X-CSRF-TOKEN", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Test User","email":"%s","password":"TestPassword123!"}
                                """.formatted(email)))
                .andExpect(status().isCreated());

        MvcResult login = mockMvc.perform(
                        post("/api/auth/login")
                                .session(session)
                                .with(request -> {
                                    request.setRequestedSessionId(oldSessionId);
                                    request.setRequestedSessionIdValid(true);
                                    return request;
                                })
                                .header("X-CSRF-TOKEN", token)
                                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                                .param("email", email)
                                .param("password", "TestPassword123!"))
                .andExpect(status().isOk())
                .andExpect(authenticated().withUsername(email))
                .andReturn();

        MockHttpSession loggedIn = (MockHttpSession) login.getRequest().getSession(false);
        assertNotNull(loggedIn);
        assertNotEquals(oldSessionId, loggedIn.getId());

        mockMvc.perform(get("/api/auth/me").session(loggedIn))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));

        mockMvc.perform(delete("/api/cart").session(loggedIn).header("X-CSRF-TOKEN", token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Invalid or missing CSRF token"));

        MvcResult refreshed = mockMvc.perform(get("/api/auth/csrf").session(loggedIn))
                .andExpect(status().isOk())
                .andReturn();
        String newToken = JsonPath.read(refreshed.getResponse().getContentAsString(), "$.token");

        mockMvc.perform(delete("/api/cart").session(loggedIn)
                        .header("X-CSRF-TOKEN", newToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/logout").session(loggedIn)
                        .header("X-CSRF-TOKEN", newToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication required"));
    }

    @Test
    void shouldRejectWrongPasswordThroughSpringLoginFilter() throws Exception {
        String email = UUID.randomUUID() + "@example.com";

        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Test User","email":"%s","password":"TestPassword123!"}
                                """.formatted(email)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("email", email)
                        .param("password", "WrongPassword123!"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"))
                .andExpect(org.springframework.security.test.web.servlet.response
                        .SecurityMockMvcResultMatchers.unauthenticated());
    }
}
