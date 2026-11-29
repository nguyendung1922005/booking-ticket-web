import { Armchair, Bus, Clock, Crown, Plane } from 'lucide-react';

const timeFormatter = new Intl.DateTimeFormat('vi-VN', {
  hour: '2-digit',
  minute: '2-digit',
});

const dateFormatter = new Intl.DateTimeFormat('vi-VN', {
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
});

const STATUS_LABELS = {
  SCHEDULED: 'Đang mở bán',
  DEPARTED: 'Đã khởi hành',
  CANCELLED: 'Đã hủy',
};

export default function TripCard({ trip, onSelect }) {
  const isFlight = trip.vehicleType === 'FLIGHT';
  const departure = trip.departureTime ? new Date(trip.departureTime) : null;
  const arrival = trip.arrivalTime ? new Date(trip.arrivalTime) : null;

  const formatDuration = (minutes) => {
    if (!minutes && minutes !== 0) return '';
    const h = Math.floor(minutes / 60);
    const m = minutes % 60;
    return h > 0 ? `${h}h ${String(m).padStart(2, '0')}m` : `${m}m`;
  };

  const isBookable = trip.status === 'SCHEDULED' && trip.availableSeats > 0;
  const seatStatusClass =
    trip.availableSeats === 0 ? 'full' : trip.availableSeats <= 5 ? 'low' : 'ok';

  const showPriceRange =
    trip.maxSeatPrice != null &&
    trip.minSeatPrice != null &&
    Number(trip.maxSeatPrice) > Number(trip.minSeatPrice);

  return (
    <article className="tvlk-trip-card">
      <div className="trip-carrier-block">
        <span className={`trip-type-pill ${isFlight ? 'flight' : 'bus'}`}>
          {isFlight ? <Plane size={14} aria-hidden="true" /> : <Bus size={14} aria-hidden="true" />}
          {isFlight ? 'Máy bay' : 'Xe khách'}
        </span>
        <div className="trip-carrier-name">{trip.vehicleName}</div>
        <div className="trip-carrier-code">Mã: {trip.vehicleCode}</div>
      </div>

      <div className="trip-timeline-block">
        <div className="timeline-point">
          <span className="timeline-time">{departure ? timeFormatter.format(departure) : '--:--'}</span>
          <span className="timeline-city">{trip.origin}</span>
          <span className="timeline-date">{departure ? dateFormatter.format(departure) : ''}</span>
        </div>

        <div className="timeline-connector">
          <span className="timeline-duration">
            <Clock size={12} aria-hidden="true" />
            {formatDuration(trip.durationMinutes)}
          </span>
          <div className="timeline-line" aria-hidden="true" />
        </div>

        <div className="timeline-point end">
          <span className="timeline-time">{arrival ? timeFormatter.format(arrival) : '--:--'}</span>
          <span className="timeline-city">{trip.destination}</span>
          <span className="timeline-date">{arrival ? dateFormatter.format(arrival) : ''}</span>
        </div>
      </div>

      <div className="trip-price-block">
        <div className="trip-price-main">
          {Number(trip.basePrice || 0).toLocaleString('vi-VN')} VNĐ
        </div>
        {showPriceRange && (
          <div className="trip-price-range">
            VIP đến {Number(trip.maxSeatPrice).toLocaleString('vi-VN')} VNĐ
          </div>
        )}
        <div className="trip-seat-badges">
          <span className={`seat-count-badge ${seatStatusClass}`}>
            <Armchair size={13} aria-hidden="true" />
            {trip.availableSeats}/{trip.totalSeats} trống
          </span>
          {trip.availableVipSeats > 0 && (
            <span className="seat-count-badge vip">
              <Crown size={12} aria-hidden="true" />
              {trip.availableVipSeats} VIP
            </span>
          )}
        </div>
        <span className={`trip-status-tag ${trip.status}`}>
          {STATUS_LABELS[trip.status] || trip.status}
        </span>
        <button
          type="button"
          className="trip-select-btn"
          onClick={onSelect}
          disabled={!isBookable}
        >
          {trip.status !== 'SCHEDULED'
            ? STATUS_LABELS[trip.status] || 'Không khả dụng'
            : trip.availableSeats > 0
              ? 'Chọn ghế'
              : 'Hết chỗ'}
        </button>
      </div>
    </article>
  );
}
