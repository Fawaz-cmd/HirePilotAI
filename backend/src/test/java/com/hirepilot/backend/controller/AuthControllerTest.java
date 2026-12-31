package com.hirepilot.backend.controller;

import com.hirepilot.backend.entity.User;
import com.hirepilot.backend.service.AuthService;
import com.hirepilot.backend.service.UserSessionRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthService authService;

    @Mock
    private UserSessionRegistry userSessionRegistry;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                new AuthController(authService, userSessionRegistry)
        ).build();
    }

    @Test
    void currentUserReturnsSessionUsersProfile() throws Exception {
        User user = new User();
        user.setFullName("Test User");
        user.setEmail("test@example.com");
        when(authService.findById(42L)).thenReturn(user);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("authenticatedUserId", 42L);

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(42))
                .andExpect(jsonPath("$.fullName").value("Test User"))
                .andExpect(jsonPath("$.email").value("test@example.com"));

        verify(authService).findById(42L);
    }

    @Test
    void currentUserRejectsRequestsWithoutAnAuthenticatedSession()
            throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(authService);
    }

    @Test
    void logoutInvalidatesTheExistingSession() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("authenticatedUserId", 42L);

        mockMvc.perform(post("/api/auth/logout").session(session))
                .andExpect(status().isNoContent());

        assertThrows(IllegalStateException.class,
                () -> session.getAttribute("authenticatedUserId"));
    }

    @Test
    void logoutIsSafeWhenNoSessionExists() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isNoContent());
    }

    @Test
    void registrationStillCreatesAnAccount() throws Exception {
        User user = new User();
        user.setId(42L);
        user.setEmail("new@example.com");
        when(authService.register(
                org.mockito.ArgumentMatchers.any(User.class),
                org.mockito.ArgumentMatchers.eq("ValidPass1!")
        )).thenReturn(user);

        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content("""
                                {
                                  "fullName": "Test User",
                                  "email": "new@example.com",
                                  "password": "ValidPass1!",
                                  "targetRole": "Developer",
                                  "experienceLevel": "Entry"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(42))
                .andExpect(jsonPath("$.email").value("new@example.com"));
    }
}
