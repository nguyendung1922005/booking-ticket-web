import { Fragment } from 'react';
import { Bus, Check, Clock, Crown, Lock, Plane, ShieldCheck, X } from 'lucide-react';

function resolveColumnLabels(seats, colCount) {
  const labels = Array.from({ length: colCount }, (_, c) => String(c + 1));
  for (let c = 0; c < colCount; c += 1) {
    const sample = seats.find((s) => s.colIndex === c && s.seatNumber);
    if (!sample) continue;
    const match = sample.seatNumber.match(/([A-Za-z0-9]+)$/);
    const num = sample.seatNumber;
    if (/^\d+[A-Za-z]$/.test(num)) {
      labels[c] = num.slice(-1).toUpperCase();
    } else if (/^[A-Za-z]\d+$/.test(num)) {
      labels[c] = num.slice(1);
    } else if (match) {
      labels[c] = match[1].slice(-1);
    }
  }
  return labels;
}

function resolveRowLabel(rowSeats, rowIdx) {
  const sample = rowSeats.find((s) => s && s.seatNumber);
  if (sample) {
    if (/^\d+[A-Za-z]$/.test(sample.seatNumber)) {
      return sample.seatNumber.replace(/[A-Za-z]+$/, '');
    }
    if (/^[A-Za-z]+\d+$/.test(sample.seatNumber)) {
      return sample.seatNumber.replace(/\d+$/, '');
    }
  }
  return String(rowIdx + 1).padStart(2, '0');
}

function formatCompactPrice(amount) {
  const val = Number(amount || 0);
  if (val <= 0) return '';
  if (val >= 1000) return `+${Math.round(val / 1000)}k`;
  return `+${val}`;
}

export default function SeatMap({
  seats = [],
  selected = [],
  onToggle,
  vehicleType = 'FLIGHT',
  aisleAfterCol: aisleOverride,
  highlightFilter = 'ALL',
  mode = 'booking', // 'booking' | 'admin-config' | 'admin-live'
  basePrice = 0,
}) {
  if (!seats || seats.length === 0) {
    return <div className="empty">Chưa có dữ liệu cấu hình sơ đồ ghế cho phương tiện này.</div>;
  }

  const maxRow = Math.max(...seats.map((s) => s.rowIndex ?? 0));
  const maxCol = Math.max(...seats.map((s) => s.colIndex ?? 0));
  const rowCount = maxRow + 1;
  const colCount = maxCol + 1;

  const aisleAfterCol =
    typeof aisleOverride === 'number'
      ? aisleOverride
      : colCount <= 1
        ? -1
        : colCount === 2
          ? 0
          : colCount === 3
            ? 1
            : Math.floor(colCount / 2) - 1;

  const hasAisle = aisleAfterCol >= 0 && aisleAfterCol < colCount - 1;
  const leftCols = hasAisle ? aisleAfterCol + 1 : colCount;
  const rightCols = hasAisle ? colCount - leftCols : 0;

  const gridTemplateColumns = hasAisle
    ? `28px repeat(${leftCols}, var(--seat-size)) minmax(22px, 34px) repeat(${rightCols}, var(--seat-size))`
    : `28px repeat(${colCount}, var(--seat-size))`;

  const seatGridMap = new Map();
  seats.forEach((s) => {
    seatGridMap.set(`${s.rowIndex ?? 0}-${s.colIndex ?? 0}`, s);
  });

  const colLabels = resolveColumnLabels(seats, colCount);
  const selectedIds = new Set(selected.map((s) => s.id));
  const isFlight = vehicleType === 'FLIGHT';

  const getSeatUiState = (s) => {
    const isSelected = selectedIds.has(s.id);
    if (mode === 'admin-config') {
      return {
        isSelected,
        isUnavailable: false,
        className: `seat-btn ${s.seatType === 'VIP' ? 'vip' : 'available'}${isSelected ? ' selected' : ''}`,
        statusText: s.seatType === 'VIP' ? 'Hạng VIP' : 'Hạng Phổ thông',
      };
    }

    const status = s.status || 'AVAILABLE';
    const isMyHold = status === 'HOLDING' && Boolean(s.heldByCurrentUser);
    const isOtherHold = status === 'HOLDING' && !s.heldByCurrentUser;
    const isBooked = status === 'BOOKED';
    const isUnavailable = mode === 'booking' ? (isBooked || isOtherHold) : false;

    let cls = 'seat-btn';
    let statusText = 'Còn trống';

    if (isBooked) {
      cls += ' booked';
      statusText = 'Đã đặt';
    } else if (isOtherHold) {
      cls += ' other-hold';
      statusText = s.lockedByUserEmail ? `Đang giữ (${s.lockedByUserEmail})` : 'Người khác đang giữ';
    } else if (isMyHold) {
      cls += ' my-hold';
      statusText = 'Bạn đang giữ';
      if (isSelected) cls += ' selected';
    } else {
      cls += s.seatType === 'VIP' ? ' available vip' : ' available';
      if (isSelected) cls += ' selected';
    }

    if (highlightFilter === 'AVAILABLE' && status !== 'AVAILABLE' && !isMyHold) {
      cls += ' dimmed';
    } else if (highlightFilter === 'VIP' && s.seatType !== 'VIP') {
      cls += ' dimmed';
    }

    return { isSelected, isUnavailable, isMyHold, isOtherHold, isBooked, className: cls, statusText };
  };

  // Di chuyển giữa các ghế bằng phím mũi tên, bỏ qua ô trống và lối đi
  const ARROW_DELTAS = {
    ArrowUp: [-1, 0],
    ArrowDown: [1, 0],
    ArrowLeft: [0, -1],
    ArrowRight: [0, 1],
  };
  const handleGridKeyDown = (event) => {
    const delta = ARROW_DELTAS[event.key];
    if (!delta) return;
    const current = event.target.closest?.('button[data-row]');
    if (!current) return;
    event.preventDefault();
    let r = Number(current.dataset.row);
    let c = Number(current.dataset.col);
    while (true) {
      r += delta[0];
      c += delta[1];
      if (r < 0 || c < 0 || r >= rowCount || c >= colCount) return;
      if (seatGridMap.has(`${r}-${c}`)) {
        event.currentTarget
          .querySelector(`button[data-row="${r}"][data-col="${c}"]`)
          ?.focus();
        return;
      }
    }
  };

  return (
    <div
      className="seat-grid-scroll"
      role="region"
      aria-label="Sơ đồ ghế ngồi theo hàng và cột"
      tabIndex={0}
    >
      <div className={`vehicle-shell ${isFlight ? 'flight' : 'bus'}`}>
        <div className="vehicle-front-deck">
          <span className="vehicle-front-badge">
            {isFlight ? <Plane size={16} aria-hidden="true" /> : <Bus size={16} aria-hidden="true" />}
            {isFlight ? 'Khoang lái & Đầu máy bay' : 'Đầu xe & Vị trí tài xế'}
          </span>
          <span className="vehicle-door-tag">
            {isFlight ? 'Cửa lên máy bay' : 'Cửa lên xe'}
          </span>
        </div>

        <div
          className="seat-layout-grid"
          style={{ gridTemplateColumns }}
          onKeyDown={handleGridKeyDown}
        >
          {/* Header Row */}
          <div className="seat-col-header" aria-hidden="true">Hàng</div>
          {Array.from({ length: colCount }, (_, colIdx) => (
            <Fragment key={`col-hdr-${colIdx}`}>
              <div className="seat-col-header" aria-hidden="true">{colLabels[colIdx]}</div>
              {hasAisle && colIdx === aisleAfterCol && (
                <div className="seat-col-header aisle-hdr" aria-hidden="true">Lối đi</div>
              )}
            </Fragment>
          ))}

          {/* Seat Rows */}
          {Array.from({ length: rowCount }, (_, rowIdx) => {
            const rowSeats = Array.from({ length: colCount }, (__, c) =>
              seatGridMap.get(`${rowIdx}-${c}`)
            );
            const rowLabel = resolveRowLabel(rowSeats, rowIdx);

            return (
              <Fragment key={`row-${rowIdx}`}>
                <div className="seat-row-label" aria-hidden="true">
                  {rowLabel}
                </div>

                {rowSeats.map((seat, colIdx) => {
                  const aisleNode =
                    hasAisle && colIdx === aisleAfterCol ? (
                      <div key={`aisle-${rowIdx}-${colIdx}`} className="seat-aisle-cell" aria-hidden="true">
                        <span className="seat-aisle-line" />
                      </div>
                    ) : null;

                  if (!seat) {
                    return (
                      <Fragment key={`empty-${rowIdx}-${colIdx}`}>
                        <div className="seat-empty-slot" aria-hidden="true" />
                        {aisleNode}
                      </Fragment>
                    );
                  }

                  const ui = getSeatUiState(seat);
                  const effectivePrice =
                    seat.finalPrice != null
                      ? Number(seat.finalPrice)
                      : Number(basePrice || 0) + Number(seat.extraPrice || 0);
                  const tierLabel = seat.seatType === 'VIP' ? 'Ghế VIP' : 'Ghế Phổ thông';
                  const ariaLabel =
                    mode === 'admin-config'
                      ? `Ghế ${seat.seatNumber}, ${tierLabel}, phụ thu ${Number(seat.extraPrice || 0).toLocaleString('vi-VN')} đồng`
                      : `Ghế ${seat.seatNumber}, ${tierLabel}, giá ${effectivePrice.toLocaleString('vi-VN')} đồng, ${ui.statusText}`;

                  let icon = null;
                  if (ui.isBooked) icon = <X size={11} aria-hidden="true" />;
                  else if (ui.isOtherHold) icon = <Lock size={11} aria-hidden="true" />;
                  else if (ui.isMyHold) icon = <Clock size={11} aria-hidden="true" />;
                  else if (ui.isSelected) icon = <Check size={11} aria-hidden="true" />;
                  else if (seat.seatType === 'VIP') icon = <Crown size={11} aria-hidden="true" />;

                  const compactExtra = formatCompactPrice(seat.extraPrice);

                  return (
                    <Fragment key={seat.id}>
                      <button
                        type="button"
                        className={ui.className}
                        data-row={rowIdx}
                        data-col={colIdx}
                        aria-pressed={ui.isUnavailable ? undefined : ui.isSelected}
                        aria-disabled={ui.isUnavailable ? 'true' : undefined}
                        aria-label={ariaLabel}
                        title={ariaLabel}
                        onClick={() => {
                          if (ui.isUnavailable) return;
                          onToggle?.(seat);
                        }}
                      >
                        <span className="seat-btn-top">
                          {icon}
                          <span>{seat.seatNumber}</span>
                        </span>
                        <span className="seat-btn-sub">
                          {ui.isBooked
                            ? 'Đã đặt'
                            : ui.isOtherHold
                              ? 'Đang giữ'
                              : ui.isMyHold
                                ? 'Của bạn'
                                : compactExtra || (seat.seatType === 'VIP' ? 'VIP' : 'Thường')}
                        </span>
                      </button>
                      {aisleNode}
                    </Fragment>
                  );
                })}
              </Fragment>
            );
          })}
        </div>

        <div className="vehicle-rear-deck">
          <span>{isFlight ? 'Lối thoát hiểm phía sau' : 'Cuối xe'}</span>
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: '0.25rem' }}>
            <ShieldCheck size={13} aria-hidden="true" /> Khóa ghế an toàn 10 phút
          </span>
        </div>
      </div>
    </div>
  );
}
