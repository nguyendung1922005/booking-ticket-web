import { useState, useEffect } from 'react';
import Navbar from './components/Navbar';
import LoginPage from './pages/LoginPage';
import SearchPage from './pages/SearchPage';
import SeatMapPage from './pages/SeatMapPage';
import BookingPage from './pages/BookingPage';
import MyTicketsPage from './pages/MyTicketsPage';
import AdminPage from './pages/AdminPage';
import './App.css';

export default function App() {
  const savedUser = localStorage.getItem('user');
  const [user, setUser] = useState(savedUser ? JSON.parse(savedUser) : null);
  const [page, setPage] = useState('search');

  useEffect(() => {
    const onUnauthorized = () => {
      setUser(null);
      setPage('login');
    };
    window.addEventListener('auth:unauthorized', onUnauthorized);
    return () => window.removeEventListener('auth:unauthorized', onUnauthorized);
  }, []);

  // Booking flow state
  const [selectedTrip, setSelectedTrip] = useState(null);
  const [selectedSeats, setSelectedSeats] = useState([]);
  const [lastBooking, setLastBooking] = useState(null);

  const handleLogin = (userData) => {
    setUser(userData);
    setPage('search');
  };

  const handleLogout = () => {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    setUser(null);
    setPage('search');
  };

  const handleTripSelect = (trip) => {
    if (!user) { setPage('login'); return; }
    setSelectedTrip(trip);
    setPage('seatmap');
  };

  const handleSeatsSelected = (seats, trip) => {
    setSelectedSeats(seats);
    setSelectedTrip(trip);
    setPage('booking');
  };

  const handleBookingDone = (booking) => {
    setLastBooking(booking);
    setPage('tickets');
  };

  const renderPage = () => {
    switch (page) {
      case 'login':
        return <LoginPage onLogin={handleLogin} />;
      case 'search':
        return <SearchPage onSelectTrip={handleTripSelect} />;
      case 'seatmap':
        return <SeatMapPage trip={selectedTrip}
          onSeatsSelected={handleSeatsSelected}
          onBack={() => setPage('search')} />;
      case 'booking':
        return <BookingPage trip={selectedTrip} selectedSeats={selectedSeats}
          onBack={() => setPage('seatmap')}
          onDone={handleBookingDone} />;
      case 'tickets':
        return <MyTicketsPage />;
      case 'admin':
        return <AdminPage />;
      default:
        return <SearchPage onSelectTrip={handleTripSelect} />;
    }
  };

  return (
    <div className="app">
      <Navbar user={user} currentPage={page}
        onNavigate={setPage} onLogout={handleLogout} />
      <main className="main-content">
        {renderPage()}
      </main>
    </div>
  );
}
