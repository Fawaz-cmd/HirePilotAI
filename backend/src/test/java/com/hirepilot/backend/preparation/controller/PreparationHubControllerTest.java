package com.hirepilot.backend.preparation.controller;

import com.hirepilot.backend.preparation.dto.PreparationHubResponse;
import com.hirepilot.backend.preparation.service.PreparationHubService;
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

class PreparationHubControllerTest {

    private final PreparationHubService service =
            mock(PreparationHubService.class);
    private final PreparationHubController controller =
            new PreparationHubController(service);

    @Test
    void requiresAnAuthenticatedSession() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.getHub(new MockHttpSession())
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    }

    @Test
    void scopesRetrievalAndCompletionToTheSessionUser() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("authenticatedUserId", 7L);
        PreparationHubResponse response = new PreparationHubResponse(
                List.of(), 0, 0, 0
        );
        when(service.getHub(7L)).thenReturn(response);
        when(service.setTopicCompleted(7L, "Java", true))
                .thenReturn(response);

        assertEquals(response, controller.getHub(session));
        assertEquals(
                response,
                controller.setTopicCompleted(
                        new PreparationHubResponse.TopicCompletionRequest(
                                "Java", true
                        ),
                        session
                )
        );

        verify(service).getHub(7L);
        verify(service).setTopicCompleted(7L, "Java", true);
    }

    @Test
    void rejectsIncompleteCompletionRequests() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("authenticatedUserId", 7L);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.setTopicCompleted(
                        new PreparationHubResponse.TopicCompletionRequest(
                                "Java", null
                        ),
                        session
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }
}
