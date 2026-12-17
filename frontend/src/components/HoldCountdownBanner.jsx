import { useEffect, useRef, useState } from 'react';
import { AlertCircle, AlertTriangle, ArrowRight, Clock, RefreshCw } from 'lucide-react';

function formatCountdown(seconds) {
  const safe = Math.max(0, seconds);
  const mins = Math.floor(safe / 60);
  const secs = safe % 60;
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
}

export default function HoldCountdownBanner({
  conflictMessage,
  conflictSeatNumbers = [],
  onDismissConflict,
  errorMessage,
  onDismissError,
  onRefreshMap,
  holdExpiresAt,
  serverClockOffsetMs = 0,
  myHeldSeats = [],
  onReleaseAllHolds,
  onProceedToBooking,
  onHoldExpired,
  busy = false,
}) {
  const [nowMs, setNowMs] = useState(() => Date.now());
  const expiredNotifiedRef = useRef(false);

  const expiresMs =
    holdExpiresAt && myHeldSeats.length > 0 ? new Date(holdExpiresAt).getTime() : NaN;
  const hasValidExpiry = !Number.isNaN(expiresMs);

  useEffect(() => {
    expiredNotifiedRef.current = false;
    if (!hasValidExpiry) return undefined;

    const timerId = window.setInterval(() => {
      const currentNow = Date.now();
      setNowMs(currentNow);
      const diffSec = Math.max(0, Math.floor((expiresMs - (currentNow + serverClockOffsetMs)) / 1000));
      if (diffSec === 0 && !expiredNotifiedRef.current) {
        expiredNotifiedRef.current = true;
        onHoldExpired?.();
      }
    }, 1000);
    return () => window.clearInterval(timerId);
  }, [hasValidExpiry, expiresMs, serverClockOffsetMs, onHoldExpired]);

  const remainingSeconds = hasValidExpiry
    ? Math.max(0, Math.floor((expiresMs - (nowMs + serverClockOffsetMs)) / 1000))
    : null;

  const hasConflict = Boolean(conflictMessage);
  const hasError = Boolean(errorMessage);
  const hasActiveHold = myHeldSeats.length > 0 && remainingSeconds !== null && remainingSeconds > 0;

  if (!hasConflict && !hasError && !hasActiveHold) {
    return null;
  }

  const isUrgent = hasActiveHold && remainingSeconds < 120;

  return (
    <div className="hold-banner-stack">
      {hasConflict && (
        <div className="seat-alert-banner conflict" role="alert" aria-live="assertive">
          <div className="seat-alert-content">
            <AlertTriangle size={18} strokeWidth={1.5} aria-hidden="true" />
            <div>
              <div className="seat-alert-title">
                {conflictSeatNumbers.length > 0
                  ? <>Ghế <span className="mono">{conflictSeatNumbers.join(', ')}</span> không còn trống</>
                  : 'Sơ đồ ghế vừa thay đổi'}
              </div>
              <div className="seat-alert-desc">{conflictMessage}</div>
            </div>
          </div>
          <div className="seat-alert-actions">
            <button
              type="button"
              className="btn-banner-outline"
              onClick={onRefreshMap}
              disabled={busy}
            >
              <RefreshCw size={16} strokeWidth={1.5} aria-hidden="true" />
              Làm mới sơ đồ
            </button>
            {onDismissConflict && (
              <button
                type="button"
                className="btn-banner-outline"
                onClick={onDismissConflict}
              >
                Đóng
              </button>
            )}
          </div>
        </div>
      )}

      {hasError && (
        <div className="seat-alert-banner conflict" role="alert" aria-live="assertive">
          <div className="seat-alert-content">
            <AlertCircle size={18} strokeWidth={1.5} aria-hidden="true" />
            <div>
              <div className="seat-alert-title">Chưa thực hiện được thao tác với ghế</div>
              <div className="seat-alert-desc">{errorMessage}</div>
            </div>
          </div>
          <div className="seat-alert-actions">
            <button
              type="button"
              className="btn-banner-outline"
              onClick={onRefreshMap}
              disabled={busy}
            >
              <RefreshCw size={16} strokeWidth={1.5} aria-hidden="true" />
              Làm mới sơ đồ
            </button>
            {onDismissError && (
              <button
                type="button"
                className="btn-banner-outline"
                onClick={onDismissError}
              >
                Đóng
              </button>
            )}
          </div>
        </div>
      )}

      {hasActiveHold && (
        <div
          className={`seat-alert-banner ${isUrgent ? 'hold-urgent' : 'hold-active'}`}
          role="status"
          aria-live="polite"
        >
          <div className="seat-alert-content">
            <Clock size={18} strokeWidth={1.5} aria-hidden="true" />
            <div>
              <div className="seat-alert-title">
                Bạn đang giữ {myHeldSeats.length} ghế <span className="mono">{myHeldSeats.map((s) => s.seatNumber).join(', ')}</span>
              </div>
              <div className="seat-alert-desc">
                {isUrgent
                  ? 'Thời gian giữ ghế sắp hết, hãy hoàn tất thông tin hành khách để không mất chỗ'
                  : 'Ghế được khóa riêng cho bạn. Bạn có thể đổi ghế hoặc tiếp tục thanh toán'}
              </div>
            </div>
          </div>

          <div className="seat-alert-actions">
            <span className="countdown-pill mono" aria-label={`Thời gian giữ ghế còn ${formatCountdown(remainingSeconds)}`}>
              {formatCountdown(remainingSeconds)}
            </span>
            <button
              type="button"
              className="btn-banner-outline"
              onClick={onReleaseAllHolds}
              disabled={busy}
            >
              Bỏ giữ ghế
            </button>
            {onProceedToBooking && (
              <button
                type="button"
                className="btn-banner-outline"
                onClick={onProceedToBooking}
                disabled={busy}
              >
                Tiếp tục đặt vé
                <ArrowRight size={16} strokeWidth={1.5} aria-hidden="true" />
              </button>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
