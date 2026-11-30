package com.university.sis.security;

import com.university.sis.model.Admin;
import com.university.sis.model.Student;
import com.university.sis.repository.AdminRepository;
import com.university.sis.repository.StudentRepository;
import com.university.sis.service.AuditService;
import com.university.sis.service.SisException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Logs users in with their university ID and password and issues a random bearer token.
 * Sessions are kept in memory and expire after 8 hours.
 */
@Service
public class AuthService {
    private static final Duration SESSION_LENGTH = Duration.ofHours(8);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StudentRepository students;
    private final AdminRepository admins;
    private final AuditService audit;
    private final Map<String, AuthSession> sessions = new ConcurrentHashMap<>();

    public AuthService(StudentRepository students, AdminRepository admins, AuditService audit) {
        this.students = students;
        this.admins = admins;
        this.audit = audit;
    }

    public record LoginResult(String token, AuthSession session) {}

    public LoginResult login(String username, String password) {
        String id = username == null ? "" : username.trim();
        AuthSession session = null;

        Optional<Admin> admin = admins.findById(id);
        if (admin.isPresent() && PasswordHasher.matches(password, admin.get().getPasswordHash())) {
            session = new AuthSession(id, AuthSession.Role.ADMIN, admin.get().getName(), Instant.now().plus(SESSION_LENGTH));
        } else {
            Optional<Student> student = students.findById(id);
            if (student.isPresent() && PasswordHasher.matches(password, student.get().getPasswordHash())) {
                session = new AuthSession(id, AuthSession.Role.STUDENT, student.get().getName(), Instant.now().plus(SESSION_LENGTH));
            }
        }
        if (session == null) {
            audit.record(id.isEmpty() ? "unknown" : id, "LOGIN_FAILED", "Invalid ID or password");
            throw new SisException(HttpStatus.UNAUTHORIZED, "Invalid ID or password.");
        }

        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.put(token, session);
        audit.record(id, "LOGIN", session.role() + " logged in");
        return new LoginResult(token, session);
    }

    public Optional<AuthSession> authenticate(String token) {
        if (token == null) return Optional.empty();
        AuthSession s = sessions.get(token);
        if (s == null) return Optional.empty();
        if (s.isExpired()) {
            sessions.remove(token);
            return Optional.empty();
        }
        return Optional.of(s);
    }

    public void logout(String token) {
        if (token != null) sessions.remove(token);
    }
}
