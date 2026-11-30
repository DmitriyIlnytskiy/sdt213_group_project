package com.university.sis.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Optional;

/**
 * Role-based access control for /api/**.
 * Every request except /api/auth/login needs a valid session token. Controllers marked
 * {@link RequiresRole} (AdminController, StudentController) are restricted to that role.
 * The role is read from the handler that will actually run, not from the URL text,
 * so encoded or unusual paths cannot skip the check.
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
        AuthSession.Role required = requiredRole(handler);
        if (required != null && session.get().role() != required) {
            return reject(response, HttpServletResponse.SC_FORBIDDEN,
                    required == AuthSession.Role.ADMIN ? "Administrator access required." : "Student access required.");
        }
        request.setAttribute(AuthSession.REQUEST_ATTRIBUTE, session.get());
        return true;
    }

    /** The role required by the handler method or its controller class, or null if any logged-in user may call it. */
    static AuthSession.Role requiredRole(Object handler) {
        if (!(handler instanceof HandlerMethod hm)) return null;
        RequiresRole onMethod = AnnotatedElementUtils.findMergedAnnotation(hm.getMethod(), RequiresRole.class);
        if (onMethod != null) return onMethod.value();
        RequiresRole onClass = AnnotatedElementUtils.findMergedAnnotation(hm.getBeanType(), RequiresRole.class);
        return onClass == null ? null : onClass.value();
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
