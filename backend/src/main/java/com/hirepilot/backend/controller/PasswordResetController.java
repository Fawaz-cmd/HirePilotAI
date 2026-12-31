package com.hirepilot.backend.controller;

import com.hirepilot.backend.service.PasswordResetDeliveryException;
import com.hirepilot.backend.service.PasswordResetRateLimiter;
import com.hirepilot.backend.service.PasswordResetService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth/password-reset")
public class PasswordResetController {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(PasswordResetController.class);
    private static final Map<String, String> GENERIC_RESPONSE = Map.of(
            "message",
            "If an account exists for that email, password reset instructions "
                    + "will be sent shortly."
    );

    private final PasswordResetService passwordResetService;
    private final PasswordResetRateLimiter rateLimiter;

    public PasswordResetController(
            PasswordResetService passwordResetService,
            PasswordResetRateLimiter rateLimiter
    ) {
        this.passwordResetService = passwordResetService;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/request")
    public ResponseEntity<Map<String, String>> requestReset(
            @Valid @RequestBody ResetRequest request,
            HttpServletRequest servletRequest
    ) {
        if (rateLimiter.tryAcquire(servletRequest.getRemoteAddr())) {
            try {
                passwordResetService.requestPasswordReset(request.email());
            } catch (PasswordResetDeliveryException exception) {
                LOGGER.warn("Password reset email delivery failed.");
            }
        }
        return ResponseEntity.ok(GENERIC_RESPONSE);
    }

    @PostMapping("/confirm")
    public ResponseEntity<Map<String, String>> confirmReset(
            @Valid @RequestBody ConfirmResetRequest request
    ) {
        passwordResetService.resetPassword(
                request.token(),
                request.newPassword(),
                request.confirmPassword()
        );
        return ResponseEntity.ok(Map.of(
                "message",
                "Your password has been updated. You can now sign in."
        ));
    }

    public record ResetRequest(
            @NotBlank @Email @Size(max = 254) String email
    ) {
    }

    public record ConfirmResetRequest(
            @NotBlank @Size(max = 128) String token,
            @NotBlank @Size(max = 128) String newPassword,
            @NotBlank @Size(max = 128) String confirmPassword
    ) {
    }
}
