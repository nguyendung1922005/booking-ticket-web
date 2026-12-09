import { useEffect, useState } from 'react';
import { Bus, Download, Plane, Printer, X } from 'lucide-react';
import { ticketApi } from '../api/bookingApi';

function formatDateTime(value) {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return date.toLocaleString('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

function TicketBarcode({ code = '' }) {
  const seed = code || 'TRAVELOKE';
  const bars = [];
  for (let i = 0; i < 42; i += 1) {
    const ch = seed.charCodeAt(i % seed.length);
    const w = ((ch + i) % 3) + 1;
    const gap = ((ch * 3 + i) % 2) + 1;
    bars.push({ w, gap });
  }
  let x = 0;
  return (
    <svg
      className="bp-barcode-svg"
      viewBox="0 0 180 34"
      width="180"
      height="34"
      role="img"
      aria-label={`Mã vạch vé ${seed}`}
    >
      {bars.map((b, idx) => {
        const rect = (
          <rect key={idx} x={x} y={0} width={b.w} height={34} fill="currentColor" />
        );
        x += b.w + b.gap;
        return rect;
      })}
    </svg>
  );
}

export default function TicketPrint({ tickets = [], booking = null, onClose }) {
  const [downloading, setDownloading] = useState(false);
  const [pdfError, setPdfError] = useState('');

  useEffect(() => {
    const onKeyDown = (e) => {
      if (e.key === 'Escape') onClose?.();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [onClose]);

  const activeTickets = tickets.filter((t) => t.status !== 'CANCELLED');
  const displayTickets = activeTickets.length > 0 ? activeTickets : tickets;

  const handlePrint = () => window.print();

  const handleDownloadPdf = async () => {
    if (downloading || displayTickets.length === 0) return;
    setDownloading(true);
    setPdfError('');
    try {
      const useBookingEndpoint = booking?.id && displayTickets.length > 1;
      const res = useBookingEndpoint
        ? await ticketApi.downloadBookingPdf(booking.id)
        : await ticketApi.downloadPdf(displayTickets[0].id);

      const blob = new Blob([res.data], { type: 'application/pdf' });
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = useBookingEndpoint
        ? `booking-${booking.bookingCode || booking.id}.pdf`
        : `boarding-pass-${displayTickets[0].ticketCode || displayTickets[0].id}.pdf`;
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.URL.revokeObjectURL(url);
    } catch (err) {
      setPdfError(err.response?.data?.message || 'Không thể tải file PDF vé điện tử.');
    } finally {
      setDownloading(false);
    }
  };

  return (
    <div
      className="print-overlay"
      role="dialog"
      aria-modal="true"
      aria-label="In thẻ lên chuyến"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose?.();
      }}
    >
      <div className="print-container printable-ticket">
        <div className="print-actions no-print">
          <button
            type="button"
            className="btn-secondary"
            onClick={handleDownloadPdf}
            disabled={downloading || displayTickets.length === 0}
          >
            <Download size={16} strokeWidth={1.5} aria-hidden="true" />
            {downloading ? 'Đang tạo PDF...' : 'Tải PDF'}
          </button>
          <button type="button" className="btn-primary" onClick={handlePrint}>
            <Printer size={16} strokeWidth={1.5} aria-hidden="true" /> In Boarding Pass
          </button>
          <button type="button" className="btn-secondary" onClick={onClose}>
            <X size={16} strokeWidth={1.5} aria-hidden="true" /> Đóng
          </button>
        </div>

        {pdfError && (
          <div className="error-msg no-print" role="alert">
            {pdfError}
          </div>
        )}

        {displayTickets.map((t, idx) => {
          const isFlight = (t.vehicleType || booking?.vehicleType) !== 'BUS';
          return (
            <article key={t.id || t.ticketCode || idx} className="boarding-pass">
              <div className="bp-header">
                <div className="bp-brand">
                  <span className="bp-logo">
                    {isFlight ? (
                      <Plane size={16} strokeWidth={1.75} aria-hidden="true" />
                    ) : (
                      <Bus size={16} strokeWidth={1.75} aria-hidden="true" />
                    )}
                    Traveloke · {isFlight ? 'Boarding Pass' : 'Vé xe khách điện tử'}
                  </span>
                  {t.ticketCode && (
                    <span className="bp-ticket-code mono">{t.ticketCode}</span>
                  )}
                </div>
                <span className={`bp-status ${t.status === 'CANCELLED' ? 'cancelled' : 'active'}`}>
                  {t.status === 'ACTIVE' ? 'HỢP LỆ' : t.status}
                </span>
              </div>

              <div className="bp-route">
                <div className="bp-city">
                  <div className="bp-label">Điểm đi</div>
                  <div className="bp-city-name">{t.origin}</div>
                  <div className="bp-time mono">{formatDateTime(t.departureTime)}</div>
                </div>
                <div className="bp-arrow-col">
                  <div className="bp-arrow">→</div>
                  <div className="bp-vehicle-tag">
                    {t.vehicleName}
                    {t.vehicleCode ? ` (${t.vehicleCode})` : ''}
                  </div>
                </div>
                <div className="bp-city">
                  <div className="bp-label">Điểm đến</div>
                  <div className="bp-city-name">{t.destination}</div>
                  <div className="bp-time mono">
                    {t.arrivalTime ? formatDateTime(t.arrivalTime) : 'Theo lịch trình'}
                  </div>
                </div>
              </div>

              <div className="bp-details">
                <div>
                  <label>Hành khách</label>
                  <strong>{t.passengerName}</strong>
                </div>
                <div>
                  <label>Số ghế / Hạng</label>
                  <strong className="mono bp-seat-highlight">
                    {t.seatNumber} · {t.seatType === 'VIP' ? 'VIP' : 'Phổ thông'}
                  </strong>
                </div>
                <div>
                  <label>CCCD / Hộ chiếu</label>
                  <strong className="mono">{t.passengerIdCard || 'N/A'}</strong>
                </div>
                <div>
                  <label>Số điện thoại</label>
                  <strong className="mono">{t.passengerPhone || 'N/A'}</strong>
                </div>
                <div>
                  <label>Mã đặt chỗ (Booking)</label>
                  <strong className="mono">{t.bookingCode}</strong>
                </div>
                <div>
                  <label>Giá vé</label>
                  <strong className="mono">
                    {Number(t.price || 0).toLocaleString('vi-VN')} ₫
                  </strong>
                </div>
              </div>

              <div className="bp-stub">
                <div className="bp-stub-note">
                  Vui lòng có mặt trước giờ khởi hành 30 phút và xuất trình mã vé cùng giấy tờ tùy thân.
                </div>
                <div className="bp-barcode-wrap">
                  <TicketBarcode code={t.ticketCode || t.bookingCode} />
                  <span className="mono bp-barcode-label">{t.ticketCode || t.bookingCode}</span>
                </div>
              </div>
            </article>
          );
        })}
      </div>
    </div>
  );
}
