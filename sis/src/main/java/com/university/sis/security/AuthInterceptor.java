package com.university.sis.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Optional;

/**
 * Role-based access control for /api/**:
 *  /api/auth/login        - public
 *  /api/admin/**          - ADMIN only
 *  /api/student/**        - STUDENT only (always scoped to the logged-in student's own records)
 *  everything else        - any logged-in user
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {
    private final AuthService auth;

    public AuthInterceptor(AuthService auth) { this.auth = auth; }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) return true;

        Optional<AuthSession> session = auth.authenticate(bearerToken(request));
        if (session.isEmpty()) {
            return reject(response, HttpServletResponse.SC_UNAUTHORIZED, "Please log in.");
        }
        String path = request.getRequestURI().substring(request.getContextPath().length());
        AuthSession.Role role = session.get().role();
        if (path.startsWith("/api/admin/") && role != AuthSession.Role.ADMIN) {
            return reject(response, HttpServletResponse.SC_FORBIDDEN, "Administrator access required.");
        }
        if (path.startsWith("/api/student/") && role != AuthSession.Role.STUDENT) {
            return reject(response, HttpServletResponse.SC_FORBIDDEN, "Student access required.");
        }
        request.setAttribute(AuthSession.REQUEST_ATTRIBUTE, session.get());
        return true;
    }

    public static String bearerToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) return header.substring(7).trim();
        return null;
    }

    private static boolean reject(HttpServletResponse response, int status, String message) throws Exception {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().write("{\"success\":false,\"message\":\"" + message + "\"}");
        return false;
    }
}
