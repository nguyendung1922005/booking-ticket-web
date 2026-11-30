import { useCallback, useEffect, useRef, useState } from 'react';
import {
  AlertCircle,
  CheckCircle2,
  Clock,
  CreditCard,
  Printer,
  RefreshCw,
  Search,
  ShieldCheck,
  Ticket,
  XCircle,
} from 'lucide-react';
import { bookingApi, paymentApi } from '../api/bookingApi';
import TicketPrint from '../components/TicketPrint';
import '../styles/seatmap.css';

const STATUS_META = {
  PAID: { label: 'Đã thanh toán', color: '#007a41', bg: '#e6f7ee' },
  PENDING: { label: 'Chờ thanh toán', color: '#92400e', bg: '#fff8e6' },
  PROCESSING: { label: 'Đang xử lý', color: '#0770cd', bg: '#ebf5ff' },
  CANCELLED: { label: 'Đã hủy', color: '#8c1d18', bg: '#fce8e6' },
  EXPIRED: { label: 'Hết hạn giữ ghế', color: '#475569', bg: '#edf1f4' },
};

function formatRemaining(expiresAt, nowMs) {
  if (!expiresAt) return null;
  const diffSec = Math.max(0, Math.floor((new Date(expiresAt).getTime() - nowMs) / 1000));
  const mins = Math.floor(diffSec / 60);
  const secs = diffSec % 60;
  return { diffSec, text: `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}` };
}

export default function MyTicketsPage({ completionNotice = '', onClearNotice }) {
  const [bookings, setBookings] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [actionBanner, setActionBanner] = useState({ type: '', text: '' });
  const [printTicket, setPrintTicket] = useState(null);
  const [searchCode, setSearchCode] = useState('');
  const [payingId, setPayingId] = useState(null);
  const [paymentMethods, setPaymentMethods] = useState({});
  const [idempotencyKeys, setIdempotencyKeys] = useState({});
  const [nowMs, setNowMs] = useState(() => Date.now());

  const cancelDialogRef = useRef(null);
  const [pendingCancelBooking, setPendingCancelBooking] = useState(null);

  const loadMyBookings = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const res = await bookingApi.getMyBookings();
      setBookings(res.data?.data || []);
    } catch (err) {
      setLoadError(
        err.response?.data?.message || 'Không thể tải danh sách vé của bạn. Vui lòng thử lại.'
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let active = true;
    const bootstrap = async () => {
      try {
        const res = await bookingApi.getMyBookings();
        if (active) {
          setLoadError('');
          setBookings(res.data?.data || []);
        }
      } catch (err) {
        if (active) {
          setLoadError(
            err.response?.data?.message || 'Không thể tải danh sách vé của bạn. Vui lòng thử lại.'
          );
        }
      } finally {
        if (active) setLoading(false);
      }
    };
    bootstrap();
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    const hasPending = bookings.some((b) => b.status === 'PENDING' && b.expiresAt);
    if (!hasPending) return undefined;
    const timer = window.setInterval(() => setNowMs(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, [bookings]);

  const handleSearch = async (e) => {
    e.preventDefault();
    setActionBanner({ type: '', text: '' });
    if (!searchCode.trim()) {
      await loadMyBookings();
      return;
    }
    try {
      const res = await bookingApi.getByCode(searchCode.trim());
      setBookings(res.data?.data ? [res.data.data] : []);
    } catch (err) {
      setActionBanner({
        type: 'error',
        text: err.response?.data?.message || `Không tìm thấy đơn đặt vé với mã: ${searchCode.trim()}`,
      });
    }
  };

  const openCancelDialog = (booking) => {
    setPendingCancelBooking(booking);
    cancelDialogRef.current?.showModal();
  };

  const handleCancelDialogClose = async () => {
    const dialog = cancelDialogRef.current;
    const action = dialog?.returnValue || '';
    if (dialog) dialog.returnValue = '';

    const target = pendingCancelBooking;
    setPendingCancelBooking(null);
    if (action !== 'confirm' || !target) {
      return;
    }

    try {
      await bookingApi.cancel(target.id);
      setBookings((prev) => prev.map((b) => (b.id === target.id ? { ...b, status: 'CANCELLED' } : b)));
      setActionBanner({
        type: 'success',
        text: `Đã hủy đơn ${target.bookingCode} và giải phóng ghế về hệ thống.`,
      });
    } catch (err) {
      setActionBanner({
        type: 'error',
        text: err.response?.data?.message || 'Không thể hủy đơn đặt vé này.',
      });
      await loadMyBookings();
    }
  };

  const handlePayPending = async (booking) => {
    if (payingId) return;
    setPayingId(booking.id);
    setActionBanner({ type: '', text: '' });
    onClearNotice?.();

    let key = idempotencyKeys[booking.id];
    if (!key) {
      key = crypto.randomUUID();
      setIdempotencyKeys((prev) => ({ ...prev, [booking.id]: key }));
    }
    const method = paymentMethods[booking.id] || 'MANUAL';

    try {
      const res = await paymentApi.pay(
        {
          bookingId: booking.id,
          paymentMethod: method,
          idempotencyKey: key,
        },
        key
      );
      const tx = res.data?.data;
      if (tx?.status === 'FAILED') {
        setIdempotencyKeys((prev) => ({ ...prev, [booking.id]: crypto.randomUUID() }));
        setActionBanner({
          type: 'error',
          text: `Thanh toán cho đơn ${booking.bookingCode} chưa thành công. Vui lòng thử lại.`,
        });
        return;
      }
      setActionBanner({
        type: 'success',
        text: `Thanh toán thành công đơn ${booking.bookingCode} (Mã GD: ${tx?.transactionRef || 'OK'}).`,
      });
      await loadMyBookings();
    } catch (err) {
      setActionBanner({
        type: 'error',
        text: err.response?.data?.message || 'Không thể xử lý thanh toán lúc này, vui lòng thử lại.',
      });
      await loadMyBookings();
    } finally {
      setPayingId(null);
    }
  };

  if (loading) {
    return (
      <div className="loading" style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: '0.75rem' }}>
        <progress aria-label="Đang tải danh sách vé" />
        <span>Đang tải danh sách đơn đặt vé...</span>
      </div>
    );
  }

  return (
    <div className="page seatmap-page">
      {printTicket && <TicketPrint tickets={printTicket} onClose={() => setPrintTicket(null)} />}

      <dialog
        ref={cancelDialogRef}
        className="booking-dialog"
        aria-labelledby="cancel-dialog-title"
        onClose={handleCancelDialogClose}
      >
        <div className="booking-dialog-body">
          <h1 id="cancel-dialog-title" className="booking-dialog-title">
            Xác nhận hủy đơn đặt vé?
          </h1>
          <p className="booking-dialog-desc">
            {pendingCancelBooking
              ? `Đơn ${pendingCancelBooking.bookingCode} (${pendingCancelBooking.origin} → ${pendingCancelBooking.destination}) sẽ bị hủy và toàn bộ ghế sẽ được mở lại cho hành khách khác.`
              : 'Đơn đặt vé sẽ bị hủy và ghế sẽ được giải phóng.'}
          </p>
          <form method="dialog" className="booking-dialog-actions">
            <button type="submit" value="keep" className="btn-banner-outline" autoFocus>
              Giữ lại đơn
            </button>
            <button type="submit" value="confirm" className="btn-danger">
              Xác nhận hủy
            </button>
          </form>
        </div>
      </dialog>

      <div className="seatmap-topbar">
        <div className="seatmap-title-wrap">
          <h1 style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
            <Ticket size={24} aria-hidden="true" /> Vé của tôi
          </h1>
          <p className="seatmap-subtitle">
            Quản lý đơn đặt vé, thanh toán tiếp đơn đang giữ chỗ và in thẻ lên chuyến
          </p>
        </div>
        <button type="button" className="cabin-refresh-btn" onClick={loadMyBookings}>
          <RefreshCw size={14} aria-hidden="true" /> Làm mới
        </button>
      </div>

      {completionNotice && (
        <div className="seat-alert-banner info" role="status" style={{ background: '#e6f7ee', borderColor: '#86efac', color: '#007a41' }}>
          <div className="seat-alert-content">
            <CheckCircle2 size={20} aria-hidden="true" />
            <div>
              <div className="seat-alert-title">Đặt vé &amp; thanh toán thành công!</div>
              <div className="seat-alert-desc">{completionNotice}</div>
            </div>
          </div>
          {onClearNotice && (
            <button type="button" className="btn-banner-outline" onClick={onClearNotice}>
              Đóng
            </button>
          )}
        </div>
      )}

      {actionBanner.text && (
        <div
          className={`seat-alert-banner ${actionBanner.type === 'error' ? 'conflict' : 'info'}`}
          role={actionBanner.type === 'error' ? 'alert' : 'status'}
          style={
            actionBanner.type === 'success'
              ? { background: '#e6f7ee', borderColor: '#86efac', color: '#007a41' }
              : undefined
          }
        >
          <div className="seat-alert-content">
            {actionBanner.type === 'error' ? (
              <AlertCircle size={20} aria-hidden="true" />
            ) : (
              <CheckCircle2 size={20} aria-hidden="true" />
            )}
            <span>{actionBanner.text}</span>
          </div>
        </div>
      )}

      {loadError && (
        <div className="seat-alert-banner conflict" role="alert">
          <div className="seat-alert-content">
            <AlertCircle size={20} aria-hidden="true" />
            <span>{loadError}</span>
          </div>
          <button type="button" className="btn-banner-outline" onClick={loadMyBookings}>
            <RefreshCw size={14} aria-hidden="true" /> Thử lại
          </button>
        </div>
      )}

      <search>
        <form className="search-bar" onSubmit={handleSearch} aria-label="Tra cứu đơn đặt vé theo mã">
          <label htmlFor="booking-code-search" className="visually-hidden">
            Mã đặt vé
          </label>
          <input
            id="booking-code-search"
            type="search"
            placeholder="Tra cứu theo mã đặt vé (VD: BK...)"
            autoCorrect="off"
            autoCapitalize="characters"
            spellCheck={false}
            value={searchCode}
            onChange={(e) => setSearchCode(e.target.value)}
          />
          <button type="submit" className="btn-secondary" style={{ display: 'inline-flex', alignItems: 'center', gap: '0.35rem' }}>
            <Search size={15} aria-hidden="true" /> Tra cứu
          </button>
        </form>
      </search>

      {bookings.length === 0 ? (
        <div className="empty">Bạn chưa có đơn đặt vé nào</div>
      ) : (
        bookings.map((bk) => {
          const meta = STATUS_META[bk.status] || { label: bk.status, color: '#03121a', bg: '#edf1f4' };
          const countdown = bk.status === 'PENDING' ? formatRemaining(bk.expiresAt, nowMs) : null;
          const isPendingActive = bk.status === 'PENDING' && (!countdown || countdown.diffSec > 0);
          const selectedMethod = paymentMethods[bk.id] || 'MANUAL';
          const isPayingThis = payingId === bk.id;

          return (
            <div key={bk.id} className="booking-card">
              <div className="booking-header">
                <span className="booking-code">{bk.bookingCode}</span>
                <span
                  className="summary-count-pill"
                  style={{ color: meta.color, background: meta.bg }}
                >
                  ● {meta.label} ({bk.status})
                </span>
              </div>
              <div className="booking-route">
                {bk.origin} → {bk.destination}
              </div>
              <div className="booking-info" style={{ display: 'flex', flexWrap: 'wrap', gap: '0.85rem', alignItems: 'center' }}>
                <span>Khởi hành: {new Date(bk.departureTime).toLocaleString('vi-VN')}</span>
                <span>Tổng tiền: <strong>{bk.totalAmount?.toLocaleString('vi-VN')} VNĐ</strong></span>
                <span>Số vé: {bk.tickets?.length || 0}</span>
                {countdown && (
                  <span className="countdown-pill" style={{ fontSize: '0.8125rem', padding: '0.2rem 0.5rem' }}>
                    <Clock size={13} aria-hidden="true" />
                    {countdown.diffSec > 0 ? `Còn ${countdown.text}` : 'Đã hết hạn'}
                  </span>
                )}
              </div>

              <div className="booking-actions" style={{ flexWrap: 'wrap', alignItems: 'center' }}>
                {bk.status === 'PAID' && (
                  <button type="button" className="btn-secondary" onClick={() => setPrintTicket(bk.tickets)} style={{ display: 'inline-flex', alignItems: 'center', gap: '0.35rem' }}>
                    <Printer size={15} aria-hidden="true" /> In vé
                  </button>
                )}

                {isPendingActive && (
                  <>
                    <select
                      aria-label={`Phương thức thanh toán cho đơn ${bk.bookingCode}`}
                      value={selectedMethod}
                      onChange={(e) =>
                        setPaymentMethods((prev) => ({ ...prev, [bk.id]: e.target.value }))
                      }
                      style={{ minHeight: '38px', padding: '0.35rem 0.6rem', borderRadius: '8px', border: '1px solid var(--tvlk-border)' }}
                    >
                      <option value="MANUAL">MANUAL</option>
                      <option value="VNPAY">VNPAY</option>
                      <option value="MOMO">MOMO</option>
                    </select>
                    <button
                      type="button"
                      className="btn-primary"
                      disabled={Boolean(payingId)}
                      onClick={() => handlePayPending(bk)}
                      style={{ display: 'inline-flex', alignItems: 'center', gap: '0.35rem' }}
                    >
                      <CreditCard size={15} aria-hidden="true" />
                      {isPayingThis ? 'Đang thanh toán...' : 'Thanh toán ngay'}
                    </button>
                    <span className="selected-seat-sub" style={{ display: 'inline-flex', alignItems: 'center', gap: '0.25rem' }}>
                      <ShieldCheck size={13} aria-hidden="true" /> Idempotency-Key
                    </span>
                  </>
                )}

                {['PENDING', 'PROCESSING', 'PAID'].includes(bk.status) && (
                  <button
                    type="button"
                    className="btn-danger"
                    disabled={isPayingThis}
                    onClick={() => openCancelDialog(bk)}
                    style={{ display: 'inline-flex', alignItems: 'center', gap: '0.35rem' }}
                  >
                    <XCircle size={15} aria-hidden="true" /> Hủy đơn
                  </button>
                )}
              </div>
            </div>
          );
        })
      )}
    </div>
  );
}
