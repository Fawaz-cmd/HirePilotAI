package com.hirepilot.backend.service;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
public class PasswordResetRateLimiter {

    private static final long WINDOW_NANOS = 15L * 60L * 1_000_000_000L;
    private static final int MAX_REQUESTS_PER_WINDOW = 5;
    private static final int MAX_TRACKED_CLIENTS = 10_000;

    private final Map<String, RequestWindow> requestsByClient = new HashMap<>();

    public synchronized boolean tryAcquire(String clientAddress) {
        long now = System.nanoTime();
        requestsByClient.entrySet().removeIf(
                entry -> now - entry.getValue().startedAtNanos >= WINDOW_NANOS
        );

        RequestWindow window = requestsByClient.get(clientAddress);
        if (window == null) {
            if (requestsByClient.size() >= MAX_TRACKED_CLIENTS) {
                return false;
            }
            window = new RequestWindow(now);
            requestsByClient.put(clientAddress, window);
        } else if (now - window.startedAtNanos >= WINDOW_NANOS) {
            window = new RequestWindow(now);
            requestsByClient.put(clientAddress, window);
        }

        if (window.requestCount >= MAX_REQUESTS_PER_WINDOW) {
            return false;
        }
        window.requestCount++;
        return true;
    }

    private static final class RequestWindow {
        private final long startedAtNanos;
        private int requestCount;

        private RequestWindow(long startedAtNanos) {
            this.startedAtNanos = startedAtNanos;
        }
    }
}
