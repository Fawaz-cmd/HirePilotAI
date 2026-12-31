package com.hirepilot.backend.skillgap.controller;

import com.hirepilot.backend.skillgap.service.SkillGapAnalysisService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class SkillGapAnalysisControllerTest {

    private final SkillGapAnalysisService service =
            mock(SkillGapAnalysisService.class);
    private final SkillGapAnalysisController controller =
            new SkillGapAnalysisController(service);

    @Test
    void requiresAnAuthenticatedSession() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.getAnalysis(7L, new MockHttpSession())
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verifyNoInteractions(service);
    }

    @Test
    void deniesAUserRequestingAnotherUsersAnalysis() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("authenticatedUserId", 8L);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.getAnalysis(7L, session)
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verifyNoInteractions(service);
    }

    @Test
    void allowsTheAuthenticatedUserToRequestTheirAnalysis() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("authenticatedUserId", 7L);

        controller.getAnalysis(7L, session);

        verify(service).analyze(7L);
    }
}
