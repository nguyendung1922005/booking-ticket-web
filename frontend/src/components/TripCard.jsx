export default function TripCard({ trip, onSelect }) {
  const typeIcon = trip.vehicleType === 'FLIGHT' ? '✈️' : '🚌';
  const statusColor = trip.status === 'SCHEDULED' ? '#22c55e' : trip.status === 'CANCELLED' ? '#ef4444' : '#f59e0b';

  return (
    <div className="trip-card">
      <div className="trip-card-left">
        <div className="trip-type">{typeIcon} {trip.vehicleType}</div>
        <div className="trip-vehicle">{trip.vehicleName} ({trip.vehicleCode})</div>
      </div>
      <div className="trip-card-center">
        <div className="trip-route">
          <span className="city">{trip.origin}</span>
          <span className="arrow">→</span>
          <span className="city">{trip.destination}</span>
        </div>
        <div className="trip-time">
          🕐 {new Date(trip.departureTime).toLocaleString('vi-VN')}
          {trip.durationMinutes && ` (${Math.floor(trip.durationMinutes / 60)}h${trip.durationMinutes % 60}m)`}
        </div>
      </div>
      <div className="trip-card-right">
        <div className="trip-price">{trip.basePrice?.toLocaleString('vi-VN')} VNĐ</div>
        <div className="trip-seats" style={{ color: trip.availableSeats > 0 ? '#22c55e' : '#ef4444' }}>
          🪑 {trip.availableSeats}/{trip.totalSeats} ghế trống
        </div>
        <div className="trip-status" style={{ color: statusColor }}>● {trip.status}</div>
        <button className="btn-primary" onClick={onSelect} disabled={trip.availableSeats === 0}>
          {trip.availableSeats > 0 ? 'Chọn ghế' : 'Hết chỗ'}
        </button>
      </div>
    </div>
  );
}
