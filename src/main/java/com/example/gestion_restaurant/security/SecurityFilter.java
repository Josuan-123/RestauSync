package com.example.gestion_restaurant.security;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

@WebFilter("/*")
public class SecurityFilter implements Filter {
    @Override
    public void doFilter(ServletRequest incoming, ServletResponse outgoing, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) incoming;
        HttpServletResponse response = (HttpServletResponse) outgoing;
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        response.setHeader("Cache-Control", "no-store");

        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (path.equals("/api/v1") || path.startsWith("/api/v1/")) {
            chain.doFilter(incoming, outgoing);
            return;
        }
        if (isPublic(path)) {
            if ("POST".equalsIgnoreCase(request.getMethod()) && !Csrf.isValid(request)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Jeton de sécurité expiré. Rechargez la page.");
                return;
            }
            chain.doFilter(incoming, outgoing);
            return;
        }

        if (request.getSession(false) == null || request.getSession(false).getAttribute("pseudo") == null) {
            response.sendRedirect(request.getContextPath() + "/login.jsp");
            return;
        }
        if ("POST".equalsIgnoreCase(request.getMethod()) && !Csrf.isValid(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Jeton de sécurité expiré. Rechargez la page.");
            return;
        }
        chain.doFilter(incoming, outgoing);
    }

    private boolean isPublic(String path) {
        return path.equals("/") || path.equals("/index.jsp") || path.equals("/login.jsp")
                || path.equals("/login") || path.equals("/SignUp") || path.startsWith("/assets/")
                || path.startsWith("/CSS/") || path.startsWith("/JS/") || path.startsWith("/Sary/")
                || path.startsWith("/lib/") || path.startsWith("/favicon");
    }
}
