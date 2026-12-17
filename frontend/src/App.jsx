import { useState, useEffect } from 'react';
import { bookingApi } from './api/bookingApi';
import Navbar from './components/Navbar';
import LoginPage from './pages/LoginPage';
import SearchPage from './pages/SearchPage';
import SeatMapPage from './pages/SeatMapPage';
import BookingPage from './pages/BookingPage';
import MyTicketsPage from './pages/MyTicketsPage';
import AdminPage from './pages/AdminPage';
import './App.css';

function isJwtExpired(token) {
  if (!token || typeof token !== 'string') return true;
  const parts = token.split('.');
  if (parts.length !== 3) return true;
  try {
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const json = decodeURIComponent(
      atob(base64)
        .split('')
        .map((c) => `%${`00${c.charCodeAt(0).toString(16)}`.slice(-2)}`)
        .join('')
    );
    const payload = JSON.parse(json);
    if (!payload.exp) return false;
    return Date.now() >= payload.exp * 1000;
  } catch {
    return true;
  }
}

function loadInitialUser() {
  const savedUser = localStorage.getItem('user');
  const token = localStorage.getItem('token');
  if (!savedUser || isJwtExpired(token)) {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    return null;
  }
  try {
    return JSON.parse(savedUser);
  } catch {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    return null;
  }
}

export default function App() {
  const [user, setUser] = useState(loadInitialUser);
  const [page, setPage] = useState('search');
  const [loginNotice, setLoginNotice] = useState('');

  useEffect(() => {
    const onUnauthorized = () => {
      setUser(null);
      setLoginNotice('Phiên đăng nhập đã hết hạn hoặc không hợp lệ. Vui lòng đăng nhập lại.');
      setPage('login');
    };
    window.addEventListener('auth:unauthorized', onUnauthorized);
    return () => window.removeEventListener('auth:unauthorized', onUnauthorized);
  }, []);

  // Booking flow state
  const [selectedTrip, setSelectedTrip] = useState(null);
  const [selectedSeats, setSelectedSeats] = useState([]);
  const [pendingSeatIdsAfterLogin, setPendingSeatIdsAfterLogin] = useState([]);
  const [serverClockOffsetMs, setServerClockOffsetMs] = useState(0);
  const [activePendingBooking, setActivePendingBooking] = useState(null);
  const [completionNotice, setCompletionNotice] = useState('');

  const handleLogin = (userData) => {
    setUser(userData);
    setLoginNotice('');
    if (selectedTrip) {
      setPage('seatmap');
      return;
    }
    setPage('search');
  };

  const handleLogout = () => {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    setUser(null);
    setPendingSeatIdsAfterLogin([]);
    setPage('search');
  };

  const handleTripSelect = (trip) => {
    setSelectedTrip(trip);
    setPendingSeatIdsAfterLogin([]);
    setActivePendingBooking(null);
    setPage('seatmap');
  };

  const handleRequireLoginFromSeatMap = (trip, seatIds, customNotice) => {
    if (!localStorage.getItem('token')) {
      setUser(null);
    }
    setSelectedTrip(trip);
    setPendingSeatIdsAfterLogin(seatIds || []);
    setLoginNotice(
      customNotice || 'Vui lòng đăng nhập để giữ ghế và tiếp tục điền thông tin hành khách.'
    );
    setPage('login');
  };

  const handleSeatsSelected = (seats, trip, offsetMs = 0) => {
    setSelectedSeats(seats);
    setSelectedTrip(trip);
    setServerClockOffsetMs(offsetMs);
    setActivePendingBooking(null);
    setPendingSeatIdsAfterLogin([]);
    setPage('booking');
  };

  const handleResumePendingBooking = async (bookingId, trip, offsetMs = 0) => {
    try {
      const res = await bookingApi.getById(bookingId);
      setActivePendingBooking(res.data?.data || null);
      setSelectedTrip(trip);
      setSelectedSeats([]);
      setServerClockOffsetMs(offsetMs);
      setPage('booking');
    } catch {
      setPage('tickets');
    }
  };

  const handleBookingDone = (booking, payTx) => {
    setActivePendingBooking(null);
    setSelectedSeats([]);
    setPendingSeatIdsAfterLogin([]);
    setCompletionNotice(
      `Đơn ${booking?.bookingCode || ''} đã được xác nhận thanh toán${payTx?.transactionRef ? ` (Mã giao dịch: ${payTx.transactionRef})` : ''}.`
    );
    setPage('tickets');
  };

  const handleNavigate = (targetPage) => {
    if (targetPage === 'login') {
      setLoginNotice('');
    }
    setPage(targetPage);
  };

  const renderPage = () => {
    switch (page) {
      case 'login':
        return <LoginPage onLogin={handleLogin} notice={loginNotice} />;
      case 'search':
        return <SearchPage onSelectTrip={handleTripSelect} />;
      case 'seatmap':
        return (
          <SeatMapPage
            trip={selectedTrip}
            user={user}
            initialSelectedSeatIds={pendingSeatIdsAfterLogin}
            onSeatsSelected={handleSeatsSelected}
            onResumePendingBooking={handleResumePendingBooking}
            onRequireLogin={handleRequireLoginFromSeatMap}
            onBack={() => {
              setPendingSeatIdsAfterLogin([]);
              setPage('search');
            }}
          />
        );
      case 'booking':
        return (
          <BookingPage
            key={`${selectedTrip?.id || 'none'}-${activePendingBooking?.id || selectedSeats.map((s) => s.id).join(',')}`}
            trip={selectedTrip}
            selectedSeats={selectedSeats}
            initialBooking={activePendingBooking}
            serverClockOffsetMs={serverClockOffsetMs}
            onBack={() => {
              setActivePendingBooking(null);
              setPage('seatmap');
            }}
            onDone={handleBookingDone}
          />
        );
      case 'tickets':
        return (
          <MyTicketsPage
            completionNotice={completionNotice}
            onClearNotice={() => setCompletionNotice('')}
          />
        );
      case 'admin':
        return <AdminPage />;
      default:
        return <SearchPage onSelectTrip={handleTripSelect} />;
    }
  };

  return (
    <div className="app">
      <Navbar
        user={user}
        currentPage={page}
        onNavigate={handleNavigate}
        onLogout={handleLogout}
      />
      <main className="main-content">{renderPage()}</main>
    </div>
  );
}
