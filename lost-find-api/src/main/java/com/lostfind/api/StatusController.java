package com.lostfind.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class StatusController {
    @GetMapping("/")
    public Map<String, Object> status() {
        return Map.of(
                "status", "running",
                "service", "Campus Lost & Found API",
                "frontend", "http://localhost:4200",
                "health", "/api/health"
        );
    }

    @GetMapping("/api/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
