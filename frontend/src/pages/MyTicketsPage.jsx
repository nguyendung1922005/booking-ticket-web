import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertCircle,
  CheckCircle2,
  Clock,
  CreditCard,
  Download,
  Printer,
  RefreshCw,
  Search,
  ShieldCheck,
  Ticket,
  User,
  XCircle,
} from 'lucide-react';
import { bookingApi, paymentApi, ticketApi } from '../api/bookingApi';
import TicketPrint from '../components/TicketPrint';
import '../styles/seatmap.css';

const STATUS_META = {
  PAID: { label: 'Đã thanh toán', color: '#007a41', bg: '#e6f7ee' },
  PENDING: { label: 'Chờ thanh toán', color: '#92400e', bg: '#fff8e6' },
  PROCESSING: { label: 'Đang xử lý', color: '#0770cd', bg: '#ebf5ff' },
  CANCELLED: { label: 'Đã hủy', color: '#8c1d18', bg: '#fce8e6' },
  EXPIRED: { label: 'Hết hạn giữ ghế', color: '#475569', bg: '#edf1f4' },
  REFUND_NEEDED: { label: 'Cần hoàn tiền', color: '#9a3412', bg: '#ffedd5' },
};

const FILTER_OPTIONS = [
  { key: 'ALL', label: 'Tất cả' },
  { key: 'PAID', label: 'Đã thanh toán' },
  { key: 'PENDING', label: 'Chờ thanh toán' },
  { key: 'CANCELLED', label: 'Đã hủy / Hết hạn' },
];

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
  const [printState, setPrintState] = useState(null); // { tickets, booking }
  const [searchCode, setSearchCode] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [payingId, setPayingId] = useState(null);
  const [downloadingId, setDownloadingId] = useState(null);
  const [paymentMethods, setPaymentMethods] = useState({});
  const [idempotencyKeys, setIdempotencyKeys] = useState({});
  const [nowMs, setNowMs] = useState(() => Date.now());

  const cancelDialogRef = useRef(null);
  // { type: 'booking' | 'ticket', booking, ticket }
  const [pendingCancel, setPendingCancel] = useState(null);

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
    const q = searchCode.trim();
    if (!q) {
      await loadMyBookings();
      return;
    }
    try {
      if (q.toUpperCase().startsWith('TK')) {
        const ticketRes = await ticketApi.getByCode(q);
        const ticket = ticketRes.data?.data;
        if (ticket?.bookingId) {
          const bkRes = await bookingApi.getById(ticket.bookingId);
          setBookings(bkRes.data?.data ? [bkRes.data.data] : []);
          return;
        }
      }
      const res = await bookingApi.getByCode(q);
      setBookings(res.data?.data ? [res.data.data] : []);
    } catch (err) {
      setActionBanner({
        type: 'error',
        text: err.response?.data?.message || `Không tìm thấy đơn hoặc vé với mã: ${q}`,
      });
    }
  };

  const openCancelBookingDialog = (booking) => {
    setPendingCancel({ type: 'booking', booking });
    cancelDialogRef.current?.showModal();
  };

  const openCancelTicketDialog = (booking, ticket) => {
    setPendingCancel({ type: 'ticket', booking, ticket });
    cancelDialogRef.current?.showModal();
  };

  const handleCancelDialogClose = async () => {
    const dialog = cancelDialogRef.current;
    const action = dialog?.returnValue || '';
    if (dialog) dialog.returnValue = '';

    const target = pendingCancel;
    setPendingCancel(null);
    if (action !== 'confirm' || !target) {
      return;
    }

    try {
      if (target.type === 'ticket') {
        await ticketApi.cancel(target.ticket.id);
        setActionBanner({
          type: 'success',
          text: `Đã hủy vé ${target.ticket.ticketCode} (Ghế ${target.ticket.seatNumber}) và mở lại ghế về hệ thống.`,
        });
      } else {
        await bookingApi.cancel(target.booking.id);
        setActionBanner({
          type: 'success',
          text: `Đã hủy đơn ${target.booking.bookingCode} và giải phóng toàn bộ ghế về hệ thống.`,
        });
      }
      await loadMyBookings();
    } catch (err) {
      setActionBanner({
        type: 'error',
        text: err.response?.data?.message || 'Không thể thực hiện thao tác hủy.',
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

  const handleDownloadTicketPdf = async (ticket) => {
    if (downloadingId) return;
    setDownloadingId(`ticket-${ticket.id}`);
    setActionBanner({ type: '', text: '' });
    try {
      const res = await ticketApi.downloadPdf(ticket.id);
      const blob = new Blob([res.data], { type: 'application/pdf' });
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `boarding-pass-${ticket.ticketCode || ticket.id}.pdf`;
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.URL.revokeObjectURL(url);
    } catch (err) {
      setActionBanner({
        type: 'error',
        text: err.response?.data?.message || 'Không thể tải file PDF vé.',
      });
    } finally {
      setDownloadingId(null);
    }
  };

  const handleDownloadBookingPdf = async (booking) => {
    if (downloadingId) return;
    setDownloadingId(`booking-${booking.id}`);
    setActionBanner({ type: '', text: '' });
    try {
      const res = await ticketApi.downloadBookingPdf(booking.id);
      const blob = new Blob([res.data], { type: 'application/pdf' });
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `booking-${booking.bookingCode || booking.id}.pdf`;
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.URL.revokeObjectURL(url);
    } catch (err) {
      setActionBanner({
        type: 'error',
        text: err.response?.data?.message || 'Không thể tải file PDF đơn đặt vé.',
      });
    } finally {
      setDownloadingId(null);
    }
  };

  const filteredBookings = useMemo(() => {
    if (statusFilter === 'ALL') return bookings;
    if (statusFilter === 'CANCELLED') {
      return bookings.filter((b) => b.status === 'CANCELLED' || b.status === 'EXPIRED');
    }
    return bookings.filter((b) => b.status === statusFilter);
  }, [bookings, statusFilter]);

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
      {printState && (
        <TicketPrint
          tickets={printState.tickets}
          booking={printState.booking}
          onClose={() => setPrintState(null)}
        />
      )}

      <dialog
        ref={cancelDialogRef}
        className="booking-dialog"
        aria-labelledby="cancel-dialog-title"
        onClose={handleCancelDialogClose}
      >
        <div className="booking-dialog-body">
          <h1 id="cancel-dialog-title" className="booking-dialog-title">
            {pendingCancel?.type === 'ticket' ? 'Xác nhận hủy vé này?' : 'Xác nhận hủy đơn đặt vé?'}
          </h1>
          <p className="booking-dialog-desc">
            {pendingCancel?.type === 'ticket'
              ? `Vé ${pendingCancel.ticket?.ticketCode} (Ghế ${pendingCancel.ticket?.seatNumber} · ${pendingCancel.ticket?.passengerName}) sẽ bị hủy và ghế sẽ được mở lại.`
              : pendingCancel?.booking
                ? `Đơn ${pendingCancel.booking.bookingCode} (${pendingCancel.booking.origin} → ${pendingCancel.booking.destination}) sẽ bị hủy và toàn bộ ghế sẽ được mở lại cho hành khách khác.`
                : 'Đơn đặt vé sẽ bị hủy và ghế sẽ được giải phóng.'}
          </p>
          <form method="dialog" className="booking-dialog-actions">
            <button type="submit" value="keep" className="btn-banner-outline" autoFocus>
              Giữ lại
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
            Quản lý đơn đặt vé, hủy từng vé, thanh toán tiếp đơn đang giữ chỗ và in / tải PDF thẻ lên chuyến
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

      <div className="tickets-toolbar">
        <search>
          <form className="search-bar" onSubmit={handleSearch} aria-label="Tra cứu theo mã đặt vé hoặc mã vé">
            <label htmlFor="booking-code-search" className="visually-hidden">
              Mã đặt vé hoặc mã vé
            </label>
            <input
              id="booking-code-search"
              type="search"
              placeholder="Tra cứu mã đặt vé (BK...) hoặc mã vé (TK...)"
              autoCorrect="off"
              autoCapitalize="characters"
              spellCheck={false}
              value={searchCode}
              onChange={(e) => setSearchCode(e.target.value)}
            />
            <button type="submit" className="btn-secondary">
              <Search size={15} aria-hidden="true" /> Tra cứu
            </button>
          </form>
        </search>

        <div className="cabin-filter-pills" role="group" aria-label="Lọc đơn theo trạng thái">
          {FILTER_OPTIONS.map((opt) => (
            <button
              key={opt.key}
              type="button"
              className="cabin-filter-btn"
              aria-pressed={statusFilter === opt.key}
              onClick={() => setStatusFilter(opt.key)}
            >
              {opt.label}
            </button>
          ))}
        </div>
      </div>

      {filteredBookings.length === 0 ? (
        <div className="empty">Không có đơn đặt vé nào phù hợp</div>
      ) : (
        filteredBookings.map((bk) => {
          const meta = STATUS_META[bk.status] || { label: bk.status, color: '#03121a', bg: '#edf1f4' };
          const countdown = bk.status === 'PENDING' ? formatRemaining(bk.expiresAt, nowMs) : null;
          const isPendingActive = bk.status === 'PENDING' && (!countdown || countdown.diffSec > 0);
          const selectedMethod = paymentMethods[bk.id] || 'MANUAL';
          const isPayingThis = payingId === bk.id;
          const activeTickets = (bk.tickets || []).filter((t) => t.status === 'ACTIVE');
          const canCancel = ['PENDING', 'PAID'].includes(bk.status) && activeTickets.length > 0;

          return (
            <div key={bk.id} className="booking-card">
              <div className="booking-header">
                <span className="booking-code">{bk.bookingCode}</span>
                <span
                  className="summary-count-pill"
                  style={{ color: meta.color, background: meta.bg, padding: '2px 10px', borderRadius: '999px' }}
                >
                  ● {meta.label} ({bk.status})
                </span>
              </div>
              <div className="booking-route">
                {bk.origin} → {bk.destination}
              </div>
              {bk.note && (
                <div
                  className="seat-alert-desc"
                  role="note"
                  style={{ color: bk.status === 'REFUND_NEEDED' ? '#9a3412' : undefined, margin: '4px 0' }}
                >
                  {bk.note}
                </div>
              )}
              <div className="booking-info" style={{ display: 'flex', flexWrap: 'wrap', gap: '0.85rem', alignItems: 'center' }}>
                <span>Khởi hành: {new Date(bk.departureTime).toLocaleString('vi-VN')}</span>
                <span>
                  Tổng tiền: <strong className="mono">{Number(bk.totalAmount || 0).toLocaleString('vi-VN')} ₫</strong>
                </span>
                <span>
                  Số vé hiệu lực: {activeTickets.length}/{bk.tickets?.length || 0}
                </span>
                {countdown && (
                  <span className="countdown-pill" style={{ fontSize: '0.8125rem', padding: '0.2rem 0.5rem' }}>
                    <Clock size={13} aria-hidden="true" />
                    {countdown.diffSec > 0 ? `Còn ${countdown.text}` : 'Đã hết hạn'}
                  </span>
                )}
              </div>

              {bk.tickets && bk.tickets.length > 0 && (
                <div className="booking-tickets-list">
                  {bk.tickets.map((t) => {
                    const isTicketActive = t.status === 'ACTIVE';
                    const isDeparted = t.tripStatus === 'DEPARTED';
                    return (
                      <div
                        key={t.id}
                        className={`ticket-subrow ${!isTicketActive ? 'cancelled' : ''}`}
                      >
                        <div className="ticket-subrow-main">
                          <span className="ticket-code-chip mono">{t.ticketCode}</span>
                          <span className={`seat-tier-chip ${t.seatType}`}>
                            Ghế {t.seatNumber} ({t.seatType})
                          </span>
                          <span className="ticket-passenger">
                            <User size={13} aria-hidden="true" /> {t.passengerName}
                            {t.passengerIdCard ? ` · ${t.passengerIdCard}` : ''}
                          </span>
                          <span className="mono ticket-subrow-price">
                            {Number(t.price || 0).toLocaleString('vi-VN')} ₫
                          </span>
                          <span className={`badge ${isTicketActive ? 'active' : 'inactive'}`}>
                            {isTicketActive ? 'ACTIVE' : 'CANCELLED'}
                          </span>
                        </div>
                        <div className="ticket-subrow-actions">
                          {bk.status === 'PAID' && isTicketActive && (
                            <>
                              <button
                                type="button"
                                className="btn-secondary btn-compact"
                                onClick={() => setPrintState({ tickets: [t], booking: bk })}
                              >
                                <Printer size={13} aria-hidden="true" /> In vé
                              </button>
                              <button
                                type="button"
                                className="btn-secondary btn-compact"
                                disabled={downloadingId === `ticket-${t.id}`}
                                onClick={() => handleDownloadTicketPdf(t)}
                              >
                                <Download size={13} aria-hidden="true" />
                                {downloadingId === `ticket-${t.id}` ? 'Đang tải...' : 'PDF'}
                              </button>
                            </>
                          )}
                          {canCancel && isTicketActive && !isDeparted && (
                            <button
                              type="button"
                              className="btn-danger btn-compact"
                              disabled={isPayingThis}
                              onClick={() => openCancelTicketDialog(bk, t)}
                            >
                              <XCircle size={13} aria-hidden="true" /> Hủy vé
                            </button>
                          )}
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}

              <div className="booking-actions" style={{ flexWrap: 'wrap', alignItems: 'center', marginTop: '12px' }}>
                {bk.status === 'PAID' && activeTickets.length > 0 && (
                  <>
                    <button
                      type="button"
                      className="btn-secondary"
                      onClick={() => setPrintState({ tickets: activeTickets, booking: bk })}
                    >
                      <Printer size={15} aria-hidden="true" /> In tất cả Boarding Pass
                    </button>
                    <button
                      type="button"
                      className="btn-secondary"
                      disabled={downloadingId === `booking-${bk.id}`}
                      onClick={() => handleDownloadBookingPdf(bk)}
                    >
                      <Download size={15} aria-hidden="true" />
                      {downloadingId === `booking-${bk.id}` ? 'Đang tạo PDF...' : 'Tải PDF cả đơn'}
                    </button>
                  </>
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
                    >
                      <CreditCard size={15} aria-hidden="true" />
                      {isPayingThis ? 'Đang thanh toán...' : 'Thanh toán ngay'}
                    </button>
                    <span className="selected-seat-sub" style={{ display: 'inline-flex', alignItems: 'center', gap: '0.25rem' }}>
                      <ShieldCheck size={13} aria-hidden="true" /> Idempotency-Key
                    </span>
                  </>
                )}

                {canCancel && (
                  <button
                    type="button"
                    className="btn-danger"
                    disabled={isPayingThis}
                    onClick={() => openCancelBookingDialog(bk)}
                  >
                    <XCircle size={15} aria-hidden="true" /> Hủy cả đơn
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
