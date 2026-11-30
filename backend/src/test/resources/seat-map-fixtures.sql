INSERT INTO users (user_id, user_email, user_password_hash, user_full_name, user_role, user_is_active, user_created_at) VALUES
    (1, 'admin@ticketbooking.vn', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'Test Admin', 'ADMIN', TRUE, LOCALTIMESTAMP),
    (2, 'user@ticketbooking.vn', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'Test User', 'USER', TRUE, LOCALTIMESTAMP),
    (3, 'linh.tran@ticketbooking.vn', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'Test User B', 'USER', TRUE, LOCALTIMESTAMP),
    (4, 'locked@ticketbooking.vn', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'Locked User', 'USER', FALSE, LOCALTIMESTAMP);

INSERT INTO vehicles (vehicle_id, vehicle_name, vehicle_code, vehicle_type, vehicle_total_seats) VALUES
    (1, 'QA Flight', 'QAF', 'FLIGHT', 24),
    (2, 'QA Bus', 'QAB', 'BUS', 4);

INSERT INTO routes (route_id, route_origin, route_destination, route_duration_minutes) VALUES
    (1, 'Hà Nội', 'Đà Nẵng', 75),
    (2, 'Hà Nội', 'Sa Pa', 300);

INSERT INTO trips (trip_id, trip_route_id, trip_vehicle_id, trip_departure_time, trip_arrival_time, trip_base_price, trip_status) VALUES
    (7, 1, 1, DATEADD('DAY', 2, LOCALTIMESTAMP), DATEADD('MINUTE', 2955, LOCALTIMESTAMP), 1150000, 'SCHEDULED'),
    (8, 2, 2, DATEADD('DAY', 2, LOCALTIMESTAMP), DATEADD('MINUTE', 3180, LOCALTIMESTAMP), 420000, 'SCHEDULED'),
    (15, 1, 1, DATEADD('DAY', -2, LOCALTIMESTAMP), DATEADD('MINUTE', -2805, LOCALTIMESTAMP), 980000, 'DEPARTED');

INSERT INTO seats (seat_vehicle_id, seat_number, seat_type, seat_row_index, seat_col_index, seat_extra_price)
SELECT 1, CONCAT(CHR(65 + r.X), c.X + 1),
       CASE WHEN r.X < 2 THEN 'VIP' ELSE 'STANDARD' END,
       r.X, c.X, CASE WHEN r.X < 2 THEN 300000 ELSE 0 END
FROM SYSTEM_RANGE(0, 5) r CROSS JOIN SYSTEM_RANGE(0, 3) c;

INSERT INTO seats (seat_vehicle_id, seat_number, seat_type, seat_row_index, seat_col_index, seat_extra_price) VALUES
    (2, 'P01A', 'VIP', 0, 0, 100000),
    (2, 'P01B', 'VIP', 0, 1, 100000),
    (2, 'P02A', 'STANDARD', 1, 0, 0),
    (2, 'P02B', 'STANDARD', 1, 1, 0);

INSERT INTO trip_seats (trip_seat_trip_id, trip_seat_seat_id, trip_seat_status, trip_seat_final_price)
SELECT t.trip_id, s.seat_id,
       CASE WHEN t.trip_id = 7 AND s.seat_number = 'A1' THEN 'BOOKED' ELSE 'AVAILABLE' END,
       t.trip_base_price + s.seat_extra_price
FROM trips t JOIN seats s ON s.seat_vehicle_id = t.trip_vehicle_id;
