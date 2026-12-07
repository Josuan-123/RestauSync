package com.example.gestion_restaurant.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Objects;

public final class Csrf {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String SESSION_KEY = "csrfToken";

    private Csrf() { }

    public static String token(HttpSession session) {
        String token = (String) session.getAttribute(SESSION_KEY);
        if (token == null) {
            byte[] bytes = new byte[32];
            RANDOM.nextBytes(bytes);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            session.setAttribute(SESSION_KEY, token);
        }
        return token;
    }

    public static boolean isValid(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null && Objects.equals(session.getAttribute(SESSION_KEY), request.getParameter("_csrf"));
    }
}
