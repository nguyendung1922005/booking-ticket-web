import { useEffect, useMemo, useRef, useState } from 'react';
import { AlertTriangle, ArrowLeft, Clock, ShieldCheck } from 'lucide-react';
import { bookingApi, paymentApi } from '../api/bookingApi';
import TripSummaryBar from '../components/TripSummaryBar';
import BookingSteps from '../components/BookingSteps';
import '../styles/seatmap.css';

function formatCountdown(seconds) {
  const safe = Math.max(0, seconds);
  const mins = Math.floor(safe / 60);
  const secs = safe % 60;
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
}

function validatePassengerField(field, value) {
  const trimmed = (value || '').trim();
  if (field === 'passengerName') {
    if (!trimmed) return 'Vui lòng nhập họ và tên hành khách.';
    if (trimmed.length < 2) return 'Họ và tên phải có ít nhất 2 ký tự.';
    return '';
  }
  if (field === 'passengerPhone' && trimmed) {
    if (!/^[0-9+\s()-]{8,15}$/.test(trimmed)) {
      return 'Số điện thoại không hợp lệ (8–15 chữ số, VD: 0912345678).';
    }
  }
  if (field === 'passengerIdCard' && trimmed) {
    if (!/^[A-Za-z0-9]{6,20}$/.test(trimmed)) {
      return 'CCCD/CMND gồm 6–20 ký tự chữ hoặc số.';
    }
  }
  return '';
}

const PAYMENT_METHODS = [
  { value: 'MANUAL', label: 'Thanh toán trực tiếp', desc: 'Xác nhận ngay trong hệ thống, dùng khi chạy thử' },
  { value: 'VNPAY', label: 'VNPay', desc: 'Quét mã QR hoặc thẻ nội địa' },
  { value: 'MOMO', label: 'Ví MoMo', desc: 'Xác nhận trong ứng dụng MoMo' },
];

const formatVnd = (amount) => `${Number(amount || 0).toLocaleString('vi-VN')} ₫`;
const tierLabel = (type) => (type === 'VIP' ? 'VIP' : 'Phổ thông');

export default function BookingPage({
  trip,
  selectedSeats = [],
  initialBooking = null,
  serverClockOffsetMs = 0,
  onBack,
  onDone,
}) {
  const seatItems = useMemo(() => {
    if (selectedSeats && selectedSeats.length > 0) {
      return selectedSeats;
    }
    if (initialBooking?.tickets?.length) {
      return initialBooking.tickets.map((t, idx) => ({
        id: t.id || idx,
        seatNumber: t.seatNumber,
        seatType: t.seatType,
        finalPrice: t.price,
        lockedUntil: initialBooking.expiresAt,
      }));
    }
    return [];
  }, [selectedSeats, initialBooking]);

  const [passengers, setPassengers] = useState(() => {
    if (initialBooking?.tickets?.length) {
      return initialBooking.tickets.map((t) => ({
        tripSeatId: t.id,
        passengerName: t.passengerName || '',
        passengerPhone: t.passengerPhone || '',
        passengerIdCard: t.passengerIdCard || '',
      }));
    }
    return seatItems.map((s) => ({
      tripSeatId: s.id,
      passengerName: '',
      passengerPhone: '',
      passengerIdCard: '',
    }));
  });

  const [paymentMethod, setPaymentMethod] = useState('MANUAL');
  const [loading, setLoading] = useState(false);
  const [cancelling, setCancelling] = useState(false);
  const [error, setError] = useState('');
  const [isConflictError, setIsConflictError] = useState(false);
  const [touched, setTouched] = useState({});
  const [nowMs, setNowMs] = useState(() => Date.now());

  // Giữ cố định Idempotency-Key cho phiên thanh toán này để chống double-submit
  const [idempotencyKey, setIdempotencyKey] = useState(() => crypto.randomUUID());
  const [createdBooking, setCreatedBooking] = useState(initialBooking);
  const createdBookingRef = useRef(initialBooking);
  const inputRefs = useRef({});
  const headingRef = useRef(null);

  useEffect(() => {
    headingRef.current?.focus({ preventScroll: true });
  }, []);

  const earliestExpiry = useMemo(() => {
    if (createdBooking?.expiresAt) return createdBooking.expiresAt;
    return seatItems
      .map((s) => s.lockedUntil)
      .filter(Boolean)
      .sort()[0];
  }, [createdBooking, seatItems]);

  const expiresMs = earliestExpiry ? new Date(earliestExpiry).getTime() : NaN;
  const hasValidExpiry = !Number.isNaN(expiresMs);

  useEffect(() => {
    if (!hasValidExpiry) return undefined;
    const id = window.setInterval(() => {
      setNowMs(Date.now());
    }, 1000);
    return () => window.clearInterval(id);
  }, [hasValidExpiry]);

  const remainingSeconds = hasValidExpiry
    ? Math.max(0, Math.floor((expiresMs - (nowMs + serverClockOffsetMs)) / 1000))
    : null;
  const isHoldExpired = remainingSeconds === 0;

  if (!trip || seatItems.length === 0) {
    return (
      <div className="page seatmap-page">
        <div className="seat-alert-banner conflict" role="alert">
          <div className="seat-alert-content">
            <AlertTriangle size={18} strokeWidth={1.5} aria-hidden="true" />
            <div>
              <div className="seat-alert-title">Chưa có ghế nào được giữ</div>
              <div className="seat-alert-desc">
                Chọn chuyến và giữ ghế trên sơ đồ trước khi nhập thông tin hành khách
              </div>
            </div>
          </div>
          <button type="button" className="btn-banner-outline" onClick={onBack}>
            <ArrowLeft size={16} strokeWidth={1.5} aria-hidden="true" /> Quay lại sơ đồ ghế
          </button>
        </div>
      </div>
    );
  }

  const updatePassenger = (idx, field, value) => {
    setPassengers((prev) => prev.map((p, i) => (i === idx ? { ...p, [field]: value } : p)));
  };

  const markFieldTouched = (key) => {
    setTouched((prev) => (prev[key] ? prev : { ...prev, [key]: true }));
  };

  const getFieldError = (idx, field) => {
    const key = `${idx}-${field}`;
    if (!touched[key]) return '';
    return validatePassengerField(field, passengers[idx]?.[field]);
  };

  const validateAllPassengers = () => {
    const nextTouched = {};
    let firstInvalidKey = null;

    passengers.forEach((p, idx) => {
      ['passengerName', 'passengerPhone', 'passengerIdCard'].forEach((field) => {
        const key = `${idx}-${field}`;
        nextTouched[key] = true;
        const msg = validatePassengerField(field, p[field]);
        if (msg && !firstInvalidKey) {
          firstInvalidKey = key;
        }
      });
    });

    setTouched(nextTouched);
    if (firstInvalidKey) {
      inputRefs.current[firstInvalidKey]?.focus();
      return false;
    }
    return true;
  };

  const handleCancelAndBack = async () => {
    const existing = createdBookingRef.current;
    if (!existing) {
      onBack();
      return;
    }
    setCancelling(true);
    try {
      await bookingApi.cancel(existing.id);
    } catch {
      // Nếu đơn đã hết hạn hoặc đã hủy thì vẫn quay lại sơ đồ ghế để làm mới
    } finally {
      createdBookingRef.current = null;
      setCreatedBooking(null);
      setCancelling(false);
      onBack();
    }
  };

  const submit = async (e) => {
    e.preventDefault();
    if (loading || cancelling || isHoldExpired) return;
    if (!createdBookingRef.current && !validateAllPassengers()) {
      return;
    }

    setLoading(true);
    setError('');
    setIsConflictError(false);

    try {
      let bk = createdBookingRef.current;
      if (!bk) {
        const bookRes = await bookingApi.create({
          tripId: trip.id,
          tripSeatIds: seatItems.map((s) => s.id),
          passengers,
        });
        bk = bookRes.data.data;
        createdBookingRef.current = bk;
        setCreatedBooking(bk);
      }

      const payRes = await paymentApi.pay(
        {
          bookingId: bk.id,
          paymentMethod,
          idempotencyKey,
        },
        idempotencyKey
      );

      const payTx = payRes.data?.data;
      if (payTx?.status === 'FAILED') {
        setError('Giao dịch thanh toán chưa thành công. Mã chống trùng mới đã sẵn sàng để bạn thử lại.');
        setIdempotencyKey(crypto.randomUUID());
        return;
      }

      onDone(bk, payTx);
    } catch (err) {
      const status = err.response?.status;
      const errMsg = err.response?.data?.message;
      if (status === 409) {
        setIsConflictError(true);
        setError(
          errMsg ||
            'Ghế hoặc đơn đặt vé đã hết hạn giữ chỗ (10 phút) hoặc bị giao dịch khác tác động. Vui lòng quay lại sơ đồ ghế.'
        );
      } else {
        setIsConflictError(false);
        setError(
          errMsg ||
            'Thanh toán chưa hoàn tất. Bạn có thể nhấn thử lại an toàn — hệ thống giữ nguyên Idempotency-Key để chống trừ tiền trùng.'
        );
      }
    } finally {
      setLoading(false);
    }
  };

  const total = createdBooking?.totalAmount != null
    ? Number(createdBooking.totalAmount)
    : seatItems.reduce((sum, s) => {
        const price =
          s.finalPrice != null
            ? Number(s.finalPrice)
            : Number(trip.basePrice || 0) + Number(s.extraPrice || 0);
        return sum + price;
      }, 0);

  return (
    <div className="page seatmap-page">
      <div className="seatmap-topbar">
        <div className="seatmap-back-group">
          <button type="button" className="seatmap-back-btn" onClick={onBack} disabled={loading || cancelling}>
            <ArrowLeft size={16} strokeWidth={1.5} aria-hidden="true" />
            Quay lại sơ đồ ghế
          </button>
          <div className="seatmap-title-wrap">
            <h1 id="checkout-heading" ref={headingRef} tabIndex={-1}>
              Hành khách và thanh toán
            </h1>
            <p className="seatmap-subtitle">
              {createdBooking
                ? <>Đơn <span className="mono">{createdBooking.bookingCode}</span> đang chờ thanh toán</>
                : 'Hoàn tất trong thời gian giữ ghế để xác nhận vé'}
            </p>
          </div>
        </div>
        <BookingSteps current={2} />
      </div>

      <TripSummaryBar trip={trip} label="Thông tin chuyến đi đang đặt">
        <span className="trip-stat-pill">
          <span className="mono">{seatItems.length}</span> ghế
          <span className="mono">{seatItems.map((s) => s.seatNumber).join(', ')}</span>
        </span>
      </TripSummaryBar>

      {remainingSeconds !== null && (
        <div
          className={`seat-alert-banner ${isHoldExpired ? 'conflict' : remainingSeconds < 120 ? 'hold-urgent' : 'hold-active'}`}
          role={isHoldExpired ? 'alert' : 'status'}
          aria-live={isHoldExpired ? 'assertive' : 'polite'}
        >
          <div className="seat-alert-content">
            <Clock size={18} strokeWidth={1.5} aria-hidden="true" />
            <div>
              <div className="seat-alert-title">
                {isHoldExpired ? 'Hết thời gian giữ ghế' : 'Ghế đang được giữ cho bạn'}
              </div>
              <div className="seat-alert-desc">
                {isHoldExpired
                  ? 'Ghế đã được trả lại. Quay lại sơ đồ để chọn và giữ ghế mới'
                  : remainingSeconds < 120
                    ? 'Sắp hết thời gian giữ ghế, hãy hoàn tất thanh toán'
                    : <>Ghế <span className="mono">{seatItems.map((s) => s.seatNumber).join(', ')}</span> không ai khác giữ được trong lúc này</>}
              </div>
            </div>
          </div>
          <div className="seat-alert-actions">
            {!isHoldExpired && (
              <span className="countdown-pill mono" aria-label={`Còn ${formatCountdown(remainingSeconds)}`}>
                {formatCountdown(remainingSeconds)}
              </span>
            )}
            {isHoldExpired && (
              <button type="button" className="btn-banner-outline" onClick={onBack}>
                Chọn lại ghế
              </button>
            )}
          </div>
        </div>
      )}

      {error && (
        <div className="seat-alert-banner conflict" role="alert" aria-live="assertive">
          <div className="seat-alert-content">
            <AlertTriangle size={18} strokeWidth={1.5} aria-hidden="true" />
            <div>
              <div className="seat-alert-title">
                {isConflictError ? 'Ghế hoặc đơn không còn hợp lệ' : 'Thanh toán chưa hoàn tất'}
              </div>
              <div className="seat-alert-desc">{error}</div>
            </div>
          </div>
          <div className="seat-alert-actions">
            {createdBooking && !isConflictError && (
              <button type="button" className="btn-banner-outline" onClick={handleCancelAndBack} disabled={cancelling}>
                {cancelling ? 'Đang hủy' : 'Hủy đơn và chọn lại ghế'}
              </button>
            )}
            {(!createdBooking || isConflictError) && (
              <button type="button" className="btn-banner-outline" onClick={onBack}>
                Về sơ đồ ghế
              </button>
            )}
          </div>
        </div>
      )}

      <form className="checkout-workspace" aria-labelledby="checkout-heading" onSubmit={submit} noValidate>
        <div className="checkout-main-col">
          {passengers.map((p, idx) => {
            const seat = seatItems[idx];
            const nameKey = `${idx}-passengerName`;
            const phoneKey = `${idx}-passengerPhone`;
            const cardKey = `${idx}-passengerIdCard`;
            const nameId = `passenger-name-${idx}`;
            const phoneId = `passenger-phone-${idx}`;
            const idCardId = `passenger-idcard-${idx}`;
            const nameErr = getFieldError(idx, 'passengerName');
            const phoneErr = getFieldError(idx, 'passengerPhone');
            const cardErr = getFieldError(idx, 'passengerIdCard');
            const lockedFields = Boolean(createdBooking);

            return (
              <fieldset key={seat?.id || idx} className="checkout-card" disabled={lockedFields || loading}>
                <legend className="checkout-legend">
                  <span>Hành khách <span className="mono">{idx + 1}</span></span>
                  <span className="checkout-legend-seat">
                    Ghế <span className="mono">{seat?.seatNumber}</span> · {tierLabel(seat?.seatType)}
                  </span>
                </legend>

                <div className="checkout-field">
                  <label htmlFor={nameId}>
                    Họ và tên <span className="field-required" aria-hidden="true">*</span>
                  </label>
                  <input
                    ref={(el) => {
                      inputRefs.current[nameKey] = el;
                    }}
                    id={nameId}
                    name={nameId}
                    type="text"
                    required
                    minLength={2}
                    autoComplete="name"
                    enterKeyHint="next"
                    placeholder="Nguyễn Văn A"
                    aria-invalid={nameErr ? 'true' : 'false'}
                    aria-describedby={nameErr ? `${nameId}-hint ${nameId}-err` : `${nameId}-hint`}
                    value={p.passengerName}
                    onBlur={() => markFieldTouched(nameKey)}
                    onChange={(e) => updatePassenger(idx, 'passengerName', e.target.value)}
                  />
                  {nameErr ? (
                    <div id={`${nameId}-err`} className="field-error-text">
                      <AlertTriangle size={16} strokeWidth={1.5} aria-hidden="true" />
                      <span>{nameErr}</span>
                    </div>
                  ) : (
                    <span id={`${nameId}-hint`} className="field-hint">
                      Đúng như trên giấy tờ tùy thân
                    </span>
                  )}
                </div>

                <div className="checkout-field-row">
                  <div className="checkout-field">
                    <label htmlFor={phoneId}>Số điện thoại</label>
                    <input
                      ref={(el) => {
                        inputRefs.current[phoneKey] = el;
                      }}
                      id={phoneId}
                      name={phoneId}
                      type="tel"
                      inputMode="tel"
                      autoComplete="tel"
                      pattern="[0-9+\s()-]{8,15}"
                      enterKeyHint="next"
                      placeholder="0912 345 678"
                      aria-invalid={phoneErr ? 'true' : 'false'}
                      aria-describedby={phoneErr ? `${phoneId}-hint ${phoneId}-err` : `${phoneId}-hint`}
                      value={p.passengerPhone}
                      onBlur={() => markFieldTouched(phoneKey)}
                      onChange={(e) => updatePassenger(idx, 'passengerPhone', e.target.value)}
                    />
                    {phoneErr ? (
                      <div id={`${phoneId}-err`} className="field-error-text">
                        <AlertTriangle size={16} strokeWidth={1.5} aria-hidden="true" />
                        <span>{phoneErr}</span>
                      </div>
                    ) : (
                      <span id={`${phoneId}-hint`} className="field-hint">Không bắt buộc</span>
                    )}
                  </div>

                  <div className="checkout-field">
                    <label htmlFor={idCardId}>CCCD, CMND hoặc hộ chiếu</label>
                    <input
                      ref={(el) => {
                        inputRefs.current[cardKey] = el;
                      }}
                      id={idCardId}
                      name={idCardId}
                      type="text"
                      inputMode="numeric"
                      pattern="[A-Za-z0-9]{6,20}"
                      autoCorrect="off"
                      autoCapitalize="none"
                      spellCheck={false}
                      enterKeyHint="done"
                      aria-invalid={cardErr ? 'true' : 'false'}
                      aria-describedby={cardErr ? `${idCardId}-hint ${idCardId}-err` : `${idCardId}-hint`}
                      value={p.passengerIdCard}
                      onBlur={() => markFieldTouched(cardKey)}
                      onChange={(e) => updatePassenger(idx, 'passengerIdCard', e.target.value)}
                    />
                    {cardErr ? (
                      <div id={`${idCardId}-err`} className="field-error-text">
                        <AlertTriangle size={16} strokeWidth={1.5} aria-hidden="true" />
                        <span>{cardErr}</span>
                      </div>
                    ) : (
                      <span id={`${idCardId}-hint`} className="field-hint">6 đến 20 chữ hoặc số</span>
                    )}
                  </div>
                </div>
              </fieldset>
            );
          })}

          <fieldset className="checkout-card" disabled={loading}>
            <legend className="checkout-legend">Phương thức thanh toán</legend>
            <div className="payment-method-grid">
              {PAYMENT_METHODS.map((m) => {
                const radioId = `pay-method-${m.value}`;
                return (
                  <label
                    key={m.value}
                    htmlFor={radioId}
                    className={`payment-radio-card${paymentMethod === m.value ? ' active' : ''}`}
                  >
                    <input
                      id={radioId}
                      type="radio"
                      name="paymentMethod"
                      value={m.value}
                      checked={paymentMethod === m.value}
                      onChange={() => setPaymentMethod(m.value)}
                    />
                    <div>
                      <div className="payment-radio-title">{m.label}</div>
                      <div className="payment-radio-desc">{m.desc}</div>
                    </div>
                  </label>
                );
              })}
            </div>
          </fieldset>
        </div>

        <aside className="seatmap-summary-panel" aria-label="Tóm tắt thanh toán">
          <div className="summary-heading">
            <h2>Chi tiết thanh toán</h2>
            {createdBooking && <span className="summary-count-pill mono">{createdBooking.bookingCode}</span>}
          </div>

          <ul className="selected-seat-list" aria-label="Danh sách ghế thanh toán">
            {seatItems.map((seat) => {
              const price =
                seat.finalPrice != null
                  ? Number(seat.finalPrice)
                  : Number(trip.basePrice || 0) + Number(seat.extraPrice || 0);
              return (
                <li key={seat.id} className="selected-seat-row">
                  <div className="selected-seat-info">
                    <span className="selected-seat-code">
                      <span className="mono">{seat.seatNumber}</span>
                      <span className={`seat-tier-chip ${seat.seatType}`}>{tierLabel(seat.seatType)}</span>
                    </span>
                  </div>
                  <span className="selected-seat-price mono">{formatVnd(price)}</span>
                </li>
              );
            })}
          </ul>

          <div className="summary-price-breakdown">
            <div className="price-line total">
              <span>Tổng thanh toán</span>
              <span className="total-amount mono">{formatVnd(total)}</span>
            </div>
          </div>

          <button
            type="submit"
            className="btn-seatmap-cta"
            disabled={loading || cancelling || isHoldExpired}
          >
            {loading
              ? 'Đang xử lý thanh toán'
              : isHoldExpired
                ? 'Hết thời gian giữ ghế'
                : <>Thanh toán <span className="mono">{formatVnd(total)}</span></>}
          </button>

          {createdBooking && (
            <button
              type="button"
              className="btn-seatmap-secondary"
              disabled={loading || cancelling}
              onClick={handleCancelAndBack}
            >
              {cancelling ? 'Đang hủy đơn' : 'Hủy đơn và chọn lại ghế'}
            </button>
          )}

          <div className="idempotency-chip" title={idempotencyKey}>
            <ShieldCheck size={16} strokeWidth={1.5} aria-hidden="true" />
            <span>
              Bấm thanh toán nhiều lần cũng chỉ trừ tiền một lần. Mã giao dịch <code>{idempotencyKey.slice(0, 8)}</code>
            </span>
          </div>
        </aside>
      </form>
    </div>
  );
}
