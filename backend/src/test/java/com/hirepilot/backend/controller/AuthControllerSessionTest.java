package com.hirepilot.backend.controller;

import com.hirepilot.backend.entity.User;
import com.hirepilot.backend.service.AuthService;
import com.hirepilot.backend.service.UserSessionRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthControllerSessionTest {

    @Test
    void successfulLoginStoresAuthenticatedUserInServerSession() {
        AuthService authService = mock(AuthService.class);
        User user = new User();
        user.setId(7L);
        user.setFullName("Test User");
        user.setEmail("user@example.com");
        user.setTargetRole("Developer");
        user.setExperienceLevel("Entry");
        when(authService.login("user@example.com", "password"))
                .thenReturn(user);

        UserSessionRegistry userSessionRegistry = mock(UserSessionRegistry.class);
        AuthController controller = new AuthController(
                authService, userSessionRegistry);
        AuthController.LoginRequest login =
                new AuthController.LoginRequest();
        login.setEmail("user@example.com");
        login.setPassword("password");
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession anonymousSession =
                (MockHttpSession) request.getSession(true);
        String anonymousSessionId = anonymousSession.getId();

        controller.login(login, request);

        MockHttpSession session = (MockHttpSession) request.getSession(false);
        assertNotEquals(anonymousSessionId, session.getId());
        assertEquals(7L, session.getAttribute("authenticatedUserId"));
        verify(userSessionRegistry).unregister(anonymousSessionId);
        verify(userSessionRegistry).register(7L, session);
    }
}
