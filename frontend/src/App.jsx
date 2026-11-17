import React, { useState, useEffect } from 'react';
import './App.css';
import apiClient from './api/client';
import { 
  Plane, Bus, Search, Calendar, MapPin, 
  Ticket as TicketIcon, CheckCircle, Printer, 
  BarChart3, User, Shield, CreditCard, X
} from 'lucide-react';

export default function App() {
  const [activeTab, setActiveTab] = useState('search'); // 'search' | 'tickets' | 'admin'
  const [tripTypeFilter, setTripTypeFilter] = useState('ALL'); // 'ALL' | 'FLIGHT' | 'BUS'
  const [origin, setOrigin] = useState('');
  const [destination, setDestination] = useState('');
  const [searchDate, setSearchDate] = useState('');
  
  // Data States
  const [trips, setTrips] = useState([]);
  const [selectedTrip, setSelectedTrip] = useState(null);
  const [selectedSeats, setSelectedSeats] = useState([]);
  const [passengerName, setPassengerName] = useState('');
  const [passengerPhone, setPassengerPhone] = useState('');
  const [passengerEmail, setPassengerEmail] = useState('');
  const [paymentMethod, setPaymentMethod] = useState('CREDIT_CARD');
  
  // Bookings list (stored locally or fetched)
  const [bookings, setBookings] = useState([
    {
      id: 1,
      bookingCode: 'VN-BK8921',
      passengerName: 'Nguyễn Tiến Dũng',
      passengerPhone: '0901234567',
      tripType: 'FLIGHT',
      vehicleName: 'Airbus A321 Neo (VN-A612)',
      route: 'Hà Nội (HAN) ➔ TP. Hồ Chí Minh (SGN)',
      departureTime: '2026-11-20 08:30',
      seats: ['12A', '12B'],
      totalAmount: 3600000,
      status: 'CONFIRMED',
      paymentStatus: 'COMPLETED'
    },
    {
      id: 2,
      bookingCode: 'BUS-BK4412',
      passengerName: 'Phạm Văn Khải',
      passengerPhone: '0912345678',
      tripType: 'BUS',
      vehicleName: 'Hyundai Universe Express',
      route: 'TP. Hồ Chí Minh ➔ Đà Lạt',
      departureTime: '2026-11-22 22:00',
      seats: ['B05'],
      totalAmount: 320000,
      status: 'CONFIRMED',
      paymentStatus: 'COMPLETED'
    }
  ]);

  const [activeTicket, setActiveTicket] = useState(null);

  // Default sample trips for demo
  const sampleTrips = [
    {
      id: 1,
      tripType: 'FLIGHT',
      vehicleName: 'Airbus A321 Neo',
      vehicleCode: 'VN-A612',
      origin: 'Hà Nội (HAN)',
      destination: 'TP. Hồ Chí Minh (SGN)',
      departureTime: '08:00',
      arrivalTime: '10:15',
      duration: '2h 15m',
      date: '2026-11-20',
      price: 1800000,
      availableSeats: 42
    },
    {
      id: 2,
      tripType: 'FLIGHT',
      vehicleName: 'Boeing 787-9 Dreamliner',
      vehicleCode: 'VN-A861',
      origin: 'TP. Hồ Chí Minh (SGN)',
      destination: 'Đà Nẵng (DAD)',
      departureTime: '13:30',
      arrivalTime: '14:50',
      duration: '1h 20m',
      date: '2026-11-20',
      price: 1250000,
      availableSeats: 18
    },
    {
      id: 3,
      tripType: 'BUS',
      vehicleName: 'Hyundai Universe Express',
      vehicleCode: 'BUS-51B-12345',
      origin: 'TP. Hồ Chí Minh',
      destination: 'Đà Lạt',
      departureTime: '22:00',
      arrivalTime: '05:30',
      duration: '7h 30m',
      date: '2026-11-20',
      price: 320000,
      availableSeats: 12
    },
    {
      id: 4,
      tripType: 'BUS',
      vehicleName: 'Thaco Mobihome Sleeper',
      vehicleCode: 'BUS-29B-98765',
      origin: 'Hà Nội',
      destination: 'Sa Pa',
      departureTime: '06:30',
      arrivalTime: '12:00',
      duration: '5h 30m',
      date: '2026-11-20',
      price: 350000,
      availableSeats: 8
    }
  ];

  useEffect(() => {
    // Try to load trips from Backend API if running
    apiClient.get('/trips')
      .then(res => {
        if (res.data?.data && res.data.data.length > 0) {
          setTrips(res.data.data);
        } else {
          setTrips(sampleTrips);
        }
      })
      .catch(() => {
        setTrips(sampleTrips);
      });
  }, []);

  // Filter trips
  const filteredTrips = trips.filter(trip => {
    const matchType = tripTypeFilter === 'ALL' || trip.tripType === tripTypeFilter;
    const matchOrigin = !origin || trip.origin.toLowerCase().includes(origin.toLowerCase());
    const matchDest = !destination || trip.destination.toLowerCase().includes(destination.toLowerCase());
    return matchType && matchOrigin && matchDest;
  });

  // Sample seats for modal
  const generateSeats = (trip) => {
    const isFlight = trip.tripType === 'FLIGHT';
    const total = isFlight ? 30 : 20;
    const booked = ['01A', '02B', '03C', '10A', 'B02', 'B04'];
    
    return Array.from({ length: total }, (_, i) => {
      const seatNo = isFlight 
        ? `${Math.floor(i / 6) + 1}${String.fromCharCode(65 + (i % 6))}`
        : `B${(i + 1).toString().padStart(2, '0')}`;
      const isBooked = booked.includes(seatNo);
      const isBusiness = isFlight && i < 6;
      return {
        number: seatNo,
        isBooked,
        isBusiness,
        priceMultiplier: isBusiness ? 1.5 : 1.0
      };
    });
  };

  const handleSeatClick = (seat) => {
    if (seat.isBooked) return;
    if (selectedSeats.includes(seat.number)) {
      setSelectedSeats(selectedSeats.filter(s => s !== seat.number));
    } else {
      setSelectedSeats([...selectedSeats, seat.number]);
    }
  };

  const handleConfirmBooking = (e) => {
    e.preventDefault();
    if (!passengerName || !passengerPhone || selectedSeats.length === 0) {
      alert('Vui lòng nhập đầy đủ thông tin hành khách và chọn ít nhất 1 ghế!');
      return;
    }

    const newBooking = {
      id: bookings.length + 1,
      bookingCode: `${selectedTrip.tripType === 'FLIGHT' ? 'VN' : 'BUS'}-BK${Math.floor(1000 + Math.random() * 9000)}`,
      passengerName,
      passengerPhone,
      passengerEmail,
      tripType: selectedTrip.tripType,
      vehicleName: `${selectedTrip.vehicleName} (${selectedTrip.vehicleCode})`,
      route: `${selectedTrip.origin} ➔ ${selectedTrip.destination}`,
      departureTime: `${selectedTrip.date || '2026-11-20'} ${selectedTrip.departureTime}`,
      seats: [...selectedSeats],
      totalAmount: selectedTrip.price * selectedSeats.length,
      status: 'CONFIRMED',
      paymentStatus: 'COMPLETED'
    };

    setBookings([newBooking, ...bookings]);
    setActiveTicket(newBooking);
    setSelectedTrip(null);
    setSelectedSeats([]);
    setPassengerName('');
    setPassengerPhone('');
    setActiveTab('tickets');
  };

  return (
    <div className="app-container">
      {/* Navigation Header */}
      <nav className="navbar no-print">
        <a href="#" className="nav-brand" onClick={() => setActiveTab('search')}>
          <Plane className="w-6 h-6" />
          <span>Vexere & FlyBooking</span>
        </a>
        <div className="nav-links">
          <button 
            className={`nav-link ${activeTab === 'search' ? 'active' : ''}`}
            onClick={() => setActiveTab('search')}
          >
            <Search size={18} />
            <span>Tìm Chuyến Đi</span>
          </button>
          <button 
            className={`nav-link ${activeTab === 'tickets' ? 'active' : ''}`}
            onClick={() => setActiveTab('tickets')}
          >
            <TicketIcon size={18} />
            <span>Vé Của Tôi & In Vé</span>
          </button>
          <button 
            className={`nav-link ${activeTab === 'admin' ? 'active' : ''}`}
            onClick={() => setActiveTab('admin')}
          >
            <BarChart3 size={18} />
            <span>Quản Trị & Thống Kê</span>
          </button>
        </div>
      </nav>

      {/* Main Content Area */}
      <main className="main-content">
        {/* ================= TAB 1: SEARCH & BOOKING ================= */}
        {activeTab === 'search' && (
          <div>
            {/* Banner & Search Filter */}
            <div className="search-banner no-print">
              <h1>Hệ Thống Đặt Vé Máy Bay & Xe Khách</h1>
              <p>Dự án Bài tập lớn Java Spring Boot - Nhóm 7 (A47114 - A47170 - A47781)</p>
              
              <div className="search-form">
                <div className="form-group">
                  <label>Loại phương tiện</label>
                  <select 
                    className="form-control"
                    value={tripTypeFilter} 
                    onChange={(e) => setTripTypeFilter(e.target.value)}
                  >
                    <option value="ALL">✈️ & 🚌 Tất cả phương tiện</option>
                    <option value="FLIGHT">✈️ Máy bay (Flight)</option>
                    <option value="BUS">🚌 Xe khách (Bus)</option>
                  </select>
                </div>

                <div className="form-group">
                  <label>Điểm đi</label>
                  <input 
                    type="text" 
                    className="form-control" 
                    placeholder="VD: Hà Nội, TP.HCM..."
                    value={origin}
                    onChange={(e) => setOrigin(e.target.value)}
                  />
                </div>

                <div className="form-group">
                  <label>Điểm đến</label>
                  <input 
                    type="text" 
                    className="form-control" 
                    placeholder="VD: Đà Nẵng, Đà Lạt..."
                    value={destination}
                    onChange={(e) => setDestination(e.target.value)}
                  />
                </div>

                <div className="form-group">
                  <label>Ngày khởi hành</label>
                  <input 
                    type="date" 
                    className="form-control" 
                    value={searchDate}
                    onChange={(e) => setSearchDate(e.target.value)}
                  />
                </div>
              </div>
            </div>

            {/* Trips List */}
            <section className="trips-section no-print">
              <h2>
                <span>Danh Sách Chuyến Đi Khả Dụng ({filteredTrips.length})</span>
                <span style={{ fontSize: '0.9rem', fontWeight: 'normal', color: 'var(--gray-600)' }}>
                  Backend REST API: http://localhost:8080/api/trips
                </span>
              </h2>

              {filteredTrips.map(trip => (
                <div key={trip.id} className="trip-card">
                  <div className="trip-info-left">
                    <div className={`vehicle-badge ${trip.tripType.toLowerCase()}`}>
                      {trip.tripType === 'FLIGHT' ? <Plane size={24} /> : <Bus size={24} />}
                    </div>
                    <div>
                      <h4 style={{ fontSize: '1.1rem', fontWeight: 700 }}>
                        {trip.vehicleName}
                      </h4>
                      <p style={{ fontSize: '0.85rem', color: 'var(--gray-600)' }}>
                        Mã hiệu: <strong>{trip.vehicleCode}</strong> • Còn {trip.availableSeats} chỗ
                      </p>
                    </div>
                  </div>

                  <div className="trip-timeline">
                    <div className="time-point">
                      <div className="time">{trip.departureTime}</div>
                      <div className="place">{trip.origin}</div>
                    </div>
                    <div className="duration-line">
                      <span>{trip.duration}</span>
                      <hr />
                    </div>
                    <div className="time-point">
                      <div className="time">{trip.arrivalTime}</div>
                      <div className="place">{trip.destination}</div>
                    </div>
                  </div>

                  <div className="trip-price-action">
                    <div className="price-tag">
                      <div className="amount">
                        {trip.price.toLocaleString('vi-VN')} đ
                      </div>
                      <div className="unit">/ hành khách</div>
                    </div>
                    <button 
                      className="btn-primary"
                      onClick={() => {
                        setSelectedTrip(trip);
                        setSelectedSeats([]);
                      }}
                    >
                      Chọn Chỗ & Đặt Vé
                    </button>
                  </div>
                </div>
              ))}
            </section>
          </div>
        )}

        {/* ================= MODAL: SEAT SELECTION & BOOKING ================= */}
        {selectedTrip && (
          <div className="modal-overlay no-print">
            <div className="modal-content">
              <div className="modal-header">
                <h3>
                  Sơ Đồ Chọn Ghế - {selectedTrip.vehicleName} ({selectedTrip.origin} ➔ {selectedTrip.destination})
                </h3>
                <button 
                  className="btn-secondary" 
                  style={{ padding: '0.3rem 0.6rem' }}
                  onClick={() => setSelectedTrip(null)}
                >
                  <X size={20} />
                </button>
              </div>

              <div className="modal-body">
                {/* Seat Map */}
                <div className="seat-map-container">
                  <div className="seat-legend">
                    <div className="legend-item">
                      <div className="seat-indicator" style={{ background: 'white', border: '1px solid var(--gray-300)' }} />
                      <span>Ghế trống</span>
                    </div>
                    <div className="legend-item">
                      <div className="seat-indicator" style={{ background: 'var(--primary)' }} />
                      <span>Đang chọn</span>
                    </div>
                    <div className="legend-item">
                      <div className="seat-indicator" style={{ background: 'var(--gray-200)' }} />
                      <span>Đã được đặt</span>
                    </div>
                    {selectedTrip.tripType === 'FLIGHT' && (
                      <div className="legend-item">
                        <div className="seat-indicator" style={{ border: '2px solid #f59e0b' }} />
                        <span>Hạng Thương gia (+50%)</span>
                      </div>
                    )}
                  </div>

                  {/* Seat grid */}
                  <div className={`seat-grid ${selectedTrip.tripType === 'FLIGHT' ? 'flight-layout' : ''}`}>
                    {generateSeats(selectedTrip).map((seat, idx) => (
                      <button
                        key={idx}
                        disabled={seat.isBooked}
                        className={`seat-button ${seat.isBooked ? 'booked' : 'available'} ${
                          selectedSeats.includes(seat.number) ? 'selected' : ''
                        } ${seat.isBusiness ? 'business' : ''}`}
                        onClick={() => handleSeatClick(seat)}
                      >
                        {seat.number}
                      </button>
                    ))}
                  </div>

                  <div style={{ textAlign: 'center', marginTop: '0.5rem' }}>
                    <strong>Ghế đã chọn: </strong> 
                    {selectedSeats.length > 0 ? selectedSeats.join(', ') : 'Chưa chọn ghế nào'}
                    <div style={{ fontSize: '1.2rem', color: 'var(--primary)', fontWeight: 800, marginTop: '0.3rem' }}>
                      Tổng tiền: {(selectedTrip.price * selectedSeats.length).toLocaleString('vi-VN')} đ
                    </div>
                  </div>
                </div>

                {/* Passenger Form */}
                <form onSubmit={handleConfirmBooking} style={{ marginTop: '1.5rem' }}>
                  <h4 style={{ marginBottom: '1rem', fontWeight: 700 }}>Thông Tin Hành Khách</h4>
                  <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: '1rem' }}>
                    <div className="form-group">
                      <label>Họ và tên *</label>
                      <input 
                        type="text" 
                        required 
                        className="form-control" 
                        placeholder="Nguyễn Văn A"
                        value={passengerName}
                        onChange={(e) => setPassengerName(e.target.value)}
                      />
                    </div>
                    <div className="form-group">
                      <label>Số điện thoại *</label>
                      <input 
                        type="tel" 
                        required 
                        className="form-control" 
                        placeholder="0912345678"
                        value={passengerPhone}
                        onChange={(e) => setPassengerPhone(e.target.value)}
                      />
                    </div>
                    <div className="form-group">
                      <label>Email xác nhận</label>
                      <input 
                        type="email" 
                        className="form-control" 
                        placeholder="email@example.com"
                        value={passengerEmail}
                        onChange={(e) => setPassengerEmail(e.target.value)}
                      />
                    </div>
                    <div className="form-group">
                      <label>Phương thức thanh toán</label>
                      <select 
                        className="form-control"
                        value={paymentMethod}
                        onChange={(e) => setPaymentMethod(e.target.value)}
                      >
                        <option value="CREDIT_CARD">Thẻ ATM / Thẻ tín dụng</option>
                        <option value="MOMO">Ví MoMo / ZaloPay</option>
                        <option value="BANK_TRANSFER">Chuyển khoản ngân hàng</option>
                        <option value="CASH">Thanh toán khi lên xe</option>
                      </select>
                    </div>
                  </div>

                  <div className="modal-footer" style={{ marginTop: '1.5rem', padding: '1rem 0 0 0' }}>
                    <button 
                      type="button" 
                      className="btn-secondary" 
                      onClick={() => setSelectedTrip(null)}
                    >
                      Hủy bỏ
                    </button>
                    <button 
                      type="submit" 
                      className="btn-primary"
                      disabled={selectedSeats.length === 0}
                    >
                      Xác Nhận & Xuất Vé
                    </button>
                  </div>
                </form>
              </div>
            </div>
          </div>
        )}

        {/* ================= TAB 2: MY TICKETS & PRINT ================= */}
        {activeTab === 'tickets' && (
          <div>
            <div className="no-print" style={{ marginBottom: '1.5rem', display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <div>
                <h2>Danh Sách Vé Đã Đặt</h2>
                <p style={{ color: 'var(--gray-600)' }}>Quản lý vé, kiểm tra trạng thái và in vé điện tử / thẻ lên máy bay</p>
              </div>
            </div>

            {/* List of bookings */}
            <div className="no-print" style={{ display: 'grid', gap: '1rem', marginBottom: '2rem' }}>
              {bookings.map(b => (
                <div key={b.id} className="trip-card" style={{ cursor: 'pointer' }} onClick={() => setActiveTicket(b)}>
                  <div className="trip-info-left">
                    <div className={`vehicle-badge ${b.tripType.toLowerCase()}`}>
                      {b.tripType === 'FLIGHT' ? <Plane size={24} /> : <Bus size={24} />}
                    </div>
                    <div>
                      <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center' }}>
                        <strong style={{ fontSize: '1.1rem' }}>Mã vé: {b.bookingCode}</strong>
                        <span style={{ 
                          fontSize: '0.75rem', 
                          padding: '0.2rem 0.5rem', 
                          borderRadius: '4px', 
                          background: '#dcfce7', 
                          color: '#15803d',
                          fontWeight: 700 
                        }}>
                          {b.status}
                        </span>
                      </div>
                      <p style={{ fontSize: '0.9rem', color: 'var(--gray-600)' }}>
                        Hành khách: <strong>{b.passengerName}</strong> ({b.passengerPhone}) • Ghế: <strong>{b.seats.join(', ')}</strong>
                      </p>
                      <p style={{ fontSize: '0.85rem', color: 'var(--gray-600)' }}>
                        Tuyến: {b.route} • Khởi hành: {b.departureTime}
                      </p>
                    </div>
                  </div>

                  <div className="trip-price-action">
                    <div className="price-tag">
                      <div className="amount">{b.totalAmount.toLocaleString('vi-VN')} đ</div>
                      <div className="unit">Đã thanh toán</div>
                    </div>
                    <button 
                      className="btn-primary" 
                      onClick={(e) => {
                        e.stopPropagation();
                        setActiveTicket(b);
                      }}
                    >
                      <Printer size={16} /> Xem & In Vé
                    </button>
                  </div>
                </div>
              ))}
            </div>

            {/* Printable Ticket Display */}
            {activeTicket && (
              <div>
                <div className="no-print" style={{ textAlign: 'center', marginBottom: '1rem' }}>
                  <button 
                    className="btn-primary" 
                    style={{ margin: '0 auto', fontSize: '1.1rem', padding: '0.8rem 2rem' }}
                    onClick={() => window.print()}
                  >
                    <Printer size={20} /> IN VÉ NGAY / XUẤT PDF
                  </button>
                </div>

                <div className="printable-ticket">
                  <div className="ticket-header">
                    <div>
                      <h2 style={{ color: 'var(--primary)', display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
                        {activeTicket.tripType === 'FLIGHT' ? <Plane /> : <Bus />}
                        <span>VÉ ĐIỆN TỬ / BOARDING PASS</span>
                      </h2>
                      <p style={{ fontSize: '0.85rem', color: 'var(--gray-600)' }}>
                        Hệ thống Bán vé Máy bay & Xe khách Nhóm 7
                      </p>
                    </div>
                    <div className="ticket-code">{activeTicket.bookingCode}</div>
                  </div>

                  <div className="ticket-grid">
                    <div className="ticket-field">
                      <div className="label">Hành khách</div>
                      <div className="value">{activeTicket.passengerName}</div>
                    </div>
                    <div className="ticket-field">
                      <div className="label">Số điện thoại</div>
                      <div className="value">{activeTicket.passengerPhone}</div>
                    </div>
                    <div className="ticket-field">
                      <div className="label">Tuyến đường</div>
                      <div className="value">{activeTicket.route}</div>
                    </div>
                    <div className="ticket-field">
                      <div className="label">Phương tiện</div>
                      <div className="value">{activeTicket.vehicleName}</div>
                    </div>
                    <div className="ticket-field">
                      <div className="label">Thời gian khởi hành</div>
                      <div className="value">{activeTicket.departureTime}</div>
                    </div>
                    <div className="ticket-field">
                      <div className="label">Số ghế ngồi</div>
                      <div className="value" style={{ color: 'var(--primary)', fontSize: '1.4rem' }}>
                        {activeTicket.seats.join(', ')}
                      </div>
                    </div>
                  </div>

                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', borderTop: '1px solid var(--gray-200)', paddingTop: '1rem' }}>
                    <div>
                      <div style={{ fontSize: '0.8rem', color: 'var(--gray-600)' }}>Tổng giá vé</div>
                      <div style={{ fontSize: '1.3rem', fontWeight: 800, color: 'var(--success)' }}>
                        {activeTicket.totalAmount.toLocaleString('vi-VN')} VNĐ
                      </div>
                    </div>
                    <div className="ticket-barcode">
                      * {activeTicket.bookingCode} *
                    </div>
                  </div>
                </div>
              </div>
            )}
          </div>
        )}

        {/* ================= TAB 3: ADMIN & STATISTICS ================= */}
        {activeTab === 'admin' && (
          <div>
            <div style={{ marginBottom: '1.5rem' }}>
              <h2>Báo Cáo Thống Kê & Quản Trị Hệ Thống</h2>
              <p style={{ color: 'var(--gray-600)' }}>Đáp ứng 5 chức năng bắt buộc theo đề tài bài tập lớn</p>
            </div>

            {/* Stats Cards */}
            <div className="stats-grid">
              <div className="stat-card">
                <div className="stat-icon" style={{ background: '#dbeafe', color: '#1d4ed8' }}>
                  <Plane />
                </div>
                <div>
                  <div className="stat-val">{sampleTrips.length}</div>
                  <div className="stat-label">Tổng Chuyến Bay / Xe</div>
                </div>
              </div>

              <div className="stat-card">
                <div className="stat-icon" style={{ background: '#dcfce7', color: '#15803d' }}>
                  <TicketIcon />
                </div>
                <div>
                  <div className="stat-val">{bookings.length}</div>
                  <div className="stat-label">Số Vé Đã Bán</div>
                </div>
              </div>

              <div className="stat-card">
                <div className="stat-icon" style={{ background: '#fef3c7', color: '#b45309' }}>
                  <CreditCard />
                </div>
                <div>
                  <div className="stat-val">
                    {(bookings.reduce((sum, b) => sum + b.totalAmount, 0)).toLocaleString('vi-VN')} đ
                  </div>
                  <div className="stat-label">Tổng Doanh Thu</div>
                </div>
              </div>
            </div>

            {/* Management Table */}
            <div style={{ background: 'white', padding: '1.5rem', borderRadius: '12px', border: '1px solid var(--gray-200)' }}>
              <h3 style={{ marginBottom: '1rem' }}>Danh Sách Giao Dịch Gần Đây (JTable Mapping)</h3>
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Mã Đặt Chỗ</th>
                    <th>Hành Khách</th>
                    <th>Loại</th>
                    <th>Tuyến Đường</th>
                    <th>Chỗ Ngồi</th>
                    <th>Tổng Tiền</th>
                    <th>Trạng Thái</th>
                  </tr>
                </thead>
                <tbody>
                  {bookings.map(b => (
                    <tr key={b.id}>
                      <td><strong>{b.bookingCode}</strong></td>
                      <td>{b.passengerName}</td>
                      <td>{b.tripType === 'FLIGHT' ? '✈️ Máy bay' : '🚌 Xe khách'}</td>
                      <td>{b.route}</td>
                      <td><strong>{b.seats.join(', ')}</strong></td>
                      <td>{b.totalAmount.toLocaleString('vi-VN')} đ</td>
                      <td>
                        <span style={{ 
                          padding: '0.2rem 0.5rem', 
                          borderRadius: '4px', 
                          background: '#dcfce7', 
                          color: '#15803d',
                          fontSize: '0.8rem',
                          fontWeight: 700 
                        }}>
                          {b.status}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}
      </main>
    </div>
  );
}
