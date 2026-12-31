package com.hirepilot.backend.service;

import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import org.springframework.stereotype.Component;

@Component
public class UserSessionListener implements HttpSessionListener {

    private final UserSessionRegistry userSessionRegistry;

    public UserSessionListener(UserSessionRegistry userSessionRegistry) {
        this.userSessionRegistry = userSessionRegistry;
    }

    @Override
    public void sessionDestroyed(HttpSessionEvent event) {
        userSessionRegistry.unregister(event.getSession().getId());
    }
}
