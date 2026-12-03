import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertCircle,
  ArrowLeft,
  ArrowRight,
  Bus,
  Check,
  Clock,
  Crown,
  Info,
  Lock,
  LogIn,
  Plane,
  RefreshCw,
  Sparkles,
  Trash2,
  X,
} from 'lucide-react';
import { tripSeatApi } from '../api/tripApi';
import SeatMap from '../components/SeatMap';
import HoldCountdownBanner from '../components/HoldCountdownBanner';
import '../styles/seatmap.css';

const timeFormatter = new Intl.DateTimeFormat('vi-VN', {
  hour: '2-digit',
  minute: '2-digit',
});

const dateFormatter = new Intl.DateTimeFormat('vi-VN', {
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
});

export default function SeatMapPage({
  trip: initialTrip,
  user,
  initialSelectedSeatIds = [],
  onSeatsSelected,
  onResumePendingBooking,
  onRequireLogin,
  onBack,
}) {
  const [seatMapData, setSeatMapData] = useState(null);
  const [selected, setSelected] = useState([]);
  const [highlightFilter, setHighlightFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [loadError, setLoadError] = useState('');
  const [actionError, setActionError] = useState('');
  const [conflictState, setConflictState] = useState({ message: '', seatNumbers: [] });
  const [liveNotice, setLiveNotice] = useState('');
  const [serverClockOffsetMs, setServerClockOffsetMs] = useState(0);
  const [lastUpdatedAt, setLastUpdatedAt] = useState(null);
  const [suggestCount, setSuggestCount] = useState(1);
  const [suggestType, setSuggestType] = useState('');
  const [suggesting, setSuggesting] = useState(false);

  const selectedRef = useRef([]);
  useEffect(() => {
    selectedRef.current = selected;
  }, [selected]);

  const tripId = initialTrip?.id;

  const applyLoadedPayload = useCallback((payload, restoreSeatIds = []) => {
    const seatsList = payload?.seats || [];

    // Phát hiện ghế đang chọn vừa bị người khác giữ/đặt trong lúc sơ đồ tự làm mới
    const freshById = new Map(seatsList.map((s) => [s.id, s]));
    const lostSeats = selectedRef.current.filter((s) => {
      const fresh = freshById.get(s.id);
      if (!fresh) return true;
      return fresh.status === 'BOOKED' || (fresh.status === 'HOLDING' && !fresh.heldByCurrentUser);
    });
    if (lostSeats.length > 0) {
      const lostNumbers = lostSeats.map((s) => s.seatNumber);
      setConflictState({
        message: `Ghế ${lostNumbers.join(', ')} vừa được hành khách khác giữ hoặc đặt nên đã bị bỏ khỏi lựa chọn của bạn. Vui lòng chọn ghế khác.`,
        seatNumbers: lostNumbers,
      });
      setLiveNotice(`Ghế ${lostNumbers.join(', ')} không còn trống và đã bị bỏ chọn.`);
    }

    if (payload?.serverTime) {
      const parsedServerMs = new Date(payload.serverTime).getTime();
      if (!Number.isNaN(parsedServerMs)) {
        setServerClockOffsetMs(parsedServerMs - Date.now());
      }
    }

    setSeatMapData(payload);
    setLastUpdatedAt(new Date());

    setSelected((prev) => {
      const prevIds = new Set(prev.map((s) => s.id));
      const restoreSet = new Set(restoreSeatIds);
      return seatsList.filter((s) => {
        if (s.status === 'BOOKED') return false;
        if (s.status === 'HOLDING' && !s.heldByCurrentUser) return false;
        return Boolean(s.heldByCurrentUser) || prevIds.has(s.id) || restoreSet.has(s.id);
      });
    });
  }, []);

  const loadSeatMap = useCallback(
    async ({ silent = false, restoreSeatIds = [] } = {}) => {
      if (!tripId) return;
      if (silent) setRefreshing(true);
      else setLoading(true);

      setLoadError('');
      try {
        const res = await tripSeatApi.getMapByTrip(tripId);
        applyLoadedPayload(res.data?.data, restoreSeatIds);
      } catch (err) {
        setLoadError(
          err.response?.data?.message ||
            'Không thể tải sơ đồ ghế từ máy chủ. Vui lòng kiểm tra kết nối và thử lại.'
        );
      } finally {
        setLoading(false);
        setRefreshing(false);
      }
    },
    [tripId, applyLoadedPayload]
  );

  useEffect(() => {
    if (!tripId) return undefined;
    let active = true;
    const bootstrap = async () => {
      try {
        const res = await tripSeatApi.getMapByTrip(tripId);
        if (!active) return;
        setLoadError('');
        applyLoadedPayload(res.data?.data, initialSelectedSeatIds);
      } catch (err) {
        if (!active) return;
        setLoadError(
          err.response?.data?.message ||
            'Không thể tải sơ đồ ghế từ máy chủ. Vui lòng kiểm tra kết nối và thử lại.'
        );
      } finally {
        if (active) setLoading(false);
      }
    };
    bootstrap();
    return () => {
      active = false;
    };
  }, [tripId, initialSelectedSeatIds, applyLoadedPayload]);

  // Tự động đồng bộ sơ đồ ghế mỗi 20 giây và ngay khi người dùng quay lại tab trình duyệt
  useEffect(() => {
    if (!tripId) return undefined;
    const pollId = window.setInterval(() => {
      // Không gọi API khi tab đang ẩn; sẽ đồng bộ lại ngay khi người dùng quay về tab
      if (!submitting && document.visibilityState === 'visible') {
        loadSeatMap({ silent: true });
      }
    }, 20000);
    const onVisibilityChange = () => {
      if (document.visibilityState === 'visible' && !submitting) {
        loadSeatMap({ silent: true });
      }
    };
    document.addEventListener('visibilitychange', onVisibilityChange);
    return () => {
      window.clearInterval(pollId);
      document.removeEventListener('visibilitychange', onVisibilityChange);
    };
  }, [tripId, submitting, loadSeatMap]);

  const trip = seatMapData?.trip || initialTrip;
  const seats = useMemo(() => seatMapData?.seats || [], [seatMapData]);

  const myHeldSeats = useMemo(
    () => seats.filter((s) => s.status === 'HOLDING' && s.heldByCurrentUser),
    [seats]
  );

  const maxSeats = seatMapData?.maxSeatsPerBooking || 8;

  const toggleSeat = (seat) => {
    const canSelect =
      seat.status === 'AVAILABLE' || (seat.status === 'HOLDING' && seat.heldByCurrentUser);
    if (!canSelect) return;

    setConflictState({ message: '', seatNumbers: [] });
    const exists = selected.some((s) => s.id === seat.id);
    if (!exists && selected.length >= maxSeats) {
      const msg = `Mỗi lần đặt chỉ được chọn tối đa ${maxSeats} ghế. Hãy bỏ bớt ghế trước khi chọn ghế ${seat.seatNumber}.`;
      setActionError(msg);
      setLiveNotice(msg);
      return;
    }

    setActionError('');
    const next = exists ? selected.filter((s) => s.id !== seat.id) : [...selected, seat];
    setSelected(next);
    setLiveNotice(
      exists
        ? `Đã bỏ chọn ghế ${seat.seatNumber}. Đang chọn ${next.length} ghế.`
        : `Đã chọn ghế ${seat.seatNumber} (${seat.seatType === 'VIP' ? 'Hạng VIP' : 'Phổ thông'}).`
    );
  };

  const handleSuggestSeats = async () => {
    if (!tripId) return;
    setSuggesting(true);
    setActionError('');
    setConflictState({ message: '', seatNumbers: [] });
    try {
      const res = await tripSeatApi.suggest(tripId, suggestCount, suggestType || undefined);
      const suggestedIds = new Set((res.data?.data || []).map((s) => s.id));
      // Lấy object ghế từ sơ đồ hiện tại để giữ đồng bộ trạng thái hiển thị
      const suggestedSeats = seats.filter((s) => suggestedIds.has(s.id));
      if (suggestedSeats.length !== suggestedIds.size) {
        await loadSeatMap({ silent: true, restoreSeatIds: [...suggestedIds] });
        setSelected((prev) => prev.filter((s) => suggestedIds.has(s.id)));
      } else {
        setSelected(suggestedSeats);
      }
      setLiveNotice(
        `Đã gợi ý ${suggestedIds.size} ghế: ${(res.data?.data || []).map((s) => s.seatNumber).join(', ')}.`
      );
    } catch (err) {
      setActionError(err.response?.data?.message || 'Không thể gợi ý ghế lúc này, vui lòng thử lại.');
    } finally {
      setSuggesting(false);
    }
  };

  const removeSelectedSeat = (seatId) => {
    const target = selected.find((s) => s.id === seatId);
    setSelected((prev) => prev.filter((s) => s.id !== seatId));
    if (target) {
      setLiveNotice(`Đã bỏ ghế ${target.seatNumber} khỏi danh sách chọn.`);
    }
  };

  const handleReleaseAllMyHolds = async () => {
    if (!user || myHeldSeats.length === 0) return;
    setSubmitting(true);
    setConflictState({ message: '', seatNumbers: [] });
    setActionError('');
    try {
      await tripSeatApi.releaseMyHoldsByTrip(trip.id);
      const heldIdSet = new Set(myHeldSeats.map((s) => s.id));
      setSelected((prev) => prev.filter((s) => !heldIdSet.has(s.id)));
      setLiveNotice('Đã hủy giữ tất cả ghế bạn đang giữ trên chuyến đi này.');
      await loadSeatMap({ silent: true });
    } catch (err) {
      setActionError(err.response?.data?.message || 'Không thể hủy giữ ghế, vui lòng thử lại.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleHoldExpired = useCallback(() => {
    setConflictState({
      message: 'Thời gian giữ ghế 10 phút đã hết. Sơ đồ ghế vừa được làm mới.',
      seatNumbers: [],
    });
    loadSeatMap({ silent: true });
  }, [loadSeatMap]);

  const holdSelectedAndProceed = async () => {
    if (selected.length === 0 || !trip) return;

    if (!user) {
      onRequireLogin?.(
        trip,
        selected.map((s) => s.id)
      );
      return;
    }

    setSubmitting(true);
    setConflictState({ message: '', seatNumbers: [] });
    setActionError('');

    try {
      const selectedIdSet = new Set(selected.map((s) => s.id));
      const deselectedHeldIds = myHeldSeats
        .filter((s) => !selectedIdSet.has(s.id))
        .map((s) => s.id);

      if (deselectedHeldIds.length > 0) {
        await tripSeatApi.release(deselectedHeldIds);
      }

      const res = await tripSeatApi.hold({
        tripId: trip.id,
        tripSeatIds: selected.map((s) => s.id),
      });
      const heldSeats = res.data?.data || selected;
      onSeatsSelected(heldSeats, trip, serverClockOffsetMs);
    } catch (err) {
      const status = err.response?.status;
      const errData = err.response?.data;
      const conflictIds = errData?.data?.conflictingTripSeatIds || [];
      const conflictNumbers = errData?.data?.conflictingSeatNumbers || [];

      if (status === 409) {
        setConflictState({
          message:
            errData?.message ||
            'Một số ghế bạn chọn vừa có hành khách khác đặt hoặc giữ trước. Vui lòng chọn ghế còn trống khác.',
          seatNumbers: conflictNumbers,
        });
        if (conflictIds.length > 0) {
          const conflictSet = new Set(conflictIds);
          setSelected((prev) => prev.filter((s) => !conflictSet.has(s.id)));
        }
        await loadSeatMap({ silent: true });
      } else if (status === 401 || (status === 403 && !errData?.message)) {
        localStorage.removeItem('token');
        localStorage.removeItem('user');
        onRequireLogin?.(
          trip,
          selected.map((s) => s.id),
          errData?.message || 'Phiên đăng nhập đã hết hạn hoặc chưa hợp lệ. Vui lòng đăng nhập lại để giữ ghế.'
        );
      } else {
        setActionError(
          errData?.message ||
            (status ? `Lỗi máy chủ (${status}) khi giữ ghế. Vui lòng thử lại.` : 'Không thể kết nối máy chủ để giữ ghế.')
        );
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleProceedExistingHolds = () => {
    if (myHeldSeats.length === 0) return;
    if (seatMapData?.pendingBookingId && onResumePendingBooking) {
      onResumePendingBooking(seatMapData.pendingBookingId, trip, serverClockOffsetMs);
      return;
    }
    onSeatsSelected(myHeldSeats, trip, serverClockOffsetMs);
  };

  const pricingSummary = useMemo(() => {
    const base = Number(trip?.basePrice || 0);
    let baseSubtotal = 0;
    let vipExtraTotal = 0;
    let grandTotal = 0;

    selected.forEach((s) => {
      const extra = Number(s.extraPrice || 0);
      const finalVal = s.finalPrice != null ? Number(s.finalPrice) : base + extra;
      baseSubtotal += finalVal - extra;
      vipExtraTotal += extra;
      grandTotal += finalVal;
    });

    return { baseSubtotal, vipExtraTotal, grandTotal };
  }, [selected, trip]);

  if (!trip) {
    return (
      <div className="page">
        <div className="empty">Chưa chọn chuyến đi. Vui lòng quay lại trang tìm kiếm.</div>
      </div>
    );
  }

  const isFlight = trip.vehicleType === 'FLIGHT';
  const departureDate = trip.departureTime ? new Date(trip.departureTime) : null;
  const arrivalDate = trip.arrivalTime ? new Date(trip.arrivalTime) : null;
  const isTripBookable = trip.status === 'SCHEDULED';

  const availableCount =
    seatMapData?.availableCount ??
    seats.filter((s) => s.status === 'AVAILABLE').length;
  const holdingCount =
    seatMapData?.holdingCount ??
    seats.filter((s) => s.status === 'HOLDING').length;
  const bookedCount =
    seatMapData?.bookedCount ??
    seats.filter((s) => s.status === 'BOOKED').length;

  return (
    <div className="page seatmap-page">
      <div className="seatmap-topbar">
        <div className="seatmap-back-group">
          <button type="button" className="seatmap-back-btn" onClick={onBack}>
            <ArrowLeft size={16} aria-hidden="true" />
            Đổi chuyến khác
          </button>
          <div className="seatmap-title-wrap">
            <h1>Chọn chỗ ngồi</h1>
            <p className="seatmap-subtitle">
              Nhấn vào ghế còn trống để chọn — ghế được giữ tạm tối đa 10 phút khi thanh toán
            </p>
          </div>
        </div>

        <ol className="booking-steps" aria-label="Tiến trình đặt vé">
          <li className="booking-step done">
            <Check size={14} aria-hidden="true" /> 1. Chọn chuyến
          </li>
          <li className="booking-step current" aria-current="step">
            2. Sơ đồ ghế
          </li>
          <li className="booking-step">3. Hành khách &amp; Thanh toán</li>
        </ol>
      </div>

      <section className="seatmap-trip-banner" aria-label="Thông tin chuyến đi đã chọn">
        <div className="trip-banner-route">
          <div className="trip-banner-cities">
            <span>{trip.origin}</span>
            <ArrowRight size={18} aria-hidden="true" />
            <span>{trip.destination}</span>
          </div>
          <div className="trip-banner-meta">
            <span className="trip-banner-meta-item">
              {isFlight ? <Plane size={15} aria-hidden="true" /> : <Bus size={15} aria-hidden="true" />}
              {trip.vehicleName} ({trip.vehicleCode})
            </span>
            <span className="trip-banner-meta-item">
              <Clock size={15} aria-hidden="true" />
              {departureDate ? `${timeFormatter.format(departureDate)} · ${dateFormatter.format(departureDate)}` : ''}
              {arrivalDate ? ` → ${timeFormatter.format(arrivalDate)}` : ''}
            </span>
          </div>
        </div>

        <div className="trip-banner-stats">
          <span className="trip-stat-pill">
            Còn trống: {availableCount}/{trip.totalSeats || seats.length}
          </span>
          {holdingCount > 0 && (
            <span className="trip-stat-pill">Đang giữ: {holdingCount}</span>
          )}
          <span className="trip-stat-pill">Đã đặt: {bookedCount}</span>
        </div>
      </section>

      {!isTripBookable && (
        <div className="seat-alert-banner conflict" role="alert">
          <div className="seat-alert-content">
            <AlertCircle size={20} aria-hidden="true" />
            <div>
              <div className="seat-alert-title">Chuyến đi không còn mở bán</div>
              <div className="seat-alert-desc">
                Chuyến này đang ở trạng thái {trip.status}, bạn chỉ có thể xem sơ đồ tham khảo.
              </div>
            </div>
          </div>
        </div>
      )}

      {seatMapData?.pendingBookingId && (
        <div className="seat-alert-banner info" role="status">
          <div className="seat-alert-content">
            <Info size={20} aria-hidden="true" style={{ flexShrink: 0, marginTop: '2px' }} />
            <div>
              <div className="seat-alert-title">
                Bạn đang có đơn chờ thanh toán {seatMapData.pendingBookingCode}
              </div>
              <div className="seat-alert-desc">
                Bạn có thể thanh toán tiếp đơn này ngay hoặc nhấn &ldquo;Hủy giữ ghế&rdquo; để giải phóng và chọn lại ghế khác.
              </div>
            </div>
          </div>
          {onResumePendingBooking && (
            <div className="seat-alert-actions">
              <button
                type="button"
                className="btn-banner-outline"
                disabled={submitting}
                onClick={() => onResumePendingBooking(seatMapData.pendingBookingId, trip, serverClockOffsetMs)}
              >
                Thanh toán tiếp <ArrowRight size={14} aria-hidden="true" />
              </button>
            </div>
          )}
        </div>
      )}

      <HoldCountdownBanner
        conflictMessage={conflictState.message}
        conflictSeatNumbers={conflictState.seatNumbers}
        onDismissConflict={() => setConflictState({ message: '', seatNumbers: [] })}
        errorMessage={actionError}
        onDismissError={() => setActionError('')}
        onRefreshMap={() => loadSeatMap({ silent: true })}
        holdExpiresAt={seatMapData?.myHoldExpiresAt}
        serverClockOffsetMs={serverClockOffsetMs}
        myHeldSeats={myHeldSeats}
        onReleaseAllHolds={handleReleaseAllMyHolds}
        onProceedToBooking={
          selected.length === myHeldSeats.length &&
          myHeldSeats.every((h) => selected.some((s) => s.id === h.id))
            ? handleProceedExistingHolds
            : undefined
        }
        onHoldExpired={handleHoldExpired}
        busy={submitting || refreshing}
      />

      {loadError && (
        <div className="seat-alert-banner conflict" role="alert">
          <div className="seat-alert-content">
            <AlertCircle size={20} aria-hidden="true" />
            <div>
              <div className="seat-alert-title">Lỗi tải sơ đồ ghế</div>
              <div className="seat-alert-desc">{loadError}</div>
            </div>
          </div>
          <button
            type="button"
            className="btn-banner-outline"
            onClick={() => loadSeatMap({ silent: false })}
          >
            <RefreshCw size={14} aria-hidden="true" /> Thử lại
          </button>
        </div>
      )}

      {/* Live region cho trình đọc màn hình khi chọn/bỏ ghế */}
      <div className="visually-hidden" aria-live="polite" aria-atomic="true">
        {liveNotice}
      </div>

      {loading ? (
        <div className="loading" style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: '0.75rem' }}>
          <progress aria-label="Đang tải sơ đồ ghế" />
          <span>Đang tải sơ đồ ghế từ máy chủ...</span>
        </div>
      ) : (
        <div className="seatmap-workspace">
          <section className="seatmap-cabin-panel" aria-labelledby="cabin-heading">
            <div className="cabin-toolbar">
              <h2 id="cabin-heading" className="cabin-toolbar-title">
                {isFlight ? <Plane size={18} aria-hidden="true" /> : <Bus size={18} aria-hidden="true" />}
                Sơ đồ {isFlight ? 'khoang hành khách' : 'ghế xe khách'}
              </h2>

              <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.5rem', alignItems: 'center' }}>
                <div className="cabin-filter-pills" role="group" aria-label="Lọc hiển thị ghế trên sơ đồ">
                  <button
                    type="button"
                    className="cabin-filter-btn"
                    aria-pressed={highlightFilter === 'ALL'}
                    onClick={() => setHighlightFilter('ALL')}
                  >
                    Tất cả ({seats.length})
                  </button>
                  <button
                    type="button"
                    className="cabin-filter-btn"
                    aria-pressed={highlightFilter === 'AVAILABLE'}
                    onClick={() => setHighlightFilter('AVAILABLE')}
                  >
                    Còn trống ({availableCount})
                  </button>
                  <button
                    type="button"
                    className="cabin-filter-btn"
                    aria-pressed={highlightFilter === 'VIP'}
                    onClick={() => setHighlightFilter('VIP')}
                  >
                    <Crown size={13} aria-hidden="true" /> Hạng VIP
                  </button>
                </div>

                <button
                  type="button"
                  className="cabin-refresh-btn"
                  onClick={() => loadSeatMap({ silent: true })}
                  disabled={refreshing}
                  title={
                    lastUpdatedAt
                      ? `Cập nhật lúc ${lastUpdatedAt.toLocaleTimeString('vi-VN')}`
                      : 'Làm mới sơ đồ ghế'
                  }
                >
                  <RefreshCw size={14} aria-hidden="true" />
                  {refreshing ? 'Đang cập nhật...' : 'Làm mới'}
                </button>
              </div>
            </div>

            <div className="seat-legend-grid" aria-label="Chú thích trạng thái ghế">
              <span className="seat-legend-item">
                <span className="legend-swatch standard" aria-hidden="true" />
                Phổ thông trống
              </span>
              <span className="seat-legend-item">
                <span className="legend-swatch vip" aria-hidden="true">
                  <Crown size={12} />
                </span>
                Hạng VIP (+phụ thu)
              </span>
              <span className="seat-legend-item">
                <span className="legend-swatch selected" aria-hidden="true">
                  <Check size={12} />
                </span>
                Đang chọn
              </span>
              <span className="seat-legend-item">
                <span className="legend-swatch my-hold" aria-hidden="true">
                  <Clock size={12} />
                </span>
                Bạn đang giữ
              </span>
              <span className="seat-legend-item">
                <span className="legend-swatch other-hold" aria-hidden="true">
                  <Lock size={12} />
                </span>
                Người khác giữ
              </span>
              <span className="seat-legend-item">
                <span className="legend-swatch booked" aria-hidden="true">
                  <X size={12} />
                </span>
                Đã đặt
              </span>
            </div>

            <SeatMap
              seats={seats}
              selected={selected}
              onToggle={isTripBookable ? toggleSeat : undefined}
              vehicleType={trip.vehicleType}
              aisleAfterCol={seatMapData?.aisleAfterCol}
              highlightFilter={highlightFilter}
              mode="booking"
              basePrice={trip.basePrice}
            />
          </section>

          <aside className="seatmap-summary-panel" aria-labelledby="seat-summary-heading">
            <div className="summary-heading">
              <h2 id="seat-summary-heading" style={{ fontSize: '1.0625rem', fontWeight: 800 }}>
                Ghế đã chọn
              </h2>
              <span className="summary-count-pill">
                {selected.length}/{maxSeats} ghế
              </span>
            </div>

            {isTripBookable && (
              <div className="seat-suggest-box" role="group" aria-labelledby="seat-suggest-heading">
                <div id="seat-suggest-heading" className="seat-suggest-title">
                  <Sparkles size={15} aria-hidden="true" /> Gợi ý ghế ngồi cạnh nhau
                </div>
                <div className="seat-suggest-controls">
                  <label className="seat-suggest-field">
                    <span>Số khách</span>
                    <select
                      value={suggestCount}
                      onChange={(e) => setSuggestCount(Number(e.target.value))}
                      disabled={suggesting || submitting}
                    >
                      {Array.from({ length: maxSeats }, (_, i) => i + 1).map((n) => (
                        <option key={n} value={n}>
                          {n}
                        </option>
                      ))}
                    </select>
                  </label>
                  <label className="seat-suggest-field">
                    <span>Hạng ghế</span>
                    <select
                      value={suggestType}
                      onChange={(e) => setSuggestType(e.target.value)}
                      disabled={suggesting || submitting}
                    >
                      <option value="">Bất kỳ</option>
                      <option value="STANDARD">Phổ thông</option>
                      <option value="VIP">VIP</option>
                    </select>
                  </label>
                  <button
                    type="button"
                    className="seat-suggest-btn"
                    onClick={handleSuggestSeats}
                    disabled={suggesting || submitting}
                  >
                    {suggesting ? 'Đang tìm...' : 'Gợi ý'}
                  </button>
                </div>
              </div>
            )}

            {selected.length === 0 ? (
              <div className="summary-empty">
                Chọn ít nhất 1 ghế còn trống trên sơ đồ bên trái để xem chi tiết giá và giữ chỗ.
              </div>
            ) : (
              <ul className="selected-seat-list" aria-label="Danh sách ghế đang chọn">
                {selected.map((seat) => {
                  const finalPrice =
                    seat.finalPrice != null
                      ? Number(seat.finalPrice)
                      : Number(trip.basePrice || 0) + Number(seat.extraPrice || 0);
                  const extra = Number(seat.extraPrice || 0);
                  return (
                    <li key={seat.id} className="selected-seat-row">
                      <div className="selected-seat-info">
                        <span className="selected-seat-code">
                          Ghế {seat.seatNumber}
                          <span className={`seat-tier-chip ${seat.seatType}`}>
                            {seat.seatType}
                          </span>
                        </span>
                        <span className="selected-seat-sub">
                          {extra > 0
                            ? `Giá gốc + phụ thu ${extra.toLocaleString('vi-VN')}₫`
                            : 'Tiêu chuẩn (không phụ thu)'}
                        </span>
                      </div>
                      <div className="selected-seat-price-col">
                        <span className="selected-seat-price">
                          {finalPrice.toLocaleString('vi-VN')}₫
                        </span>
                        <button
                          type="button"
                          className="seat-remove-btn"
                          aria-label={`Bỏ chọn ghế ${seat.seatNumber}`}
                          onClick={() => removeSelectedSeat(seat.id)}
                        >
                          <X size={15} aria-hidden="true" />
                        </button>
                      </div>
                    </li>
                  );
                })}
              </ul>
            )}

            <div className="summary-price-breakdown">
              <div className="price-line">
                <span>Giá vé cơ bản ({selected.length} ghế)</span>
                <span>{pricingSummary.baseSubtotal.toLocaleString('vi-VN')} VNĐ</span>
              </div>
              <div className="price-line">
                <span>Phụ thu hạng VIP</span>
                <span>{pricingSummary.vipExtraTotal.toLocaleString('vi-VN')} VNĐ</span>
              </div>
              <div className="price-line total">
                <span>Tổng tạm tính</span>
                <span className="total-amount">
                  {pricingSummary.grandTotal.toLocaleString('vi-VN')} VNĐ
                </span>
              </div>
            </div>

            <button
              type="button"
              className="btn-seatmap-cta"
              disabled={selected.length === 0 || submitting || !isTripBookable}
              onClick={holdSelectedAndProceed}
            >
              {!user ? <LogIn size={18} aria-hidden="true" /> : <ArrowRight size={18} aria-hidden="true" />}
              {submitting
                ? 'Đang khóa ghế...'
                : !user
                  ? 'Đăng nhập để giữ ghế'
                  : `Giữ ghế & Tiếp tục (${selected.length})`}
            </button>

            {user && myHeldSeats.length > 0 && (
              <button
                type="button"
                className="btn-seatmap-secondary"
                disabled={submitting}
                onClick={handleReleaseAllMyHolds}
              >
                <Trash2 size={15} aria-hidden="true" />
                Hủy giữ tất cả ghế ({myHeldSeats.length})
              </button>
            )}

            <p className="summary-hold-note">
              <Info size={15} aria-hidden="true" style={{ flexShrink: 0, marginTop: '2px' }} />
              <span>
                {user
                  ? 'Khi nhấn Tiếp tục, hệ thống dùng khóa giao dịch (PESSIMISTIC_WRITE) giữ ghế cho bạn trong 10 phút.'
                  : 'Bạn có thể xem trước sơ đồ ghế và giá vé; đăng nhập để khóa ghế và điền thông tin hành khách.'}
              </span>
            </p>
          </aside>
        </div>
      )}

      {selected.length > 0 && (
        <div className="seatmap-mobile-bar" role="region" aria-label="Tóm tắt ghế đã chọn">
          <div className="mobile-bar-summary">
            <span className="mobile-bar-seats">
              {selected.length} ghế: {selected.map((s) => s.seatNumber).join(', ')}
            </span>
            <span className="mobile-bar-total">
              {pricingSummary.grandTotal.toLocaleString('vi-VN')} VNĐ
            </span>
          </div>
          <button
            type="button"
            className="mobile-bar-cta"
            disabled={submitting || !isTripBookable}
            onClick={holdSelectedAndProceed}
          >
            {submitting ? 'Đang giữ...' : !user ? 'Đăng nhập' : 'Tiếp tục'}
          </button>
        </div>
      )}
    </div>
  );
}
