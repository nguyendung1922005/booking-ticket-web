import { useEffect, useRef, useState } from 'react';
import { AlertCircle, AlertTriangle, ArrowRight, Clock, RefreshCw, Trash2 } from 'lucide-react';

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
            <AlertTriangle size={20} aria-hidden="true" style={{ flexShrink: 0, marginTop: '2px' }} />
            <div>
              <div className="seat-alert-title">
                Xung đột giữ ghế (409 Conflict)
                {conflictSeatNumbers.length > 0 ? ` — Ghế ${conflictSeatNumbers.join(', ')}` : ''}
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
              <RefreshCw size={14} aria-hidden="true" />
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
            <AlertCircle size={20} aria-hidden="true" style={{ flexShrink: 0, marginTop: '2px' }} />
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
              <RefreshCw size={14} aria-hidden="true" />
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
            <Clock size={20} aria-hidden="true" style={{ flexShrink: 0, marginTop: '2px' }} />
            <div>
              <div className="seat-alert-title">
                Bạn đang giữ {myHeldSeats.length} ghế: {myHeldSeats.map((s) => s.seatNumber).join(', ')}
              </div>
              <div className="seat-alert-desc">
                {isUrgent
                  ? 'Thời gian giữ ghế sắp hết! Hãy hoàn tất thông tin hành khách ngay để không mất chỗ.'
                  : 'Hệ thống đã khóa tạm ghế riêng cho bạn trong 10 phút. Bạn có thể điều chỉnh hoặc tiếp tục thanh toán.'}
              </div>
            </div>
          </div>

          <div className="seat-alert-actions">
            <span className="countdown-pill" aria-label={`Thời gian giữ ghế còn ${formatCountdown(remainingSeconds)}`}>
              <Clock size={15} aria-hidden="true" />
              {formatCountdown(remainingSeconds)}
            </span>
            <button
              type="button"
              className="btn-banner-outline"
              onClick={onReleaseAllHolds}
              disabled={busy}
            >
              <Trash2 size={14} aria-hidden="true" />
              Hủy giữ ghế
            </button>
            {onProceedToBooking && (
              <button
                type="button"
                className="btn-banner-outline"
                onClick={onProceedToBooking}
                disabled={busy}
              >
                Tiếp tục đặt vé
                <ArrowRight size={14} aria-hidden="true" />
              </button>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
