# 🎫 HỆ THỐNG BÁN VÉ MÁY BAY / XE KHÁCH

> **Dự án Bài tập lớn - Nhóm 7**
> - **A47114** - Nguyễn Tiến Dũng
> - **A47170** - Phạm Văn Khải
> - **A47781** - Phùng Mạnh Dũng
> - **Đề tài:** Phần mềm Bán vé Máy bay / Xe khách (Tìm chuyến, chọn chỗ ngồi, đặt vé, in vé)

---

## 📂 CẤU TRÚC DỰ ÁN (FRONTEND & BACKEND RIÊNG BIỆT)

```text
D:\JavaProject/
├── backend/                  # ☕ BACKEND (Spring Boot REST API)
│   ├── pom.xml               # Quản lý thư viện Maven (JPA, Security, JWT, Swagger, iText PDF...)
│   ├── mvnw / mvnw.cmd       # Maven Wrapper
│   └── src/
│       ├── main/
│       │   ├── java/com/ticketbooking/
│       │   │   ├── TicketBookingApplication.java
│       │   │   ├── config/       # Security, CORS, Swagger
│       │   │   ├── controller/   # REST Controllers (/api/trips, /api/bookings...)
│       │   │   ├── dto/          # Data Transfer Objects (Request/Response)
│       │   │   ├── exception/    # Global Exception Handling
│       │   │   ├── model/        # JPA Entities (User, Trip, Vehicle, Seat, Booking...)
│       │   │   ├── repository/   # Spring Data JPA Repositories
│       │   │   ├── security/     # JWT Token & Authentication Filter
│       │   │   ├── service/      # Business Logic Interfaces & Impl
│       │   │   └── util/         # PDF Ticket Generator, DateTimeUtil
│       │   └── resources/
│       │       ├── application.properties    # Cấu hình chính (chạy H2 In-Memory)
│       │       ├── application-dev.properties
│       │       └── data.sql                  # Dữ liệu mẫu khởi tạo
│       └── test/
│
└── frontend/                 # ⚛️ FRONTEND (React + Vite)
    ├── package.json          # Thư viện React, Lucide-Icons, Axios
    ├── vite.config.js
    ├── index.html
    └── src/
        ├── api/client.js     # Axios client kết nối http://localhost:8080/api
        ├── App.jsx           # Giao diện chính: Tìm chuyến, Sơ đồ chọn ghế, In vé, Thống kê
        ├── App.css           # Bố cục giao diện đặt vé, sơ đồ ghế, vé in
        └── index.css
```

---

## 🚀 HƯỚNG DẪN CHẠY DỰ ÁN

### 1. Khởi động Backend (Spring Boot):
Mở một cửa sổ PowerShell tại thư mục `backend`:
```powershell
cd D:\JavaProject\backend
.\mvnw spring-boot:run
```
- API Documentation (Swagger UI): **http://localhost:8080/swagger-ui.html**
- CSDL H2 Console: **http://localhost:8080/h2-console** (JDBC URL: `jdbc:h2:mem:ticket_booking_db`)

---

### 2. Khởi động Frontend (React Web):
Mở một cửa sổ PowerShell thứ hai tại thư mục `frontend`:
```powershell
cd D:\JavaProject\frontend
npm run dev
```
- Mở trình duyệt vào địa chỉ hiển thị trên màn hình: **http://localhost:5173**
- Giao diện gồm đầy đủ:
  - 🔍 **Tìm kiếm chuyến đi**: Lọc theo Máy bay / Xe khách, điểm đi, điểm đến, ngày đi.
  - 💺 **Sơ đồ chọn ghế tương tác trực quan**: Phân biệt ghế trống, ghế đã đặt, ghế hạng thương gia, tính tiền tự động theo số ghế.
  - 🎫 **Đặt vé & In vé (Boarding Pass)**: Có nút in vé trực tiếp hoặc xuất PDF ra máy in.
  - 📊 **Quản trị & Thống kê**: Báo cáo tổng doanh thu, số vé đã bán và bảng danh sách giao dịch.
