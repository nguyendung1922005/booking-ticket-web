import { useEffect, useMemo, useState } from 'react';
import { AlertCircle, RefreshCw, SlidersHorizontal, X } from 'lucide-react';
import { tripApi } from '../api/tripApi';
import HeroSearchWidget from '../components/HeroSearchWidget';
import AdvancedFilterSidebar from '../components/AdvancedFilterSidebar';
import TripCard from '../components/TripCard';
import DateSuggestionStrip from '../components/DateSuggestionStrip';
import {
  EMPTY_FLIGHT_LEG,
  FLIGHT_TYPES,
  getFlightLegs,
  getLegLabel,
  readFlightItinerary,
  validateFlightItinerary,
} from '../flightItinerary';
import '../styles/search.css';

const DEFAULT_CRITERIA = {
  origin: '',
  destination: '',
  departureDateFrom: '',
  departureDateTo: '',
  vehicleType: '',
  flightType: 'oneway',
  flightDateRange: false,
  returnDate: '',
  extraLegs: [EMPTY_FLIGHT_LEG],
  activeLeg: 0,
  minPrice: '',
  maxPrice: '',
  departureTimeSlots: [],
  seatType: '',
  maxDurationMinutes: '',
  keyword: '',
  vehicleCode: '',
  includeAllStatuses: false,
  sortBy: 'departureTime',
  sortDir: 'asc',
  page: 0,
  size: 8,
};

const EMPTY_PAGE = { content: [], page: 0, totalElements: 0, totalPages: 0, facets: null, nearbyDates: [] };

/** Đổi ngày khởi hành của tiêu chí hiện tại (hoặc của chặng bay đang xem) sang `date`. */
function withSearchDate(criteria, date) {
  const next = { ...criteria, page: 0 };
  if (getFlightLegs(criteria).length > 0) {
    if (criteria.activeLeg === 0) next.departureDateFrom = date;
    else if (criteria.flightType === 'roundtrip') next.returnDate = date;
    else {
      next.extraLegs = criteria.extraLegs.map((leg, idx) =>
        idx === criteria.activeLeg - 1 ? { ...leg, date } : leg
      );
    }
    return next;
  }
  next.departureDateFrom = date;
  next.departureDateTo = criteria.vehicleType === 'FLIGHT' && !criteria.flightDateRange ? '' : date;
  return next;
}

const legDateFormatter = new Intl.DateTimeFormat('vi-VN', { dateStyle: 'short', timeZone: 'UTC' });

const TIME_SLOT_LABELS = {
  EARLY_MORNING: 'Sáng sớm (00-06h)',
  MORNING: 'Buổi sáng (06-12h)',
  AFTERNOON: 'Buổi chiều (12-18h)',
  EVENING: 'Buổi tối (18-24h)',
};

function readInitialCriteriaFromUrl() {
  const params = new URLSearchParams(window.location.search);
  const slots = params
    .getAll('slot')
    .map((s) => s.trim())
    .filter(Boolean);
  const legacySingleDate = params.get('departureDate') || '';
  const vehicleType = params.get('vehicleType') || '';

  return {
    ...DEFAULT_CRITERIA,
    origin: params.get('origin') || '',
    destination: params.get('destination') || '',
    departureDateFrom: params.get('from') || legacySingleDate,
    departureDateTo: params.get('to') || (vehicleType === 'FLIGHT' ? '' : legacySingleDate),
    vehicleType,
    ...readFlightItinerary(params, vehicleType),
    flightDateRange: vehicleType === 'FLIGHT' && !params.has('flightType') && (params.has('from') || params.has('to')),
    minPrice: params.get('minPrice') || '',
    maxPrice: params.get('maxPrice') || '',
    departureTimeSlots: slots,
    seatType: params.get('seatType') || '',
    maxDurationMinutes: params.get('maxDuration') || '',
    keyword: params.get('keyword') || '',
    vehicleCode: params.get('vehicleCode') || '',
    includeAllStatuses: params.get('allStatuses') === 'true',
    sortBy: params.get('sortBy') || 'departureTime',
    sortDir: params.get('sortDir') || 'asc',
    page: Math.max(0, Number.parseInt(params.get('page') || '0', 10) || 0),
    size: [8, 12, 20].includes(Number.parseInt(params.get('size') || '8', 10))
      ? Number.parseInt(params.get('size') || '8', 10)
      : 8,
  };
}

function syncUrlWithCriteria(criteria) {
  const params = new URLSearchParams();
  if (criteria.origin.trim()) params.set('origin', criteria.origin.trim());
  if (criteria.destination.trim()) params.set('destination', criteria.destination.trim());
  if (criteria.vehicleType === 'FLIGHT' && criteria.flightType === 'oneway' && !criteria.flightDateRange) {
    if (criteria.departureDateFrom) params.set('departureDate', criteria.departureDateFrom);
  } else {
    if (criteria.departureDateFrom) params.set('from', criteria.departureDateFrom);
    if (criteria.departureDateTo) params.set('to', criteria.departureDateTo);
  }
  if (criteria.vehicleType) params.set('vehicleType', criteria.vehicleType);
  if (getFlightLegs(criteria).length > 0) {
    params.set('flightType', criteria.flightType);
    if (criteria.flightType === 'roundtrip') params.set('returnDate', criteria.returnDate);
    if (criteria.flightType === 'multicity') {
      criteria.extraLegs.forEach(({ origin, destination, date }) => {
        params.append('leg', [origin.trim(), destination.trim(), date].join('\n'));
      });
    }
    if (criteria.activeLeg > 0) params.set('activeLeg', String(criteria.activeLeg));
  }
  if (criteria.minPrice) params.set('minPrice', criteria.minPrice);
  if (criteria.maxPrice) params.set('maxPrice', criteria.maxPrice);
  criteria.departureTimeSlots.forEach((slot) => params.append('slot', slot));
  if (criteria.seatType) params.set('seatType', criteria.seatType);
  if (criteria.maxDurationMinutes) params.set('maxDuration', criteria.maxDurationMinutes);
  if (criteria.keyword.trim()) params.set('keyword', criteria.keyword.trim());
  if (criteria.vehicleCode) params.set('vehicleCode', criteria.vehicleCode);
  if (criteria.includeAllStatuses) params.set('allStatuses', 'true');
  if (criteria.sortBy !== 'departureTime') params.set('sortBy', criteria.sortBy);
  if (criteria.sortDir !== 'asc') params.set('sortDir', criteria.sortDir);
  if (criteria.page > 0) params.set('page', String(criteria.page));
  if (criteria.size !== 8) params.set('size', String(criteria.size));

  const query = params.toString();
  const nextUrl = query ? `${window.location.pathname}?${query}` : window.location.pathname;
  window.history.replaceState(null, '', nextUrl);
}

function toApiPayload(criteria) {
  const leg = getFlightLegs(criteria)[criteria.activeLeg];
  const singleFlightDate = criteria.vehicleType === 'FLIGHT' && !criteria.flightDateRange
    ? criteria.departureDateFrom
    : '';
  return {
    origin: (leg?.origin ?? criteria.origin).trim() || null,
    destination: (leg?.destination ?? criteria.destination).trim() || null,
    departureDate: leg?.date || singleFlightDate || null,
    departureDateFrom: leg || singleFlightDate ? null : criteria.departureDateFrom || null,
    departureDateTo: leg || singleFlightDate ? null : criteria.departureDateTo || null,
    vehicleType: criteria.vehicleType || null,
    minPrice: criteria.minPrice !== '' ? Number(criteria.minPrice) : null,
    maxPrice: criteria.maxPrice !== '' ? Number(criteria.maxPrice) : null,
    departureTimeSlots:
      criteria.departureTimeSlots.length > 0 ? criteria.departureTimeSlots : null,
    minAvailableSeats: null,
    seatType: criteria.seatType || null,
    maxDurationMinutes:
      criteria.maxDurationMinutes !== '' ? Number.parseInt(criteria.maxDurationMinutes, 10) : null,
    keyword: criteria.keyword.trim() || null,
    vehicleCode: criteria.vehicleCode || null,
    includeAllStatuses: criteria.includeAllStatuses,
    sortBy: criteria.sortBy,
    sortDir: criteria.sortDir,
    page: criteria.page,
    size: criteria.size,
  };
}

function validateRanges(criteria) {
  let dateError = validateFlightItinerary(criteria);
  let priceError = '';

  if (
    getFlightLegs(criteria).length === 0 &&
    criteria.departureDateFrom &&
    criteria.departureDateTo &&
    criteria.departureDateFrom > criteria.departureDateTo
  ) {
    dateError = 'Ngày bắt đầu không được sau ngày kết thúc.';
  }

  if (criteria.minPrice !== '' && Number(criteria.minPrice) < 0) {
    priceError = 'Giá vé không được âm.';
  } else if (criteria.maxPrice !== '' && Number(criteria.maxPrice) < 0) {
    priceError = 'Giá vé không được âm.';
  } else if (
    criteria.minPrice !== '' &&
    criteria.maxPrice !== '' &&
    Number(criteria.minPrice) > Number(criteria.maxPrice)
  ) {
    priceError = 'Giá tối thiểu không được lớn hơn giá tối đa.';
  }

  return { dateError, priceError };
}

export default function SearchPage({ onSelectTrip }) {
  const initialCriteria = useMemo(() => readInitialCriteriaFromUrl(), []);
  const initialValidation = useMemo(() => validateRanges(initialCriteria), [initialCriteria]);
  const [heroForm, setHeroForm] = useState(initialCriteria);
  const [sidebarDraft, setSidebarDraft] = useState(initialCriteria);
  const [appliedCriteria, setAppliedCriteria] = useState(initialCriteria);

  const [searchOptions, setSearchOptions] = useState(null);
  const [pageData, setPageData] = useState(EMPTY_PAGE);
  const [loading, setLoading] = useState(!initialValidation.dateError && !initialValidation.priceError);
  const [error, setError] = useState('');
  const [dateError, setDateError] = useState(initialValidation.dateError);
  const [priceError, setPriceError] = useState(initialValidation.priceError);
  const [mobileFiltersOpen, setMobileFiltersOpen] = useState(false);

  const executeSearch = (nextCriteria, updateHero = true) => {
    const validation = validateRanges(nextCriteria);
    setDateError(validation.dateError);
    setPriceError(validation.priceError);
    if (validation.dateError || validation.priceError) {
      return;
    }

    setLoading(true);
    setError('');
    setAppliedCriteria({ ...nextCriteria });
    if (updateHero) setHeroForm(nextCriteria);
    setSidebarDraft(nextCriteria);
    syncUrlWithCriteria(nextCriteria);
  };

  useEffect(() => {
    const controller = new AbortController();
    tripApi.getSearchOptions({ signal: controller.signal }).then((res) => {
      if (!controller.signal.aborted) setSearchOptions(res.data?.data || null);
    }).catch(() => {
      // City suggestions are optional; search works with typed locations.
    });
    return () => controller.abort();
  }, []);

  useEffect(() => {
    const { dateError, priceError } = validateRanges(appliedCriteria);
    if (dateError || priceError) return;

    const controller = new AbortController();
    tripApi.searchPaged(toApiPayload(appliedCriteria), { signal: controller.signal })
      .then((res) => {
        if (!controller.signal.aborted) setPageData(res.data?.data || EMPTY_PAGE);
      })
      .catch((err) => {
        if (controller.signal.aborted) return;
        setPageData(EMPTY_PAGE);
        setError(
          err.response?.data?.message ||
            'Không thể tải kết quả tìm kiếm từ máy chủ. Vui lòng kiểm tra kết nối và thử lại.'
        );
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [appliedCriteria]);

  const getHeroCriteria = () => ({
    ...sidebarDraft,
    origin: heroForm.origin,
    destination: heroForm.destination,
    departureDateFrom: heroForm.departureDateFrom,
    departureDateTo: heroForm.departureDateTo,
    vehicleType: heroForm.vehicleType,
    flightType: heroForm.flightType,
    flightDateRange: heroForm.flightDateRange,
    returnDate: heroForm.returnDate,
    extraLegs: heroForm.extraLegs,
    keyword: heroForm.keyword,
    activeLeg: 0,
    page: 0,
  });

  const handleHeroFieldChange = (field, value) => {
    if (field === 'vehicleType') {
      if (value === heroForm.vehicleType) return;
      executeSearch({
        ...getHeroCriteria(),
        vehicleType: value,
        flightType: 'oneway',
        flightDateRange: value === 'FLIGHT' && Boolean(heroForm.departureDateTo),
        vehicleCode: '',
      });
      return;
    }

    setHeroForm({ ...heroForm, [field]: value });
    setDateError('');
  };

  const handleSwapLocations = () => {
    setHeroForm((prev) => ({
      ...prev,
      origin: prev.destination,
      destination: prev.origin,
    }));
    setDateError('');
  };

  const handleHeroSubmit = (e) => {
    e.preventDefault();
    const criteria = getHeroCriteria();
    executeSearch(getFlightLegs(criteria).length > 0
      ? { ...criteria, flightDateRange: false, departureDateTo: '' }
      : criteria);
  };

  const handleSelectPopularRoute = (route) => {
    executeSearch({
      ...getHeroCriteria(),
      origin: route.origin,
      destination: route.destination,
    });
  };

  const handleSidebarDraftChange = (field, value) => {
    setSidebarDraft((prev) => {
      const updated = { ...prev, [field]: value };
      const { priceError: nextPriceErr } = validateRanges(updated);
      setPriceError(nextPriceErr);
      return updated;
    });
  };

  const handleToggleTimeSlot = (slotId) => {
    setSidebarDraft((prev) => {
      const exists = prev.departureTimeSlots.includes(slotId);
      const nextSlots = exists
        ? prev.departureTimeSlots.filter((s) => s !== slotId)
        : [...prev.departureTimeSlots, slotId];
      return { ...prev, departureTimeSlots: nextSlots };
    });
  };

  const handlePricePreset = (minPrice, maxPrice) => {
    setPriceError('');
    const next = {
      ...sidebarDraft,
      minPrice,
      maxPrice,
      page: 0,
    };
    executeSearch(next, false);
  };

  const handleApplySidebarFilters = (e) => {
    e.preventDefault();
    executeSearch({ ...sidebarDraft, page: 0 }, false);
  };

  const handleResetSidebarOnly = () => {
    setPriceError('');
    const next = {
      ...appliedCriteria,
      departureTimeSlots: [],
      minPrice: '',
      maxPrice: '',
      seatType: '',
      maxDurationMinutes: '',
      vehicleCode: '',
      includeAllStatuses: false,
      page: 0,
    };
    executeSearch(next, false);
  };

  const handleResetAll = () => {
    setDateError('');
    setPriceError('');
    executeSearch({ ...DEFAULT_CRITERIA });
  };

  const handleSortChange = (combinedValue) => {
    const [sortBy, sortDir] = combinedValue.split(':');
    executeSearch({ ...appliedCriteria, sortBy, sortDir, page: 0 }, false);
  };

  const handlePageSizeChange = (newSize) => {
    executeSearch({ ...appliedCriteria, size: Number(newSize), page: 0 }, false);
  };

  const handlePageChange = (newPage) => {
    executeSearch({ ...appliedCriteria, page: newPage }, false);
  };

  const sidebarFilterCount = useMemo(() => {
    let count = 0;
    if (appliedCriteria.departureTimeSlots.length > 0) count += appliedCriteria.departureTimeSlots.length;
    if (appliedCriteria.minPrice !== '' || appliedCriteria.maxPrice !== '') count += 1;
    if (appliedCriteria.seatType) count += 1;
    if (appliedCriteria.maxDurationMinutes) count += 1;
    if (appliedCriteria.vehicleCode) count += 1;
    if (appliedCriteria.includeAllStatuses) count += 1;
    return count;
  }, [appliedCriteria]);

  const resultLegs = validateFlightItinerary(appliedCriteria) ? [] : getFlightLegs(appliedCriteria);
  const activeChips = (() => {
    const chips = [];
    if (resultLegs.length === 0 && appliedCriteria.origin.trim()) {
      chips.push({
        key: 'origin',
        label: `Đi từ: ${appliedCriteria.origin.trim()}`,
        clear: () => executeSearch({ ...appliedCriteria, origin: '', page: 0 }),
      });
    }
    if (resultLegs.length === 0 && appliedCriteria.destination.trim()) {
      chips.push({
        key: 'destination',
        label: `Đến: ${appliedCriteria.destination.trim()}`,
        clear: () => executeSearch({ ...appliedCriteria, destination: '', page: 0 }),
      });
    }
    if (resultLegs.length === 0 && (appliedCriteria.departureDateFrom || appliedCriteria.departureDateTo)) {
      chips.push({
        key: 'dateRange',
        label: appliedCriteria.vehicleType === 'FLIGHT' && !appliedCriteria.flightDateRange
          ? `Ngày đi: ${appliedCriteria.departureDateFrom}`
          : `Từ ${appliedCriteria.departureDateFrom || '...'} đến ${appliedCriteria.departureDateTo || '...'}`,
        clear: () =>
          executeSearch({
            ...appliedCriteria,
            departureDateFrom: '',
            departureDateTo: '',
            page: 0,
          }),
      });
    }
    if (appliedCriteria.vehicleType) {
      chips.push({
        key: 'vehicleType',
        label: appliedCriteria.vehicleType === 'FLIGHT' ? 'Máy bay' : 'Xe khách',
        clear: () => executeSearch({
          ...appliedCriteria, vehicleType: '', vehicleCode: '', flightType: 'oneway', activeLeg: 0, page: 0,
        }),
      });
    }
    if (appliedCriteria.keyword.trim()) {
      chips.push({
        key: 'keyword',
        label: `Từ khóa: ${appliedCriteria.keyword.trim()}`,
        clear: () => executeSearch({ ...appliedCriteria, keyword: '', page: 0 }),
      });
    }
    appliedCriteria.departureTimeSlots.forEach((slot) => {
      chips.push({
        key: `slot-${slot}`,
        label: TIME_SLOT_LABELS[slot] || slot,
        clear: () =>
          executeSearch({
            ...appliedCriteria,
            departureTimeSlots: appliedCriteria.departureTimeSlots.filter((s) => s !== slot),
            page: 0,
          }),
      });
    });
    if (appliedCriteria.minPrice !== '' || appliedCriteria.maxPrice !== '') {
      const minLbl = appliedCriteria.minPrice
        ? `${Number(appliedCriteria.minPrice).toLocaleString('vi-VN')} ₫`
        : '0 ₫';
      const maxLbl = appliedCriteria.maxPrice
        ? `${Number(appliedCriteria.maxPrice).toLocaleString('vi-VN')} ₫`
        : 'không giới hạn';
      chips.push({
        key: 'price',
        label: `Giá: ${minLbl} – ${maxLbl}`,
        clear: () => executeSearch({ ...appliedCriteria, minPrice: '', maxPrice: '', page: 0 }),
      });
    }
    if (appliedCriteria.seatType) {
      chips.push({
        key: 'seatType',
        label: appliedCriteria.seatType === 'VIP' ? 'Có ghế VIP' : 'Có ghế Phổ thông',
        clear: () => executeSearch({ ...appliedCriteria, seatType: '', page: 0 }),
      });
    }
    if (appliedCriteria.maxDurationMinutes) {
      chips.push({
        key: 'maxDuration',
        label: `Tối đa ${Math.round(Number(appliedCriteria.maxDurationMinutes) / 60)} giờ`,
        clear: () => executeSearch({ ...appliedCriteria, maxDurationMinutes: '', page: 0 }),
      });
    }
    if (appliedCriteria.vehicleCode) {
      chips.push({
        key: 'vehicleCode',
        label: `Mã phương tiện: ${appliedCriteria.vehicleCode}`,
        clear: () => executeSearch({ ...appliedCriteria, vehicleCode: '', page: 0 }),
      });
    }
    if (appliedCriteria.includeAllStatuses) {
      chips.push({
        key: 'allStatuses',
        label: 'Bao gồm mọi trạng thái',
        clear: () => executeSearch({ ...appliedCriteria, includeAllStatuses: false, page: 0 }),
      });
    }
    return chips;
  })();

  // Danh sách nút trang rút gọn: trang đầu, trang cuối, trang hiện tại ±1,
  // phần bị bỏ qua thay bằng 'ellipsis'. VD: 1 … 49 50 51 … 549
  const pageNumbers = useMemo(() => {
    const total = pageData.totalPages;
    if (total <= 1) return [];
    const current = pageData.page;
    const siblings = 1;
    // Ít trang thì hiện hết (đủ chỗ cho đầu, cuối, hiện tại ±1 và 2 dấu …)
    if (total <= 7) return Array.from({ length: total }, (_, idx) => idx);

    let start = Math.max(1, current - siblings);
    let end = Math.min(total - 2, current + siblings);
    // Giữ số nút ổn định khi ở gần đầu hoặc cuối
    if (current <= 2 + siblings) {
      start = 1;
      end = 2 + siblings * 2;
    } else if (current >= total - 3 - siblings) {
      start = total - 3 - siblings * 2;
      end = total - 2;
    }

    const items = [0];
    if (start > 1) items.push('ellipsis-start');
    for (let idx = start; idx <= end; idx += 1) items.push(idx);
    if (end < total - 2) items.push('ellipsis-end');
    items.push(total - 1);
    return items;
  }, [pageData.totalPages, pageData.page]);

  return (
    <div className="page search-page">
      <HeroSearchWidget
        criteria={heroForm}
        onFieldChange={handleHeroFieldChange}
        onSwapLocations={handleSwapLocations}
        onSubmit={handleHeroSubmit}
        onSelectPopularRoute={handleSelectPopularRoute}
        onResetAll={handleResetAll}
        searchOptions={searchOptions}
        loading={loading}
        dateError={dateError}
        hasActiveFilters={activeChips.length > 0}
      />

      <div className="mobile-filter-bar">
        <button
          type="button"
          className="mobile-filter-toggle"
          aria-expanded={mobileFiltersOpen}
          onClick={() => setMobileFiltersOpen((prev) => !prev)}
        >
          <SlidersHorizontal size={16} strokeWidth={1.5} aria-hidden="true" />
          Bộ lọc{sidebarFilterCount > 0 && <span className="mono filter-count-badge">{sidebarFilterCount}</span>}
        </button>
      </div>

      <div className="search-workspace">
        <AdvancedFilterSidebar
          draftFilters={sidebarDraft}
          facets={pageData.facets}
          searchOptions={searchOptions}
          activeFilterCount={sidebarFilterCount}
          onDraftChange={handleSidebarDraftChange}
          onToggleTimeSlot={handleToggleTimeSlot}
          onPricePreset={handlePricePreset}
          onApplyFilters={handleApplySidebarFilters}
          onResetFilters={handleResetSidebarOnly}
          mobileOpen={mobileFiltersOpen}
          priceError={priceError}
        />

        <section className="results-column" aria-label="Danh sách chuyến đi phù hợp">
          {resultLegs.length > 0 && (
            <div className="itinerary-results">
              <h2>{FLIGHT_TYPES[appliedCriteria.flightType]}</h2>
              <div className="itinerary-result-legs" role="group" aria-label="Chọn chặng để xem chuyến bay">
                {resultLegs.map((leg, index) => (
                  <button
                    key={index}
                    type="button"
                    className="itinerary-result-leg"
                    aria-pressed={index === appliedCriteria.activeLeg}
                    onClick={() => {
                      if (index !== appliedCriteria.activeLeg) {
                        executeSearch({ ...appliedCriteria, activeLeg: index, page: 0 }, false);
                      }
                    }}
                  >
                    <span>{getLegLabel(appliedCriteria.flightType, index)}</span>
                    <strong>{leg.origin.trim()} → {leg.destination.trim()}</strong>
                    <span>{legDateFormatter.format(new Date(`${leg.date}T00:00:00Z`))}</span>
                  </button>
                ))}
              </div>
            </div>
          )}
          <div className="results-toolbar">
            <div className="results-summary" role="status" aria-live="polite">
              {loading ? (
                'Đang tìm chuyến'
              ) : (
                <>
                  <strong className="mono">{pageData.totalElements}</strong> chuyến phù hợp
                  {pageData.totalPages > 1 && (
                    <span className="results-page-info">
                      Trang <span className="mono">{pageData.page + 1}/{pageData.totalPages}</span>
                    </span>
                  )}
                </>
              )}
            </div>

            <div className="results-sort-controls">
              <label htmlFor="sort-option">Sắp xếp</label>
              <select
                id="sort-option"
                className="sort-select"
                value={`${appliedCriteria.sortBy}:${appliedCriteria.sortDir}`}
                onChange={(e) => handleSortChange(e.target.value)}
              >
                <option value="departureTime:asc">Khởi hành sớm nhất</option>
                <option value="departureTime:desc">Khởi hành muộn nhất</option>
                <option value="arrivalTime:asc">Đến nơi sớm nhất</option>
                <option value="price:asc">Giá vé thấp nhất</option>
                <option value="price:desc">Giá vé cao nhất</option>
                <option value="duration:asc">Di chuyển nhanh nhất</option>
                <option value="availableSeats:desc">Nhiều ghế trống nhất</option>
              </select>

              <label htmlFor="page-size">Mỗi trang</label>
              <select
                id="page-size"
                className="sort-select"
                value={appliedCriteria.size}
                onChange={(e) => handlePageSizeChange(e.target.value)}
              >
                <option value={8}>8 chuyến</option>
                <option value={12}>12 chuyến</option>
                <option value={20}>20 chuyến</option>
              </select>
            </div>
          </div>

          <DateSuggestionStrip
            dates={pageData.nearbyDates}
            disabled={loading}
            onSelectDate={(date) => executeSearch(withSearchDate(appliedCriteria, date))}
          />

          {activeChips.length > 0 && (
            <div className="active-chips-bar" aria-label="Các bộ lọc đang áp dụng">
              {activeChips.map((chip) => (
                <button
                  key={chip.key}
                  type="button"
                  className="active-chip"
                  onClick={chip.clear}
                  aria-label={`Xóa bộ lọc ${chip.label}`}
                >
                  <span>{chip.label}</span>
                  <X size={14} strokeWidth={1.5} aria-hidden="true" />
                </button>
              ))}
            </div>
          )}

          {error && (
            <div className="search-error-banner" role="alert">
              <span className="search-error-text">
                <AlertCircle size={16} strokeWidth={1.5} aria-hidden="true" />
                {error}
              </span>
              <button
                type="button"
                className="btn-secondary"
                onClick={() => executeSearch(appliedCriteria, false)}
              >
                <RefreshCw size={16} strokeWidth={1.5} aria-hidden="true" /> Thử lại
              </button>
            </div>
          )}

          {loading ? (
            <div className="tvlk-trip-list" aria-hidden="true">
              {[0, 1, 2].map((n) => <div key={n} className="trip-skeleton" />)}
            </div>
          ) : pageData.content.length === 0 && !error ? (
            <div className="search-empty-card">
              <p>{resultLegs.length > 0
                ? 'Không tìm thấy chuyến bay nào cho chặng này.'
                : 'Không tìm thấy chuyến đi nào khớp với bộ lọc hiện tại.'}</p>
              {pageData.nearbyDates?.some((d) => d.tripCount > 0) && (
                <p className="search-empty-hint">
                  Các ngày lân cận vẫn còn chuyến, chọn một ngày trong lịch giá phía trên
                </p>
              )}
              <button type="button" className="btn-secondary" onClick={handleResetAll}>
                Xóa tất cả bộ lọc
              </button>
            </div>
          ) : (
            <div className="tvlk-trip-list">
              {pageData.content.map((trip) => (
                <TripCard key={trip.id} trip={trip} onSelect={() => onSelectTrip(trip)} />
              ))}
            </div>
          )}

          {!loading && pageNumbers.length > 1 && (
            <nav className="pagination-bar" aria-label="Phân trang kết quả tìm kiếm">
              <button
                type="button"
                className="page-btn"
                disabled={!pageData.hasPrevious}
                onClick={() => handlePageChange(pageData.page - 1)}
              >
                Trước
              </button>
              {pageNumbers.map((pageIdx) => (typeof pageIdx === 'string' ? (
                <span key={pageIdx} className="page-ellipsis" aria-hidden="true">…</span>
              ) : (
                <button
                  key={pageIdx}
                  type="button"
                  className="page-btn"
                  aria-current={pageIdx === pageData.page ? 'page' : undefined}
                  onClick={() => handlePageChange(pageIdx)}
                >
                  {pageIdx + 1}
                </button>
              )))}
              <button
                type="button"
                className="page-btn"
                disabled={!pageData.hasNext}
                onClick={() => handlePageChange(pageData.page + 1)}
              >
                Sau
              </button>
            </nav>
          )}
        </section>
      </div>
    </div>
  );
}
