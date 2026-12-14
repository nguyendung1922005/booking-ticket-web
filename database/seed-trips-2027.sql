-- Thêm lịch chuyến cho cả năm 2027 (01/01/2027 - 31/12/2027).
-- Mỗi tuyến 2 chuyến/ngày; tự sinh trip_seats từ ghế của phương tiện.
-- Giá: cuối tuần (T6, T7, CN) +10%, dịp Tết (30/01 - 14/02/2027) +30%.
-- Chạy lại an toàn: bỏ qua chuyến đã tồn tại (cùng tuyến, phương tiện, giờ khởi hành).
--
-- Cách chạy (XAMPP):
--   c:\xampp\mysql\bin\mysql.exe -uroot --default-character-set=utf8mb4 ticket_booking_db < database\seed-trips-2027.sql

START TRANSACTION;

DROP TEMPORARY TABLE IF EXISTS tmp_days;
CREATE TEMPORARY TABLE tmp_days (d DATE PRIMARY KEY);
INSERT INTO tmp_days (d)
SELECT DATE_ADD('2027-01-01', INTERVAL (a.n + b.n * 10 + c.n * 100) DAY)
FROM (SELECT 0 n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
      UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) a
CROSS JOIN (SELECT 0 n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
      UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) b
CROSS JOIN (SELECT 0 n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3) c
WHERE a.n + b.n * 10 + c.n * 100 < 365;

-- Lịch mẫu: tuyến, phương tiện, giờ khởi hành (giờ Việt Nam), giá gốc.
-- App kết nối với serverTimezone=UTC nên giờ được lưu theo UTC (trừ 7 tiếng).
DROP TEMPORARY TABLE IF EXISTS tmp_schedule;
CREATE TEMPORARY TABLE tmp_schedule (
    route_id BIGINT, vehicle_id BIGINT, dep_time TIME, base_price DECIMAL(12,2)
);
INSERT INTO tmp_schedule VALUES
    (1, 1, '07:00:00', 1500000), (1, 3, '19:30:00', 1350000),  -- Hà Nội -> TP. Hồ Chí Minh (bay)
    (2, 3, '08:30:00', 1650000), (2, 1, '20:00:00', 1450000),  -- TP. Hồ Chí Minh -> Hà Nội (bay)
    (3, 3, '06:15:00', 1150000), (3, 1, '15:45:00', 1050000),  -- Hà Nội -> Đà Nẵng (bay)
    (5, 1, '11:00:00',  980000), (5, 3, '17:20:00',  920000),  -- Đà Nẵng -> TP. Hồ Chí Minh (bay)
    (4, 2, '07:30:00',  280000), (4, 4, '22:00:00',  380000),  -- TP. Hồ Chí Minh -> Đà Lạt (xe)
    (6, 4, '06:00:00',  420000), (6, 2, '21:30:00',  320000);  -- Hà Nội -> Sa Pa (xe)

INSERT INTO trips (trip_route_id, trip_vehicle_id, trip_departure_time, trip_arrival_time, trip_base_price, trip_status)
SELECT s.route_id,
       s.vehicle_id,
       TIMESTAMP(d.d, s.dep_time) - INTERVAL 7 HOUR,
       TIMESTAMP(d.d, s.dep_time) - INTERVAL 7 HOUR + INTERVAL r.route_duration_minutes MINUTE,
       ROUND(s.base_price
             * CASE WHEN d.d BETWEEN '2027-01-30' AND '2027-02-14' THEN 1.30
                    WHEN DAYOFWEEK(d.d) IN (1, 6, 7) THEN 1.10
                    ELSE 1.00 END, -3),
       'SCHEDULED'
FROM tmp_days d
CROSS JOIN tmp_schedule s
JOIN routes r ON r.route_id = s.route_id
WHERE NOT EXISTS (
    SELECT 1 FROM trips t
    WHERE t.trip_route_id = s.route_id
      AND t.trip_vehicle_id = s.vehicle_id
      AND t.trip_departure_time = TIMESTAMP(d.d, s.dep_time) - INTERVAL 7 HOUR
);

-- Sinh ghế cho các chuyến 2027 chưa có ghế
INSERT INTO trip_seats (trip_seat_trip_id, trip_seat_seat_id, trip_seat_status, trip_seat_final_price)
SELECT t.trip_id, se.seat_id, 'AVAILABLE', t.trip_base_price + COALESCE(se.seat_extra_price, 0)
FROM trips t
JOIN seats se ON se.seat_vehicle_id = t.trip_vehicle_id
WHERE t.trip_departure_time >= '2027-01-01' - INTERVAL 7 HOUR
  AND t.trip_departure_time < '2028-01-01' - INTERVAL 7 HOUR
  AND NOT EXISTS (SELECT 1 FROM trip_seats ts WHERE ts.trip_seat_trip_id = t.trip_id);

COMMIT;

DROP TEMPORARY TABLE IF EXISTS tmp_schedule;
DROP TEMPORARY TABLE IF EXISTS tmp_days;
