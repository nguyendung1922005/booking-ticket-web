import { useState, useEffect } from 'react';
import { tripSeatApi } from '../api/tripApi';
import SeatMap from '../components/SeatMap';

export default function SeatMapPage({ trip, onSeatsSelected, onBack }) {
  const [seats, setSeats] = useState([]);
  const [selected, setSelected] = useState([]);
  const [loading, setLoading] = useState(true);
  const [holding, setHolding] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    tripSeatApi.getByTrip(trip.id)
      .then(res => setSeats(res.data.data || []))
      .catch(() => setError('Không tải được sơ đồ ghế'))
      .finally(() => setLoading(false));
  }, [trip.id]);

  const toggleSeat = (seat) => {
    if (seat.status !== 'AVAILABLE') return;
    setSelected(prev =>
      prev.find(s => s.id === seat.id)
        ? prev.filter(s => s.id !== seat.id)
        : [...prev, seat]
    );
  };

  const holdSelected = async () => {
    if (selected.length === 0) return;
    setHolding(true); setError('');
    try {
      await tripSeatApi.hold({ tripId: trip.id, tripSeatIds: selected.map(s => s.id) });
      onSeatsSelected(selected, trip);
    } catch (err) {
      setError(err.response?.data?.message || 'Không thể giữ ghế, vui lòng thử lại');
    } finally { setHolding(false); }
  };

  if (loading) return <div className="loading">Đang tải sơ đồ ghế...</div>;

  return (
    <div className="page">
      <div className="page-header">
        <button className="btn-back" onClick={onBack}>← Quay lại</button>
        <h2>🗺️ Chọn ghế - {trip.origin} → {trip.destination}</h2>
      </div>
      <div className="trip-info-bar">
        <span>🚌 {trip.vehicleName}</span>
        <span>🕐 {new Date(trip.departureTime).toLocaleString('vi-VN')}</span>
        <span>💰 Từ {trip.basePrice?.toLocaleString('vi-VN')} VNĐ</span>
        <span>🪑 Còn {trip.availableSeats}/{trip.totalSeats} ghế</span>
      </div>
      {error && <div className="error-msg">{error}</div>}
      <SeatMap seats={seats} selected={selected} onToggle={toggleSeat} />
      <div className="seat-legend">
        <span className="legend-item available">□ Trống</span>
        <span className="legend-item holding">□ Đang giữ</span>
        <span className="legend-item booked">□ Đã đặt</span>
        <span className="legend-item selected-legend">□ Đang chọn</span>
      </div>
      {selected.length > 0 && (
        <div className="selection-bar">
          <span>Đã chọn: {selected.map(s => s.seatNumber).join(', ')}</span>
          <button className="btn-primary" onClick={holdSelected} disabled={holding}>
            {holding ? 'Đang giữ ghế...' : `Tiếp tục (${selected.length} ghế)`}
          </button>
        </div>
      )}
    </div>
  );
}
