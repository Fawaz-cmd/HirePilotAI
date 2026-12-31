package com.hirepilot.backend.service;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class UserSessionRegistry {

    private final ConcurrentHashMap<Long, ConcurrentHashMap<String, HttpSession>>
            sessionsByUser = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> usersBySession =
            new ConcurrentHashMap<>();

    public void register(Long userId, HttpSession session) {
        String sessionId = session.getId();
        sessionsByUser.computeIfAbsent(userId, ignored ->
                new ConcurrentHashMap<>()).put(sessionId, session);
        usersBySession.put(sessionId, userId);
    }

    public void unregister(String sessionId) {
        Long userId = usersBySession.remove(sessionId);
        if (userId == null) {
            return;
        }

        sessionsByUser.computeIfPresent(userId, (ignored, sessions) -> {
            sessions.remove(sessionId);
            return sessions.isEmpty() ? null : sessions;
        });
    }

    public void invalidateSessionsForUser(Long userId) {
        ConcurrentHashMap<String, HttpSession> sessions =
                sessionsByUser.get(userId);
        if (sessions == null) {
            return;
        }

        List.copyOf(sessions.entrySet()).forEach(entry -> {
            try {
                entry.getValue().invalidate();
            } catch (IllegalStateException ignored) {
                // The session may have expired between the snapshot and invalidation.
            } finally {
                unregister(entry.getKey());
            }
        });
    }
}
