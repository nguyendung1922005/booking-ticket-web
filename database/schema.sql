-- ============================================================
-- SCHEMA: ticket_booking_db
-- ERD: 9 bảng, Nhóm 7 - Phần mềm Bán vé Máy bay / Xe khách
-- ============================================================

CREATE DATABASE IF NOT EXISTS ticket_booking_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE ticket_booking_db;

-- 1. USERS
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(100) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    phone VARCHAR(15),
    role ENUM('USER', 'ADMIN') NOT NULL DEFAULT 'USER',
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 2. VEHICLES
CREATE TABLE IF NOT EXISTS vehicles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    code VARCHAR(20) NOT NULL UNIQUE,
    type ENUM('FLIGHT', 'BUS') NOT NULL,
    total_seats INT NOT NULL
) ENGINE=InnoDB;

-- 3. SEATS (cấu trúc ghế tĩnh của phương tiện)
CREATE TABLE IF NOT EXISTS seats (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    vehicle_id BIGINT NOT NULL,
    seat_number VARCHAR(10) NOT NULL,
    seat_type ENUM('STANDARD', 'VIP') NOT NULL DEFAULT 'STANDARD',
    row_index INT,
    col_index INT,
    extra_price DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    FOREIGN KEY (vehicle_id) REFERENCES vehicles(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 4. ROUTES
CREATE TABLE IF NOT EXISTS routes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    origin VARCHAR(100) NOT NULL,
    destination VARCHAR(100) NOT NULL,
    duration_minutes INT
) ENGINE=InnoDB;

-- 5. TRIPS
CREATE TABLE IF NOT EXISTS trips (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    route_id BIGINT NOT NULL,
    vehicle_id BIGINT NOT NULL,
    departure_time DATETIME NOT NULL,
    arrival_time DATETIME NOT NULL,
    base_price DECIMAL(12,2) NOT NULL,
    status ENUM('SCHEDULED','DEPARTED','CANCELLED') NOT NULL DEFAULT 'SCHEDULED',
    FOREIGN KEY (route_id) REFERENCES routes(id),
    FOREIGN KEY (vehicle_id) REFERENCES vehicles(id)
) ENGINE=InnoDB;

-- 6. TRIP_SEATS (trạng thái ghế động theo từng chuyến - hỗ trợ concurrency)
CREATE TABLE IF NOT EXISTS trip_seats (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    trip_id BIGINT NOT NULL,
    seat_id BIGINT NOT NULL,
    locked_by_user_id BIGINT,
    status ENUM('AVAILABLE','HOLDING','BOOKED') NOT NULL DEFAULT 'AVAILABLE',
    locked_until DATETIME,
    final_price DECIMAL(12,2),
    UNIQUE KEY uq_trip_seat (trip_id, seat_id),
    FOREIGN KEY (trip_id) REFERENCES trips(id) ON DELETE CASCADE,
    FOREIGN KEY (seat_id) REFERENCES seats(id),
    FOREIGN KEY (locked_by_user_id) REFERENCES users(id) ON DELETE SET NULL,
    INDEX idx_trip_status (trip_id, status),
    INDEX idx_holding_expire (status, locked_until)
) ENGINE=InnoDB;

-- 7. BOOKINGS
CREATE TABLE IF NOT EXISTS bookings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_code VARCHAR(20) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    trip_id BIGINT NOT NULL,
    total_amount DECIMAL(12,2) NOT NULL,
    status ENUM('PENDING','PROCESSING','PAID','CANCELLED','EXPIRED') NOT NULL DEFAULT 'PENDING',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (trip_id) REFERENCES trips(id),
    INDEX idx_booking_user (user_id),
    INDEX idx_booking_status (status)
) ENGINE=InnoDB;

-- 8. TICKETS
CREATE TABLE IF NOT EXISTS tickets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_id BIGINT NOT NULL,
    trip_seat_id BIGINT NOT NULL,
    passenger_name VARCHAR(100) NOT NULL,
    passenger_phone VARCHAR(15),
    passenger_id_card VARCHAR(20),
    price DECIMAL(12,2) NOT NULL,
    status ENUM('ACTIVE','CANCELLED') NOT NULL DEFAULT 'ACTIVE',
    FOREIGN KEY (booking_id) REFERENCES bookings(id) ON DELETE CASCADE,
    FOREIGN KEY (trip_seat_id) REFERENCES trip_seats(id)
) ENGINE=InnoDB;

-- 9. PAYMENT_TRANSACTIONS (Idempotency-Key để tránh double-submit)
CREATE TABLE IF NOT EXISTS payment_transactions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_id BIGINT NOT NULL,
    idempotency_key VARCHAR(64) NOT NULL UNIQUE,
    amount DECIMAL(12,2) NOT NULL,
    payment_method ENUM('MANUAL','VNPAY','MOMO') NOT NULL,
    status ENUM('PENDING','SUCCESS','FAILED') NOT NULL DEFAULT 'PENDING',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (booking_id) REFERENCES bookings(id)
) ENGINE=InnoDB;

-- ============================================================
-- SAMPLE DATA
-- ============================================================

-- Admin account (password: admin123)
INSERT IGNORE INTO users (email, password_hash, full_name, phone, role) VALUES
('admin@ticketbooking.vn', '$2a$10$rI0Hm.XEVl6uQSwJbaMjwuRVA6Dj1Jg7YkO9lhFJXUW7lZQvLv1G', 'Admin Hệ Thống', '0900000000', 'ADMIN');

-- Vehicles
INSERT IGNORE INTO vehicles (name, code, type, total_seats) VALUES
('Boeing 737', 'VN001', 'FLIGHT', 20),
('Xe Phương Trang 44 chỗ', 'PT002', 'BUS', 44);

-- Seats for Boeing 737 (5x4 grid)
INSERT IGNORE INTO seats (vehicle_id, seat_number, seat_type, row_index, col_index, extra_price)
SELECT v.id, CONCAT(r.rw, c.cn), IF(r.rw IN ('A','B') AND c.cn = 1, 'VIP', 'STANDARD'),
       ASCII(r.rw) - 65, c.cn - 1, IF(r.rw IN ('A','B') AND c.cn = 1, 200000, 0)
FROM vehicles v
CROSS JOIN (SELECT 'A' rw UNION SELECT 'B' UNION SELECT 'C' UNION SELECT 'D' UNION SELECT 'E') r
CROSS JOIN (SELECT 1 cn UNION SELECT 2 UNION SELECT 3 UNION SELECT 4) c
WHERE v.code = 'VN001';

-- Routes
INSERT IGNORE INTO routes (origin, destination, duration_minutes) VALUES
('Hà Nội', 'TP. Hồ Chí Minh', 120),
('TP. Hồ Chí Minh', 'Hà Nội', 120),
('Hà Nội', 'Đà Nẵng', 75),
('TP. Hồ Chí Minh', 'Đà Lạt', 240);
