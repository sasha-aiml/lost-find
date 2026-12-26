package com.lostfind.service;

import com.lostfind.api.ApiExceptionHandler.ApiException;
import com.lostfind.service.AuthService.Session;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.util.List;
import java.util.Map;

@Service
public class AppService {
    private final JdbcTemplate db;

    public AppService(JdbcTemplate db) {
        this.db = db;
    }

    public Map<String, Object> dashboard(Session session) {
        if ("admin".equals(session.role())) {
            return db.queryForMap("""
                SELECT (SELECT COUNT(*) FROM student) AS students,
                       (SELECT COUNT(*) FROM lost_report) AS lost,
                       (SELECT COUNT(*) FROM found_report) AS found,
                       (SELECT COUNT(*) FROM claim) AS claims,
                       (SELECT COUNT(*) FROM claim WHERE claim_status='Pending') AS pending
                """);
        }
        return db.queryForMap("""
            SELECT (SELECT COUNT(*) FROM lost_report WHERE student_id=?) AS lost,
                   (SELECT COUNT(*) FROM found_report WHERE student_id=?) AS found,
                   (SELECT COUNT(*) FROM claim WHERE student_id=?) AS claims,
                   (SELECT COUNT(*) FROM claim WHERE student_id=? AND claim_status='Pending') AS pending
            """, session.id(), session.id(), session.id(), session.id());
    }

    public List<Map<String, Object>> foundItems(String search, String category) {
        String sql = """
            SELECT f.*, i.item_name, i.category, i.description, i.photo_url, s.name, s.usn
            FROM found_report f
            JOIN item i ON i.item_id=f.item_id
            JOIN student s ON s.student_id=f.student_id
            WHERE f.status='Available'
              AND (LOWER(i.item_name) LIKE ? OR LOWER(i.description) LIKE ?)
            """;
        Object[] args;
        if (category == null || category.isBlank()) {
            sql += " ORDER BY f.found_report_id DESC";
            args = new Object[]{"%" + search.toLowerCase() + "%", "%" + search.toLowerCase() + "%"};
        } else {
            sql += " AND i.category=? ORDER BY f.found_report_id DESC";
            args = new Object[]{"%" + search.toLowerCase() + "%", "%" + search.toLowerCase() + "%", category};
        }
        return db.queryForList(sql, args);
    }

    public List<Map<String, Object>> lostReports(Session session) {
        return db.queryForList("""
            SELECT l.*, i.item_name, i.category, i.description, i.photo_url
            FROM lost_report l JOIN item i ON i.item_id=l.item_id
            WHERE l.student_id=? ORDER BY l.lost_report_id DESC
            """, session.id());
    }

    public List<Map<String, Object>> foundReports(Session session) {
        return db.queryForList("""
            SELECT f.*, i.item_name, i.category, i.description, i.photo_url
            FROM found_report f JOIN item i ON i.item_id=f.item_id
            WHERE f.student_id=? ORDER BY f.found_report_id DESC
            """, session.id());
    }

    public void createLost(Session session, Map<String, Object> body) {
        int itemId = createItem(body);
        db.update("""
            INSERT INTO lost_report(student_id,item_id,lost_date,location,status)
            VALUES (?,?,?,?, 'Pending')
            """, session.id(), itemId, parseDate(body, "lostDate"), text(body, "location").trim());
    }

    public void updateLost(Session session, int id, Map<String, Object> body) {
        int updated = db.update("""
            UPDATE lost_report SET lost_date=?, location=? 
            WHERE lost_report_id=? AND student_id=?
            """, parseDate(body, "lostDate"), text(body, "location").trim(), id, session.id());
        if (updated == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Report not found");
        db.update("""
            UPDATE item SET item_name=?, category=?, description=?, photo_url=?
            WHERE item_id=(SELECT item_id FROM lost_report WHERE lost_report_id=?)
            """, text(body, "itemName").trim(), text(body, "category"), text(body, "description"),
                text(body, "image"), id);
    }

    public void deleteLost(Session session, int id) {
        int updated = db.update("DELETE FROM lost_report WHERE lost_report_id=? AND student_id=?",
                id, session.id());
        if (updated == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Report not found");
    }

    public void createFound(Session session, Map<String, Object> body) {
        int itemId = createItem(body);
        db.update("""
            INSERT INTO found_report(student_id,item_id,found_date,location,status)
            VALUES (?,?,?,?, 'Available')
            """, session.id(), itemId, parseDate(body, "foundDate"), text(body, "location").trim());
    }

    public void updateFound(Session session, int id, Map<String, Object> body) {
        int updated = db.update("""
            UPDATE found_report SET found_date=?, location=? 
            WHERE found_report_id=? AND student_id=?
            """, parseDate(body, "foundDate"), text(body, "location").trim(), id, session.id());
        if (updated == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Report not found");
        db.update("""
            UPDATE item SET item_name=?, category=?, description=?, photo_url=?
            WHERE item_id=(SELECT item_id FROM found_report WHERE found_report_id=?)
            """, text(body, "itemName").trim(), text(body, "category"), text(body, "description"),
                text(body, "image"), id);
    }

    public void deleteFound(Session session, int id) {
        int updated = db.update("DELETE FROM found_report WHERE found_report_id=? AND student_id=?",
                id, session.id());
        if (updated == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Report not found");
    }

    public void createClaim(Session session, Map<String, Object> body) {
        int foundId = integer(body, "foundReportId");
        Map<String, Object> found;
        try {
            found = db.queryForMap("SELECT status FROM found_report WHERE found_report_id=?", foundId);
        } catch (org.springframework.dao.EmptyResultDataAccessException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Found report not found");
        }
        if (!"Available".equals(found.get("status"))) {
            throw new ApiException(HttpStatus.CONFLICT, "This item is no longer available");
        }
        Integer pending = db.queryForObject("""
            SELECT COUNT(*) FROM claim
            WHERE found_report_id=? AND student_id=? AND claim_status='Pending'
            """, Integer.class, foundId, session.id());
        if (pending != null && pending > 0) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "You already have a pending claim for this item");
        }
        db.update("""
            INSERT INTO claim(found_report_id,student_id,claim_date,claim_status)
            VALUES (?, ?,CURRENT_DATE,'Pending')
            """, foundId, session.id());
    }

    public List<Map<String, Object>> claims(Session session) {
        if ("admin".equals(session.role())) {
            return db.queryForList("""
                SELECT c.*, i.item_name, i.category, f.location,
                       f.status AS found_status, st.name AS student_name, st.usn
                FROM claim c JOIN found_report f ON f.found_report_id=c.found_report_id
                JOIN item i ON i.item_id=f.item_id JOIN student st ON st.student_id=c.student_id
                ORDER BY c.claim_id DESC
                """);
        }
        return db.queryForList("""
            SELECT c.*, i.item_name, i.category, f.location, f.status AS found_status
            FROM claim c JOIN found_report f ON f.found_report_id=c.found_report_id
            JOIN item i ON i.item_id=f.item_id
            WHERE c.student_id=? ORDER BY c.claim_id DESC
            """, session.id());
    }

    public void updateClaim(Session session, int id, Map<String, Object> body) {
        String status = text(body, "status");
        if (!List.of("Approved", "Rejected", "Pending").contains(status)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid claim status");
        }
        Map<String, Object> claim;
        try {
            claim = db.queryForMap("SELECT found_report_id FROM claim WHERE claim_id=?", id);
        } catch (org.springframework.dao.EmptyResultDataAccessException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Claim not found");
        }
        int foundId = ((Number) claim.get("found_report_id")).intValue();
        db.update("UPDATE claim SET claim_status=?,admin_id=? WHERE claim_id=?",
                status, session.id(), id);
        String foundStatus = "Approved".equals(status) ? "Claimed"
                : "Rejected".equals(status) ? "Available" : "Reserved";
        db.update("UPDATE found_report SET status=?,admin_id=? WHERE found_report_id=?",
                foundStatus, session.id(), foundId);
    }

    public List<Map<String, Object>> adminStudents() {
        return db.queryForList("""
            SELECT student_id,usn,name,email,phone FROM student ORDER BY student_id
            """);
    }

    public List<Map<String, Object>> adminLost() {
        return db.queryForList("""
            SELECT l.*,i.item_name,i.category,i.description,i.photo_url,s.name,s.usn
            FROM lost_report l JOIN item i ON i.item_id=l.item_id
            JOIN student s ON s.student_id=l.student_id ORDER BY l.lost_report_id DESC
            """);
    }

    public List<Map<String, Object>> adminFound() {
        return db.queryForList("""
            SELECT f.*,i.item_name,i.category,i.description,i.photo_url,s.name,s.usn
            FROM found_report f JOIN item i ON i.item_id=f.item_id
            JOIN student s ON s.student_id=f.student_id ORDER BY f.found_report_id DESC
            """);
    }

    public void updateReportStatus(Session session, String type, int id,
                                   Map<String, Object> body) {
        String status = text(body, "status");
        String table = "lost".equals(type) ? "lost_report" : "found_report";
        String idColumn = "lost".equals(type) ? "lost_report_id" : "found_report_id";
        List<String> allowed = "lost".equals(type)
                ? List.of("Pending", "Searching", "Matched", "Returned", "Closed")
                : List.of("Available", "Reserved", "Claimed", "Closed");
        if (!allowed.contains(status)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid " + type + " report status");
        }
        int updated = db.update("UPDATE " + table + " SET status=?,admin_id=? WHERE " + idColumn + "=?",
                status, session.id(), id);
        if (updated == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Report not found");
    }

    public void deleteAdminReport(String type, int id) {
        String table = "lost".equals(type) ? "lost_report" : "found_report";
        String idColumn = "lost".equals(type) ? "lost_report_id" : "found_report_id";
        int updated = db.update("DELETE FROM " + table + " WHERE " + idColumn + "=?", id);
        if (updated == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Report not found");
    }

    private int createItem(Map<String, Object> body) {
        String name = text(body, "itemName").trim();
        if (name.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "itemName is required");
        Integer itemId = db.queryForObject("""
            INSERT INTO item(item_name,category,description,photo_url)
            VALUES (?,?,?,?) RETURNING item_id
            """, Integer.class, name, text(body, "category"),
                text(body, "description"), text(body, "image"));
        if (itemId == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Item could not be created");
        }
        return itemId;
    }

    private static Date parseDate(Map<String, Object> body, String key) {
        try {
            return Date.valueOf(text(body, key));
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid " + key);
        }
    }

    private static int integer(Map<String, Object> body, String key) {
        try {
            return Integer.parseInt(text(body, key));
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid " + key);
        }
    }

    private static String text(Map<String, Object> body, String key) {
        Object value = body.get(key);
        return value == null ? "" : value.toString();
    }
}
