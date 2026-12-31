package com.hirepilot.backend.controller;

import com.hirepilot.backend.service.PasswordResetRateLimiter;
import com.hirepilot.backend.service.PasswordResetService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PasswordResetControllerTest {

    @Mock
    private PasswordResetService passwordResetService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                new PasswordResetController(
                        passwordResetService,
                        new PasswordResetRateLimiter()
                )
        ).build();
    }

    @Test
    void existingAndUnknownEmailsReceiveTheSameGenericResponse()
            throws Exception {
        String expected = """
                {"message":"If an account exists for that email, password reset instructions will be sent shortly."}
                """.trim();

        mockMvc.perform(post("/api/auth/password-reset/request")
                        .with(request -> {
                            request.setRemoteAddr("192.0.2.10");
                            return request;
                        })
                        .contentType("application/json")
                        .content("{\"email\":\"known@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(content().json(expected));

        mockMvc.perform(post("/api/auth/password-reset/request")
                        .with(request -> {
                            request.setRemoteAddr("192.0.2.10");
                            return request;
                        })
                        .contentType("application/json")
                        .content("{\"email\":\"unknown@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(content().json(expected));

        verify(passwordResetService).requestPasswordReset("known@example.com");
        verify(passwordResetService).requestPasswordReset("unknown@example.com");
    }

    @Test
    void rateLimitedRequestsKeepTheSameGenericResponse() throws Exception {
        String expected = """
                {"message":"If an account exists for that email, password reset instructions will be sent shortly."}
                """.trim();

        for (int requestNumber = 0; requestNumber < 6; requestNumber++) {
            mockMvc.perform(post("/api/auth/password-reset/request")
                            .with(request -> {
                                request.setRemoteAddr("192.0.2.11");
                                return request;
                            })
                            .contentType("application/json")
                            .content("{\"email\":\"known@example.com\"}"))
                    .andExpect(status().isOk())
                    .andExpect(content().json(expected));
        }

        org.mockito.Mockito.verify(passwordResetService,
                org.mockito.Mockito.times(5))
                .requestPasswordReset("known@example.com");
    }

    @Test
    void confirmEndpointAcceptsTheResetPayload() throws Exception {
        mockMvc.perform(post("/api/auth/password-reset/confirm")
                        .contentType("application/json")
                        .content("""
                                {
                                  "token": "one-time-token",
                                  "newPassword": "NewSecure1!",
                                  "confirmPassword": "NewSecure1!"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"message":"Your password has been updated. You can now sign in."}
                        """));

        verify(passwordResetService).resetPassword(
                "one-time-token",
                "NewSecure1!",
                "NewSecure1!"
        );
    }
}
