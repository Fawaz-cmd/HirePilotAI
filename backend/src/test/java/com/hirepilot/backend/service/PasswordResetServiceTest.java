package com.hirepilot.backend.service;

import com.hirepilot.backend.entity.PasswordResetToken;
import com.hirepilot.backend.entity.User;
import com.hirepilot.backend.repository.PasswordResetTokenRepository;
import com.hirepilot.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordResetTokenRepository tokenRepository;

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private UserSessionRegistry userSessionRegistry;

    private PasswordEncoder passwordEncoder;
    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        service = new PasswordResetService(
                userRepository,
                tokenRepository,
                passwordEncoder,
                mailSender,
                userSessionRegistry,
                "sender@example.com",
                "http://localhost:5500"
        );
    }

    @Test
    void unknownEmailDoesNotCreateTokenOrSendMail() {
        when(userRepository.findByEmailForUpdate("unknown@example.com"))
                .thenReturn(Optional.empty());

        service.requestPasswordReset("unknown@example.com");

        verify(tokenRepository, never()).save(any());
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void resetTokenIsHashedAndSuccessfulResetUsesBcryptAndInvalidatesSessions() {
        User user = new User();
        user.setId(7L);
        user.setEmail("person@example.com");
        user.setPasswordHash(passwordEncoder.encode("OldPass1!"));
        when(userRepository.findByEmailForUpdate("person@example.com"))
                .thenReturn(Optional.of(user));
        when(tokenRepository.save(any(PasswordResetToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.requestPasswordReset("person@example.com");

        ArgumentCaptor<PasswordResetToken> tokenCaptor =
                ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        PasswordResetToken storedToken = tokenCaptor.getValue();
        assertTrue(storedToken.getTokenHash().matches("[a-f0-9]{64}"));

        ArgumentCaptor<SimpleMailMessage> messageCaptor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(messageCaptor.capture());
        String resetLink = messageCaptor.getValue().getText()
                .lines()
                .filter(line -> line.contains("reset-password.html?token="))
                .findFirst()
                .orElseThrow();
        assertTrue(resetLink.startsWith(
                "http://localhost:5500/frontend/reset-password.html?token="
        ));
        String rawToken = resetLink.substring(resetLink.indexOf("?token=") + 7);
        assertNotEquals(rawToken, storedToken.getTokenHash());

        when(tokenRepository.findByTokenHashForUpdate(anyString()))
                .thenReturn(Optional.of(storedToken));
        when(tokenRepository.findByTokenHash(anyString()))
                .thenReturn(Optional.of(storedToken));
        when(userRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(user));
        service.resetPassword(rawToken, "NewSecure1!", "NewSecure1!");

        assertTrue(storedToken.isUsed());
        assertTrue(passwordEncoder.matches("NewSecure1!", user.getPasswordHash()));
        assertFalse(passwordEncoder.matches("OldPass1!", user.getPasswordHash()));
        verify(userRepository).save(user);
        verify(userSessionRegistry).invalidateSessionsForUser(7L);
    }

    @Test
    void invalidTokenIsRejectedWithoutChangingPassword() {
        when(tokenRepository.findByTokenHash(anyString()))
                .thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class,
                () -> service.resetPassword(
                        "invalid-token",
                        "NewSecure1!",
                        "NewSecure1!"
                ));

        verify(userRepository, never()).save(any());
    }

    @Test
    void expiredTokenIsRejected() {
        PasswordResetToken token = tokenFor(
                LocalDateTime.now().minusSeconds(1),
                false
        );
        when(tokenRepository.findByTokenHashForUpdate(anyString()))
                .thenReturn(Optional.of(token));
        when(tokenRepository.findByTokenHash(anyString()))
                .thenReturn(Optional.of(token));
        when(userRepository.findByIdForUpdate(7L))
                .thenReturn(Optional.of(token.getUser()));

        assertThrows(ResponseStatusException.class,
                () -> service.resetPassword(
                        "expired-token",
                        "NewSecure1!",
                        "NewSecure1!"
                ));

        verify(userRepository, never()).save(any());
    }

    @Test
    void usedTokenCannotBeReused() {
        PasswordResetToken token = tokenFor(
                LocalDateTime.now().plusMinutes(10),
                true
        );
        when(tokenRepository.findByTokenHashForUpdate(anyString()))
                .thenReturn(Optional.of(token));
        when(tokenRepository.findByTokenHash(anyString()))
                .thenReturn(Optional.of(token));
        when(userRepository.findByIdForUpdate(7L))
                .thenReturn(Optional.of(token.getUser()));

        assertThrows(ResponseStatusException.class,
                () -> service.resetPassword(
                        "used-token",
                        "NewSecure1!",
                        "NewSecure1!"
                ));

        verify(userRepository, never()).save(any());
    }

    @Test
    void passwordMismatchAndWeakPasswordAreRejected() {
        assertThrows(ResponseStatusException.class,
                () -> service.resetPassword(
                        "token",
                        "weakpass",
                        "different"
                ));
        assertThrows(ResponseStatusException.class,
                () -> service.resetPassword(
                        "token",
                        "weakpass",
                        "weakpass"
                ));

        verify(tokenRepository, never()).findByTokenHash(anyString());
    }

    @Test
    void blankMailConfigurationDoesNotPersistAResetToken() {
        PasswordResetService unconfiguredService = new PasswordResetService(
                userRepository,
                tokenRepository,
                passwordEncoder,
                mailSender,
                userSessionRegistry,
                "",
                "http://localhost:5500"
        );
        User user = new User();
        user.setId(8L);
        when(userRepository.findByEmailForUpdate("person@example.com"))
                .thenReturn(Optional.of(user));

        assertThrows(PasswordResetDeliveryException.class,
                () -> unconfiguredService.requestPasswordReset(
                        "person@example.com"
                ));

        verify(tokenRepository, never()).save(any());
    }

    private PasswordResetToken tokenFor(
            LocalDateTime expiresAt,
            boolean used
    ) {
        User user = new User();
        user.setId(7L);
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setTokenHash("already-hashed");
        token.setExpiresAt(expiresAt);
        token.setUsed(used);
        return token;
    }
}
