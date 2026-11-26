import { useState, useEffect } from 'react';
import { bookingApi } from '../api/bookingApi';
import TicketPrint from '../components/TicketPrint';

export default function MyTicketsPage() {
  const [bookings, setBookings] = useState([]);
  const [loading, setLoading] = useState(true);
  const [printTicket, setPrintTicket] = useState(null);
  const [searchCode, setSearchCode] = useState('');

  useEffect(() => {
    bookingApi.getMyBookings()
      .then(res => setBookings(res.data.data || []))
      .catch(console.error)
      .finally(() => setLoading(false));
  }, []);

  const handleSearch = async () => {
    if (!searchCode.trim()) return;
    try {
      const res = await bookingApi.getByCode(searchCode.trim());
      setBookings([res.data.data]);
    } catch {
      alert('Không tìm thấy đơn đặt vé với mã: ' + searchCode);
    }
  };

  const cancelBooking = async (id) => {
    if (!confirm('Bạn có chắc muốn hủy đơn này?')) return;
    try {
      await bookingApi.cancel(id);
      setBookings(prev => prev.map(b => b.id === id ? { ...b, status: 'CANCELLED' } : b));
    } catch (err) {
      alert(err.response?.data?.message || 'Không thể hủy đơn');
    }
  };

  const statusColor = { PAID: '#22c55e', PENDING: '#f59e0b', CANCELLED: '#ef4444', EXPIRED: '#6b7280' };

  if (loading) return <div className="loading">Đang tải...</div>;

  return (
    <div className="page">
      {printTicket && <TicketPrint tickets={printTicket} onClose={() => setPrintTicket(null)} />}
      <h2>🎫 Vé của tôi</h2>
      <div className="search-bar">
        <input placeholder="Tra cứu theo mã đặt vé (BK...)" value={searchCode}
          onChange={e => setSearchCode(e.target.value)} />
        <button className="btn-secondary" onClick={handleSearch}>Tra cứu</button>
      </div>
      {bookings.length === 0
        ? <div className="empty">Bạn chưa có đơn đặt vé nào</div>
        : bookings.map(bk => (
          <div key={bk.id} className="booking-card">
            <div className="booking-header">
              <span className="booking-code">{bk.bookingCode}</span>
              <span className="booking-status" style={{ color: statusColor[bk.status] || '#000' }}>
                ● {bk.status}
              </span>
            </div>
            <div className="booking-route">
              {bk.origin} → {bk.destination}
            </div>
            <div className="booking-info">
              🕐 {new Date(bk.departureTime).toLocaleString('vi-VN')} |
              💰 {bk.totalAmount?.toLocaleString('vi-VN')} VNĐ |
              📋 {bk.tickets?.length || 0} vé
            </div>
            <div className="booking-actions">
              {bk.status === 'PAID' && (
                <button className="btn-secondary" onClick={() => setPrintTicket(bk.tickets)}>
                  🖨️ In vé
                </button>
              )}
              {['PENDING', 'PROCESSING'].includes(bk.status) && (
                <button className="btn-danger" onClick={() => cancelBooking(bk.id)}>
                  ❌ Hủy đơn
                </button>
              )}
            </div>
          </div>
        ))
      }
    </div>
  );
}
