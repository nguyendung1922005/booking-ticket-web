-- Seed Data for Ticket Booking System
-- Passwords: password (BCrypt: $2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi)

-- 1. Insert Users (Admin and Customer)
INSERT IGNORE INTO users (id, username, password, full_name, email, phone_number, role, created_at, updated_at)
VALUES 
(1, 'admin', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'System Administrator', 'admin@ticketbooking.com', '0901234567', 'ROLE_ADMIN', NOW(), NOW()),
(2, 'john_doe', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'John Doe', 'john.doe@example.com', '0912345678', 'ROLE_USER', NOW(), NOW()),
(3, 'jane_smith', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'Jane Smith', 'jane.smith@example.com', '0987654321', 'ROLE_USER', NOW(), NOW());

-- 2. Insert Routes
INSERT IGNORE INTO routes (id, origin, destination, distance_km, estimated_duration_minutes, created_at, updated_at)
VALUES 
(1, 'Hanoi (HAN)', 'Ho Chi Minh City (SGN)', 1140.0, 130, NOW(), NOW()),
(2, 'Ho Chi Minh City (SGN)', 'Da Nang (DAD)', 605.0, 80, NOW(), NOW()),
(3, 'Hanoi', 'Hai Phong', 120.0, 90, NOW(), NOW()),
(4, 'Ho Chi Minh City', 'Da Lat', 305.0, 360, NOW(), NOW()),
(5, 'Hanoi', 'Sa Pa', 315.0, 330, NOW(), NOW());

-- 3. Insert Vehicles
INSERT IGNORE INTO vehicles (id, name, code, type, total_seats, manufacturer, model)
VALUES 
(1, 'Airbus A321 Neo', 'VN-A612', 'FLIGHT', 180, 'Airbus', 'A321-200neo'),
(2, 'Boeing 787-9 Dreamliner', 'VN-A861', 'FLIGHT', 274, 'Boeing', '787-9'),
(3, 'Hyundai Universe Express', 'BUS-51B-12345', 'BUS', 36, 'Hyundai', 'Universe Express Luxury'),
(4, 'Thaco Mobihome Sleeper', 'BUS-29B-98765', 'BUS', 34, 'Thaco', 'Mobihome TB120SL');

-- 4. Insert Sample Seats for Vehicles
-- Seats for Vehicle 1 (Flight)
INSERT IGNORE INTO seats (id, seat_number, seat_class, status, vehicle_id)
VALUES 
(1, '01A', 'BUSINESS', 'AVAILABLE', 1),
(2, '01B', 'BUSINESS', 'AVAILABLE', 1),
(3, '01C', 'BUSINESS', 'AVAILABLE', 1),
(4, '01D', 'BUSINESS', 'AVAILABLE', 1),
(5, '10A', 'ECONOMY', 'AVAILABLE', 1),
(6, '10B', 'ECONOMY', 'AVAILABLE', 1),
(7, '10C', 'ECONOMY', 'AVAILABLE', 1),
(8, '10D', 'ECONOMY', 'AVAILABLE', 1),
(9, '10E', 'ECONOMY', 'AVAILABLE', 1),
(10, '10F', 'ECONOMY', 'AVAILABLE', 1);

-- Seats for Vehicle 3 (Bus)
INSERT IGNORE INTO seats (id, seat_number, seat_class, status, vehicle_id)
VALUES 
(11, 'A01', 'VIP', 'AVAILABLE', 3),
(12, 'A02', 'VIP', 'AVAILABLE', 3),
(13, 'A03', 'STANDARD', 'AVAILABLE', 3),
(14, 'A04', 'STANDARD', 'AVAILABLE', 3),
(15, 'B01', 'STANDARD', 'AVAILABLE', 3),
(16, 'B02', 'STANDARD', 'AVAILABLE', 3);

-- 5. Insert Sample Trips
INSERT IGNORE INTO trips (id, trip_number, trip_type, route_id, vehicle_id, departure_time, arrival_time, base_price, status)
VALUES 
(1, 'VN213', 'FLIGHT', 1, 1, DATE_ADD(NOW(), INTERVAL 2 DAY), DATE_ADD(DATE_ADD(NOW(), INTERVAL 2 DAY), INTERVAL 130 MINUTE), 1500000.00, 'SCHEDULED'),
(2, 'VN128', 'FLIGHT', 2, 2, DATE_ADD(NOW(), INTERVAL 3 DAY), DATE_ADD(DATE_ADD(NOW(), INTERVAL 3 DAY), INTERVAL 80 MINUTE), 1200000.00, 'SCHEDULED'),
(3, 'BUS-HN-HP-01', 'BUS', 3, 3, DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_ADD(DATE_ADD(NOW(), INTERVAL 1 DAY), INTERVAL 90 MINUTE), 120000.00, 'SCHEDULED'),
(4, 'BUS-SG-DL-02', 'BUS', 4, 4, DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_ADD(DATE_ADD(NOW(), INTERVAL 1 DAY), INTERVAL 360 MINUTE), 280000.00, 'SCHEDULED');
