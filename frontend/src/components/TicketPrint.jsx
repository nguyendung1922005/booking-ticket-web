import { Printer, X } from 'lucide-react';

export default function TicketPrint({ tickets, onClose }) {
  const handlePrint = () => window.print();

  return (
    <div className="print-overlay">
      <div className="print-container">
        <div className="print-actions no-print">
          <button className="btn-primary" onClick={handlePrint}><Printer size={16} strokeWidth={1.5} aria-hidden="true" /> In vé</button>
          <button className="btn-secondary" onClick={onClose}><X size={16} strokeWidth={1.5} aria-hidden="true" /> Đóng</button>
        </div>
        {tickets?.map((t, idx) => (
          <div key={idx} className="boarding-pass">
            <div className="bp-header">
              <span className="bp-logo">Traveloke · Vé đi lại</span>
              <span className="bp-status">{t.status}</span>
            </div>
            <div className="bp-route">
              <div className="bp-city">
                <div className="bp-city-name">{t.origin}</div>
                <div className="bp-label">Điểm đi</div>
              </div>
              <div className="bp-arrow">→</div>
              <div className="bp-city">
                <div className="bp-city-name">{t.destination}</div>
                <div className="bp-label">Điểm đến</div>
              </div>
            </div>
            <div className="bp-details">
              <div><label>Hành khách:</label> <strong>{t.passengerName}</strong></div>
              <div><label>CCCD/CMT:</label> <strong>{t.passengerIdCard || 'N/A'}</strong></div>
              <div><label>SĐT:</label> <strong>{t.passengerPhone || 'N/A'}</strong></div>
              <div><label>Số ghế:</label> <strong>{t.seatNumber} ({t.seatType})</strong></div>
              <div><label>Khởi hành:</label> <strong>{t.departureTime}</strong></div>
              <div><label>Phương tiện:</label> <strong>{t.vehicleName}</strong></div>
              <div><label>Giá vé:</label> <strong>{t.price?.toLocaleString('vi-VN')} ₫</strong></div>
              <div><label>Mã đặt vé:</label> <strong>{t.bookingCode}</strong></div>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
