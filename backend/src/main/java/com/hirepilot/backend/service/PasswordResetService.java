package com.hirepilot.backend.service;

import com.hirepilot.backend.entity.PasswordResetToken;
import com.hirepilot.backend.entity.User;
import com.hirepilot.backend.repository.PasswordResetTokenRepository;
import com.hirepilot.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class PasswordResetService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;
    private static final int TOKEN_LIFETIME_MINUTES = 15;

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;
    private final UserSessionRegistry userSessionRegistry;
    private final String mailUsername;
    private final String frontendBaseUrl;

    public PasswordResetService(
            UserRepository userRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            JavaMailSender mailSender,
            UserSessionRegistry userSessionRegistry,
            @Value("${spring.mail.username:}") String mailUsername,
            @Value("${hirepilot.frontend-base-url:http://localhost:5500}")
            String frontendBaseUrl
    ) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailSender = mailSender;
        this.userSessionRegistry = userSessionRegistry;
        this.mailUsername = mailUsername;
        this.frontendBaseUrl = frontendBaseUrl;
    }

    @Transactional
    public void requestPasswordReset(String email) {
        User user = userRepository.findByEmailForUpdate(email.trim())
                .orElse(null);
        if (user == null) {
            return;
        }

        if (mailUsername.isBlank()) {
            throw new PasswordResetDeliveryException();
        }

        LocalDateTime now = LocalDateTime.now();
        tokenRepository.markUnusedTokensUsed(user.getId());

        String rawToken = generateToken();
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setTokenHash(hashToken(rawToken));
        resetToken.setCreatedAt(now);
        resetToken.setExpiresAt(now.plusMinutes(TOKEN_LIFETIME_MINUTES));
        resetToken.setUsed(false);
        tokenRepository.save(resetToken);

        try {
            mailSender.send(createMessage(user.getEmail(), rawToken));
        } catch (MailException exception) {
            throw new PasswordResetDeliveryException();
        }
    }

    @Transactional
    public void resetPassword(
            String rawToken,
            String newPassword,
            String confirmPassword
    ) {
        validatePassword(newPassword, confirmPassword);

        String tokenHash = hashToken(rawToken);
        PasswordResetToken candidate = tokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(this::invalidTokenException);
        User user = userRepository.findByIdForUpdate(candidate.getUser().getId())
                .orElseThrow(this::invalidTokenException);
        PasswordResetToken resetToken = tokenRepository
                .findByTokenHashForUpdate(tokenHash)
                .orElseThrow(this::invalidTokenException);
        LocalDateTime now = LocalDateTime.now();
        if (resetToken.isUsed() || !resetToken.getExpiresAt().isAfter(now)) {
            throw invalidTokenException();
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        resetToken.setUsed(true);
        tokenRepository.save(resetToken);
        userSessionRegistry.invalidateSessionsForUser(user.getId());
    }

    private SimpleMailMessage createMessage(String email, String rawToken) {
        String baseUrl = frontendBaseUrl.replaceAll("/+$", "");
        String resetLink = baseUrl + "/frontend/reset-password.html?token=" + rawToken;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailUsername);
        message.setTo(email);
        message.setSubject("Reset your HirePilot AI password");
        message.setText(
                "A password reset was requested for your HirePilot AI account.\n\n"
                        + "Use the link below within 15 minutes to choose a new password:\n"
                        + resetLink
                        + "\n\nIf you did not request this, you can ignore this email."
        );
        return message;
    }

    private void validatePassword(String password, String confirmation) {
        if (password == null || !password.equals(confirmation)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The passwords do not match."
            );
        }

        int byteLength = password.getBytes(StandardCharsets.UTF_8).length;
        if (password.length() < 8
                || byteLength > 72
                || !password.matches("(?s).*\\p{Ll}.*")
                || !password.matches("(?s).*\\p{Lu}.*")
                || !password.matches("(?s).*\\d.*")
                || !password.matches("(?s).*[^\\p{L}\\p{N}\\s].*")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Use at least 8 characters with an uppercase letter, "
                            + "lowercase letter, number, and symbol."
            );
        }
    }

    private ResponseStatusException invalidTokenException() {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "This password reset link is invalid or has expired."
        );
    }

    private String generateToken() {
        byte[] tokenBytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(tokenBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
    }

    private String hashToken(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }
}
