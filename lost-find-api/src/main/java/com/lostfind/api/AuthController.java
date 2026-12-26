package com.lostfind.api;

import com.lostfind.service.AuthService;
import com.lostfind.service.AuthService.Session;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/auth/register")
    public Map<String, Object> register(@RequestBody Map<String, Object> body) {
        return auth.register(body);
    }

    @PostMapping("/auth/login")
    public Map<String, Object> login(@RequestBody Map<String, Object> body) {
        return auth.login(body, false);
    }

    @PostMapping("/auth/admin-login")
    public Map<String, Object> adminLogin(@RequestBody Map<String, Object> body) {
        return auth.login(body, true);
    }

    @PostMapping("/auth/logout")
    public Map<String, String> logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        auth.logout(authorization);
        return Map.of("message", "Logged out");
    }

    @GetMapping("/me")
    public Map<String, Object> me(@RequestHeader("Authorization") String authorization) {
        Session session = auth.authenticate(authorization);
        return Map.of("role", session.role(), "name", session.name(), "id", session.id());
    }
}
