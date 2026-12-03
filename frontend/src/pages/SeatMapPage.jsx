import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertCircle,
  ArrowLeft,
  ArrowRight,
  Check,
  Clock,
  Info,
  Lock,
  LogIn,
  RefreshCw,
  X,
} from 'lucide-react';
import { tripSeatApi } from '../api/tripApi';
import SeatMap from '../components/SeatMap';
import HoldCountdownBanner from '../components/HoldCountdownBanner';
import TripSummaryBar from '../components/TripSummaryBar';
import BookingSteps from '../components/BookingSteps';
import '../styles/seatmap.css';

const STATUS_LABELS = {
  DEPARTED: 'đã khởi hành',
  CANCELLED: 'đã bị hủy',
};

const formatVnd = (amount) => `${Number(amount || 0).toLocaleString('vi-VN')} ₫`;
const tierLabel = (type) => (type === 'VIP' ? 'VIP' : 'Phổ thông');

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

  const vipExtras = seats.filter((s) => s.seatType === 'VIP').map((s) => Number(s.extraPrice || 0));
  const vipExtra = vipExtras.length > 0 ? Math.min(...vipExtras) : 0;

  return (
    <div className="page seatmap-page">
      <div className="seatmap-topbar">
        <div className="seatmap-back-group">
          <button type="button" className="seatmap-back-btn" onClick={onBack}>
            <ArrowLeft size={16} strokeWidth={1.5} aria-hidden="true" />
            Đổi chuyến khác
          </button>
          <div className="seatmap-title-wrap">
            <h1>Chọn chỗ ngồi</h1>
            <p className="seatmap-subtitle">
              Ghế bạn chọn được giữ riêng 10 phút khi chuyển sang bước thanh toán
            </p>
          </div>
        </div>
        <BookingSteps current={1} />
      </div>

      <TripSummaryBar trip={trip} label="Thông tin chuyến đi đã chọn">
        <span className="trip-stat-pill">
          <span className="mono">{availableCount}/{trip.totalSeats || seats.length}</span> ghế trống
        </span>
        {holdingCount > 0 && (
          <span className="trip-stat-pill"><span className="mono">{holdingCount}</span> đang giữ</span>
        )}
        <span className="trip-stat-pill"><span className="mono">{bookedCount}</span> đã đặt</span>
      </TripSummaryBar>

      {!isTripBookable && (
        <div className="seat-alert-banner conflict" role="alert">
          <div className="seat-alert-content">
            <AlertCircle size={18} strokeWidth={1.5} aria-hidden="true" />
            <div>
              <div className="seat-alert-title">Chuyến đi không còn mở bán</div>
              <div className="seat-alert-desc">
                Chuyến này {STATUS_LABELS[trip.status] || trip.status}, sơ đồ dưới đây chỉ để tham khảo
              </div>
            </div>
          </div>
        </div>
      )}

      {seatMapData?.pendingBookingId && (
        <div className="seat-alert-banner info" role="status">
          <div className="seat-alert-content">
            <Info size={18} strokeWidth={1.5} aria-hidden="true" />
            <div>
              <div className="seat-alert-title">
                Bạn có đơn <span className="mono">{seatMapData.pendingBookingCode}</span> đang chờ thanh toán
              </div>
              <div className="seat-alert-desc">
                Thanh toán tiếp đơn này, hoặc bỏ giữ ghế để chọn lại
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
                Thanh toán tiếp <ArrowRight size={16} strokeWidth={1.5} aria-hidden="true" />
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
            <AlertCircle size={18} strokeWidth={1.5} aria-hidden="true" />
            <div>
              <div className="seat-alert-title">Chưa tải được sơ đồ ghế</div>
              <div className="seat-alert-desc">{loadError}</div>
            </div>
          </div>
          <button
            type="button"
            className="btn-banner-outline"
            onClick={() => loadSeatMap({ silent: false })}
          >
            <RefreshCw size={16} strokeWidth={1.5} aria-hidden="true" /> Thử lại
          </button>
        </div>
      )}

      {/* Live region cho trình đọc màn hình khi chọn/bỏ ghế */}
      <div className="visually-hidden" aria-live="polite" aria-atomic="true">
        {liveNotice}
      </div>

      {loading ? (
        <div className="seatmap-loading" role="status">
          <span className="seatmap-loading-shape" aria-hidden="true" />
          <span>Đang tải sơ đồ ghế</span>
        </div>
      ) : (
        <div className="seatmap-workspace">
          <section className="seatmap-cabin-panel" aria-labelledby="cabin-heading">
            <div className="cabin-toolbar">
              <h2 id="cabin-heading" className="cabin-toolbar-title">
                Sơ đồ {isFlight ? 'khoang hành khách' : 'ghế trên xe'}
              </h2>

              <div className="cabin-toolbar-actions">
                <div className="cabin-filter-pills" role="group" aria-label="Lọc hiển thị ghế trên sơ đồ">
                  <button
                    type="button"
                    className="cabin-filter-btn"
                    aria-pressed={highlightFilter === 'ALL'}
                    onClick={() => setHighlightFilter('ALL')}
                  >
                    Tất cả <span className="mono">{seats.length}</span>
                  </button>
                  <button
                    type="button"
                    className="cabin-filter-btn"
                    aria-pressed={highlightFilter === 'AVAILABLE'}
                    onClick={() => setHighlightFilter('AVAILABLE')}
                  >
                    Còn trống <span className="mono">{availableCount}</span>
                  </button>
                  <button
                    type="button"
                    className="cabin-filter-btn"
                    aria-pressed={highlightFilter === 'VIP'}
                    onClick={() => setHighlightFilter('VIP')}
                  >
                    VIP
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
                  <RefreshCw size={16} strokeWidth={1.5} aria-hidden="true" />
                  {refreshing ? 'Đang cập nhật' : 'Làm mới'}
                </button>
              </div>
            </div>

            <div className="seat-legend-grid" aria-label="Chú thích trạng thái ghế">
              <span className="seat-legend-item">
                <span className="legend-swatch standard" aria-hidden="true" />
                Còn trống
              </span>
              <span className="seat-legend-item">
                <span className="legend-swatch vip" aria-hidden="true" />
                VIP{vipExtra > 0 && <span className="mono">+{vipExtra.toLocaleString('vi-VN')} ₫</span>}
              </span>
              <span className="seat-legend-item">
                <span className="legend-swatch selected" aria-hidden="true">
                  <Check size={12} strokeWidth={2} />
                </span>
                Đang chọn
              </span>
              <span className="seat-legend-item">
                <span className="legend-swatch my-hold" aria-hidden="true">
                  <Clock size={12} strokeWidth={2} />
                </span>
                Bạn đang giữ
              </span>
              <span className="seat-legend-item">
                <span className="legend-swatch other-hold" aria-hidden="true">
                  <Lock size={12} strokeWidth={2} />
                </span>
                Người khác giữ
              </span>
              <span className="seat-legend-item">
                <span className="legend-swatch booked" aria-hidden="true" />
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
              <h2 id="seat-summary-heading">Ghế đã chọn</h2>
              <span className="summary-count-pill mono" aria-label={`${selected.length} trên tối đa ${maxSeats} ghế`}>
                {selected.length}/{maxSeats}
              </span>
            </div>

            {isTripBookable && (
              <div className="seat-suggest-box" role="group" aria-labelledby="seat-suggest-heading">
                <div id="seat-suggest-heading" className="seat-suggest-title">
                  Gợi ý ghế ngồi cạnh nhau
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
                    {suggesting ? 'Đang tìm' : 'Gợi ý'}
                  </button>
                </div>
              </div>
            )}

            {selected.length === 0 ? (
              <div className="summary-empty">
                Chọn một ghế còn trống trên sơ đồ để xem giá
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
                          <span className="mono">{seat.seatNumber}</span>
                          <span className={`seat-tier-chip ${seat.seatType}`}>
                            {tierLabel(seat.seatType)}
                          </span>
                        </span>
                        {extra > 0 && (
                          <span className="selected-seat-sub">
                            Gồm phụ thu <span className="mono">{formatVnd(extra)}</span>
                          </span>
                        )}
                      </div>
                      <div className="selected-seat-price-col">
                        <span className="selected-seat-price mono">{formatVnd(finalPrice)}</span>
                        <button
                          type="button"
                          className="seat-remove-btn"
                          aria-label={`Bỏ chọn ghế ${seat.seatNumber}`}
                          onClick={() => removeSelectedSeat(seat.id)}
                        >
                          <X size={16} strokeWidth={1.5} aria-hidden="true" />
                        </button>
                      </div>
                    </li>
                  );
                })}
              </ul>
            )}

            <div className="summary-price-breakdown">
              <div className="price-line">
                <span>Giá vé, <span className="mono">{selected.length}</span> ghế</span>
                <span className="mono">{formatVnd(pricingSummary.baseSubtotal)}</span>
              </div>
              {pricingSummary.vipExtraTotal > 0 && (
                <div className="price-line">
                  <span>Phụ thu VIP</span>
                  <span className="mono">{formatVnd(pricingSummary.vipExtraTotal)}</span>
                </div>
              )}
              <div className="price-line total">
                <span>Tạm tính</span>
                <span className="total-amount mono">{formatVnd(pricingSummary.grandTotal)}</span>
              </div>
            </div>

            <button
              type="button"
              className="btn-seatmap-cta"
              disabled={selected.length === 0 || submitting || !isTripBookable}
              onClick={holdSelectedAndProceed}
            >
              {!user && <LogIn size={16} strokeWidth={1.5} aria-hidden="true" />}
              {submitting
                ? 'Đang giữ ghế'
                : !user
                  ? 'Đăng nhập để giữ ghế'
                  : selected.length > 0
                    ? `Giữ ${selected.length} ghế và tiếp tục`
                    : 'Giữ ghế và tiếp tục'}
            </button>

            {user && myHeldSeats.length > 0 && (
              <button
                type="button"
                className="btn-seatmap-secondary"
                disabled={submitting}
                onClick={handleReleaseAllMyHolds}
              >
                Bỏ giữ <span className="mono">{myHeldSeats.length}</span> ghế đang giữ
              </button>
            )}

            <p className="summary-hold-note">
              {user
                ? 'Khi bấm tiếp tục, ghế được khóa riêng cho bạn trong 10 phút. Người khác không giữ được ghế đó trong lúc này.'
                : 'Bạn có thể xem sơ đồ và giá trước. Đăng nhập để giữ ghế và nhập thông tin hành khách.'}
            </p>
          </aside>
        </div>
      )}

      {selected.length > 0 && (
        <div className="seatmap-mobile-bar" role="region" aria-label="Tóm tắt ghế đã chọn">
          <div className="mobile-bar-summary">
            <span className="mobile-bar-seats">
              {selected.length} ghế: <span className="mono">{selected.map((s) => s.seatNumber).join(', ')}</span>
            </span>
            <span className="mobile-bar-total mono">{formatVnd(pricingSummary.grandTotal)}</span>
          </div>
          <button
            type="button"
            className="mobile-bar-cta"
            disabled={submitting || !isTripBookable}
            onClick={holdSelectedAndProceed}
          >
            {submitting ? 'Đang giữ' : !user ? 'Đăng nhập' : 'Tiếp tục'}
          </button>
        </div>
      )}
    </div>
  );
}
