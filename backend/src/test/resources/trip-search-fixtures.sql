INSERT INTO routes (route_id, route_origin, route_destination, route_duration_minutes) VALUES
    (1, 'Hà Nội', 'TP. Hồ Chí Minh', 120),
    (2, 'Hà Nội', 'TP. Hồ Chí Minh', 1200),
    (3, 'Hà Nội', 'Đà Nẵng', 780),
    (4, 'TP. Hồ Chí Minh', 'Hà Nội', 1200);

INSERT INTO vehicles (vehicle_id, vehicle_name, vehicle_code, vehicle_type, vehicle_total_seats) VALUES
    (1, 'Hãng Hàng Không Mẫu', 'QA100', 'FLIGHT', 5),
    (2, 'Xe Khách Thử Nghiệm', 'QA200', 'BUS', 5);

INSERT INTO trips (trip_id, trip_route_id, trip_vehicle_id, trip_departure_time, trip_arrival_time, trip_base_price, trip_status) VALUES
    (1, 1, 1, '2035-06-14 23:59:59', '2035-06-15 01:59:59', 1200000, 'SCHEDULED'),
    (2, 1, 1, '2035-06-15 00:00:00', '2035-06-15 02:00:00', 1200000, 'SCHEDULED'),
    (3, 2, 2, '2035-06-15 05:59:59', '2035-06-16 01:59:59', 300000, 'SCHEDULED'),
    (4, 1, 1, '2035-06-15 06:00:00', '2035-06-15 08:00:00', 900000, 'SCHEDULED'),
    (5, 1, 1, '2035-06-15 12:00:00', '2035-06-15 14:00:00', 900000, 'SCHEDULED'),
    (6, 1, 1, '2035-06-15 18:00:00', '2035-06-15 20:00:00', 1500000, 'SCHEDULED'),
    (7, 2, 2, '2035-06-15 23:59:59', '2035-06-16 19:59:59', 450000, 'SCHEDULED'),
    (8, 1, 1, '2035-06-16 00:00:00', '2035-06-16 02:00:00', 1100000, 'SCHEDULED'),
    (9, 1, 1, '2035-06-15 10:00:00', '2035-06-15 12:00:00', 800000, 'DEPARTED'),
    (10, 3, 2, '2035-06-15 08:00:00', '2035-06-15 21:00:00', 280000, 'SCHEDULED'),
    (11, 4, 2, '2035-06-15 09:00:00', '2035-06-16 05:00:00', 350000, 'SCHEDULED'),
    -- Chuyến SCHEDULED nhưng đã qua giờ khởi hành: phải bị ẩn khỏi kết quả mặc định.
    (12, 3, 2, '2020-01-10 08:00:00', '2020-01-10 21:00:00', 100000, 'SCHEDULED');

INSERT INTO seats (seat_id, seat_vehicle_id, seat_number, seat_type, seat_row_index, seat_col_index, seat_extra_price) VALUES
    (1, 1, 'A1', 'VIP', 0, 0, 150000),
    (2, 1, 'A2', 'VIP', 0, 1, 150000),
    (3, 1, 'A3', 'VIP', 0, 2, 150000),
    (4, 1, 'A4', 'VIP', 0, 3, 150000),
    (5, 1, 'B1', 'STANDARD', 1, 0, 0);

INSERT INTO trip_seats (trip_seat_trip_id, trip_seat_seat_id, trip_seat_status, trip_seat_locked_until, trip_seat_final_price) VALUES
    (4, 1, 'AVAILABLE', NULL, 1050000),
    (4, 2, 'HOLDING', DATEADD('HOUR', -1, LOCALTIMESTAMP), 1050000),
    (4, 3, 'HOLDING', DATEADD('HOUR', 1, LOCALTIMESTAMP), 1050000),
    (4, 4, 'BOOKED', NULL, 1050000),
    (4, 5, 'AVAILABLE', NULL, 900000),
    (5, 1, 'AVAILABLE', NULL, 1050000);
