package com.hirepilot.backend.service;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import static org.junit.jupiter.api.Assertions.assertThrows;

class UserSessionRegistryTest {

    @Test
    void resetInvalidatesEveryRegisteredSessionForTheUser() {
        UserSessionRegistry registry = new UserSessionRegistry();
        MockHttpSession firstSession = new MockHttpSession();
        MockHttpSession secondSession = new MockHttpSession();
        registry.register(12L, firstSession);
        registry.register(12L, secondSession);

        registry.invalidateSessionsForUser(12L);

        assertThrows(IllegalStateException.class, firstSession::getCreationTime);
        assertThrows(IllegalStateException.class, secondSession::getCreationTime);
    }
}
