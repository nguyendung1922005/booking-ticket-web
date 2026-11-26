import { useState } from 'react';
import { bookingApi, paymentApi } from '../api/bookingApi';

export default function BookingPage({ trip, selectedSeats, onBack, onDone }) {
  const [passengers, setPassengers] = useState(
    selectedSeats.map(s => ({ tripSeatId: s.id, passengerName: '', passengerPhone: '', passengerIdCard: '' }))
  );
  const [paymentMethod, setPaymentMethod] = useState('MANUAL');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [booking, setBooking] = useState(null);

  const updatePassenger = (idx, field, value) => {
    setPassengers(prev => prev.map((p, i) => i === idx ? { ...p, [field]: value } : p));
  };

  const submit = async (e) => {
    e.preventDefault();
    setLoading(true); setError('');
    try {
      // 1. Tạo booking
      const bookRes = await bookingApi.create({
        tripId: trip.id,
        tripSeatIds: selectedSeats.map(s => s.id),
        passengers,
      });
      const bk = bookRes.data.data;

      // 2. Thanh toán (Idempotency-Key để tránh double submit)
      await paymentApi.pay({
        bookingId: bk.id,
        paymentMethod,
        idempotencyKey: crypto.randomUUID(),
      });

      setBooking(bk);
      onDone(bk);
    } catch (err) {
      setError(err.response?.data?.message || 'Đặt vé thất bại, vui lòng thử lại');
    } finally { setLoading(false); }
  };

  const total = selectedSeats.reduce((sum, s) =>
    sum + (trip.basePrice || 0) + (s.extraPrice || 0), 0);

  return (
    <div className="page">
      <div className="page-header">
        <button className="btn-back" onClick={onBack}>← Quay lại</button>
        <h2>📝 Nhập thông tin hành khách</h2>
      </div>
      {error && <div className="error-msg">{error}</div>}
      <form onSubmit={submit}>
        {passengers.map((p, idx) => (
          <div key={idx} className="passenger-card">
            <h4>Hành khách {idx + 1} - Ghế: {selectedSeats[idx]?.seatNumber} ({selectedSeats[idx]?.seatType})</h4>
            <input placeholder="Họ và tên *" value={p.passengerName} required
              onChange={e => updatePassenger(idx, 'passengerName', e.target.value)} />
            <input placeholder="Số điện thoại" value={p.passengerPhone}
              onChange={e => updatePassenger(idx, 'passengerPhone', e.target.value)} />
            <input placeholder="CCCD/CMND" value={p.passengerIdCard}
              onChange={e => updatePassenger(idx, 'passengerIdCard', e.target.value)} />
          </div>
        ))}
        <div className="payment-section">
          <h4>💳 Phương thức thanh toán</h4>
          {['MANUAL', 'VNPAY', 'MOMO'].map(m => (
            <label key={m} className="radio-label">
              <input type="radio" value={m} checked={paymentMethod === m}
                onChange={() => setPaymentMethod(m)} /> {m}
            </label>
          ))}
        </div>
        <div className="total-bar">
          <span>Tổng cộng: <strong>{total.toLocaleString('vi-VN')} VNĐ</strong></span>
          <button type="submit" className="btn-primary" disabled={loading}>
            {loading ? 'Đang xử lý...' : '✅ Xác nhận đặt vé & Thanh toán'}
          </button>
        </div>
      </form>
    </div>
  );
}
