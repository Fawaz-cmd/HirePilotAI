package com.hirepilot.backend.controller;

import com.hirepilot.backend.entity.User;
import com.hirepilot.backend.service.AuthService;
import com.hirepilot.backend.service.UserSessionRegistry;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final UserSessionRegistry userSessionRegistry;

    public AuthController(
            AuthService authService,
            UserSessionRegistry userSessionRegistry
    ) {
        this.authService = authService;
        this.userSessionRegistry = userSessionRegistry;
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfile> currentUser(
            HttpServletRequest servletRequest
    ) {
        HttpSession session = servletRequest.getSession(false);
        if (session == null
                || !(session.getAttribute("authenticatedUserId")
                instanceof Long userId)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        User user = authService.findById(userId);
        return ResponseEntity.ok(new UserProfile(
                userId,
                user.getFullName(),
                user.getEmail()
        ));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest servletRequest) {
        HttpSession session = servletRequest.getSession(false);
        if (session != null) {
            String sessionId = session.getId();
            session.invalidate();
            userSessionRegistry.unregister(sessionId);
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterRequest request) {

        User user = new User();

        user.setFullName(request.getFullName());
        user.setEmail(request.getEmail());
        user.setTargetRole(request.getTargetRole());
        user.setExperienceLevel(request.getExperienceLevel());

     User savedUser = authService.register(user, request.getPassword());

return ResponseEntity.ok(
        java.util.Map.of(
                "message", "Account created successfully",
                "userId", savedUser.getId(),
                "email", savedUser.getEmail()
        )
);
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @RequestBody LoginRequest request,
            HttpServletRequest servletRequest
    ) {
        User user = authService.login(request.getEmail(), request.getPassword());
        HttpSession session = servletRequest.getSession(true);
        userSessionRegistry.unregister(session.getId());
        servletRequest.changeSessionId();
        session = servletRequest.getSession(false);
        session.setAttribute("authenticatedUserId", user.getId());
        userSessionRegistry.register(user.getId(), session);

        return ResponseEntity.ok(
        java.util.Map.of(
                "message", "Login successful",
                "userId", user.getId(),
                "fullName", user.getFullName(),
                "email", user.getEmail(),
                "targetRole", user.getTargetRole(),
                "experienceLevel", user.getExperienceLevel()
        )
);
    }

    public record UserProfile(Long userId, String fullName, String email) {
    }

    public static class RegisterRequest {

        private String fullName;
        private String email;
        private String password;
        private String targetRole;
        private String experienceLevel;

        public String getFullName() {
            return fullName;
        }

        public void setFullName(String fullName) {
            this.fullName = fullName;
        }

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public String getTargetRole() {
            return targetRole;
        }

        public void setTargetRole(String targetRole) {
            this.targetRole = targetRole;
        }

        public String getExperienceLevel() {
            return experienceLevel;
        }

        public void setExperienceLevel(String experienceLevel) {
            this.experienceLevel = experienceLevel;
        }
    }
    
    public static class LoginRequest {

    private String email;
    private String password;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
    
}