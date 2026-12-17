-- ============================================================
-- SCHEMA: ticket_booking_db
-- Synchronized with the new 9-table ERD (dbdiagram.io)
-- ============================================================

CREATE DATABASE IF NOT EXISTS ticket_booking_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
USE ticket_booking_db;

-- 1. USERS
CREATE TABLE IF NOT EXISTS users (
    user_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_email VARCHAR(100) NOT NULL,
    user_password_hash VARCHAR(255) NOT NULL,
    user_full_name VARCHAR(100) NOT NULL,
    user_phone VARCHAR(15) NULL,
    user_role ENUM('USER', 'ADMIN') NOT NULL DEFAULT 'USER',
    user_is_active TINYINT(1) NOT NULL DEFAULT 1,
    user_created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_users_email UNIQUE (user_email)
) ENGINE=InnoDB;

-- 2. VEHICLES
CREATE TABLE IF NOT EXISTS vehicles (
    vehicle_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    vehicle_name VARCHAR(100) NOT NULL,
    vehicle_code VARCHAR(20) NOT NULL,
    vehicle_type ENUM('FLIGHT', 'BUS') NOT NULL,
    vehicle_total_seats INT NOT NULL,
    CONSTRAINT uk_vehicles_code UNIQUE (vehicle_code)
) ENGINE=InnoDB;

-- 3. SEATS (Static seat layout per vehicle)
CREATE TABLE IF NOT EXISTS seats (
    seat_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    seat_vehicle_id BIGINT NOT NULL,
    seat_number VARCHAR(10) NOT NULL,
    seat_type ENUM('STANDARD', 'VIP') NOT NULL DEFAULT 'STANDARD',
    seat_row_index INT NOT NULL,
    seat_col_index INT NOT NULL,
    seat_extra_price DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    CONSTRAINT fk_seats_vehicle FOREIGN KEY (seat_vehicle_id) REFERENCES vehicles(vehicle_id) ON DELETE CASCADE,
    CONSTRAINT uk_seats_vehicle_number UNIQUE (seat_vehicle_id, seat_number),
    CONSTRAINT uk_seats_vehicle_grid UNIQUE (seat_vehicle_id, seat_row_index, seat_col_index)
) ENGINE=InnoDB;

-- 4. ROUTES
CREATE TABLE IF NOT EXISTS routes (
    route_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    route_origin VARCHAR(100) NOT NULL,
    route_destination VARCHAR(100) NOT NULL,
    route_duration_minutes INT NOT NULL,
    INDEX idx_routes_origin_dest (route_origin, route_destination)
) ENGINE=InnoDB;

-- 5. TRIPS
CREATE TABLE IF NOT EXISTS trips (
    trip_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    trip_route_id BIGINT NOT NULL,
    trip_vehicle_id BIGINT NOT NULL,
    trip_departure_time DATETIME NOT NULL,
    trip_arrival_time DATETIME NOT NULL,
    trip_base_price DECIMAL(12,2) NOT NULL,
    trip_status ENUM('SCHEDULED', 'DEPARTED', 'CANCELLED') NOT NULL DEFAULT 'SCHEDULED',
    CONSTRAINT fk_trips_route FOREIGN KEY (trip_route_id) REFERENCES routes(route_id),
    CONSTRAINT fk_trips_vehicle FOREIGN KEY (trip_vehicle_id) REFERENCES vehicles(vehicle_id),
    INDEX idx_trips_departure (trip_departure_time, trip_status)
) ENGINE=InnoDB;

-- 6. TRIP_SEATS (Dynamic per-trip seat state for PESSIMISTIC_WRITE concurrency control)
CREATE TABLE IF NOT EXISTS trip_seats (
    trip_seat_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    trip_seat_trip_id BIGINT NOT NULL,
    trip_seat_seat_id BIGINT NOT NULL,
    trip_seat_locked_by_user_id BIGINT NULL,
    trip_seat_status ENUM('AVAILABLE', 'HOLDING', 'BOOKED') NOT NULL DEFAULT 'AVAILABLE',
    trip_seat_locked_until DATETIME NULL,
    trip_seat_final_price DECIMAL(12,2) NOT NULL,
    CONSTRAINT uk_trip_seats_trip_seat UNIQUE (trip_seat_trip_id, trip_seat_seat_id),
    CONSTRAINT fk_trip_seats_trip FOREIGN KEY (trip_seat_trip_id) REFERENCES trips(trip_id) ON DELETE CASCADE,
    CONSTRAINT fk_trip_seats_seat FOREIGN KEY (trip_seat_seat_id) REFERENCES seats(seat_id),
    CONSTRAINT fk_trip_seats_locked_user FOREIGN KEY (trip_seat_locked_by_user_id) REFERENCES users(user_id) ON DELETE SET NULL,
    INDEX idx_trip_seats_trip_status (trip_seat_trip_id, trip_seat_status),
    INDEX idx_trip_seats_holding_expire (trip_seat_status, trip_seat_locked_until)
) ENGINE=InnoDB;

-- 7. BOOKINGS
CREATE TABLE IF NOT EXISTS bookings (
    booking_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_code VARCHAR(20) NOT NULL,
    booking_user_id BIGINT NOT NULL,
    booking_trip_id BIGINT NOT NULL,
    booking_total_amount DECIMAL(12,2) NOT NULL,
    booking_status ENUM('PENDING', 'PROCESSING', 'PAID', 'CANCELLED', 'EXPIRED', 'REFUND_NEEDED') NOT NULL DEFAULT 'PENDING',
    booking_note VARCHAR(255) NULL,
    booking_expires_at DATETIME NOT NULL,
    booking_created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    booking_updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_bookings_code UNIQUE (booking_code),
    CONSTRAINT fk_bookings_user FOREIGN KEY (booking_user_id) REFERENCES users(user_id),
    CONSTRAINT fk_bookings_trip FOREIGN KEY (booking_trip_id) REFERENCES trips(trip_id),
    INDEX idx_bookings_user_created (booking_user_id, booking_created_at),
    INDEX idx_bookings_status_expires (booking_status, booking_expires_at)
) ENGINE=InnoDB;

-- 8. TICKETS
CREATE TABLE IF NOT EXISTS tickets (
    ticket_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_code VARCHAR(30) NOT NULL,
    ticket_booking_id BIGINT NOT NULL,
    ticket_trip_seat_id BIGINT NOT NULL,
    ticket_passenger_name VARCHAR(100) NOT NULL,
    ticket_passenger_phone VARCHAR(15) NULL,
    ticket_passenger_id_card VARCHAR(20) NULL,
    ticket_price DECIMAL(12,2) NOT NULL,
    ticket_status ENUM('ACTIVE', 'CANCELLED') NOT NULL DEFAULT 'ACTIVE',
    ticket_active_trip_seat_guard BIGINT GENERATED ALWAYS AS (IF(ticket_status = 'ACTIVE', ticket_trip_seat_id, NULL)) STORED,
    CONSTRAINT uk_tickets_code UNIQUE (ticket_code),
    CONSTRAINT uk_tickets_active_trip_seat UNIQUE (ticket_active_trip_seat_guard),
    CONSTRAINT fk_tickets_booking FOREIGN KEY (ticket_booking_id) REFERENCES bookings(booking_id) ON DELETE CASCADE,
    CONSTRAINT fk_tickets_trip_seat FOREIGN KEY (ticket_trip_seat_id) REFERENCES trip_seats(trip_seat_id),
    INDEX idx_tickets_booking (ticket_booking_id),
    INDEX idx_tickets_trip_seat_status (ticket_trip_seat_id, ticket_status)
) ENGINE=InnoDB;

-- 9. PAYMENT_TRANSACTIONS (Idempotency-Key anti double-submit)
CREATE TABLE IF NOT EXISTS payment_transactions (
    payment_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    payment_booking_id BIGINT NOT NULL,
    payment_idempotency_key VARCHAR(64) NOT NULL,
    payment_transaction_ref VARCHAR(100) NULL,
    payment_amount DECIMAL(12,2) NOT NULL,
    payment_method ENUM('MANUAL', 'VNPAY', 'MOMO', 'SEPAY') NOT NULL,
    payment_status ENUM('PENDING', 'SUCCESS', 'FAILED') NOT NULL DEFAULT 'PENDING',
    payment_paid_at DATETIME NULL,
    payment_created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_payment_tx_idempotency UNIQUE (payment_idempotency_key),
    CONSTRAINT uk_payment_tx_ref UNIQUE (payment_transaction_ref),
    CONSTRAINT fk_payment_tx_booking FOREIGN KEY (payment_booking_id) REFERENCES bookings(booking_id),
    INDEX idx_payment_tx_booking (payment_booking_id, payment_status)
) ENGINE=InnoDB;

-- ============================================================
-- SAMPLE DATA (Idempotent)
-- ============================================================

-- Users (admin password: password / BCrypt sample hash)
INSERT IGNORE INTO users (user_id, user_email, user_password_hash, user_full_name, user_phone, user_role, user_is_active) VALUES
(1, 'admin@ticketbooking.vn', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'Admin Hệ Thống', '0900000000', 'ADMIN', 1),
(2, 'user@ticketbooking.vn', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'Nguyễn Văn A', '0912345678', 'USER', 1);

-- Vehicles
INSERT IGNORE INTO vehicles (vehicle_id, vehicle_name, vehicle_code, vehicle_type, vehicle_total_seats) VALUES
(1, 'Boeing 737', 'VN001', 'FLIGHT', 20),
(2, 'Xe Phương Trang 44 chỗ', 'PT002', 'BUS', 44),
(3, 'Vietnam Airlines A321', 'VN210', 'FLIGHT', 24),
(4, 'Vietjet Air A320', 'VJ152', 'FLIGHT', 24),
(5, 'Bamboo Airways E190', 'QH204', 'FLIGHT', 16),
(6, 'Limousine Hải Vân', 'HV020', 'BUS', 20),
(7, 'Xe Thành Bưởi Giường Nằm', 'TB036', 'BUS', 36);

-- Seats for Boeing 737 (5x4 grid = 20 seats)
INSERT IGNORE INTO seats (seat_vehicle_id, seat_number, seat_type, seat_row_index, seat_col_index, seat_extra_price)
SELECT v.vehicle_id,
       CONCAT(r.rw, c.cn),
       IF(r.rw IN ('A', 'B') AND c.cn = 1, 'VIP', 'STANDARD'),
       ASCII(r.rw) - 65,
       c.cn - 1,
       IF(r.rw IN ('A', 'B') AND c.cn = 1, 200000.00, 0.00)
FROM vehicles v
CROSS JOIN (SELECT 'A' rw UNION SELECT 'B' UNION SELECT 'C' UNION SELECT 'D' UNION SELECT 'E') r
CROSS JOIN (SELECT 1 cn UNION SELECT 2 UNION SELECT 3 UNION SELECT 4) c
WHERE v.vehicle_code = 'VN001';

-- Seats for Xe Phương Trang 44 chỗ (11x4 grid = 44 seats)
INSERT IGNORE INTO seats (seat_vehicle_id, seat_number, seat_type, seat_row_index, seat_col_index, seat_extra_price)
SELECT v.vehicle_id,
       CONCAT(LPAD(r.rn, 2, '0'), c.col_char),
       IF(r.rn <= 2, 'VIP', 'STANDARD'),
       r.rn - 1,
       c.col_idx,
       IF(r.rn <= 2, 50000.00, 0.00)
FROM vehicles v
CROSS JOIN (
    SELECT 1 rn UNION SELECT 2 UNION SELECT 3 UNION SELECT 4 UNION SELECT 5 UNION SELECT 6
    UNION SELECT 7 UNION SELECT 8 UNION SELECT 9 UNION SELECT 10 UNION SELECT 11
) r
CROSS JOIN (
    SELECT 0 col_idx, 'A' col_char UNION SELECT 1, 'B' UNION SELECT 2, 'C' UNION SELECT 3, 'D'
) c
WHERE v.vehicle_code = 'PT002';

-- Seats for Vietnam Airlines A321 & Vietjet Air A320 (6x4 grid = 24 seats)
INSERT IGNORE INTO seats (seat_vehicle_id, seat_number, seat_type, seat_row_index, seat_col_index, seat_extra_price)
SELECT v.vehicle_id,
       CONCAT(r.rw, c.cn),
       IF(r.rw = 'A' OR (v.vehicle_code = 'VN210' AND r.rw = 'B'), 'VIP', 'STANDARD'),
       ASCII(r.rw) - 65,
       c.cn - 1,
       CASE
           WHEN v.vehicle_code = 'VN210' AND r.rw IN ('A', 'B') THEN 350000.00
           WHEN v.vehicle_code = 'VJ152' AND r.rw = 'A' THEN 250000.00
           ELSE 0.00
       END
FROM vehicles v
CROSS JOIN (SELECT 'A' rw UNION SELECT 'B' UNION SELECT 'C' UNION SELECT 'D' UNION SELECT 'E' UNION SELECT 'F') r
CROSS JOIN (SELECT 1 cn UNION SELECT 2 UNION SELECT 3 UNION SELECT 4) c
WHERE v.vehicle_code IN ('VN210', 'VJ152');

-- Seats for Bamboo Airways E190 (4x4 grid = 16 seats)
INSERT IGNORE INTO seats (seat_vehicle_id, seat_number, seat_type, seat_row_index, seat_col_index, seat_extra_price)
SELECT v.vehicle_id,
       CONCAT(r.rw, c.cn),
       IF(r.rw = 'A', 'VIP', 'STANDARD'),
       ASCII(r.rw) - 65,
       c.cn - 1,
       IF(r.rw = 'A', 300000.00, 0.00)
FROM vehicles v
CROSS JOIN (SELECT 'A' rw UNION SELECT 'B' UNION SELECT 'C' UNION SELECT 'D') r
CROSS JOIN (SELECT 1 cn UNION SELECT 2 UNION SELECT 3 UNION SELECT 4) c
WHERE v.vehicle_code = 'QH204';

-- Seats for Limousine Hải Vân (5x4 grid = 20 seats)
INSERT IGNORE INTO seats (seat_vehicle_id, seat_number, seat_type, seat_row_index, seat_col_index, seat_extra_price)
SELECT v.vehicle_id,
       CONCAT(LPAD(r.rn, 2, '0'), c.col_char),
       IF(r.rn <= 2, 'VIP', 'STANDARD'),
       r.rn - 1,
       c.col_idx,
       IF(r.rn <= 2, 80000.00, 0.00)
FROM vehicles v
CROSS JOIN (SELECT 1 rn UNION SELECT 2 UNION SELECT 3 UNION SELECT 4 UNION SELECT 5) r
CROSS JOIN (SELECT 0 col_idx, 'A' col_char UNION SELECT 1, 'B' UNION SELECT 2, 'C' UNION SELECT 3, 'D') c
WHERE v.vehicle_code = 'HV020';

-- Seats for Xe Thành Bưởi Giường Nằm (9x4 grid = 36 seats)
INSERT IGNORE INTO seats (seat_vehicle_id, seat_number, seat_type, seat_row_index, seat_col_index, seat_extra_price)
SELECT v.vehicle_id,
       CONCAT(LPAD(r.rn, 2, '0'), c.col_char),
       IF(r.rn <= 2, 'VIP', 'STANDARD'),
       r.rn - 1,
       c.col_idx,
       IF(r.rn <= 2, 60000.00, 0.00)
FROM vehicles v
CROSS JOIN (
    SELECT 1 rn UNION SELECT 2 UNION SELECT 3 UNION SELECT 4 UNION SELECT 5
    UNION SELECT 6 UNION SELECT 7 UNION SELECT 8 UNION SELECT 9
) r
CROSS JOIN (SELECT 0 col_idx, 'A' col_char UNION SELECT 1, 'B' UNION SELECT 2, 'C' UNION SELECT 3, 'D') c
WHERE v.vehicle_code = 'TB036';

-- Routes
INSERT IGNORE INTO routes (route_id, route_origin, route_destination, route_duration_minutes) VALUES
(1, 'Hà Nội', 'TP. Hồ Chí Minh', 120),
(2, 'TP. Hồ Chí Minh', 'Hà Nội', 120),
(3, 'Hà Nội', 'Đà Nẵng', 75),
(4, 'TP. Hồ Chí Minh', 'Đà Lạt', 240),
(5, 'Hà Nội', 'Phú Quốc', 130),
(6, 'TP. Hồ Chí Minh', 'Đà Nẵng', 80),
(7, 'Hà Nội', 'Nha Trang', 115),
(8, 'Đà Nẵng', 'Huế', 120),
(9, 'Hà Nội', 'Sapa', 330);

-- Sample Trips
INSERT IGNORE INTO trips (trip_id, trip_route_id, trip_vehicle_id, trip_departure_time, trip_arrival_time, trip_base_price, trip_status) VALUES
(1, 1, 1, DATE_ADD(NOW(), INTERVAL 2 DAY), DATE_ADD(DATE_ADD(NOW(), INTERVAL 2 DAY), INTERVAL 120 MINUTE), 1500000.00, 'SCHEDULED'),
(2, 4, 2, DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_ADD(DATE_ADD(NOW(), INTERVAL 1 DAY), INTERVAL 240 MINUTE), 280000.00, 'SCHEDULED'),
(3, 1, 3, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '05:30:00'), TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '07:30:00'), 1850000.00, 'SCHEDULED'),
(4, 1, 4, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '09:15:00'), TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '11:15:00'), 1190000.00, 'SCHEDULED'),
(5, 1, 5, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 2 DAY), '15:20:00'), TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 2 DAY), '17:20:00'), 1620000.00, 'SCHEDULED'),
(6, 2, 3, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 2 DAY), '20:30:00'), TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 2 DAY), '22:30:00'), 1920000.00, 'SCHEDULED'),
(7, 3, 4, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '07:45:00'), TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '09:00:00'), 890000.00, 'SCHEDULED'),
(8, 3, 5, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 3 DAY), '14:10:00'), TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 3 DAY), '15:25:00'), 1050000.00, 'SCHEDULED'),
(9, 4, 7, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '22:15:00'), DATE_ADD(TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '22:15:00'), INTERVAL 240 MINUTE), 320000.00, 'SCHEDULED'),
(10, 5, 3, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 3 DAY), '08:00:00'), TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 3 DAY), '10:10:00'), 2150000.00, 'SCHEDULED'),
(11, 6, 4, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 2 DAY), '13:00:00'), TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 2 DAY), '14:20:00'), 940000.00, 'SCHEDULED'),
(12, 9, 6, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '06:30:00'), TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '12:00:00'), 450000.00, 'SCHEDULED'),
(13, 8, 6, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 2 DAY), '16:30:00'), TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 2 DAY), '18:30:00'), 220000.00, 'SCHEDULED'),
(14, 7, 5, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 4 DAY), '19:45:00'), TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 4 DAY), '21:40:00'), 1420000.00, 'SCHEDULED'),
(15, 2, 4, TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 1 DAY), '10:00:00'), TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 1 DAY), '12:00:00'), 1100000.00, 'DEPARTED');

-- Trip Seats generated for Sample Trips
INSERT IGNORE INTO trip_seats (trip_seat_trip_id, trip_seat_seat_id, trip_seat_locked_by_user_id, trip_seat_status, trip_seat_locked_until, trip_seat_final_price)
SELECT t.trip_id,
       s.seat_id,
       NULL,
       'AVAILABLE',
       NULL,
       t.trip_base_price + s.seat_extra_price
FROM trips t
JOIN seats s ON s.seat_vehicle_id = t.trip_vehicle_id;
