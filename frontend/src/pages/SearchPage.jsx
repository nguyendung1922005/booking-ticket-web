import { useEffect, useMemo, useState } from 'react';
import { AlertCircle, RefreshCw, SlidersHorizontal, X } from 'lucide-react';
import { tripApi } from '../api/tripApi';
import HeroSearchWidget from '../components/HeroSearchWidget';
import AdvancedFilterSidebar from '../components/AdvancedFilterSidebar';
import TripCard from '../components/TripCard';
import '../styles/search.css';

const DEFAULT_CRITERIA = {
  origin: '',
  destination: '',
  departureDateFrom: '',
  departureDateTo: '',
  vehicleType: '',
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

  return {
    ...DEFAULT_CRITERIA,
    origin: params.get('origin') || '',
    destination: params.get('destination') || '',
    departureDateFrom: params.get('from') || legacySingleDate,
    departureDateTo: params.get('to') || legacySingleDate,
    vehicleType: params.get('vehicleType') || '',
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
  if (criteria.departureDateFrom) params.set('from', criteria.departureDateFrom);
  if (criteria.departureDateTo) params.set('to', criteria.departureDateTo);
  if (criteria.vehicleType) params.set('vehicleType', criteria.vehicleType);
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
  return {
    origin: criteria.origin.trim() || null,
    destination: criteria.destination.trim() || null,
    departureDate: null,
    departureDateFrom: criteria.departureDateFrom || null,
    departureDateTo: criteria.departureDateTo || null,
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
  let dateError = '';
  let priceError = '';

  if (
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
  const [heroForm, setHeroForm] = useState(initialCriteria);
  const [sidebarDraft, setSidebarDraft] = useState(initialCriteria);
  const [appliedCriteria, setAppliedCriteria] = useState(initialCriteria);

  const [searchOptions, setSearchOptions] = useState(null);
  const [pageData, setPageData] = useState({
    content: [],
    page: 0,
    size: 8,
    totalElements: 0,
    totalPages: 0,
    hasNext: false,
    hasPrevious: false,
    facets: null,
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [dateError, setDateError] = useState('');
  const [priceError, setPriceError] = useState('');
  const [mobileFiltersOpen, setMobileFiltersOpen] = useState(false);

  const executeSearch = async (nextCriteria) => {
    const validation = validateRanges(nextCriteria);
    setDateError(validation.dateError);
    setPriceError(validation.priceError);
    if (validation.dateError || validation.priceError) {
      return;
    }

    setLoading(true);
    setError('');
    setAppliedCriteria(nextCriteria);
    setHeroForm(nextCriteria);
    setSidebarDraft(nextCriteria);
    syncUrlWithCriteria(nextCriteria);

    try {
      const res = await tripApi.searchPaged(toApiPayload(nextCriteria));
      const data = res.data?.data;
      setPageData({
        content: data?.content || [],
        page: data?.page ?? 0,
        size: data?.size ?? nextCriteria.size,
        totalElements: data?.totalElements ?? 0,
        totalPages: data?.totalPages ?? 0,
        hasNext: Boolean(data?.hasNext),
        hasPrevious: Boolean(data?.hasPrevious),
        facets: data?.facets || null,
      });
    } catch (err) {
      setError(
        err.response?.data?.message ||
          'Không thể tải kết quả tìm kiếm từ máy chủ. Vui lòng kiểm tra kết nối và thử lại.'
      );
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    let active = true;
    const bootstrap = async () => {
      try {
        const [optionsRes, pagedRes] = await Promise.all([
          tripApi.getSearchOptions(),
          tripApi.searchPaged(toApiPayload(initialCriteria)),
        ]);
        if (!active) return;
        setSearchOptions(optionsRes.data?.data || null);
        const data = pagedRes.data?.data;
        setPageData({
          content: data?.content || [],
          page: data?.page ?? 0,
          size: data?.size ?? initialCriteria.size,
          totalElements: data?.totalElements ?? 0,
          totalPages: data?.totalPages ?? 0,
          hasNext: Boolean(data?.hasNext),
          hasPrevious: Boolean(data?.hasPrevious),
          facets: data?.facets || null,
        });
      } catch (err) {
        if (!active) return;
        setError(
          err.response?.data?.message ||
            'Không thể kết nối máy chủ để tải dữ liệu tìm kiếm.'
        );
      } finally {
        if (active) setLoading(false);
      }
    };
    bootstrap();
    return () => {
      active = false;
    };
  }, [initialCriteria]);

  const handleHeroFieldChange = (field, value) => {
    if (field === 'vehicleType') {
      const next = {
        ...appliedCriteria,
        ...sidebarDraft,
        ...heroForm,
        vehicleType: value,
        vehicleCode: '',
        page: 0,
      };
      executeSearch(next);
      return;
    }

    setHeroForm((prev) => {
      const updated = { ...prev, [field]: value };
      const { dateError: nextDateErr } = validateRanges(updated);
      setDateError(nextDateErr);
      return updated;
    });
  };

  const handleSwapLocations = () => {
    setHeroForm((prev) => ({
      ...prev,
      origin: prev.destination,
      destination: prev.origin,
    }));
  };

  const handleHeroSubmit = (e) => {
    e.preventDefault();
    const merged = {
      ...appliedCriteria,
      ...sidebarDraft,
      origin: heroForm.origin,
      destination: heroForm.destination,
      departureDateFrom: heroForm.departureDateFrom,
      departureDateTo: heroForm.departureDateTo,
      vehicleType: heroForm.vehicleType,
      keyword: heroForm.keyword,
      page: 0,
    };
    executeSearch(merged);
  };

  const handleSelectPopularRoute = (route) => {
    const next = {
      ...appliedCriteria,
      ...sidebarDraft,
      ...heroForm,
      origin: route.origin,
      destination: route.destination,
      departureDateFrom: heroForm.departureDateFrom,
      departureDateTo: heroForm.departureDateTo,
      page: 0,
    };
    executeSearch(next);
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
      ...appliedCriteria,
      ...heroForm,
      ...sidebarDraft,
      minPrice,
      maxPrice,
      page: 0,
    };
    executeSearch(next);
  };

  const handleApplySidebarFilters = (e) => {
    e.preventDefault();
    const next = {
      ...appliedCriteria,
      ...heroForm,
      departureTimeSlots: sidebarDraft.departureTimeSlots,
      minPrice: sidebarDraft.minPrice,
      maxPrice: sidebarDraft.maxPrice,
      seatType: sidebarDraft.seatType,
      maxDurationMinutes: sidebarDraft.maxDurationMinutes,
      vehicleCode: sidebarDraft.vehicleCode,
      includeAllStatuses: sidebarDraft.includeAllStatuses,
      page: 0,
    };
    executeSearch(next);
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
    executeSearch(next);
  };

  const handleResetAll = () => {
    setDateError('');
    setPriceError('');
    executeSearch({ ...DEFAULT_CRITERIA });
  };

  const handleSortChange = (combinedValue) => {
    const [sortBy, sortDir] = combinedValue.split(':');
    executeSearch({ ...appliedCriteria, sortBy, sortDir, page: 0 });
  };

  const handlePageSizeChange = (newSize) => {
    executeSearch({ ...appliedCriteria, size: Number(newSize), page: 0 });
  };

  const handlePageChange = (newPage) => {
    executeSearch({ ...appliedCriteria, page: newPage });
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

  const activeChips = (() => {
    const chips = [];
    if (appliedCriteria.origin.trim()) {
      chips.push({
        key: 'origin',
        label: `Đi từ: ${appliedCriteria.origin.trim()}`,
        clear: () => executeSearch({ ...appliedCriteria, origin: '', page: 0 }),
      });
    }
    if (appliedCriteria.destination.trim()) {
      chips.push({
        key: 'destination',
        label: `Đến: ${appliedCriteria.destination.trim()}`,
        clear: () => executeSearch({ ...appliedCriteria, destination: '', page: 0 }),
      });
    }
    if (appliedCriteria.departureDateFrom || appliedCriteria.departureDateTo) {
      chips.push({
        key: 'dateRange',
        label: `Từ ${appliedCriteria.departureDateFrom || '...'} đến ${appliedCriteria.departureDateTo || '...'}`,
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
        clear: () => executeSearch({ ...appliedCriteria, vehicleType: '', vehicleCode: '', page: 0 }),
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
        ? `${Number(appliedCriteria.minPrice).toLocaleString('vi-VN')}₫`
        : '0₫';
      const maxLbl = appliedCriteria.maxPrice
        ? `${Number(appliedCriteria.maxPrice).toLocaleString('vi-VN')}₫`
        : '∞';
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
        label: `Thời lượng ≤ ${Math.round(Number(appliedCriteria.maxDurationMinutes) / 60)}h`,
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

  const pageNumbers = useMemo(() => {
    const total = pageData.totalPages;
    if (total <= 1) return [];
    return Array.from({ length: total }, (_, idx) => idx);
  }, [pageData.totalPages]);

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
          <SlidersHorizontal size={16} aria-hidden="true" />
          Bộ lọc nâng cao {sidebarFilterCount > 0 ? `(${sidebarFilterCount})` : ''}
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
          <div className="results-toolbar">
            <div className="results-summary" role="status" aria-live="polite">
              {loading ? (
                'Đang tìm kiếm chuyến đi phù hợp...'
              ) : (
                <>
                  Tìm thấy <strong>{pageData.totalElements}</strong> chuyến phù hợp
                  {pageData.totalPages > 1 && (
                    <span>
                      {' '}
                      (Trang {pageData.page + 1}/{pageData.totalPages})
                    </span>
                  )}
                </>
              )}
            </div>

            <div className="results-sort-controls">
              <label htmlFor="sort-option">Sắp xếp:</label>
              <select
                id="sort-option"
                className="sort-select"
                value={`${appliedCriteria.sortBy}:${appliedCriteria.sortDir}`}
                onChange={(e) => handleSortChange(e.target.value)}
              >
                <option value="departureTime:asc">Khởi hành sớm nhất</option>
                <option value="departureTime:desc">Khởi hành muộn nhất</option>
                <option value="price:asc">Giá vé thấp nhất</option>
                <option value="price:desc">Giá vé cao nhất</option>
                <option value="duration:asc">Di chuyển nhanh nhất</option>
                <option value="availableSeats:desc">Nhiều ghế trống nhất</option>
              </select>

              <label htmlFor="page-size">Hiển thị:</label>
              <select
                id="page-size"
                className="sort-select"
                value={appliedCriteria.size}
                onChange={(e) => handlePageSizeChange(e.target.value)}
              >
                <option value={8}>8 / trang</option>
                <option value={12}>12 / trang</option>
                <option value={20}>20 / trang</option>
              </select>
            </div>
          </div>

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
                  <X size={14} aria-hidden="true" />
                </button>
              ))}
            </div>
          )}

          {error && (
            <div className="search-error-banner" role="alert">
              <span style={{ display: 'inline-flex', alignItems: 'center', gap: '0.5rem' }}>
                <AlertCircle size={18} aria-hidden="true" />
                {error}
              </span>
              <button
                type="button"
                className="btn-secondary"
                onClick={() => executeSearch(appliedCriteria)}
              >
                <RefreshCw size={14} aria-hidden="true" /> Thử lại
              </button>
            </div>
          )}

          {loading ? (
            <div className="loading">Đang tìm kiếm chuyến đi phù hợp...</div>
          ) : pageData.content.length === 0 && !error ? (
            <div className="search-empty-card">
              <p>Không tìm thấy chuyến đi nào khớp với bộ lọc hiện tại.</p>
              <button type="button" className="btn-secondary" onClick={handleResetAll}>
                Xóa tất cả bộ lọc để xem toàn bộ chuyến đi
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
              {pageNumbers.map((pageIdx) => (
                <button
                  key={pageIdx}
                  type="button"
                  className="page-btn"
                  aria-current={pageIdx === pageData.page ? 'page' : undefined}
                  onClick={() => handlePageChange(pageIdx)}
                >
                  {pageIdx + 1}
                </button>
              ))}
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
