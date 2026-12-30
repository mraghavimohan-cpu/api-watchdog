package com.watchdog.web;

import com.watchdog.model.User;
import com.watchdog.repo.UserRepository;
import com.watchdog.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock UserRepository users;

    PasswordEncoder encoder = new BCryptPasswordEncoder();
    JwtService jwt = new JwtService("test-secret-test-secret-test-secret-123", 60);
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new AuthController(users, encoder, jwt)).build();
    }

    private String body(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    private User savedUser(String email, String password) {
        User u = new User();
        u.setId(5L);
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(password));
        return u;
    }

    @Test
    void registerCreatesAnAccountAndReturnsAToken() throws Exception {
        when(users.existsByEmail("a@b.com")).thenReturn(false);
        when(users.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(5L);
            return u;
        });

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("A@B.com", "password123")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("a@b.com"))   // stored in lower case
                .andExpect(jsonPath("$.userId").value(5))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void registerRejectsADuplicateEmail() throws Exception {
        when(users.existsByEmail("a@b.com")).thenReturn(true);

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("a@b.com", "password123")))
                .andExpect(status().isConflict());

        verify(users, never()).save(any());
    }

    @Test
    void registerRejectsAShortPassword() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("a@b.com", "short")))
                .andExpect(status().isBadRequest());

        verify(users, never()).save(any());
    }

    @Test
    void registerRejectsAnInvalidEmail() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("not-an-email", "password123")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginWithTheRightPasswordReturnsAToken() throws Exception {
        when(users.findByEmail("a@b.com")).thenReturn(Optional.of(savedUser("a@b.com", "password123")));

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body("a@b.com", "password123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void loginWithAWrongPasswordIsRejected() throws Exception {
        when(users.findByEmail("a@b.com")).thenReturn(Optional.of(savedUser("a@b.com", "password123")));

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body("a@b.com", "wrong-password")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginWithAnUnknownEmailIsRejected() throws Exception {
        when(users.findByEmail("nobody@b.com")).thenReturn(Optional.empty());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body("nobody@b.com", "password123")))
                .andExpect(status().isUnauthorized());
    }
}