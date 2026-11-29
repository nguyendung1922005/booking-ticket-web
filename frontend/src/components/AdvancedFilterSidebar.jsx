import { useId } from 'react';
import { ChevronRight, Filter, RotateCcw, SlidersHorizontal } from 'lucide-react';

const TIME_SLOTS = [
  { id: 'EARLY_MORNING', label: 'Sáng sớm', hours: '00:00 – 06:00' },
  { id: 'MORNING', label: 'Buổi sáng', hours: '06:00 – 12:00' },
  { id: 'AFTERNOON', label: 'Buổi chiều', hours: '12:00 – 18:00' },
  { id: 'EVENING', label: 'Buổi tối', hours: '18:00 – 24:00' },
];

export default function AdvancedFilterSidebar({
  draftFilters,
  facets,
  searchOptions,
  activeFilterCount,
  onDraftChange,
  onToggleTimeSlot,
  onPricePreset,
  onApplyFilters,
  onResetFilters,
  mobileOpen,
  priceError,
}) {
  const headingId = useId();
  const priceErrorId = useId();

  const vehicles = (searchOptions?.vehicles || []).filter(
    (v) => !draftFilters.vehicleType || v.type === draftFilters.vehicleType
  );

  return (
    <aside
      className={`filter-sidebar${mobileOpen ? '' : ' collapsed-mobile'}`}
      aria-labelledby={headingId}
    >
      <div className="filter-sidebar-header">
        <h2 id={headingId} className="filter-sidebar-title">
          <SlidersHorizontal size={18} aria-hidden="true" />
          Bộ lọc nâng cao
          {activeFilterCount > 0 && (
            <span className="filter-count-badge">{activeFilterCount}</span>
          )}
        </h2>
        <button type="button" className="filter-reset-btn" onClick={onResetFilters}>
          <RotateCcw size={13} aria-hidden="true" /> Xóa lọc
        </button>
      </div>

      <form onSubmit={onApplyFilters} aria-labelledby={headingId}>
        <details className="filter-accordion-group" open>
          <summary className="filter-summary">
            <ChevronRight size={16} className="filter-summary-chevron" aria-hidden="true" />
            <span>Khung giờ khởi hành</span>
          </summary>
          <fieldset className="filter-fieldset">
            <legend className="visually-hidden">Chọn khung giờ khởi hành</legend>
            <div className="time-slot-grid">
              {TIME_SLOTS.map((slot) => {
                const checked = draftFilters.departureTimeSlots.includes(slot.id);
                const count = facets?.timeSlotCounts?.[slot.id];
                const inputId = `slot-${slot.id}`;
                return (
                  <div key={slot.id} className="time-slot-option">
                    <input
                      id={inputId}
                      type="checkbox"
                      name="departureTimeSlots"
                      value={slot.id}
                      className="visually-hidden"
                      checked={checked}
                      onChange={() => onToggleTimeSlot(slot.id)}
                    />
                    <label htmlFor={inputId} className="time-slot-label">
                      <span className="time-slot-title">
                        <span>{slot.label}</span>
                        {typeof count === 'number' && <span>({count})</span>}
                      </span>
                      <span className="time-slot-hours">{slot.hours}</span>
                    </label>
                  </div>
                );
              })}
            </div>
          </fieldset>
        </details>

        <details className="filter-accordion-group" open>
          <summary className="filter-summary">
            <ChevronRight size={16} className="filter-summary-chevron" aria-hidden="true" />
            <span>Khoảng giá vé (VNĐ)</span>
          </summary>
          <fieldset className="filter-fieldset">
            <legend className="visually-hidden">Lọc theo mức giá</legend>
            <div className="price-inputs-row">
              <div className="search-field">
                <label htmlFor="filter-min-price">Giá từ</label>
                <input
                  id="filter-min-price"
                  type="number"
                  name="minPrice"
                  min={0}
                  step={10000}
                  inputMode="numeric"
                  className={`search-control${priceError ? ' user-invalid-fallback' : ''}`}
                  placeholder="0"
                  value={draftFilters.minPrice}
                  aria-invalid={priceError ? 'true' : 'false'}
                  onChange={(e) => onDraftChange('minPrice', e.target.value)}
                />
              </div>
              <div className="search-field">
                <label htmlFor="filter-max-price">Đến</label>
                <input
                  id="filter-max-price"
                  type="number"
                  name="maxPrice"
                  min={0}
                  step={10000}
                  inputMode="numeric"
                  className={`search-control${priceError ? ' user-invalid-fallback' : ''}`}
                  placeholder="3.000.000"
                  value={draftFilters.maxPrice}
                  aria-invalid={priceError ? 'true' : 'false'}
                  aria-describedby={priceError ? priceErrorId : undefined}
                  onChange={(e) => onDraftChange('maxPrice', e.target.value)}
                />
              </div>
            </div>
            {priceError && (
              <div id={priceErrorId} className="field-error-text" style={{ marginBottom: '0.5rem' }}>
                <span role="img" aria-label="Lỗi">!</span> {priceError}
              </div>
            )}
            <div className="price-presets">
              <button
                type="button"
                className="preset-pill-btn"
                onClick={() => onPricePreset('', '500000')}
              >
                Dưới 500k
              </button>
              <button
                type="button"
                className="preset-pill-btn"
                onClick={() => onPricePreset('500000', '1500000')}
              >
                500k – 1.5tr
              </button>
              <button
                type="button"
                className="preset-pill-btn"
                onClick={() => onPricePreset('1500000', '')}
              >
                Trên 1.5tr
              </button>
            </div>
          </fieldset>
        </details>

        <details className="filter-accordion-group" open>
          <summary className="filter-summary">
            <ChevronRight size={16} className="filter-summary-chevron" aria-hidden="true" />
            <span>Hạng ghế còn trống</span>
          </summary>
          <fieldset className="filter-fieldset">
            <legend className="visually-hidden">Chọn hạng ghế</legend>
            <div className="radio-stack">
              <label className="radio-row">
                <input
                  type="radio"
                  name="seatType"
                  value=""
                  checked={draftFilters.seatType === ''}
                  onChange={() => onDraftChange('seatType', '')}
                />
                <span>Tất cả hạng ghế</span>
              </label>
              <label className="radio-row">
                <input
                  type="radio"
                  name="seatType"
                  value="VIP"
                  checked={draftFilters.seatType === 'VIP'}
                  onChange={() => onDraftChange('seatType', 'VIP')}
                />
                <span>Hạng VIP / Thương gia</span>
              </label>
              <label className="radio-row">
                <input
                  type="radio"
                  name="seatType"
                  value="STANDARD"
                  checked={draftFilters.seatType === 'STANDARD'}
                  onChange={() => onDraftChange('seatType', 'STANDARD')}
                />
                <span>Hạng Phổ thông (Standard)</span>
              </label>
            </div>
          </fieldset>
        </details>

        <details className="filter-accordion-group">
          <summary className="filter-summary">
            <ChevronRight size={16} className="filter-summary-chevron" aria-hidden="true" />
            <span>Thời gian di chuyển tối đa</span>
          </summary>
          <fieldset className="filter-fieldset">
            <legend className="visually-hidden">Thời gian di chuyển tối đa</legend>
            <div className="radio-stack">
              {[
                { value: '', label: 'Bất kỳ thời lượng' },
                { value: '120', label: 'Nhanh (≤ 2 giờ)' },
                { value: '240', label: 'Trung bình (≤ 4 giờ)' },
                { value: '360', label: 'Tối đa 6 giờ' },
              ].map((opt) => (
                <label key={opt.value || 'any'} className="radio-row">
                  <input
                    type="radio"
                    name="maxDurationMinutes"
                    value={opt.value}
                    checked={String(draftFilters.maxDurationMinutes) === opt.value}
                    onChange={() => onDraftChange('maxDurationMinutes', opt.value)}
                  />
                  <span>{opt.label}</span>
                </label>
              ))}
            </div>
          </fieldset>
        </details>

        <details className="filter-accordion-group">
          <summary className="filter-summary">
            <ChevronRight size={16} className="filter-summary-chevron" aria-hidden="true" />
            <span>Phương tiện &amp; Hãng khai thác</span>
          </summary>
          <div className="filter-fieldset search-field">
            <label htmlFor="filter-vehicle-code">Chọn phương tiện cụ thể</label>
            <select
              id="filter-vehicle-code"
              name="vehicleCode"
              className="search-control"
              value={draftFilters.vehicleCode}
              onChange={(e) => onDraftChange('vehicleCode', e.target.value)}
            >
              <option value="">Tất cả hãng / phương tiện</option>
              {vehicles.map((v) => (
                <option key={v.id} value={v.code}>
                  {v.name} ({v.code})
                </option>
              ))}
            </select>
          </div>
        </details>

        <details className="filter-accordion-group">
          <summary className="filter-summary">
            <ChevronRight size={16} className="filter-summary-chevron" aria-hidden="true" />
            <span>Trạng thái chuyến đi</span>
          </summary>
          <fieldset className="filter-fieldset">
            <legend className="visually-hidden">Trạng thái chuyến đi</legend>
            <label className="radio-row">
              <input
                type="checkbox"
                name="includeAllStatuses"
                checked={draftFilters.includeAllStatuses}
                onChange={(e) => onDraftChange('includeAllStatuses', e.target.checked)}
              />
              <span>Hiển thị cả chuyến đã khởi hành / đã hủy</span>
            </label>
          </fieldset>
        </details>

        <button type="submit" className="filter-apply-btn">
          <Filter size={16} aria-hidden="true" />
          Áp dụng bộ lọc
        </button>
      </form>
    </aside>
  );
}
