package com.hirepilot.backend.progress.controller;

import com.hirepilot.backend.progress.dto.ProgressTrackingResponse;
import com.hirepilot.backend.progress.service.ProgressTrackingService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProgressTrackingControllerTest {

    private final ProgressTrackingService service =
            mock(ProgressTrackingService.class);
    private final ProgressTrackingController controller =
            new ProgressTrackingController(service);

    @Test
    void requiresAnAuthenticatedSession() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.getProgress(new MockHttpSession())
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    }

    @Test
    void usesTheSessionUserAndAcceptsNoClientSuppliedUserId() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("authenticatedUserId", 8L);
        ProgressTrackingResponse response = new ProgressTrackingResponse(
                null, 0, new ProgressTrackingResponse.ResumeProgress(
                        false, false, null, null
                ), new ProgressTrackingResponse.InterviewProgress(
                        0, 0, 0, null, List.of()
                ), null, null, null, List.of()
        );
        when(service.getProgress(8L)).thenReturn(response);

        assertEquals(response, controller.getProgress(session));

        verify(service).getProgress(8L);
    }
}
