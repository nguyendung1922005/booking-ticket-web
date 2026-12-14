-- Dữ liệu cho TripAdvancedSearchIntegrationTest: chép lại phần SAMPLE DATA của
-- database/schema.sql (7 phương tiện, 9 tuyến, 15 chuyến) theo cú pháp H2.
-- Giờ khởi hành tính theo ngày chạy test để các chuyến SCHEDULED luôn ở tương lai.

INSERT INTO vehicles (vehicle_id, vehicle_name, vehicle_code, vehicle_type, vehicle_total_seats) VALUES
    (1, 'Boeing 737', 'VN001', 'FLIGHT', 20),
    (2, 'Xe Phương Trang 44 chỗ', 'PT002', 'BUS', 44),
    (3, 'Vietnam Airlines A321', 'VN210', 'FLIGHT', 24),
    (4, 'Vietjet Air A320', 'VJ152', 'FLIGHT', 24),
    (5, 'Bamboo Airways E190', 'QH204', 'FLIGHT', 16),
    (6, 'Limousine Hải Vân', 'HV020', 'BUS', 20),
    (7, 'Xe Thành Bưởi Giường Nằm', 'TB036', 'BUS', 36);

-- Boeing 737: 5 hàng x 4 cột, A1/B1 là VIP
INSERT INTO seats (seat_vehicle_id, seat_number, seat_type, seat_row_index, seat_col_index, seat_extra_price)
SELECT 1, CONCAT(CHR(65 + r.X), c.X + 1),
       CASE WHEN r.X < 2 AND c.X = 0 THEN 'VIP' ELSE 'STANDARD' END,
       r.X, c.X, CASE WHEN r.X < 2 AND c.X = 0 THEN 200000 ELSE 0 END
FROM SYSTEM_RANGE(0, 4) r CROSS JOIN SYSTEM_RANGE(0, 3) c;

-- Xe Phương Trang: 11 hàng x 4 cột, 2 hàng đầu VIP
INSERT INTO seats (seat_vehicle_id, seat_number, seat_type, seat_row_index, seat_col_index, seat_extra_price)
SELECT 2, CONCAT(LPAD(CAST(r.X + 1 AS VARCHAR), 2, '0'), CHR(65 + c.X)),
       CASE WHEN r.X < 2 THEN 'VIP' ELSE 'STANDARD' END,
       r.X, c.X, CASE WHEN r.X < 2 THEN 50000 ELSE 0 END
FROM SYSTEM_RANGE(0, 10) r CROSS JOIN SYSTEM_RANGE(0, 3) c;

-- Vietnam Airlines A321: 6 hàng x 4 cột, hàng A/B là VIP
INSERT INTO seats (seat_vehicle_id, seat_number, seat_type, seat_row_index, seat_col_index, seat_extra_price)
SELECT 3, CONCAT(CHR(65 + r.X), c.X + 1),
       CASE WHEN r.X < 2 THEN 'VIP' ELSE 'STANDARD' END,
       r.X, c.X, CASE WHEN r.X < 2 THEN 350000 ELSE 0 END
FROM SYSTEM_RANGE(0, 5) r CROSS JOIN SYSTEM_RANGE(0, 3) c;

-- Vietjet Air A320: 6 hàng x 4 cột, hàng A là VIP
INSERT INTO seats (seat_vehicle_id, seat_number, seat_type, seat_row_index, seat_col_index, seat_extra_price)
SELECT 4, CONCAT(CHR(65 + r.X), c.X + 1),
       CASE WHEN r.X = 0 THEN 'VIP' ELSE 'STANDARD' END,
       r.X, c.X, CASE WHEN r.X = 0 THEN 250000 ELSE 0 END
FROM SYSTEM_RANGE(0, 5) r CROSS JOIN SYSTEM_RANGE(0, 3) c;

-- Bamboo Airways E190: 4 hàng x 4 cột, hàng A là VIP
INSERT INTO seats (seat_vehicle_id, seat_number, seat_type, seat_row_index, seat_col_index, seat_extra_price)
SELECT 5, CONCAT(CHR(65 + r.X), c.X + 1),
       CASE WHEN r.X = 0 THEN 'VIP' ELSE 'STANDARD' END,
       r.X, c.X, CASE WHEN r.X = 0 THEN 300000 ELSE 0 END
FROM SYSTEM_RANGE(0, 3) r CROSS JOIN SYSTEM_RANGE(0, 3) c;

-- Limousine Hải Vân: 5 hàng x 4 cột, 2 hàng đầu VIP
INSERT INTO seats (seat_vehicle_id, seat_number, seat_type, seat_row_index, seat_col_index, seat_extra_price)
SELECT 6, CONCAT(LPAD(CAST(r.X + 1 AS VARCHAR), 2, '0'), CHR(65 + c.X)),
       CASE WHEN r.X < 2 THEN 'VIP' ELSE 'STANDARD' END,
       r.X, c.X, CASE WHEN r.X < 2 THEN 80000 ELSE 0 END
FROM SYSTEM_RANGE(0, 4) r CROSS JOIN SYSTEM_RANGE(0, 3) c;

-- Xe Thành Bưởi: 9 hàng x 4 cột, 2 hàng đầu VIP
INSERT INTO seats (seat_vehicle_id, seat_number, seat_type, seat_row_index, seat_col_index, seat_extra_price)
SELECT 7, CONCAT(LPAD(CAST(r.X + 1 AS VARCHAR), 2, '0'), CHR(65 + c.X)),
       CASE WHEN r.X < 2 THEN 'VIP' ELSE 'STANDARD' END,
       r.X, c.X, CASE WHEN r.X < 2 THEN 60000 ELSE 0 END
FROM SYSTEM_RANGE(0, 8) r CROSS JOIN SYSTEM_RANGE(0, 3) c;

INSERT INTO routes (route_id, route_origin, route_destination, route_duration_minutes) VALUES
    (1, 'Hà Nội', 'TP. Hồ Chí Minh', 120),
    (2, 'TP. Hồ Chí Minh', 'Hà Nội', 120),
    (3, 'Hà Nội', 'Đà Nẵng', 75),
    (4, 'TP. Hồ Chí Minh', 'Đà Lạt', 240),
    (5, 'Hà Nội', 'Phú Quốc', 130),
    (6, 'TP. Hồ Chí Minh', 'Đà Nẵng', 80),
    (7, 'Hà Nội', 'Nha Trang', 115),
    (8, 'Đà Nẵng', 'Huế', 120),
    (9, 'Hà Nội', 'Sapa', 330);

-- DATEADD('MINUTE', m, CAST(DATEADD('DAY', d, CURRENT_DATE) AS TIMESTAMP)) = ngày hôm nay + d, lúc m phút sau nửa đêm.
INSERT INTO trips (trip_id, trip_route_id, trip_vehicle_id, trip_departure_time, trip_arrival_time, trip_base_price, trip_status) VALUES
    (1, 1, 1, DATEADD('DAY', 2, LOCALTIMESTAMP), DATEADD('MINUTE', 120, DATEADD('DAY', 2, LOCALTIMESTAMP)), 1500000, 'SCHEDULED'),
    (2, 4, 2, DATEADD('DAY', 1, LOCALTIMESTAMP), DATEADD('MINUTE', 240, DATEADD('DAY', 1, LOCALTIMESTAMP)), 280000, 'SCHEDULED'),
    (3, 1, 3, DATEADD('MINUTE', 330, CAST(DATEADD('DAY', 1, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 450, CAST(DATEADD('DAY', 1, CURRENT_DATE) AS TIMESTAMP)), 1850000, 'SCHEDULED'),
    (4, 1, 4, DATEADD('MINUTE', 555, CAST(DATEADD('DAY', 1, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 675, CAST(DATEADD('DAY', 1, CURRENT_DATE) AS TIMESTAMP)), 1190000, 'SCHEDULED'),
    (5, 1, 5, DATEADD('MINUTE', 920, CAST(DATEADD('DAY', 2, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 1040, CAST(DATEADD('DAY', 2, CURRENT_DATE) AS TIMESTAMP)), 1620000, 'SCHEDULED'),
    (6, 2, 3, DATEADD('MINUTE', 1230, CAST(DATEADD('DAY', 2, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 1350, CAST(DATEADD('DAY', 2, CURRENT_DATE) AS TIMESTAMP)), 1920000, 'SCHEDULED'),
    (7, 3, 4, DATEADD('MINUTE', 465, CAST(DATEADD('DAY', 1, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 540, CAST(DATEADD('DAY', 1, CURRENT_DATE) AS TIMESTAMP)), 890000, 'SCHEDULED'),
    (8, 3, 5, DATEADD('MINUTE', 850, CAST(DATEADD('DAY', 3, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 925, CAST(DATEADD('DAY', 3, CURRENT_DATE) AS TIMESTAMP)), 1050000, 'SCHEDULED'),
    (9, 4, 7, DATEADD('MINUTE', 1335, CAST(DATEADD('DAY', 1, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 1575, CAST(DATEADD('DAY', 1, CURRENT_DATE) AS TIMESTAMP)), 320000, 'SCHEDULED'),
    (10, 5, 3, DATEADD('MINUTE', 480, CAST(DATEADD('DAY', 3, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 610, CAST(DATEADD('DAY', 3, CURRENT_DATE) AS TIMESTAMP)), 2150000, 'SCHEDULED'),
    (11, 6, 4, DATEADD('MINUTE', 780, CAST(DATEADD('DAY', 2, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 860, CAST(DATEADD('DAY', 2, CURRENT_DATE) AS TIMESTAMP)), 940000, 'SCHEDULED'),
    (12, 9, 6, DATEADD('MINUTE', 390, CAST(DATEADD('DAY', 1, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 720, CAST(DATEADD('DAY', 1, CURRENT_DATE) AS TIMESTAMP)), 450000, 'SCHEDULED'),
    (13, 8, 6, DATEADD('MINUTE', 990, CAST(DATEADD('DAY', 2, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 1110, CAST(DATEADD('DAY', 2, CURRENT_DATE) AS TIMESTAMP)), 220000, 'SCHEDULED'),
    (14, 7, 5, DATEADD('MINUTE', 1185, CAST(DATEADD('DAY', 4, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 1300, CAST(DATEADD('DAY', 4, CURRENT_DATE) AS TIMESTAMP)), 1420000, 'SCHEDULED'),
    (15, 2, 4, DATEADD('MINUTE', 600, CAST(DATEADD('DAY', -1, CURRENT_DATE) AS TIMESTAMP)), DATEADD('MINUTE', 720, CAST(DATEADD('DAY', -1, CURRENT_DATE) AS TIMESTAMP)), 1100000, 'DEPARTED');

INSERT INTO trip_seats (trip_seat_trip_id, trip_seat_seat_id, trip_seat_status, trip_seat_final_price)
SELECT t.trip_id, s.seat_id, 'AVAILABLE', t.trip_base_price + s.seat_extra_price
FROM trips t JOIN seats s ON s.seat_vehicle_id = t.trip_vehicle_id;
