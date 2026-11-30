package com.university.sis.controller;

import com.university.sis.security.AuthInterceptor;
import com.university.sis.security.AuthService;
import com.university.sis.security.AuthSession;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) { this.auth = auth; }

    public record LoginRequest(String username, String password) {}

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody LoginRequest req) {
        AuthService.LoginResult r = auth.login(req.username(), req.password());
        return Map.of("success", true, "token", r.token(), "userId", r.session().userId(),
                "role", r.session().role().name(), "name", r.session().name());
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(HttpServletRequest request) {
        auth.logout(AuthInterceptor.bearerToken(request));
        return Map.of("success", true);
    }

    @GetMapping("/me")
    public Map<String, Object> me(@RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession s) {
        return Map.of("userId", s.userId(), "role", s.role().name(), "name", s.name());
    }
}
