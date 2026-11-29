import { useId } from 'react';
import {
  ArrowLeftRight,
  Bus,
  Calendar,
  Compass,
  MapPin,
  Plane,
  RotateCcw,
  Search,
  Sparkles,
} from 'lucide-react';

export default function HeroSearchWidget({
  criteria,
  onFieldChange,
  onSwapLocations,
  onSubmit,
  onSelectPopularRoute,
  onResetAll,
  searchOptions,
  loading,
  dateError,
  hasActiveFilters,
}) {
  const headingId = useId();
  const originListId = useId();
  const destListId = useId();
  const dateErrorId = useId();

  const handleImeSafeKeyDown = (event) => {
    if (event.key !== 'Enter') return;
    if (event.nativeEvent?.isComposing || event.keyCode === 229) {
      event.preventDefault();
    }
  };

  const formatVnd = (amount) => {
    if (amount == null) return '';
    return `${Number(amount).toLocaleString('vi-VN')} ₫`;
  };

  const origins = searchOptions?.origins || [];
  const destinations = searchOptions?.destinations || [];
  const popularRoutes = searchOptions?.popularRoutes || [];

  return (
    <section className="hero-search-banner" aria-labelledby={headingId}>
      <div className="hero-header">
        <div>
          <h1 id={headingId} className="hero-title">
            Tìm kiếm chuyến đi
          </h1>
        </div>
        {hasActiveFilters && (
          <button type="button" className="hero-reset-link" onClick={onResetAll}>
            <RotateCcw size={16} aria-hidden="true" />
            Đặt lại tìm kiếm
          </button>
        )}
      </div>

      <div className="hero-search-card">
        <div className="mode-tabs" role="group" aria-label="Chọn loại phương tiện">
          <button
            type="button"
            className="mode-tab-btn"
            aria-pressed={criteria.vehicleType === ''}
            onClick={() => onFieldChange('vehicleType', '')}
          >
            <Compass size={18} aria-hidden="true" />
            Tất cả phương tiện
          </button>
          <button
            type="button"
            className="mode-tab-btn"
            aria-pressed={criteria.vehicleType === 'FLIGHT'}
            onClick={() => onFieldChange('vehicleType', 'FLIGHT')}
          >
            <Plane size={18} aria-hidden="true" />
            Vé máy bay
          </button>
          <button
            type="button"
            className="mode-tab-btn"
            aria-pressed={criteria.vehicleType === 'BUS'}
            onClick={() => onFieldChange('vehicleType', 'BUS')}
          >
            <Bus size={18} aria-hidden="true" />
            Xe khách &amp; Limousine
          </button>
        </div>

        <search>
          <form onSubmit={onSubmit} aria-labelledby={headingId}>
            <div className="hero-form-grid">
              <div className="search-field">
                <label htmlFor="search-origin">
                  <MapPin size={15} aria-hidden="true" />
                  Điểm khởi hành
                </label>
                <input
                  id="search-origin"
                  name="origin"
                  type="text"
                  list={originListId}
                  className="search-control"
                  placeholder="VD: Hà Nội, Ha Noi, TP. Hồ Chí Minh..."
                  value={criteria.origin}
                  onChange={(e) => onFieldChange('origin', e.target.value)}
                  onKeyDown={handleImeSafeKeyDown}
                  autoCorrect="off"
                  autoCapitalize="none"
                  spellCheck={false}
                  enterKeyHint="search"
                />
                <datalist id={originListId}>
                  {origins.map((city) => (
                    <option key={city} value={city} />
                  ))}
                </datalist>
              </div>

              <button
                type="button"
                className="swap-route-btn"
                onClick={onSwapLocations}
                aria-label="Đổi điểm đi và điểm đến"
              >
                <ArrowLeftRight size={18} aria-hidden="true" />
              </button>

              <div className="search-field">
                <label htmlFor="search-destination">
                  <MapPin size={15} aria-hidden="true" />
                  Điểm đến
                </label>
                <input
                  id="search-destination"
                  name="destination"
                  type="text"
                  list={destListId}
                  className="search-control"
                  placeholder="VD: Đà Nẵng, Da Nang, Đà Lạt..."
                  value={criteria.destination}
                  onChange={(e) => onFieldChange('destination', e.target.value)}
                  onKeyDown={handleImeSafeKeyDown}
                  autoCorrect="off"
                  autoCapitalize="none"
                  spellCheck={false}
                  enterKeyHint="search"
                />
                <datalist id={destListId}>
                  {destinations.map((city) => (
                    <option key={city} value={city} />
                  ))}
                </datalist>
              </div>
            </div>

            <div className="hero-secondary-grid">
              <div className="search-field">
                <label htmlFor="search-date-from">
                  <Calendar size={15} aria-hidden="true" />
                  Khởi hành từ ngày
                </label>
                <input
                  id="search-date-from"
                  name="departureDateFrom"
                  type="date"
                  className="search-control"
                  value={criteria.departureDateFrom}
                  onChange={(e) => onFieldChange('departureDateFrom', e.target.value)}
                />
              </div>

              <div className="search-field">
                <label htmlFor="search-date-to">
                  <Calendar size={15} aria-hidden="true" />
                  Đến ngày
                </label>
                <input
                  id="search-date-to"
                  name="departureDateTo"
                  type="date"
                  className={`search-control${dateError ? ' user-invalid-fallback' : ''}`}
                  value={criteria.departureDateTo}
                  aria-invalid={dateError ? 'true' : 'false'}
                  aria-describedby={dateError ? dateErrorId : undefined}
                  onChange={(e) => onFieldChange('departureDateTo', e.target.value)}
                />
              </div>

              <div className="search-field">
                <label htmlFor="search-keyword">
                  <Search size={15} aria-hidden="true" />
                  Hãng / Mã chuyến
                </label>
                <input
                  id="search-keyword"
                  name="keyword"
                  type="search"
                  className="search-control"
                  placeholder="VD: VN210, Boeing, Hải Vân"
                  value={criteria.keyword}
                  onChange={(e) => onFieldChange('keyword', e.target.value)}
                  onKeyDown={handleImeSafeKeyDown}
                  autoCorrect="off"
                  autoCapitalize="none"
                  spellCheck={false}
                  enterKeyHint="search"
                />
              </div>

              <button type="submit" className="btn-tvlk-cta" disabled={loading}>
                <Search size={18} aria-hidden="true" />
                {loading ? 'Đang tìm...' : 'Tìm chuyến đi'}
              </button>
            </div>

            {dateError && (
              <div id={dateErrorId} className="field-error-text hero-date-error">
                <span role="img" aria-label="Lỗi">!</span> {dateError}
              </div>
            )}
          </form>
        </search>

        {popularRoutes.length > 0 && (
          <div className="popular-routes-bar">
            <span className="popular-routes-label">
              <Sparkles size={14} aria-hidden="true" />
              Tuyến phổ biến:
            </span>
            {popularRoutes.slice(0, 5).map((route) => (
              <button
                key={`${route.origin}-${route.destination}`}
                type="button"
                className="popular-route-chip"
                onClick={() => onSelectPopularRoute(route)}
              >
                <span>
                  {route.origin} → {route.destination}
                </span>
                <span className="popular-route-price">từ {formatVnd(route.minPrice)}</span>
              </button>
            ))}
          </div>
        )}
      </div>
    </section>
  );
}
