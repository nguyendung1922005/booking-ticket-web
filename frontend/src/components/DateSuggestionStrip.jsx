const weekdayFormatter = new Intl.DateTimeFormat('vi-VN', { weekday: 'short', timeZone: 'UTC' });
const dayFormatter = new Intl.DateTimeFormat('vi-VN', { day: '2-digit', month: '2-digit', timeZone: 'UTC' });

function formatShortPrice(value) {
  const amount = Number(value);
  if (amount >= 1_000_000) {
    return `${(amount / 1_000_000).toLocaleString('vi-VN', { maximumFractionDigits: 2 })}tr`;
  }
  return `${Math.round(amount / 1000).toLocaleString('vi-VN')}K`;
}

/**
 * Lịch giá các ngày lân cận ngày đã chọn: mỗi ô hiển thị số chuyến và giá thấp nhất,
 * ô rẻ nhất được đánh dấu. Bấm vào một ngày để tìm lại theo ngày đó.
 */
export default function DateSuggestionStrip({ dates, onSelectDate, disabled }) {
  if (!dates || dates.length === 0) return null;

  const prices = dates.filter((d) => d.tripCount > 0 && d.minPrice != null).map((d) => Number(d.minPrice));
  const cheapest = prices.length > 0 ? Math.min(...prices) : null;

  return (
    <div className="date-strip" role="group" aria-label="Lịch giá các ngày lân cận">
      {dates.map((d) => {
        const date = new Date(`${d.date}T00:00:00Z`);
        const hasTrips = d.tripCount > 0;
        const isCheapest = hasTrips && cheapest != null && Number(d.minPrice) === cheapest;
        return (
          <button
            key={d.date}
            type="button"
            className={`date-strip-item${isCheapest ? ' is-cheapest' : ''}`}
            aria-pressed={d.selected}
            disabled={disabled || d.selected}
            onClick={() => onSelectDate(d.date)}
            title={hasTrips ? `${d.tripCount} chuyến` : 'Không có chuyến'}
          >
            <span className="date-strip-day">
              {weekdayFormatter.format(date)}, {dayFormatter.format(date)}
            </span>
            <strong className="date-strip-price">
              {hasTrips ? `từ ${formatShortPrice(d.minPrice)}` : 'Hết chuyến'}
            </strong>
            {hasTrips && <span className="date-strip-count">{d.tripCount} chuyến</span>}
          </button>
        );
      })}
    </div>
  );
}
