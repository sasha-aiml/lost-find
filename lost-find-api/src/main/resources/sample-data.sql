INSERT INTO admin(username, password_hash)
SELECT 'admin', '$2a$10$GeqpxSpdXuzmo4pOcUGBr.tkuWHLKk4foLG6zWSLv1ci9IIsEODY.'
WHERE NOT EXISTS (SELECT 1 FROM admin WHERE username = 'admin');

INSERT INTO student(usn, name, email, phone, password_hash)
SELECT '1ABC22CS001', 'Aarav Sharma', 'aarav@campus.edu', '+91 98765 43210',
       '$2a$10$ma999/QoRKFVQMkEUtOowe9UHZa/GEBvDzD47ccP3CXG8uhrKS/x6'
WHERE NOT EXISTS (SELECT 1 FROM student WHERE usn = '1ABC22CS001' OR email = 'aarav@campus.edu');

INSERT INTO student(usn, name, email, phone, password_hash)
SELECT '1ABC22CS002', 'Diya Patel', 'diya@campus.edu', '+91 98765 43211',
       '$2a$10$ma999/QoRKFVQMkEUtOowe9UHZa/GEBvDzD47ccP3CXG8uhrKS/x6'
WHERE NOT EXISTS (SELECT 1 FROM student WHERE usn = '1ABC22CS002' OR email = 'diya@campus.edu');

INSERT INTO student(usn, name, email, phone, password_hash)
SELECT '1ABC22EC003', 'Kabir Rao', 'kabir@campus.edu', '+91 98765 43212',
       '$2a$10$ma999/QoRKFVQMkEUtOowe9UHZa/GEBvDzD47ccP3CXG8uhrKS/x6'
WHERE NOT EXISTS (SELECT 1 FROM student WHERE usn = '1ABC22EC003' OR email = 'kabir@campus.edu');

INSERT INTO student(usn, name, email, phone, password_hash)
SELECT '1ABC22ME004', 'Meera Nair', 'meera@campus.edu', '+91 98765 43213',
       '$2a$10$ma999/QoRKFVQMkEUtOowe9UHZa/GEBvDzD47ccP3CXG8uhrKS/x6'
WHERE NOT EXISTS (SELECT 1 FROM student WHERE usn = '1ABC22ME004' OR email = 'meera@campus.edu');

INSERT INTO item(item_name, category, description, photo_url)
SELECT 'Black Laptop Backpack', 'Bags', 'Black backpack with a blue zipper and a 15-inch laptop sleeve.', NULL
WHERE NOT EXISTS (
  SELECT 1 FROM item WHERE item_name = 'Black Laptop Backpack' AND category = 'Bags'
);

INSERT INTO item(item_name, category, description, photo_url)
SELECT 'Wireless Earbuds', 'Electronics', 'White wireless earbuds in a charging case.', NULL
WHERE NOT EXISTS (
  SELECT 1 FROM item WHERE item_name = 'Wireless Earbuds' AND category = 'Electronics'
);

INSERT INTO item(item_name, category, description, photo_url)
SELECT 'Campus ID Card', 'Cards & ID', 'Student ID card found near the central library.', NULL
WHERE NOT EXISTS (
  SELECT 1 FROM item WHERE item_name = 'Campus ID Card' AND category = 'Cards & ID'
);

INSERT INTO item(item_name, category, description, photo_url)
SELECT 'Calculus Textbook', 'Books', 'Calculus textbook with a green name label inside.', NULL
WHERE NOT EXISTS (
  SELECT 1 FROM item WHERE item_name = 'Calculus Textbook' AND category = 'Books'
);

INSERT INTO lost_report(student_id, item_id, lost_date, location, status)
SELECT s.student_id, i.item_id, DATE '2026-12-20', 'Central Library', 'Searching'
FROM student s CROSS JOIN item i
WHERE s.email = 'aarav@campus.edu'
  AND i.item_name = 'Black Laptop Backpack'
  AND NOT EXISTS (
    SELECT 1 FROM lost_report l
    WHERE l.student_id = s.student_id AND l.item_id = i.item_id
      AND l.lost_date = DATE '2026-12-20'
  );

INSERT INTO lost_report(student_id, item_id, lost_date, location, status)
SELECT s.student_id, i.item_id, DATE '2026-12-21', 'Engineering Block', 'Pending'
FROM student s CROSS JOIN item i
WHERE s.email = 'diya@campus.edu'
  AND i.item_name = 'Wireless Earbuds'
  AND NOT EXISTS (
    SELECT 1 FROM lost_report l
    WHERE l.student_id = s.student_id AND l.item_id = i.item_id
      AND l.lost_date = DATE '2026-12-21'
  );

INSERT INTO found_report(student_id, item_id, found_date, location, status)
SELECT s.student_id, i.item_id, DATE '2026-12-22', 'Main Cafeteria', 'Available'
FROM student s CROSS JOIN item i
WHERE s.email = 'kabir@campus.edu'
  AND i.item_name = 'Campus ID Card'
  AND NOT EXISTS (
    SELECT 1 FROM found_report f
    WHERE f.student_id = s.student_id AND f.item_id = i.item_id
      AND f.found_date = DATE '2026-12-22'
  );

INSERT INTO found_report(student_id, item_id, found_date, location, status)
SELECT s.student_id, i.item_id, DATE '2026-12-23', 'Science Block', 'Available'
FROM student s CROSS JOIN item i
WHERE s.email = 'meera@campus.edu'
  AND i.item_name = 'Calculus Textbook'
  AND NOT EXISTS (
    SELECT 1 FROM found_report f
    WHERE f.student_id = s.student_id AND f.item_id = i.item_id
      AND f.found_date = DATE '2026-12-23'
  );

INSERT INTO claim(found_report_id, student_id, claim_date, claim_status)
SELECT f.found_report_id, s.student_id, DATE '2026-12-24', 'Pending'
FROM found_report f
JOIN item i ON i.item_id = f.item_id
JOIN student s ON s.email = 'aarav@campus.edu'
WHERE i.item_name = 'Campus ID Card'
  AND NOT EXISTS (
    SELECT 1 FROM claim c
    WHERE c.found_report_id = f.found_report_id AND c.student_id = s.student_id
  );

INSERT INTO claim(found_report_id, student_id, claim_date, claim_status)
SELECT f.found_report_id, s.student_id, DATE '2026-12-24', 'Approved'
FROM found_report f
JOIN item i ON i.item_id = f.item_id
JOIN student s ON s.email = 'diya@campus.edu'
JOIN admin a ON a.username = 'admin'
WHERE i.item_name = 'Calculus Textbook'
  AND NOT EXISTS (
    SELECT 1 FROM claim c
    WHERE c.found_report_id = f.found_report_id AND c.student_id = s.student_id
  );

UPDATE found_report f
SET status = 'Claimed',
    admin_id = (SELECT admin_id FROM admin WHERE username = 'admin')
WHERE f.item_id IN (
  SELECT i.item_id
  FROM item i
  WHERE i.item_name = 'Calculus Textbook'
)
AND EXISTS (
  SELECT 1
  FROM claim c
  WHERE c.found_report_id = f.found_report_id
    AND c.claim_status = 'Approved'
);
