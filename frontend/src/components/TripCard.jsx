import { Bus, Plane } from 'lucide-react';

const timeFormatter = new Intl.DateTimeFormat('vi-VN', {
  hour: '2-digit',
  minute: '2-digit',
});

const dateFormatter = new Intl.DateTimeFormat('vi-VN', {
  weekday: 'short',
  day: '2-digit',
  month: '2-digit',
});

const STATUS_LABELS = {
  SCHEDULED: 'Đang mở bán',
  DEPARTED: 'Đã khởi hành',
  CANCELLED: 'Đã hủy',
};

const formatVnd = (amount) => `${Number(amount || 0).toLocaleString('vi-VN')} ₫`;

function formatDuration(minutes) {
  if (!minutes && minutes !== 0) return '';
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  if (h === 0) return `${m} phút`;
  return m === 0 ? `${h} giờ` : `${h} giờ ${String(m).padStart(2, '0')} phút`;
}

export default function TripCard({ trip, onSelect }) {
  const isFlight = trip.vehicleType === 'FLIGHT';
  const departure = trip.departureTime ? new Date(trip.departureTime) : null;
  const arrival = trip.arrivalTime ? new Date(trip.arrivalTime) : null;
  const sameDay = departure && arrival && departure.toDateString() === arrival.toDateString();

  const isScheduled = trip.status === 'SCHEDULED';
  const isBookable = isScheduled && trip.availableSeats > 0;
  const seatLevel =
    trip.availableSeats === 0 ? 'full' : trip.availableSeats <= 5 ? 'low' : 'ok';

  const showVipPrice =
    trip.maxSeatPrice != null &&
    trip.minSeatPrice != null &&
    Number(trip.maxSeatPrice) > Number(trip.minSeatPrice);

  const TypeIcon = isFlight ? Plane : Bus;

  return (
    <article className={`tvlk-trip-card${isScheduled ? '' : ' is-closed'}`}>
      <div className="trip-carrier-block">
        <span className="trip-type">
          <TypeIcon size={16} strokeWidth={1.5} aria-hidden="true" />
          {isFlight ? 'Máy bay' : 'Xe khách'}
        </span>
        <div className="trip-carrier-name">{trip.vehicleName}</div>
        <div className="trip-carrier-code mono">{trip.vehicleCode}</div>
      </div>

      <div className="trip-timeline-block">
        <div className="timeline-point">
          <span className="timeline-time mono">{departure ? timeFormatter.format(departure) : '--:--'}</span>
          <span className="timeline-city">{trip.origin}</span>
          <span className="timeline-date">{departure ? dateFormatter.format(departure) : ''}</span>
        </div>

        <div className="timeline-connector" aria-label={`Thời gian di chuyển ${formatDuration(trip.durationMinutes)}`}>
          <span className="timeline-duration mono">{formatDuration(trip.durationMinutes)}</span>
          <span className="timeline-line" aria-hidden="true" />
        </div>

        <div className="timeline-point end">
          <span className="timeline-time mono">{arrival ? timeFormatter.format(arrival) : '--:--'}</span>
          <span className="timeline-city">{trip.destination}</span>
          <span className="timeline-date">
            {arrival && !sameDay ? dateFormatter.format(arrival) : arrival ? 'Cùng ngày' : ''}
          </span>
        </div>
      </div>

      <div className="trip-price-block">
        <div className="trip-price-main mono">{formatVnd(trip.basePrice)}</div>
        {showVipPrice && (
          <div className="trip-price-range">VIP từ <span className="mono">{formatVnd(trip.maxSeatPrice)}</span></div>
        )}
        <div className={`trip-seats ${seatLevel}`}>
          <span className="trip-seat-dot" aria-hidden="true" />
          {trip.availableSeats === 0 ? (
            'Hết ghế'
          ) : (
            <span>
              Còn <span className="mono">{trip.availableSeats}/{trip.totalSeats}</span> ghế
              {trip.availableVipSeats > 0 && <>, <span className="mono">{trip.availableVipSeats}</span> VIP</>}
            </span>
          )}
        </div>
        <button
          type="button"
          className="trip-select-btn"
          onClick={onSelect}
          disabled={!isBookable}
        >
          {!isScheduled
            ? STATUS_LABELS[trip.status] || 'Không khả dụng'
            : trip.availableSeats > 0
              ? 'Chọn ghế'
              : 'Hết chỗ'}
        </button>
      </div>
    </article>
  );
}
