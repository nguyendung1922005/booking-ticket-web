import { ArrowRight, Bus, Plane } from 'lucide-react';

const timeFormatter = new Intl.DateTimeFormat('vi-VN', { hour: '2-digit', minute: '2-digit' });
const dateFormatter = new Intl.DateTimeFormat('vi-VN', { weekday: 'long', day: '2-digit', month: '2-digit', year: 'numeric' });

/** Dải tóm tắt chuyến đi ở đầu các bước đặt vé: giờ đi, giờ đến kiểu bảng khởi hành. */
export default function TripSummaryBar({ trip, label, children }) {
  const isFlight = trip.vehicleType === 'FLIGHT';
  const departure = trip.departureTime ? new Date(trip.departureTime) : null;
  const arrival = trip.arrivalTime ? new Date(trip.arrivalTime) : null;
  const TypeIcon = isFlight ? Plane : Bus;

  return (
    <section className="seatmap-trip-banner" aria-label={label}>
      <div className="trip-banner-route">
        <div className="trip-banner-cities">
          <span className="trip-banner-stop">
            <span className="trip-banner-time mono">{departure ? timeFormatter.format(departure) : '--:--'}</span>
            <span>{trip.origin}</span>
          </span>
          <ArrowRight size={16} strokeWidth={1.5} aria-hidden="true" className="trip-banner-arrow" />
          <span className="trip-banner-stop">
            <span className="trip-banner-time mono">{arrival ? timeFormatter.format(arrival) : '--:--'}</span>
            <span>{trip.destination}</span>
          </span>
        </div>
        <div className="trip-banner-meta">
          <span className="trip-banner-meta-item">
            <TypeIcon size={16} strokeWidth={1.5} aria-hidden="true" />
            {trip.vehicleName}
            <span className="mono">{trip.vehicleCode}</span>
          </span>
          {departure && <span className="trip-banner-meta-item">{dateFormatter.format(departure)}</span>}
        </div>
      </div>
      {children && <div className="trip-banner-stats">{children}</div>}
    </section>
  );
}
