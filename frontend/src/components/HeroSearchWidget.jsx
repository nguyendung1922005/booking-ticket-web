import { useId } from 'react';
import {
  ArrowLeftRight,
  Bus,
  Calendar,
  Compass,
  MapPin,
  Plane,
  Plus,
  RotateCcw,
  Search,
  X,
  AlertCircle,
} from 'lucide-react';
import { EMPTY_FLIGHT_LEG, FLIGHT_TYPES } from '../flightItinerary';

function preventImeSubmit(event) {
  if (event.key === 'Enter' && (event.nativeEvent?.isComposing || event.keyCode === 229)) {
    event.preventDefault();
  }
}

function SearchRouteFields({ idPrefix, origin, destination, originListId, destListId, onChange, onSwap }) {
  const generatedId = useId();
  const id = idPrefix || generatedId;

  return (
    <div className="hero-form-grid">
      <div className="search-field">
        <label htmlFor={`${id}-origin`}><MapPin size={16} strokeWidth={1.5} aria-hidden="true" /> Điểm khởi hành</label>
        <input
          id={`${id}-origin`}
          name="origin"
          type="text"
          list={originListId}
          className="search-control"
          placeholder="VD: Hà Nội"
          value={origin}
          onChange={(e) => onChange('origin', e.target.value)}
          onKeyDown={preventImeSubmit}
          autoCorrect="off"
          autoCapitalize="none"
          spellCheck={false}
          enterKeyHint="search"
        />
      </div>
      <button type="button" className="swap-route-btn" onClick={onSwap} aria-label="Đổi điểm đi và điểm đến">
        <ArrowLeftRight size={16} strokeWidth={1.5} aria-hidden="true" />
      </button>
      <div className="search-field">
        <label htmlFor={`${id}-destination`}><MapPin size={16} strokeWidth={1.5} aria-hidden="true" /> Điểm đến</label>
        <input
          id={`${id}-destination`}
          name="destination"
          type="text"
          list={destListId}
          className="search-control"
          placeholder="VD: Đà Nẵng"
          value={destination}
          onChange={(e) => onChange('destination', e.target.value)}
          onKeyDown={preventImeSubmit}
          autoCorrect="off"
          autoCapitalize="none"
          spellCheck={false}
          enterKeyHint="search"
        />
      </div>
    </div>
  );
}

function SearchDateField({ id, name, label, value, onChange, errorId }) {
  const generatedId = useId();
  const inputId = id || generatedId;

  return (
    <div className="search-field">
      <label htmlFor={inputId}><Calendar size={16} strokeWidth={1.5} aria-hidden="true" /> {label}</label>
      <input
        id={inputId}
        name={name}
        type="date"
        className={`search-control${errorId ? ' user-invalid-fallback' : ''}`}
        value={value}
        aria-invalid={errorId ? true : undefined}
        aria-describedby={errorId}
        onChange={(e) => onChange(e.target.value)}
      />
    </div>
  );
}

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

  const formatVnd = (amount) => {
    if (amount == null) return '';
    return `${Number(amount).toLocaleString('vi-VN')} ₫`;
  };

  const origins = searchOptions?.origins || [];
  const destinations = searchOptions?.destinations || [];
  const popularRoutes = searchOptions?.popularRoutes || [];
  const isFlight = criteria.vehicleType === 'FLIGHT';
  const isMultiCity = isFlight && criteria.flightType === 'multicity';
  const isRoundTrip = isFlight && criteria.flightType === 'roundtrip';
  const showDateRange = !isFlight || (criteria.flightType === 'oneway' && criteria.flightDateRange);
  const extraLegs = criteria.extraLegs;

  const updateExtraLeg = (index, fields) => {
    onFieldChange('extraLegs', extraLegs.map((leg, current) => current === index ? { ...leg, ...fields } : leg));
  };

  const firstRoute = (
    <SearchRouteFields
      idPrefix="search"
      origin={criteria.origin}
      destination={criteria.destination}
      originListId={originListId}
      destListId={destListId}
      onChange={onFieldChange}
      onSwap={onSwapLocations}
    />
  );

  return (
    <section className="hero-search-banner" aria-labelledby={headingId}>
      <div className="hero-header">
        <div>
          <h1 id={headingId} className="hero-title">
            Vé máy bay và xe khách
          </h1>
          <p className="hero-subtitle">
            So giá theo ngày, chọn chỗ trên sơ đồ ghế và giữ ghế trong lúc thanh toán
          </p>
        </div>
        {hasActiveFilters && (
          <button type="button" className="hero-reset-link" onClick={onResetAll}>
            <RotateCcw size={16} strokeWidth={1.5} aria-hidden="true" />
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
            <Compass size={16} strokeWidth={1.5} aria-hidden="true" />
            Tất cả
          </button>
          <button
            type="button"
            className="mode-tab-btn"
            aria-pressed={criteria.vehicleType === 'FLIGHT'}
            onClick={() => onFieldChange('vehicleType', 'FLIGHT')}
          >
            <Plane size={16} strokeWidth={1.5} aria-hidden="true" />
            Vé máy bay
          </button>
          <button
            type="button"
            className="mode-tab-btn"
            aria-pressed={criteria.vehicleType === 'BUS'}
            onClick={() => onFieldChange('vehicleType', 'BUS')}
          >
            <Bus size={16} strokeWidth={1.5} aria-hidden="true" />
            Xe khách và limousine
          </button>
        </div>

        <search>
          <form onSubmit={onSubmit} aria-labelledby={headingId} aria-describedby={dateError ? dateErrorId : undefined}>
            {isFlight && (
              <fieldset className="flight-type-options">
                <legend>Loại hành trình</legend>
                <div className="flight-type-choices">
                  {Object.entries(FLIGHT_TYPES).map(([value, label]) => (
                    <label key={value}>
                      <input
                        type="radio"
                        name="flightType"
                        value={value}
                        checked={criteria.flightType === value}
                        onChange={() => onFieldChange('flightType', value)}
                      />
                      {label}
                    </label>
                  ))}
                </div>
              </fieldset>
            )}

            <datalist id={originListId}>
              {origins.map((city) => <option key={city} value={city} />)}
            </datalist>
            <datalist id={destListId}>
              {destinations.map((city) => <option key={city} value={city} />)}
            </datalist>

            {isMultiCity ? (
              <div className="multicity-fields">
                <fieldset className="multicity-leg">
                  <legend>Chặng 1</legend>
                  {firstRoute}
                  <SearchDateField
                    id="search-date-from"
                    name="departureDateFrom"
                    label="Ngày bay"
                    value={criteria.departureDateFrom}
                    onChange={(date) => onFieldChange('departureDateFrom', date)}
                  />
                </fieldset>
                {extraLegs.map((leg, index) => (
                  <fieldset key={index} className="multicity-leg">
                    <legend>Chặng {index + 2}</legend>
                    <SearchRouteFields
                      origin={leg.origin}
                      destination={leg.destination}
                      originListId={originListId}
                      destListId={destListId}
                      onChange={(field, value) => updateExtraLeg(index, { [field]: value })}
                      onSwap={() => updateExtraLeg(index, { origin: leg.destination, destination: leg.origin })}
                    />
                    <div className="multicity-leg-footer">
                      <SearchDateField label="Ngày bay" value={leg.date} onChange={(date) => updateExtraLeg(index, { date })} />
                      {extraLegs.length > 1 && (
                        <button
                          type="button"
                          className="btn-secondary"
                          aria-label={`Xóa chặng ${index + 2}`}
                          onClick={() => onFieldChange('extraLegs', extraLegs.filter((_, current) => current !== index))}
                        >
                          <X size={16} strokeWidth={1.5} aria-hidden="true" /> Xóa chặng
                        </button>
                      )}
                    </div>
                  </fieldset>
                ))}
                <button
                  type="button"
                  className="btn-secondary add-flight-leg"
                  onClick={() => onFieldChange('extraLegs', [
                    ...extraLegs,
                    { ...EMPTY_FLIGHT_LEG, origin: extraLegs.at(-1).destination },
                  ])}
                >
                  <Plus size={16} strokeWidth={1.5} aria-hidden="true" /> Thêm chặng bay
                </button>
              </div>
            ) : firstRoute}

            <div className="hero-secondary-grid">
              {!isMultiCity && (
                <SearchDateField
                  id="search-date-from"
                  name="departureDateFrom"
                  label={showDateRange ? 'Khởi hành từ ngày' : 'Ngày đi'}
                  value={criteria.departureDateFrom}
                  onChange={(date) => onFieldChange('departureDateFrom', date)}
                />
              )}
              {showDateRange && (
                <SearchDateField
                  id="search-date-to"
                  name="departureDateTo"
                  label="Đến ngày"
                  value={criteria.departureDateTo}
                  errorId={dateError ? dateErrorId : undefined}
                  onChange={(date) => onFieldChange('departureDateTo', date)}
                />
              )}
              {isRoundTrip && (
                <SearchDateField label="Ngày về" value={criteria.returnDate} onChange={(date) => onFieldChange('returnDate', date)} />
              )}

              <div className="search-field">
                <label htmlFor="search-keyword">
                  <Search size={16} strokeWidth={1.5} aria-hidden="true" />
                  Hãng hoặc mã chuyến
                </label>
                <input
                  id="search-keyword"
                  name="keyword"
                  type="search"
                  className="search-control"
                  placeholder="VD: VN210, Boeing, Hải Vân"
                  value={criteria.keyword}
                  onChange={(e) => onFieldChange('keyword', e.target.value)}
                  onKeyDown={preventImeSubmit}
                  autoCorrect="off"
                  autoCapitalize="none"
                  spellCheck={false}
                  enterKeyHint="search"
                />
              </div>

              <button type="submit" className="btn-tvlk-cta" disabled={loading}>
                <Search size={16} strokeWidth={1.5} aria-hidden="true" />
                {loading ? 'Đang tìm' : isFlight ? 'Tìm chuyến bay' : 'Tìm chuyến đi'}
              </button>
            </div>

            {dateError && (
              <div id={dateErrorId} className="field-error-text hero-date-error" role="alert">
                <AlertCircle size={16} strokeWidth={1.5} aria-hidden="true" /> {dateError}
              </div>
            )}
          </form>
        </search>

        {!isRoundTrip && !isMultiCity && popularRoutes.length > 0 && (
          <div className="popular-routes-bar">
            <span className="popular-routes-label">Tuyến phổ biến</span>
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
                <span className="popular-route-price">từ <span className="mono">{formatVnd(route.minPrice)}</span></span>
              </button>
            ))}
          </div>
        )}
      </div>
    </section>
  );
}
