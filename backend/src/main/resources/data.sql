-- ============================================================
-- Idempotent Seed Data for Ticket Booking System (ERD v2)
-- ============================================================

-- 1. Users (sample password for all accounts: password)
INSERT IGNORE INTO users (user_id, user_email, user_password_hash, user_full_name, user_phone, user_role, user_is_active, user_created_at) VALUES
(1, 'admin@ticketbooking.vn', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'Admin Hệ Thống', '0900000000', 'ADMIN', 1, NOW()),
(2, 'user@ticketbooking.vn', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'Nguyễn Văn A', '0912345678', 'USER', 1, NOW()),
(3, 'linh.tran@ticketbooking.vn', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'Trần Thị Linh', '0934567890', 'USER', 1, NOW()),
(4, 'minh.le@ticketbooking.vn', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'Lê Hoàng Minh', '0978123456', 'USER', 1, NOW()),
(5, 'locked@ticketbooking.vn', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'Tài Khoản Bị Khóa', '0909999999', 'USER', 0, NOW());

-- 2. Vehicles
INSERT IGNORE INTO vehicles (vehicle_id, vehicle_name, vehicle_code, vehicle_type, vehicle_total_seats) VALUES
(1, 'Boeing 737', 'VN001', 'FLIGHT', 20),
(2, 'Xe Phương Trang 44 chỗ', 'PT002', 'BUS', 44),
(3, 'Airbus A321 Neo', 'VJ321', 'FLIGHT', 24),
(4, 'Limousine 22 phòng', 'LM022', 'BUS', 22);

-- 3. Seats
-- Boeing 737 (5x4 = 20 seats)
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

-- Xe Phương Trang 44 chỗ (11x4 = 44 seats)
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

-- Airbus A321 Neo (6x4 = 24 seats)
INSERT IGNORE INTO seats (seat_vehicle_id, seat_number, seat_type, seat_row_index, seat_col_index, seat_extra_price)
SELECT v.vehicle_id,
       CONCAT(r.rw, c.cn),
       IF(r.rw IN ('A', 'B'), 'VIP', 'STANDARD'),
       ASCII(r.rw) - 65,
       c.cn - 1,
       IF(r.rw IN ('A', 'B'), 300000.00, 0.00)
FROM vehicles v
CROSS JOIN (SELECT 'A' rw UNION SELECT 'B' UNION SELECT 'C' UNION SELECT 'D' UNION SELECT 'E' UNION SELECT 'F') r
CROSS JOIN (SELECT 1 cn UNION SELECT 2 UNION SELECT 3 UNION SELECT 4) c
WHERE v.vehicle_code = 'VJ321';

-- Limousine 22 phòng (11x2 = 22 seats)
INSERT IGNORE INTO seats (seat_vehicle_id, seat_number, seat_type, seat_row_index, seat_col_index, seat_extra_price)
SELECT v.vehicle_id,
       CONCAT('P', LPAD(r.rn, 2, '0'), c.col_char),
       IF(r.rn <= 3, 'VIP', 'STANDARD'),
       r.rn - 1,
       c.col_idx,
       IF(r.rn <= 3, 100000.00, 0.00)
FROM vehicles v
CROSS JOIN (
    SELECT 1 rn UNION SELECT 2 UNION SELECT 3 UNION SELECT 4 UNION SELECT 5 UNION SELECT 6
    UNION SELECT 7 UNION SELECT 8 UNION SELECT 9 UNION SELECT 10 UNION SELECT 11
) r
CROSS JOIN (
    SELECT 0 col_idx, 'A' col_char UNION SELECT 1, 'B'
) c
WHERE v.vehicle_code = 'LM022';

-- 4. Routes
INSERT IGNORE INTO routes (route_id, route_origin, route_destination, route_duration_minutes) VALUES
(1, 'Hà Nội', 'TP. Hồ Chí Minh', 120),
(2, 'TP. Hồ Chí Minh', 'Hà Nội', 120),
(3, 'Hà Nội', 'Đà Nẵng', 75),
(4, 'TP. Hồ Chí Minh', 'Đà Lạt', 240),
(5, 'Đà Nẵng', 'TP. Hồ Chí Minh', 85),
(6, 'Hà Nội', 'Sa Pa', 300);

-- 5. Trips
INSERT IGNORE INTO trips (trip_id, trip_route_id, trip_vehicle_id, trip_departure_time, trip_arrival_time, trip_base_price, trip_status) VALUES
(1, 1, 1, DATE_ADD(NOW(), INTERVAL 2 DAY), DATE_ADD(DATE_ADD(NOW(), INTERVAL 2 DAY), INTERVAL 120 MINUTE), 1500000.00, 'SCHEDULED'),
(2, 4, 2, DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_ADD(DATE_ADD(NOW(), INTERVAL 1 DAY), INTERVAL 240 MINUTE), 280000.00, 'SCHEDULED'),
(3, 3, 3, DATE_ADD(NOW(), INTERVAL 3 DAY), DATE_ADD(DATE_ADD(NOW(), INTERVAL 3 DAY), INTERVAL 75 MINUTE), 1150000.00, 'SCHEDULED'),
(4, 2, 1, DATE_ADD(NOW(), INTERVAL 4 DAY), DATE_ADD(DATE_ADD(NOW(), INTERVAL 4 DAY), INTERVAL 120 MINUTE), 1650000.00, 'SCHEDULED'),
(5, 6, 4, DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_ADD(DATE_ADD(NOW(), INTERVAL 1 DAY), INTERVAL 300 MINUTE), 420000.00, 'SCHEDULED'),
(6, 5, 3, DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_ADD(DATE_SUB(NOW(), INTERVAL 2 DAY), INTERVAL 85 MINUTE), 980000.00, 'DEPARTED');

-- 6. Trip Seats (auto-generated for all trips)
INSERT IGNORE INTO trip_seats (trip_seat_trip_id, trip_seat_seat_id, trip_seat_locked_by_user_id, trip_seat_status, trip_seat_locked_until, trip_seat_final_price)
SELECT t.trip_id,
       s.seat_id,
       NULL,
       'AVAILABLE',
       NULL,
       t.trip_base_price + s.seat_extra_price
FROM trips t
JOIN seats s ON s.seat_vehicle_id = t.trip_vehicle_id;

-- Mark sample booked / holding trip_seats
UPDATE trip_seats ts
JOIN seats s ON s.seat_id = ts.trip_seat_seat_id
SET ts.trip_seat_status = 'BOOKED'
WHERE (ts.trip_seat_trip_id = 1 AND s.seat_number IN ('A1', 'A2'))
   OR (ts.trip_seat_trip_id = 2 AND s.seat_number = '01A')
   OR (ts.trip_seat_trip_id = 3 AND s.seat_number = 'A1');

UPDATE trip_seats ts
JOIN seats s ON s.seat_id = ts.trip_seat_seat_id
SET ts.trip_seat_status = 'HOLDING',
    ts.trip_seat_locked_by_user_id = 2,
    ts.trip_seat_locked_until = DATE_ADD(NOW(), INTERVAL 10 MINUTE)
WHERE ts.trip_seat_trip_id = 4 AND s.seat_number = 'B1'
  AND ts.trip_seat_status = 'AVAILABLE';

-- 7. Sample Bookings
INSERT IGNORE INTO bookings (booking_id, booking_code, booking_user_id, booking_trip_id, booking_total_amount, booking_status, booking_expires_at, booking_created_at, booking_updated_at) VALUES
(1, 'BK20260001', 2, 1, 3200000.00, 'PAID', DATE_ADD(NOW(), INTERVAL 10 MINUTE), NOW(), NOW()),
(2, 'BK20260002', 3, 2, 330000.00, 'PAID', DATE_ADD(NOW(), INTERVAL 10 MINUTE), NOW(), NOW()),
(3, 'BK20260003', 4, 3, 1450000.00, 'PENDING', DATE_ADD(NOW(), INTERVAL 10 MINUTE), NOW(), NOW());

-- 8. Sample Tickets
INSERT IGNORE INTO tickets (ticket_id, ticket_code, ticket_booking_id, ticket_trip_seat_id, ticket_passenger_name, ticket_passenger_phone, ticket_passenger_id_card, ticket_price, ticket_status)
SELECT 1, 'TK20260001', 1, ts.trip_seat_id, 'Nguyễn Văn A', '0912345678', '001099001122', ts.trip_seat_final_price, 'ACTIVE'
FROM trip_seats ts
JOIN seats s ON s.seat_id = ts.trip_seat_seat_id
WHERE ts.trip_seat_trip_id = 1 AND s.seat_number = 'A1';

INSERT IGNORE INTO tickets (ticket_id, ticket_code, ticket_booking_id, ticket_trip_seat_id, ticket_passenger_name, ticket_passenger_phone, ticket_passenger_id_card, ticket_price, ticket_status)
SELECT 2, 'TK20260002', 1, ts.trip_seat_id, 'Nguyễn Thị B', '0912345679', '001099001133', ts.trip_seat_final_price, 'ACTIVE'
FROM trip_seats ts
JOIN seats s ON s.seat_id = ts.trip_seat_seat_id
WHERE ts.trip_seat_trip_id = 1 AND s.seat_number = 'A2';

INSERT IGNORE INTO tickets (ticket_id, ticket_code, ticket_booking_id, ticket_trip_seat_id, ticket_passenger_name, ticket_passenger_phone, ticket_passenger_id_card, ticket_price, ticket_status)
SELECT 3, 'TK20260003', 2, ts.trip_seat_id, 'Trần Thị Linh', '0934567890', '079198002244', ts.trip_seat_final_price, 'ACTIVE'
FROM trip_seats ts
JOIN seats s ON s.seat_id = ts.trip_seat_seat_id
WHERE ts.trip_seat_trip_id = 2 AND s.seat_number = '01A';

INSERT IGNORE INTO tickets (ticket_id, ticket_code, ticket_booking_id, ticket_trip_seat_id, ticket_passenger_name, ticket_passenger_phone, ticket_passenger_id_card, ticket_price, ticket_status)
SELECT 4, 'TK20260004', 3, ts.trip_seat_id, 'Lê Hoàng Minh', '0978123456', '048095003355', ts.trip_seat_final_price, 'ACTIVE'
FROM trip_seats ts
JOIN seats s ON s.seat_id = ts.trip_seat_seat_id
WHERE ts.trip_seat_trip_id = 3 AND s.seat_number = 'A1';

-- 9. Sample Payment Transactions
INSERT IGNORE INTO payment_transactions (payment_id, payment_booking_id, payment_idempotency_key, payment_transaction_ref, payment_amount, payment_method, payment_status, payment_paid_at, payment_created_at) VALUES
(1, 1, '11111111-1111-4111-8111-111111111101', 'TXN-VNPAY-20260001', 3200000.00, 'VNPAY', 'SUCCESS', NOW(), NOW()),
(2, 2, '22222222-2222-4222-8222-222222222202', 'TXN-MOMO-20260002', 330000.00, 'MOMO', 'SUCCESS', NOW(), NOW()),
(3, 3, '33333333-3333-4333-8333-333333333303', NULL, 1450000.00, 'MANUAL', 'PENDING', NULL, NOW());
