package com.hirepilot.backend.careerroadmap.controller;

import com.hirepilot.backend.careerroadmap.dto.CareerRoadmapResponse;
import com.hirepilot.backend.careerroadmap.service.CareerRoadmapService;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CareerRoadmapControllerTest {

    private final CareerRoadmapService service =
            mock(CareerRoadmapService.class);
    private final CareerRoadmapController controller =
            new CareerRoadmapController(service);
    private final HttpSession session = mock(HttpSession.class);

    @Test
    void requiresAuthenticatedSession() {
        when(session.getAttribute("authenticatedUserId")).thenReturn(null);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.getRoadmap(session)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    }

    @Test
    void scopesRoadmapRequestsToAuthenticatedUser() {
        when(session.getAttribute("authenticatedUserId")).thenReturn(7L);
        CareerRoadmapResponse roadmap = new CareerRoadmapResponse(
                "Backend Engineer", List.of(), 0, 0, 0,
                null, 0, false, "2026-01-01T00:00:00"
        );
        when(service.getRoadmap(7L)).thenReturn(roadmap);

        assertEquals(roadmap, controller.getRoadmap(session));
        verify(service).getRoadmap(7L);
    }
}
