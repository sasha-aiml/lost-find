package com.lostfind.service;

import com.lostfind.api.ApiExceptionHandler.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {
    public record Session(String role, int id, String name) {}

    private final JdbcTemplate db;
    private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder();
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    public AuthService(JdbcTemplate db) {
        this.db = db;
    }

    public void seedAdmin() {
        Integer count = db.queryForObject(
                "SELECT COUNT(*) FROM ADMIN WHERE username = 'admin'", Integer.class);
        if (count != null && count == 0) {
            db.update("INSERT INTO ADMIN(username, password_hash) VALUES (?, ?)",
                    "admin", passwords.encode("admin123"));
        } else {
            db.update("UPDATE ADMIN SET password_hash=? WHERE username='admin'",
                    passwords.encode("admin123"));
        }
    }

    public Map<String, Object> register(Map<String, Object> body) {
        String usn = text(body, "usn").trim();
        String name = text(body, "name").trim();
        String email = text(body, "email").trim().toLowerCase();
        String phone = text(body, "phone").trim();
        String password = text(body, "password");
        if (usn.length() < 3 || name.length() < 2 ||
                !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$") || password.length() < 6) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Enter a valid USN, name, email and a password of at least 6 characters");
        }
        Integer registeredId = db.queryForObject(
                "INSERT INTO STUDENT(usn,name,email,phone,password_hash) VALUES (?,?,?,?,?) RETURNING student_id",
                Integer.class, usn, name, email, phone, passwords.encode(password));
        if (registeredId == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Registration failed");
        }
        int id = registeredId;
        return Map.of("message", "Registration successful", "id", id);
    }

    public Map<String, Object> login(Map<String, Object> body, boolean admin) {
        String login = text(body, admin ? "username" : "email").trim();
        String password = text(body, "password");
        if (login.isEmpty() || password.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Login credentials are required");
        }
        try {
            Map<String, Object> row = db.queryForMap(admin
                            ? "SELECT admin_id AS id,username AS name,password_hash FROM ADMIN WHERE username=?"
                            : "SELECT student_id AS id,name,password_hash FROM STUDENT WHERE email=?",
                    admin ? login : login.toLowerCase());
            if (!passwords.matches(password, row.get("password_hash").toString())) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid login credentials");
            }
            String token = UUID.randomUUID().toString();
            int id = ((Number) row.get("id")).intValue();
            String name = row.get("name").toString();
            sessions.put(token, new Session(admin ? "admin" : "student", id, name));
            return Map.of("token", token, "role", admin ? "admin" : "student",
                    "name", name, "id", id);
        } catch (org.springframework.dao.EmptyResultDataAccessException ex) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid login credentials");
        }
    }

    public Session authenticate(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Please log in first");
        }
        Session session = sessions.get(authorization.substring(7));
        if (session == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Please log in first");
        }
        return session;
    }

    public void requireRole(Session session, String role) {
        if (!session.role().equals(role)) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    role.equals("admin") ? "Admin access required" : "Student access required");
        }
    }

    public void logout(String authorization) {
        if (authorization != null && authorization.startsWith("Bearer ")) {
            sessions.remove(authorization.substring(7));
        }
    }

    private static String text(Map<String, Object> body, String key) {
        Object value = body.get(key);
        return value == null ? "" : value.toString();
    }
}
