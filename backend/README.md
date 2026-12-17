# Hệ Thống Đặt Vé Trực Tuyến (Máy Bay & Xe Khách) - Backend RESTful API

Hệ thống cung cấp dịch vụ đặt vé trực tuyến toàn diện cho các chuyến bay (Flights) và chuyến xe khách (Buses), được phát triển trên nền tảng **Spring Boot 3.x**, cơ sở dữ liệu **MySQL**, bảo mật với **Spring Security & JWT**, hỗ trợ xuất vé điện tử định dạng **PDF** bằng **iText 7** và tài liệu API tương tác với **Swagger / OpenAPI 3**.

---

## 🚀 Tính Năng Chính

1. **Tìm kiếm chuyến đi linh hoạt:**
   - Tra cứu chuyến bay hoặc chuyến xe khách theo điểm đi, điểm đến, ngày khởi hành và loại hình phương tiện.
   - Hiển thị thông tin giá vé, thời gian dự kiến và số lượng ghế còn trống theo thời gian thực.
2. **Sơ đồ & Chọn chỗ ngồi:**
   - Xem sơ đồ ghế theo từng phương tiện (máy bay, xe khách giường nằm, ghế ngồi cao cấp).
   - Kiểm tra trạng thái ghế (Trống, Đang giữ chỗ, Đã đặt) theo từng chuyến đi cụ thể.
3. **Đặt vé & Quản lý đơn hàng:**
   - Đặt vé cho một hoặc nhiều hành khách trong cùng một đơn đặt chỗ.
   - Sinh mã đặt chỗ duy nhất (Booking Reference) và quản lý trạng thái thanh toán.
   - Hủy vé và xử lý hoàn tiền theo chính sách.
4. **Xuất vé điện tử dạng PDF (Boarding Pass / E-Ticket):**
   - Tích hợp thư viện **iText 7** cho phép tải về và in vé trực tiếp với đầy đủ thông tin chuyến đi, ghế ngồi, tên hành khách và mã tra cứu.
5. **Xác thực & Phân quyền bảo mật (JWT & Spring Security):**
   - Đăng ký, đăng nhập người dùng, cấp phát token JWT chuẩn Stateless.
   - Phân quyền theo vai trò (`ROLE_USER`, `ROLE_ADMIN`).
6. **Kênh quản trị (Admin Management):**
   - Quản lý tuyến đường (Routes): thêm, sửa, xóa các tuyến di chuyển.
   - Quản lý phương tiện (Vehicles): quản lý máy bay, xe khách và cấu hình sơ đồ ghế.
   - Quản lý lịch trình (Trips): lên lịch chuyến đi, điều chỉnh giá và thời gian khởi hành.
   - Quản lý danh sách đặt chỗ và tài khoản người dùng trên toàn hệ thống.

---

## 🛠 Công Nghệ Sử Dụng

- **Java:** JDK 17 trở lên (đã kiểm tra với JDK 17)
- **Bytecode:** Java 17 (`--release 17`)
- **Framework:** Spring Boot 3.5.16
- **ORM / Data Access:** Spring Data JPA / Hibernate
- **Cơ sở dữ liệu:** MySQL 8.x
- **Bảo mật:** Spring Security 6.x, JJWT (io.jsonwebtoken 0.12.6)
- **Tài liệu API:** SpringDoc OpenAPI 3 (v2.6.0) & Swagger UI
- **Tạo tài liệu PDF:** iText 7 Core (v7.2.5)
- **Công cụ hỗ trợ:** Lombok, MapStruct 1.5.5.Final
- **Build Tool:** Maven

---

## 📁 Cấu Trúc Thư Mục Dự Án

```
d:\JavaProject/
├── pom.xml                                   # Cấu hình Maven dependencies & plugins
├── .gitignore                                # Cấu hình loại trừ file của Git
├── README.md                                 # Hướng dẫn chi tiết dự án (Tiếng Việt)
├── src/
│   ├── main/
│   │   ├── java/com/ticketbooking/
│   │   │   ├── TicketBookingApplication.java # Class khởi chạy Spring Boot
│   │   │   ├── config/                       # Các cấu hình hệ thống
│   │   │   │   ├── SecurityConfig.java       # Phân quyền Spring Security & JWT Filter
│   │   │   │   ├── CorsConfig.java           # Cấu hình CORS cho Frontend React/Vue
│   │   │   │   └── SwaggerConfig.java        # Cấu hình OpenAPI 3 / Swagger
│   │   │   ├── controller/                   # Các REST Controller tiếp nhận request
│   │   │   │   ├── AuthController.java       # Đăng ký, đăng nhập
│   │   │   │   ├── TripController.java       # Tìm kiếm, xem chi tiết chuyến đi
│   │   │   │   ├── BookingController.java    # Đặt vé, hủy vé, lịch sử đặt vé
│   │   │   │   ├── SeatController.java       # Tra cứu trạng thái ghế
│   │   │   │   ├── TicketController.java     # Chi tiết vé, xuất PDF vé điện tử
│   │   │   │   ├── UserController.java       # Quản lý hồ sơ cá nhân
│   │   │   │   └── AdminController.java      # Quản trị tuyến đường, phương tiện, lịch trình
│   │   │   ├── model/                        # JPA Entities ánh xạ Database
│   │   │   │   ├── User.java                 # Bảng users
│   │   │   │   ├── Trip.java                 # Bảng trips
│   │   │   │   ├── Vehicle.java              # Bảng vehicles (máy bay, xe)
│   │   │   │   ├── Seat.java                 # Bảng seats
│   │   │   │   ├── Booking.java              # Bảng bookings
│   │   │   │   ├── Ticket.java               # Bảng tickets
│   │   │   │   ├── Route.java                # Bảng routes
│   │   │   │   ├── Payment.java              # Bảng payments
│   │   │   │   └── enums/                    # Danh mục trạng thái & phân loại
│   │   │   │       ├── TripType.java         # FLIGHT, BUS
│   │   │   │       ├── BookingStatus.java    # PENDING, CONFIRMED, CANCELLED
│   │   │   │       ├── SeatStatus.java       # AVAILABLE, RESERVED, BOOKED
│   │   │   │       ├── PaymentStatus.java    # PENDING, COMPLETED, FAILED, REFUNDED
│   │   │   │       ├── PaymentMethod.java    # CREDIT_CARD, DEBIT_CARD, PAYPAL, BANK_TRANSFER, CASH
│   │   │   │       └── Role.java             # ROLE_USER, ROLE_ADMIN
│   │   │   ├── repository/                   # Spring Data JPA Repositories
│   │   │   │   ├── UserRepository.java
│   │   │   │   ├── TripRepository.java
│   │   │   │   ├── VehicleRepository.java
│   │   │   │   ├── SeatRepository.java
│   │   │   │   ├── BookingRepository.java
│   │   │   │   ├── TicketRepository.java
│   │   │   │   ├── RouteRepository.java
│   │   │   │   └── PaymentRepository.java
│   │   │   ├── service/                      # Interface logic nghiệp vụ
│   │   │   │   ├── AuthService.java
│   │   │   │   ├── TripService.java
│   │   │   │   ├── BookingService.java
│   │   │   │   ├── SeatService.java
│   │   │   │   ├── TicketService.java
│   │   │   │   ├── UserService.java
│   │   │   │   ├── PaymentService.java
│   │   │   │   └── impl/                     # Service Implementations
│   │   │   │       ├── AuthServiceImpl.java
│   │   │   │       ├── TripServiceImpl.java
│   │   │   │       ├── BookingServiceImpl.java
│   │   │   │       ├── SeatServiceImpl.java
│   │   │   │       ├── TicketServiceImpl.java
│   │   │   │       ├── UserServiceImpl.java
│   │   │   │       └── PaymentServiceImpl.java
│   │   │   ├── dto/                          # Data Transfer Objects
│   │   │   │   ├── request/                  # DTO nhận từ client (Validation)
│   │   │   │   │   ├── LoginRequest.java
│   │   │   │   │   ├── RegisterRequest.java
│   │   │   │   │   ├── BookingRequest.java
│   │   │   │   │   ├── TripSearchRequest.java
│   │   │   │   │   └── PaymentRequest.java
│   │   │   │   └── response/                 # DTO chuẩn hóa trả về client
│   │   │   │       ├── ApiResponse.java      # Wrapper chuẩn {success, message, data}
│   │   │   │       ├── AuthResponse.java
│   │   │   │       ├── TripResponse.java
│   │   │   │       ├── BookingResponse.java
│   │   │   │       ├── SeatResponse.java
│   │   │   │       └── TicketResponse.java
│   │   │   ├── exception/                    # Xử lý ngoại lệ tập trung
│   │   │   │   ├── GlobalExceptionHandler.java
│   │   │   │   ├── ResourceNotFoundException.java
│   │   │   │   ├── BadRequestException.java
│   │   │   │   └── UnauthorizedException.java
│   │   │   ├── security/                     # Xử lý xác thực Token JWT
│   │   │   │   ├── JwtTokenProvider.java
│   │   │   │   ├── JwtAuthenticationFilter.java
│   │   │   │   └── CustomUserDetailsService.java
│   │   │   └── util/                         # Tiện ích bổ trợ
│   │   │       ├── TicketPdfGenerator.java   # Xuất file PDF bằng iText 7
│   │   │       └── DateTimeUtil.java         # Định dạng thời gian
│   │   └── resources/
│   │       ├── application.properties        # Cấu hình chính (Port, DB, JWT, OpenAPI)
│   │       ├── application-dev.properties    # Cấu hình môi trường Development
│   │       ├── application-prod.properties   # Cấu hình môi trường Production
│   │       └── data.sql                      # Dữ liệu khởi tạo mẫu
│   └── test/
│       └── java/com/ticketbooking/
│           └── TicketBookingApplicationTests.java # Unit/Integration Test khởi tạo
```

---

## ⚙️ Hướng Dẫn Cài Đặt & Khởi Chạy

### 1. Chuẩn bị môi trường
- Đã cài đặt **JDK 17** trở lên.
- Đã cài đặt máy chủ **MySQL 8.0+**.
- Tạo cơ sở dữ liệu `ticket_booking_db` trên MySQL:
  ```sql
  CREATE DATABASE ticket_booking_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  ```

### 2. Cấu hình thông tin kết nối CSDL
Mở file `src/main/resources/application-dev.properties` và chỉnh sửa tài khoản/mật khẩu MySQL nếu khác mặc định:
```properties
spring.datasource.url=jdbc:mysql://localhost:3306/ticket_booking_db?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&createDatabaseIfNotExist=true
spring.datasource.username=root
spring.datasource.password=root123
```

### 3. Build & Chạy ứng dụng
Mở terminal tại thư mục gốc của dự án (`d:\JavaProject`) và chạy lệnh Maven:

```bash
# Tải dependencies và biên dịch dự án
mvn clean install

# Khởi chạy ứng dụng
mvn spring-boot:run
```

Khi ứng dụng khởi động thành công, server sẽ lắng nghe tại cổng `8080`.

---

## 🔑 Tài Khoản Mẫu (Khởi tạo sẵn trong `data.sql`)

| Tên đăng nhập | Mật khẩu mặc định | Quyền hạn (Role) | Chú thích |
|---|---|---|---|
| `admin` | `password` | `ROLE_ADMIN` | Quản trị viên hệ thống |
| `john_doe` | `password` | `ROLE_USER` | Khách hàng mẫu |
| `jane_smith` | `password` | `ROLE_USER` | Khách hàng mẫu |

---

## 📖 Tài Liệu API & Swagger UI

Sau khi chạy ứng dụng, truy cập giao diện tương tác Swagger UI để xem và thử nghiệm đầy đủ các API:
👉 **URL:** [http://localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html)

Đặc tả chuẩn OpenAPI 3 JSON:
👉 **JSON Docs:** [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)

### Cách xác thực trên Swagger UI:
1. Gọi API `POST /api/auth/login` với tài khoản `admin` hoặc `john_doe`.
2. Sao chép chuỗi `token` từ kết quả trả về.
3. Bấm nút **Authorize** (biểu tượng ổ khóa màu xanh ở góc phải trên Swagger UI).
4. Nhập token vào ô (hoặc `Bearer <token>`) và nhấn **Authorize**.

---

## 📡 Tóm Tắt Danh Sách API Endpoints

### 1. Xác thực (`/api/auth`)
- `POST /api/auth/register`: Đăng ký tài khoản người dùng mới.
- `POST /api/auth/login`: Đăng nhập hệ thống, nhận Bearer JWT token.

### 2. Chuyến đi (`/api/trips`)
- `GET /api/trips`: Danh sách tất cả các chuyến đi.
- `GET /api/trips/{id}`: Xem chi tiết một chuyến đi.
- `GET /api/trips/search?origin=Hanoi&destination=Da Nang&tripType=FLIGHT&departureDate=2026-11-20`: Tìm kiếm chuyến theo bộ lọc.

### 3. Chỗ ngồi (`/api/seats`)
- `GET /api/seats/vehicle/{vehicleId}`: Xem toàn bộ danh sách ghế của một phương tiện.
- `GET /api/seats/trip/{tripId}`: Xem bản đồ ghế và tình trạng ghế trống/đã đặt theo chuyến đi.
- `PATCH /api/seats/{id}/status`: Cập nhật trạng thái ghế (Chỉ dành cho Admin).

### 4. Đặt vé (`/api/bookings`)
- `POST /api/bookings`: Đặt chỗ kèm danh sách số ghế và thông tin hành khách.
- `GET /api/bookings/{id}`: Xem chi tiết đơn đặt chỗ theo ID.
- `GET /api/bookings/reference/{reference}`: Tra cứu đơn đặt chỗ theo mã tra cứu (VD: `BK-12345678`).
- `GET /api/bookings/my-bookings`: Xem toàn bộ lịch sử các chuyến đã đặt của tài khoản hiện tại.
- `POST /api/bookings/{id}/cancel`: Hủy đặt chỗ và yêu cầu hoàn tiền.

### 5. Vé & Xuất PDF (`/api/tickets`)
- `GET /api/tickets/{id}`: Xem thông tin chi tiết của một vé điện tử.
- `GET /api/tickets/booking/{bookingId}`: Danh sách các vé thuộc một đơn đặt chỗ.
- `GET /api/tickets/{id}/pdf`: **Tải file PDF vé điện tử (E-Ticket / Boarding Pass)** trực tiếp về trình duyệt.

### 6. Người dùng (`/api/users`)
- `GET /api/users/profile`: Lấy thông tin cá nhân của tài khoản đang đăng nhập.
- `PUT /api/users/profile`: Cập nhật họ tên, số điện thoại của tài khoản đang đăng nhập.

### 7. Quản trị hệ thống (`/api/admin`) - Yêu cầu quyền `ROLE_ADMIN`
- `GET, POST, DELETE /api/admin/routes`: Quản lý danh mục tuyến đường.
- `GET, POST, DELETE /api/admin/vehicles`: Quản lý danh mục phương tiện (Máy bay, Xe khách).
- `POST, PUT, DELETE /api/admin/trips`: Lên lịch và điều chỉnh các chuyến đi.
- `GET /api/admin/bookings`: Xem thống kê toàn bộ đơn đặt vé trên hệ thống.
- `GET, DELETE /api/admin/users`: Quản lý danh sách người dùng.
