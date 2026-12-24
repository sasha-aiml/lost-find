package com.lostfind;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;

public class App {
    static final String DB_URL = env("DB_URL", "jdbc:postgresql://localhost:5432/mydb");
    static final String DB_USER = env("DB_USER", "myuser");
    static final String DB_PASSWORD = env("DB_PASSWORD", "mypassword");
    static final Map<String, Session> sessions = new ConcurrentHashMap<>();
    static final SecureRandom random = new SecureRandom();

    record Session(String role, int id, String name) {}

    public static void main(String[] args) throws Exception {
        initDatabase();
        HttpServer server = HttpServer.create(new InetSocketAddress(
                Integer.parseInt(env("PORT", "8080"))), 0);
        server.createContext("/", App::staticHandler);
        server.createContext("/api/", App::apiHandler);
        server.setExecutor(java.util.concurrent.Executors.newFixedThreadPool(16));
        server.start();
        System.out.println("Campus Lost & Found running at http://localhost:" +
                env("PORT", "8080"));
    }

    static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }

    static Connection db() throws SQLException {
        return DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
    }

    static void initDatabase() throws Exception {
        Class.forName("org.postgresql.Driver");
        String sql = Files.readString(Path.of("db/schema.sql"), StandardCharsets.UTF_8);
        try (Connection c = db(); Statement s = c.createStatement()) {
            s.execute(sql);
        }
        try (Connection c = db(); PreparedStatement ps = c.prepareStatement(
                "SELECT admin_id FROM admin WHERE username=?")) {
            ps.setString(1, "admin");
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                try (PreparedStatement ins = c.prepareStatement(
                        "INSERT INTO admin(username,password_hash) VALUES (?,?)")) {
                    ins.setString(1, "admin");
                    ins.setString(2, hashPassword("admin123"));
                    ins.executeUpdate();
                }
            }
        }
    }

    static void staticHandler(HttpExchange e) throws IOException {
        String path = e.getRequestURI().getPath();
        if (path.equals("/")) path = "/index.html";
        Path file = Path.of("web").resolve(path.substring(1)).normalize();
        if (!file.startsWith(Path.of("web")) || !Files.isRegularFile(file)) {
            send(e, 404, "{\"error\":\"Not found\"}");
            return;
        }
        String mt = Files.probeContentType(file);
        if (mt == null) mt = "application/octet-stream";
        e.getResponseHeaders().set("Content-Type", mt);
        byte[] body = Files.readAllBytes(file);
        e.sendResponseHeaders(200, body.length);
        try (OutputStream out = e.getResponseBody()) { out.write(body); }
    }

    static void apiHandler(HttpExchange e) throws IOException {
        e.getResponseHeaders().set("Content-Type", "application/json");
        e.getResponseHeaders().set("Cache-Control", "no-store");
        e.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        e.getResponseHeaders().set("Access-Control-Allow-Headers", "Authorization, Content-Type");
        e.getResponseHeaders().set("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS");
        if ("OPTIONS".equals(e.getRequestMethod())) { e.sendResponseHeaders(204, -1); return; }
        try {
            dispatch(e);
        } catch (UserException ex) {
            send(e, ex.status, "{\"error\":\"" + esc(ex.getMessage()) + "\"}");
        } catch (Exception ex) {
            ex.printStackTrace();
            send(e, 500, "{\"error\":\"Server error: " + esc(ex.getMessage()) + "\"}");
        }
    }

    static void dispatch(HttpExchange e) throws Exception {
        String method = e.getRequestMethod();
        String path = e.getRequestURI().getPath();
        String suffix = path.substring("/api".length());
        Map<String, String> query = parseQuery(e.getRequestURI().getRawQuery());
        Map<String, Object> body = "GET".equals(method) || "DELETE".equals(method) ?
                Map.of() : json(readBody(e));

        if (suffix.equals("/auth/register") && method.equals("POST")) registerStudent(e, body);
        else if (suffix.equals("/auth/login") && method.equals("POST")) loginStudent(e, body);
        else if (suffix.equals("/auth/admin-login") && method.equals("POST")) loginAdmin(e, body);
        else if (suffix.equals("/auth/logout") && method.equals("POST")) logout(e);
        else if (suffix.equals("/me") && method.equals("GET")) me(e);
        else if (suffix.equals("/dashboard") && method.equals("GET")) dashboard(e);
        else if (suffix.equals("/items") && method.equals("GET")) foundItems(e, query);
        else if (suffix.equals("/lost") && method.equals("POST")) createLost(e, body);
        else if (suffix.equals("/lost") && method.equals("GET")) myLost(e);
        else if (suffix.matches("/lost/\\\\d+") && method.equals("PUT")) updateLost(e, suffix, body);
        else if (suffix.matches("/lost/\\\\d+") && method.equals("DELETE")) deleteLost(e, suffix);
        else if (suffix.equals("/found") && method.equals("POST")) createFound(e, body);
        else if (suffix.equals("/found") && method.equals("GET")) myFound(e);
        else if (suffix.matches("/found/\\\\d+") && method.equals("PUT")) updateFound(e, suffix, body);
        else if (suffix.matches("/found/\\\\d+") && method.equals("DELETE")) deleteFound(e, suffix);
        else if (suffix.equals("/claims") && method.equals("POST")) createClaim(e, body);
        else if (suffix.equals("/claims") && method.equals("GET")) claims(e);
        else if (suffix.matches("/claims/\\\\d+/status") && method.equals("PUT")) updateClaim(e, suffix, body);
        else if (suffix.equals("/admin/students") && method.equals("GET")) adminStudents(e);
        else if (suffix.equals("/admin/lost") && method.equals("GET")) adminLost(e);
        else if (suffix.equals("/admin/found") && method.equals("GET")) adminFound(e);
        else if (suffix.matches("/admin/lost/\\\\d+/status") && method.equals("PUT")) adminLostStatus(e, suffix, body);
        else if (suffix.matches("/admin/found/\\\\d+/status") && method.equals("PUT")) adminFoundStatus(e, suffix, body);
        else if (suffix.matches("/admin/lost/\\\\d+") && method.equals("DELETE")) deleteLostAdmin(e, suffix);
        else if (suffix.matches("/admin/found/\\\\d+") && method.equals("DELETE")) deleteFoundAdmin(e, suffix);
        else send(e, 404, "{\"error\":\"Endpoint not found\"}");
    }

    static Session auth(HttpExchange e) throws IOException {
        String h = e.getRequestHeaders().getFirst("Authorization");
        if (h != null && h.startsWith("Bearer ")) {
            Session s = sessions.get(h.substring(7));
            if (s != null) return s;
        }
        send(e, 401, "{\"error\":\"Please log in first\"}");
        return null;
    }

    static void requireRole(HttpExchange e, Session s, String role) throws IOException {
        if (s == null) return;
        if (!s.role().equals(role)) send(e, 403, "{\"error\":\"Admin access required\"}");
    }

    static void registerStudent(HttpExchange e, Map<String, Object> b) throws Exception {
        String usn = str(b, "usn").trim();
        String name = str(b, "name").trim();
        String email = str(b, "email").trim().toLowerCase();
        String phone = str(b, "phone").trim();
        String password = str(b, "password");
        if (usn.length() < 3 || name.length() < 2 || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$") || password.length() < 6)
            throw new UserException(400, "Enter a valid USN, name, email and a password of at least 6 characters");
        try (Connection c = db(); PreparedStatement p = c.prepareStatement(
                "INSERT INTO student(usn,name,email,phone,password_hash) VALUES (?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            p.setString(1, usn); p.setString(2, name); p.setString(3, email);
            p.setString(4, phone); p.setString(5, hashPassword(password));
            p.executeUpdate();
            ResultSet k = p.getGeneratedKeys();
            k.next();
            send(e, 201, "{\"message\":\"Registration successful\",\"id\":" + k.getInt(1) + "}");
        } catch (SQLException ex) {
            if (ex.getSQLState().equals("23505"))
                throw new UserException(409, "USN or email already registered");
            throw ex;
        }
    }

    static void loginStudent(HttpExchange e, Map<String, Object> b) throws Exception {
        login(e, b, "student");
    }

    static void loginAdmin(HttpExchange e, Map<String, Object> b) throws Exception {
        login(e, b, "admin");
    }

    static void login(HttpExchange e, Map<String, Object> b, String role) throws Exception {
        String login = str(b, role.equals("student") ? "email" : "username").trim();
        String password = str(b, "password");
        if (login.isEmpty() || password.isEmpty()) throw new UserException(400, "Login credentials are required");
        String table = role.equals("student") ? "student" : "admin";
        String column = role.equals("student") ? "email" : "username";
        String idColumn = role.equals("student") ? "student_id" : "admin_id";
        String nameColumn = role.equals("student") ? "name" : "username";
        try (Connection c = db(); PreparedStatement p = c.prepareStatement(
                "SELECT " + idColumn + "," + nameColumn + ",password_hash FROM " + table + " WHERE " + column + "=?")) {
            p.setString(1, role.equals("student") ? login.toLowerCase() : login);
            ResultSet r = p.executeQuery();
            if (!r.next() || !verifyPassword(password, r.getString("password_hash")))
                throw new UserException(401, "Invalid login credentials");
            String token = UUID.randomUUID().toString();
            int id = r.getInt(idColumn);
            sessions.put(token, new Session(role, id, r.getString(nameColumn)));
            send(e, 200, "{\"token\":\"" + token + "\",\"role\":\"" + role +
                    "\",\"name\":\"" + esc(r.getString(nameColumn)) + "\",\"id\":" + id + "}");
        }
    }

    static void logout(HttpExchange e) {
        String h = e.getRequestHeaders().getFirst("Authorization");
        if (h != null && h.startsWith("Bearer ")) sessions.remove(h.substring(7));
        send(e, 200, "{\"message\":\"Logged out\"}");
    }

    static void me(HttpExchange e) throws IOException {
        Session s = auth(e);
        if (s != null) send(e, 200, "{\"role\":\"" + s.role + "\",\"name\":\"" + esc(s.name) + "\",\"id\":" + s.id + "}");
    }

    static void dashboard(HttpExchange e) throws Exception {
        Session s = auth(e);
        if (s == null) return;
        if (s.role.equals("admin")) { adminDashboard(e); return; }
        try (Connection c = db()) {
            String sql = "SELECT " +
                    "(SELECT COUNT(*) FROM lost_report WHERE student_id=?)," +
                    "(SELECT COUNT(*) FROM found_report WHERE student_id=?)," +
                    "(SELECT COUNT(*) FROM claim WHERE student_id=?)," +
                    "(SELECT COUNT(*) FROM claim WHERE student_id=? AND claim_status='Pending')";
            try (PreparedStatement p = c.prepareStatement(sql)) {
                p.setInt(1,s.id); p.setInt(2,s.id); p.setInt(3,s.id); p.setInt(4,s.id);
                ResultSet r=p.executeQuery(); r.next();
                send(e,200,"{\"lost\":"+r.getInt(1)+",\"found\":"+r.getInt(2)+",\"claims\":"+r.getInt(3)+",\"pending\":"+r.getInt(4)+"}");
            }
        }
    }

    static void adminDashboard(HttpExchange e) throws Exception {
        try (Connection c=db(); Statement st=c.createStatement();
             ResultSet r=st.executeQuery("SELECT (SELECT COUNT(*) FROM student),(SELECT COUNT(*) FROM lost_report),(SELECT COUNT(*) FROM found_report),(SELECT COUNT(*) FROM claim),(SELECT COUNT(*) FROM claim WHERE claim_status='Pending')")) {
            r.next(); send(e,200,"{\"students\":"+r.getInt(1)+",\"lost\":"+r.getInt(2)+",\"found\":"+r.getInt(3)+",\"claims\":"+r.getInt(4)+",\"pending\":"+r.getInt(5)+"}");
        }
    }

    static int createItem(Connection c, Map<String,Object> b) throws SQLException {
        requireText(b,"itemName");
        try (PreparedStatement p=c.prepareStatement(
                "INSERT INTO item(item_name,category,description,photo_url) VALUES (?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            p.setString(1,str(b,"itemName").trim());
            p.setString(2,str(b,"category"));
            p.setString(3,str(b,"description"));
            p.setString(4,str(b,"image"));
            p.executeUpdate();
            ResultSet k=p.getGeneratedKeys(); k.next(); return k.getInt(1);
        }
    }

    static void createLost(HttpExchange e, Map<String,Object>b) throws Exception {
        Session s=auth(e); if(s==null||!s.role.equals("student")) return;
        requireDate(b,"lostDate"); requireText(b,"location");
        try(Connection c=db()){ int item=createItem(c,b);
            try(PreparedStatement p=c.prepareStatement("INSERT INTO lost_report(student_id,item_id,lost_date,location,status) VALUES (?,?,?,?,?)")){
                p.setInt(1,s.id);p.setInt(2,item);p.setDate(3,java.sql.Date.valueOf(str(b,"lostDate")));
                p.setString(4,str(b,"location").trim());p.setString(5,"Pending");p.executeUpdate();
            }
        }
        send(e,201,"{\"message\":\"Lost report submitted successfully\"}");
    }

    static void myLost(HttpExchange e) throws Exception {
        Session s=auth(e); if(s==null||!s.role.equals("student")) return;
        try(Connection c=db();PreparedStatement p=c.prepareStatement(
            "SELECT l.*,i.item_name,i.category,i.description,i.photo_url FROM lost_report l JOIN item i ON i.item_id=l.item_id WHERE l.student_id=? ORDER BY l.lost_report_id DESC")){
            p.setInt(1,s.id); sendRows(e,p.executeQuery(),new String[]{"lost_report_id","item_id","item_name","category","description","photo_url","lost_date","location","status"});
        }
    }

    static void updateLost(HttpExchange e,String suffix,Map<String,Object>b) throws Exception {
        Session s=auth(e); if(s==null||!s.role.equals("student")) return;
        int id=idAt(suffix,2); requireText(b,"location"); requireDate(b,"lostDate");
        try(Connection c=db();PreparedStatement p=c.prepareStatement(
            "UPDATE lost_report SET lost_date=?,location=? WHERE lost_report_id=? AND student_id=?")){
            p.setDate(1,java.sql.Date.valueOf(str(b,"lostDate")));p.setString(2,str(b,"location").trim());p.setInt(3,id);p.setInt(4,s.id);
            if(p.executeUpdate()==0) throw new UserException(404,"Report not found");
        }
        try(Connection c=db();PreparedStatement p=c.prepareStatement("UPDATE item SET item_name=?,category=?,description=?,photo_url=? WHERE item_id=(SELECT item_id FROM lost_report WHERE lost_report_id=?)")){
            p.setString(1,str(b,"itemName"));p.setString(2,str(b,"category"));p.setString(3,str(b,"description"));p.setString(4,str(b,"image"));p.setInt(5,id);p.executeUpdate();
        }
        send(e,200,"{\"message\":\"Lost report updated\"}");
    }

    static void deleteLost(HttpExchange e,String suffix) throws Exception {
        Session s=auth(e); if(s==null||!s.role.equals("student")) return;
        int id=idAt(suffix,2);
        try(Connection c=db();PreparedStatement p=c.prepareStatement("DELETE FROM lost_report WHERE lost_report_id=? AND student_id=?")){
            p.setInt(1,id);p.setInt(2,s.id);if(p.executeUpdate()==0)throw new UserException(404,"Report not found");
        }
        send(e,200,"{\"message\":\"Lost report deleted\"}");
    }

    static void createFound(HttpExchange e, Map<String,Object>b) throws Exception {
        Session s=auth(e); if(s==null||!s.role.equals("student")) return;
        requireDate(b,"foundDate"); requireText(b,"location");
        try(Connection c=db()){int item=createItem(c,b);
            try(PreparedStatement p=c.prepareStatement("INSERT INTO found_report(student_id,item_id,found_date,location,status) VALUES (?,?,?,?,?)")){
                p.setInt(1,s.id);p.setInt(2,item);p.setDate(3,java.sql.Date.valueOf(str(b,"foundDate")));p.setString(4,str(b,"location").trim());p.setString(5,"Available");p.executeUpdate();
            }
        }
        send(e,201,"{\"message\":\"Found report submitted successfully\"}");
    }

    static void myFound(HttpExchange e) throws Exception {
        Session s=auth(e); if(s==null||!s.role.equals("student")) return;
        try(Connection c=db();PreparedStatement p=c.prepareStatement("SELECT f.*,i.item_name,i.category,i.description,i.photo_url FROM found_report f JOIN item i ON i.item_id=f.item_id WHERE f.student_id=? ORDER BY f.found_report_id DESC")){
            p.setInt(1,s.id);sendRows(e,p.executeQuery(),new String[]{"found_report_id","item_id","item_name","category","description","photo_url","found_date","location","status"});
        }
    }

    static void updateFound(HttpExchange e,String suffix,Map<String,Object>b) throws Exception {
        Session s=auth(e); if(s==null||!s.role.equals("student")) return;
        int id=idAt(suffix,2); requireText(b,"location");requireDate(b,"foundDate");
        try(Connection c=db();PreparedStatement p=c.prepareStatement("UPDATE found_report SET found_date=?,location=? WHERE found_report_id=? AND student_id=?")){
            p.setDate(1,java.sql.Date.valueOf(str(b,"foundDate")));p.setString(2,str(b,"location").trim());p.setInt(3,id);p.setInt(4,s.id);if(p.executeUpdate()==0)throw new UserException(404,"Report not found");
        }
        try(Connection c=db();PreparedStatement p=c.prepareStatement("UPDATE item SET item_name=?,category=?,description=?,photo_url=? WHERE item_id=(SELECT item_id FROM found_report WHERE found_report_id=?)")){
            p.setString(1,str(b,"itemName"));p.setString(2,str(b,"category"));p.setString(3,str(b,"description"));p.setString(4,str(b,"image"));p.setInt(5,id);p.executeUpdate();
        }
        send(e,200,"{\"message\":\"Found report updated\"}");
    }

    static void deleteFound(HttpExchange e,String suffix) throws Exception {
        Session s=auth(e); if(s==null||!s.role.equals("student")) return;
        int id=idAt(suffix,2);
        try(Connection c=db();PreparedStatement p=c.prepareStatement("DELETE FROM found_report WHERE found_report_id=? AND student_id=?")){
            p.setInt(1,id);p.setInt(2,s.id);if(p.executeUpdate()==0)throw new UserException(404,"Report not found");
        }
        send(e,200,"{\"message\":\"Found report deleted\"}");
    }

    static void foundItems(HttpExchange e,Map<String,String>q) throws Exception {
        Session s=auth(e); if(s==null)return;
        String search="%"+q.getOrDefault("q","").toLowerCase()+"%";
        String category=q.getOrDefault("category","");
        String sql="SELECT f.*,i.item_name,i.category,i.description,i.photo_url,s.name,s.usn FROM found_report f JOIN item i ON i.item_id=f.item_id JOIN student s ON s.student_id=f.student_id WHERE f.status='Available' AND (LOWER(i.item_name) LIKE ? OR LOWER(i.description) LIKE ?)";
        if(!category.isEmpty())sql+=" AND i.category=?";
        sql+=" ORDER BY f.found_report_id DESC";
        try(Connection c=db();PreparedStatement p=c.prepareStatement(sql)){
            p.setString(1,search);p.setString(2,search);
            if(!category.isEmpty())p.setString(3,category);
            sendRows(e,p.executeQuery(),new String[]{"found_report_id","item_name","category","description","photo_url","found_date","location","status","name","usn"});
        }
    }

    static void createClaim(HttpExchange e,Map<String,Object>b) throws Exception {
        Session s=auth(e);if(s==null||!s.role.equals("student"))return;
        int found=integer(b,"foundReportId");
        try(Connection c=db()){
            try(PreparedStatement p=c.prepareStatement("SELECT status FROM found_report WHERE found_report_id=?")){
                p.setInt(1,found);ResultSet r=p.executeQuery();
                if(!r.next())throw new UserException(404,"Found report not found");
                if(!"Available".equals(r.getString("status")))throw new UserException(409,"This item is no longer available");
            }
            try(PreparedStatement p=c.prepareStatement("SELECT claim_id FROM claim WHERE found_report_id=? AND student_id=? AND claim_status='Pending'")){
                p.setInt(1,found);p.setInt(2,s.id);if(p.executeQuery().next())throw new UserException(409,"You already have a pending claim for this item");
            }
            try(PreparedStatement p=c.prepareStatement("INSERT INTO claim(found_report_id,student_id,claim_date,claim_status) VALUES (?, ?,CURRENT_DATE,'Pending')")){
                p.setInt(1,found);p.setInt(2,s.id);p.executeUpdate();
            }
        }
        send(e,201,"{\"message\":\"Claim submitted successfully\"}");
    }

    static void claims(HttpExchange e) throws Exception {
        Session s=auth(e);if(s==null)return;
        String sql=s.role.equals("admin")
            ?"SELECT c.*,i.item_name,i.category,f.location,f.status AS found_status,st.name AS student_name,st.usn FROM claim c JOIN found_report f ON f.found_report_id=c.found_report_id JOIN item i ON i.item_id=f.item_id JOIN student st ON st.student_id=c.student_id ORDER BY c.claim_id DESC"
            :"SELECT c.*,i.item_name,i.category,f.location,f.status AS found_status FROM claim c JOIN found_report f ON f.found_report_id=c.found_report_id JOIN item i ON i.item_id=f.item_id WHERE c.student_id=? ORDER BY c.claim_id DESC";
        try(Connection c=db();PreparedStatement p=c.prepareStatement(sql)){
            if(s.role.equals("student"))p.setInt(1,s.id);
            sendRows(e,p.executeQuery(),new String[]{"claim_id","found_report_id","claim_date","claim_status","item_name","category","location","found_status","student_name","usn"});
        }
    }

    static void updateClaim(HttpExchange e,String suffix,Map<String,Object>b) throws Exception {
        Session s=auth(e);if(s==null||!s.role.equals("admin")){if(s!=null)send(e,403,"{\"error\":\"Admin access required\"}");return;}
        int id=Integer.parseInt(suffix.split("/")[2]);
        String status=str(b,"status");
        if(!List.of("Approved","Rejected","Pending").contains(status))throw new UserException(400,"Invalid claim status");
        try(Connection c=db()){
            c.setAutoCommit(false);
            int foundId;
            try(PreparedStatement p=c.prepareStatement("SELECT found_report_id FROM claim WHERE claim_id=?")){
                p.setInt(1,id);ResultSet r=p.executeQuery();
                if(!r.next())throw new UserException(404,"Claim not found");
                foundId=r.getInt("found_report_id");
            }
            try(PreparedStatement p=c.prepareStatement("UPDATE claim SET claim_status=?,admin_id=? WHERE claim_id=?")){
                p.setString(1,status);p.setInt(2,s.id);p.setInt(3,id);p.executeUpdate();
            }
            try(PreparedStatement p=c.prepareStatement("UPDATE found_report SET status=?,admin_id=? WHERE found_report_id=?")){
                p.setString(1,status.equals("Approved")?"Claimed":status.equals("Rejected")?"Available":"Reserved");
                p.setInt(2,s.id);p.setInt(3,foundId);p.executeUpdate();
            }
            c.commit();
        }
        send(e,200,"{\"message\":\"Claim "+status.toLowerCase()+" successfully\"}");
    }

    static void adminStudents(HttpExchange e) throws Exception {
        Session s=auth(e);if(s==null||!s.role.equals("admin")){if(s!=null)send(e,403,"{\"error\":\"Admin access required\"}");return;}
        try(Connection c=db();Statement st=c.createStatement();ResultSet r=st.executeQuery("SELECT student_id,usn,name,email,phone FROM student ORDER BY student_id")){
            sendRows(e,r,new String[]{"student_id","usn","name","email","phone"});
        }
    }

    static void adminLost(HttpExchange e) throws Exception {
        Session s=auth(e);if(s==null||!s.role.equals("admin")){if(s!=null)send(e,403,"{\"error\":\"Admin access required\"}");return;}
        try(Connection c=db();Statement st=c.createStatement();ResultSet r=st.executeQuery("SELECT l.*,i.item_name,i.category,i.description,i.photo_url,s.name,s.usn FROM lost_report l JOIN item i ON i.item_id=l.item_id JOIN student s ON s.student_id=l.student_id ORDER BY l.lost_report_id DESC")){
            sendRows(e,r,new String[]{"lost_report_id","item_name","category","description","photo_url","lost_date","location","status","name","usn"});
        }
    }

    static void adminFound(HttpExchange e) throws Exception {
        Session s=auth(e);if(s==null||!s.role.equals("admin")){if(s!=null)send(e,403,"{\"error\":\"Admin access required\"}");return;}
        try(Connection c=db();Statement st=c.createStatement();ResultSet r=st.executeQuery("SELECT f.*,i.item_name,i.category,i.description,i.photo_url,s.name,s.usn FROM found_report f JOIN item i ON i.item_id=f.item_id JOIN student s ON s.student_id=f.student_id ORDER BY f.found_report_id DESC")){
            sendRows(e,r,new String[]{"found_report_id","item_name","category","description","photo_url","found_date","location","status","name","usn"});
        }
    }

    static void adminLostStatus(HttpExchange e,String suffix,Map<String,Object>b) throws Exception {
        Session s=auth(e);if(s==null||!s.role.equals("admin"))return;
        int id=idBefore(suffix,"/status"); String status=str(b,"status");
        if(!List.of("Pending","Searching","Matched","Returned","Closed").contains(status))throw new UserException(400,"Invalid lost report status");
        try(Connection c=db();PreparedStatement p=c.prepareStatement("UPDATE lost_report SET status=?,admin_id=? WHERE lost_report_id=?")){
            p.setString(1,status);p.setInt(2,s.id);p.setInt(3,id);if(p.executeUpdate()==0)throw new UserException(404,"Report not found");
        }
        send(e,200,"{\"message\":\"Lost report status updated\"}");
    }

    static void adminFoundStatus(HttpExchange e,String suffix,Map<String,Object>b) throws Exception {
        Session s=auth(e);if(s==null||!s.role.equals("admin"))return;
        int id=idBefore(suffix,"/status"); String status=str(b,"status");
        if(!List.of("Available","Reserved","Claimed","Closed").contains(status))throw new UserException(400,"Invalid found report status");
        try(Connection c=db();PreparedStatement p=c.prepareStatement("UPDATE found_report SET status=?,admin_id=? WHERE found_report_id=?")){
            p.setString(1,status);p.setInt(2,s.id);p.setInt(3,id);if(p.executeUpdate()==0)throw new UserException(404,"Report not found");
        }
        send(e,200,"{\"message\":\"Found report status updated\"}");
    }

    static void deleteLostAdmin(HttpExchange e,String suffix) throws Exception {
        Session s=auth(e);if(s==null||!s.role.equals("admin"))return;
        int id=idAt(suffix,2);
        try(Connection c=db();PreparedStatement p=c.prepareStatement("DELETE FROM lost_report WHERE lost_report_id=?")){
            p.setInt(1,id);if(p.executeUpdate()==0)throw new UserException(404,"Report not found");
        }send(e,200,"{\"message\":\"Lost report deleted\"}");
    }

    static void deleteFoundAdmin(HttpExchange e,String suffix) throws Exception {
        Session s=auth(e);if(s==null||!s.role.equals("admin"))return;
        int id=idAt(suffix,2);
        try(Connection c=db();PreparedStatement p=c.prepareStatement("DELETE FROM found_report WHERE found_report_id=?")){
            p.setInt(1,id);if(p.executeUpdate()==0)throw new UserException(404,"Report not found");
        }send(e,200,"{\"message\":\"Found report deleted\"}");
    }

    static String readBody(HttpExchange e) throws IOException {
        try(InputStream in=e.getRequestBody()){return new String(in.readAllBytes(),StandardCharsets.UTF_8);}
    }

    static Map<String,Object> json(String source){
        if(source==null||source.trim().isEmpty())return new HashMap<>();
        return new JsonParser(source).parseObject();
    }

    static void send(HttpExchange e,int status,String body){
        try{
            byte[] b=body.getBytes(StandardCharsets.UTF_8);
            e.sendResponseHeaders(status,b.length);
            try(OutputStream o=e.getResponseBody()){o.write(b);}
        }catch(IOException ex){throw new RuntimeException(ex);}
    }

    static void sendRows(HttpExchange e,ResultSet r,String[] fields)throws Exception{
        Set<String> names=new HashSet<>();
        ResultSetMetaData md=r.getMetaData();
        for(int i=1;i<=md.getColumnCount();i++)names.add(md.getColumnLabel(i).toLowerCase());
        StringBuilder out=new StringBuilder("[");
        boolean first=true;
        while(r.next()){
            if(!first)out.append(",");
            first=false;out.append("{");
            boolean f=true;
            for(String field:fields){
                if(!names.contains(field.toLowerCase()))continue;
                if(!f)out.append(",");
                f=false;
                out.append("\"").append(field).append("\":");
                Object v=r.getObject(field);
                if(v==null)out.append("null");
                else if(v instanceof Number)out.append(v);
                else if(v instanceof Boolean)out.append(v);
                else out.append("\"").append(esc(v.toString())).append("\"");
            }
            out.append("}");
        }
        out.append("]");
        send(e,200,out.toString());
    }

    static Map<String,String> parseQuery(String query){
        Map<String,String> out=new HashMap<>();
        if(query==null)return out;
        for(String pair:query.split("&")){
            int i=pair.indexOf('=');
            if(i<0)continue;
            try{out.put(URLDecoder.decode(pair.substring(0,i),"UTF-8"),
                    URLDecoder.decode(pair.substring(i+1),"UTF-8"));}catch(Exception ignored){}
        }
        return out;
    }

    static String str(Map<String,Object>b,String k){
        Object v=b.get(k);return v==null?"":v.toString();
    }
    static int integer(Map<String,Object>b,String k){
        try{return Integer.parseInt(str(b,k));}catch(Exception ex){throw new UserException(400,"Invalid "+k);}
    }
    static void requireText(Map<String,Object>b,String k){if(str(b,k).trim().isEmpty())throw new UserException(400,k+" is required");}
    static void requireDate(Map<String,Object>b,String k){
        try{LocalDate.parse(str(b,k));}catch(Exception ex){throw new UserException(400,"Invalid "+k);}
    }
    static int idAt(String suffix,int index){try{return Integer.parseInt(suffix.split("/")[index]);}catch(Exception ex){throw new UserException(400,"Invalid report ID");}}
    static int idBefore(String suffix,String marker){int end=suffix.indexOf(marker);return Integer.parseInt(suffix.substring(suffix.lastIndexOf("/",end-1)+1,end));}

    static String esc(String s){
        if(s==null)return "";
        return s.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n").replace("\r","\\r").replace("\t","\\t");
    }

    static String hashPassword(String password)throws Exception{
        byte[] salt=new byte[16];random.nextBytes(salt);
        byte[] hash=pbkdf2(password,salt);
        return "pbkdf2$100000$"+Base64.getEncoder().encodeToString(salt)+"$"+Base64.getEncoder().encodeToString(hash);
    }
    static boolean verifyPassword(String password,String stored){
        try{
            String[] p=stored.split("\\$");
            if(p.length!=4||!p[0].equals("pbkdf2"))return false;
            int iterations=Integer.parseInt(p[1]);byte[] salt=Base64.getDecoder().decode(p[2]);byte[] expected=Base64.getDecoder().decode(p[3]);
            byte[] actual=pbkdf2(password,salt,iterations);
            int diff=0;for(int i=0;i<actual.length;i++)diff|=actual[i]^expected[i];
            return diff==0;
        }catch(Exception ex){return false;}
    }
    static byte[] pbkdf2(String password,byte[]salt)throws Exception{return pbkdf2(password,salt,100000);}
    static byte[] pbkdf2(String password,byte[]salt,int iterations)throws Exception{
        PBEKeySpec spec=new PBEKeySpec(password.toCharArray(),salt,iterations,256);
        try{return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}
        finally{spec.clearPassword();}
    }

    static class UserException extends RuntimeException{
        final int status;
        UserException(int status,String message){super(message);this.status=status;}
    }

    static class JsonParser{
        final String s;int i=0;
        JsonParser(String s){this.s=s;}
        Map<String,Object> parseObject(){
            skip();expect('{');Map<String,Object>m=new LinkedHashMap<>();
            skip();if(peek()=='}'){i++;return m;}
            while(true){skip();String k=string();skip();expect(':');m.put(k,value());skip();if(peek()==','){i++;continue;}expect('}');break;}
            return m;
        }
        Object value(){skip();char c=peek();if(c=='"')return string();if(c=='{' )return parseObject();if(c=='['){i++;List<Object>a=new ArrayList<>();skip();if(peek()==']'){i++;return a;}while(true){a.add(value());skip();if(peek()==','){i++;continue;}expect(']');break;}return a;}if(c=='t'){i+=4;return true;}if(c=='f'){i+=5;return false;}if(c=='n'){i+=4;return null;}int start=i;while(i<s.length()&&"-+0123456789.eE".indexOf(s.charAt(i))>=0)i++;String n=s.substring(start,i);try{return n.contains(".")||n.contains("e")||n.contains("E")?Double.parseDouble(n):Long.parseLong(n);}catch(Exception ex){throw new RuntimeException("Invalid JSON");}}
        String string(){expect('"');StringBuilder b=new StringBuilder();while(i<s.length()){char c=s.charAt(i++);if(c=='"')break;if(c=='\\'){char x=s.charAt(i++);b.append(x=='n'?'\n':x=='r'?'\r':x=='t'?'\t':x=='b'?'\b':x=='f'?'\f':x);}else b.append(c);}return b.toString();}
        void skip(){while(i<s.length()&&Character.isWhitespace(s.charAt(i)))i++;}
        char peek(){return i<s.length()?s.charAt(i):'\0';}
        void expect(char c){if(peek()!=c)throw new RuntimeException("Invalid JSON");i++;}
    }
}
