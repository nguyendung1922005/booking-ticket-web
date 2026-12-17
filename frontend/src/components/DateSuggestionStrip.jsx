const weekdayFormatter = new Intl.DateTimeFormat('vi-VN', { weekday: 'short', timeZone: 'UTC' });
const dayFormatter = new Intl.DateTimeFormat('vi-VN', { day: '2-digit', month: '2-digit', timeZone: 'UTC' });

const formatVnd = (value) => `${Number(value).toLocaleString('vi-VN')} ₫`;

/**
 * Lịch giá các ngày lân cận ngày đã chọn: mỗi ô có một cột cao theo giá thấp nhất trong ngày,
 * chỉ ngày rẻ nhất mang màu nhấn. Bấm vào một ngày để tìm lại theo ngày đó.
 */
export default function DateSuggestionStrip({ dates, onSelectDate, disabled }) {
  if (!dates || dates.length === 0) return null;

  const prices = dates.filter((d) => d.tripCount > 0 && d.minPrice != null).map((d) => Number(d.minPrice));
  const cheapest = prices.length > 0 ? Math.min(...prices) : null;
  const dearest = prices.length > 0 ? Math.max(...prices) : null;

  // Cột thấp nhất 28%, cao nhất 100%, để chênh lệch nhỏ vẫn đọc được.
  const barHeight = (price) => {
    if (dearest === cheapest) return 64;
    return Math.round(28 + ((price - cheapest) / (dearest - cheapest)) * 72);
  };

  return (
    <div className="date-strip" role="group" aria-label="Lịch giá các ngày lân cận">
      {dates.map((d) => {
        const date = new Date(`${d.date}T00:00:00Z`);
        const hasTrips = d.tripCount > 0 && d.minPrice != null;
        const isCheapest = hasTrips && Number(d.minPrice) === cheapest;
        return (
          <button
            key={d.date}
            type="button"
            className={`date-strip-item${isCheapest ? ' is-cheapest' : ''}${hasTrips ? '' : ' is-empty'}`}
            aria-pressed={d.selected}
            disabled={disabled || d.selected}
            onClick={() => onSelectDate(d.date)}
            title={hasTrips ? `${d.tripCount} chuyến` : 'Không có chuyến'}
          >
            <span className="date-strip-day">
              {weekdayFormatter.format(date)} <span className="mono">{dayFormatter.format(date)}</span>
            </span>
            <span className="date-strip-bar" aria-hidden="true">
              <span style={{ blockSize: hasTrips ? `${barHeight(Number(d.minPrice))}%` : '0%' }} />
            </span>
            <span className="date-strip-price mono">
              {hasTrips ? formatVnd(d.minPrice) : 'Hết chuyến'}
            </span>
            <span className="date-strip-count">
              {hasTrips ? (isCheapest ? 'Rẻ nhất' : `${d.tripCount} chuyến`) : ' '}
            </span>
          </button>
        );
      })}
    </div>
  );
}
