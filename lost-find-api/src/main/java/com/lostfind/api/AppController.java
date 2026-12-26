package com.lostfind.api;

import com.lostfind.service.AppService;
import com.lostfind.service.AuthService;
import com.lostfind.service.AuthService.Session;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AppController {
    private final AuthService auth;
    private final AppService app;

    public AppController(AuthService auth, AppService app) {
        this.auth = auth;
        this.app = app;
    }

    private Session require(String authorization, String role) {
        Session session = auth.authenticate(authorization);
        auth.requireRole(session, role);
        return session;
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard(@RequestHeader("Authorization") String authorization) {
        return app.dashboard(auth.authenticate(authorization));
    }

    @GetMapping("/items")
    public List<Map<String, Object>> items(
            @RequestHeader("Authorization") String authorization,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String category) {
        auth.authenticate(authorization);
        return app.foundItems(q, category);
    }

    @GetMapping("/lost")
    public List<Map<String, Object>> lost(@RequestHeader("Authorization") String authorization) {
        return app.lostReports(require(authorization, "student"));
    }

    @PostMapping("/lost")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> createLost(@RequestHeader("Authorization") String authorization,
                                          @RequestBody Map<String, Object> body) {
        app.createLost(require(authorization, "student"), body);
        return Map.of("message", "Lost report submitted successfully");
    }

    @PutMapping("/lost/{id}")
    public Map<String, String> updateLost(@RequestHeader("Authorization") String authorization,
                                          @PathVariable int id,
                                          @RequestBody Map<String, Object> body) {
        app.updateLost(require(authorization, "student"), id, body);
        return Map.of("message", "Lost report updated");
    }

    @DeleteMapping("/lost/{id}")
    public Map<String, String> deleteLost(@RequestHeader("Authorization") String authorization,
                                          @PathVariable int id) {
        app.deleteLost(require(authorization, "student"), id);
        return Map.of("message", "Lost report deleted");
    }

    @GetMapping("/found")
    public List<Map<String, Object>> found(@RequestHeader("Authorization") String authorization) {
        return app.foundReports(require(authorization, "student"));
    }

    @PostMapping("/found")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> createFound(@RequestHeader("Authorization") String authorization,
                                           @RequestBody Map<String, Object> body) {
        app.createFound(require(authorization, "student"), body);
        return Map.of("message", "Found report submitted successfully");
    }

    @PutMapping("/found/{id}")
    public Map<String, String> updateFound(@RequestHeader("Authorization") String authorization,
                                           @PathVariable int id,
                                           @RequestBody Map<String, Object> body) {
        app.updateFound(require(authorization, "student"), id, body);
        return Map.of("message", "Found report updated");
    }

    @DeleteMapping("/found/{id}")
    public Map<String, String> deleteFound(@RequestHeader("Authorization") String authorization,
                                           @PathVariable int id) {
        app.deleteFound(require(authorization, "student"), id);
        return Map.of("message", "Found report deleted");
    }

    @GetMapping("/claims")
    public List<Map<String, Object>> claims(@RequestHeader("Authorization") String authorization) {
        return app.claims(auth.authenticate(authorization));
    }

    @PostMapping("/claims")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> createClaim(@RequestHeader("Authorization") String authorization,
                                           @RequestBody Map<String, Object> body) {
        app.createClaim(require(authorization, "student"), body);
        return Map.of("message", "Claim submitted successfully");
    }

    @PutMapping("/claims/{id}/status")
    public Map<String, String> updateClaim(@RequestHeader("Authorization") String authorization,
                                           @PathVariable int id,
                                           @RequestBody Map<String, Object> body) {
        app.updateClaim(require(authorization, "admin"), id, body);
        return Map.of("message", "Claim status updated");
    }

    @GetMapping("/admin/students")
    public List<Map<String, Object>> students(@RequestHeader("Authorization") String authorization) {
        require(authorization, "admin");
        return app.adminStudents();
    }

    @GetMapping("/admin/lost")
    public List<Map<String, Object>> adminLost(@RequestHeader("Authorization") String authorization) {
        require(authorization, "admin");
        return app.adminLost();
    }

    @GetMapping("/admin/found")
    public List<Map<String, Object>> adminFound(@RequestHeader("Authorization") String authorization) {
        require(authorization, "admin");
        return app.adminFound();
    }

    @PutMapping("/admin/{type}/{id}/status")
    public Map<String, String> updateStatus(@RequestHeader("Authorization") String authorization,
                                            @PathVariable String type,
                                            @PathVariable int id,
                                            @RequestBody Map<String, Object> body) {
        app.updateReportStatus(require(authorization, "admin"), type, id, body);
        return Map.of("message", "Status updated");
    }

    @DeleteMapping("/admin/{type}/{id}")
    public Map<String, String> deleteAdmin(@RequestHeader("Authorization") String authorization,
                                           @PathVariable String type,
                                           @PathVariable int id) {
        require(authorization, "admin");
        app.deleteAdminReport(type, id);
        return Map.of("message", "Report deleted");
    }
}
