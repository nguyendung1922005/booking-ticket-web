import { useState, useEffect, useCallback, useMemo } from 'react';
import {
  AlertCircle,
  Armchair,
  BarChart3,
  Bus,
  CalendarClock,
  CheckCircle2,
  Crown,
  Edit3,
  MapPin,
  Plane,
  Plus,
  RefreshCw,
  Save,
  Trash2,
  Users,
  X,
} from 'lucide-react';
import { adminApi } from '../api/adminApi';
import { tripSeatApi } from '../api/tripApi';
import StatsDashboard from '../components/StatsDashboard';
import SeatMap from '../components/SeatMap';
import '../styles/seatmap.css';

function toDateTimeLocalValue(isoString) {
  if (!isoString) return '';
  const d = new Date(isoString);
  if (Number.isNaN(d.getTime())) return String(isoString).slice(0, 16);
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

function addMinutesToLocalInput(localInput, minutes) {
  if (!localInput || !minutes) return '';
  const d = new Date(localInput);
  if (Number.isNaN(d.getTime())) return '';
  d.setMinutes(d.getMinutes() + Number(minutes));
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

const EMPTY_ROUTE_FORM = { origin: '', destination: '', durationMinutes: '120' };
const EMPTY_VEHICLE_FORM = {
  name: '',
  code: '',
  type: 'BUS',
  totalSeats: '40',
  columns: '4',
  vipRows: '2',
  vipExtraPrice: '50000',
};
const EMPTY_TRIP_FORM = {
  routeId: '',
  vehicleId: '',
  departureTime: '',
  arrivalTime: '',
  basePrice: '500000',
  status: 'SCHEDULED',
};

export default function AdminPage() {
  const [stats, setStats] = useState(null);
  const [payments, setPayments] = useState([]);
  const [users, setUsers] = useState([]);
  const [dateRange, setDateRange] = useState(() => ({
    from: new Date(Date.now() - 30 * 86400000).toISOString().split('T')[0],
    to: new Date().toISOString().split('T')[0],
  }));
  const [tab, setTab] = useState('stats');
  const [loading, setLoading] = useState(false);
  const [adminBanner, setAdminBanner] = useState({ type: '', text: '' });

  // Routes, Vehicles, Trips state
  const [routes, setRoutes] = useState([]);
  const [vehicles, setVehicles] = useState([]);
  const [trips, setTrips] = useState([]);

  // Route form
  const [editingRouteId, setEditingRouteId] = useState(null);
  const [routeForm, setRouteForm] = useState(EMPTY_ROUTE_FORM);
  const [savingRoute, setSavingRoute] = useState(false);

  // Vehicle form
  const [editingVehicleId, setEditingVehicleId] = useState(null);
  const [vehicleForm, setVehicleForm] = useState(EMPTY_VEHICLE_FORM);
  const [savingVehicle, setSavingVehicle] = useState(false);

  // Trip form & filter
  const [editingTripId, setEditingTripId] = useState(null);
  const [tripForm, setTripForm] = useState(EMPTY_TRIP_FORM);
  const [savingTrip, setSavingTrip] = useState(false);
  const [tripFilterStatus, setTripFilterStatus] = useState('ALL');
  const [tripFilterKeyword, setTripFilterKeyword] = useState('');

  // Admin Seat Map State
  const [seatSubMode, setSeatSubMode] = useState('vehicle'); // 'vehicle' | 'trip'
  const [selectedVehicleId, setSelectedVehicleId] = useState('');
  const [vehicleSeats, setVehicleSeats] = useState([]);
  const [editingSeat, setEditingSeat] = useState(null);
  const [seatForm, setSeatForm] = useState({ seatType: 'STANDARD', extraPrice: '0' });
  const [savingSeat, setSavingSeat] = useState(false);

  const [selectedTripId, setSelectedTripId] = useState('');
  const [liveSeatMap, setLiveSeatMap] = useState(null);
  const [inspectedTripSeat, setInspectedTripSeat] = useState(null);
  const [seatAdminMsg, setSeatAdminMsg] = useState({ type: '', text: '' });

  const loadStats = useCallback(async () => {
    setLoading(true);
    setAdminBanner({ type: '', text: '' });
    try {
      const [statsRes, paymentsRes] = await Promise.all([
        adminApi.getStats(dateRange.from, dateRange.to),
        adminApi.getPayments(dateRange.from, dateRange.to),
      ]);
      setStats(statsRes.data?.data || null);
      setPayments(paymentsRes.data?.data || []);
    } catch (err) {
      setAdminBanner({
        type: 'error',
        text: err.response?.data?.message || 'Không thể tải thống kê doanh thu',
      });
    } finally {
      setLoading(false);
    }
  }, [dateRange.from, dateRange.to]);

  const loadVehicleSeatLayout = useCallback(async (vehicleId) => {
    if (!vehicleId) return;
    setSeatAdminMsg({ type: '', text: '' });
    try {
      const res = await adminApi.getSeatsByVehicle(vehicleId);
      const list = res.data?.data || [];
      setVehicleSeats(list);
      setEditingSeat((prev) => (prev ? list.find((s) => s.id === prev.id) || null : null));
    } catch (err) {
      setSeatAdminMsg({
        type: 'error',
        text: err.response?.data?.message || 'Không thể tải sơ đồ ghế phương tiện',
      });
    }
  }, []);

  const loadLiveTripSeatMap = useCallback(async (tripId) => {
    if (!tripId) return;
    setSeatAdminMsg({ type: '', text: '' });
    try {
      const res = await tripSeatApi.getMapByTrip(tripId);
      const data = res.data?.data || null;
      setLiveSeatMap(data);
      setInspectedTripSeat((prev) =>
        prev && data?.seats ? data.seats.find((s) => s.id === prev.id) || null : null
      );
    } catch (err) {
      setSeatAdminMsg({
        type: 'error',
        text: err.response?.data?.message || 'Không thể tải trạng thái ghế chuyến đi',
      });
    }
  }, []);

  const loadManagementData = useCallback(async () => {
    try {
      const [routesRes, vehiclesRes, tripsRes] = await Promise.all([
        adminApi.getRoutes(),
        adminApi.getVehicles(),
        adminApi.getTrips(),
      ]);
      const rList = routesRes.data?.data || [];
      const vList = vehiclesRes.data?.data || [];
      const tList = tripsRes.data?.data || [];
      setRoutes(rList);
      setVehicles(vList);
      setTrips(tList);
      return { rList, vList, tList };
    } catch (err) {
      setAdminBanner({
        type: 'error',
        text: err.response?.data?.message || 'Không thể tải dữ liệu quản trị',
      });
      return null;
    }
  }, []);

  useEffect(() => {
    let active = true;
    const syncTab = async () => {
      setAdminBanner({ type: '', text: '' });
      if (tab === 'stats') {
        try {
          const [statsRes, paymentsRes] = await Promise.all([
            adminApi.getStats(dateRange.from, dateRange.to),
            adminApi.getPayments(dateRange.from, dateRange.to),
          ]);
          if (active) {
            setStats(statsRes.data?.data || null);
            setPayments(paymentsRes.data?.data || []);
          }
        } catch (err) {
          if (active) {
            setAdminBanner({
              type: 'error',
              text: err.response?.data?.message || 'Không thể tải thống kê doanh thu',
            });
          }
        }
      } else if (tab === 'users') {
        try {
          const res = await adminApi.getUsers();
          if (active) setUsers(res.data?.data || []);
        } catch (err) {
          if (active) {
            setAdminBanner({
              type: 'error',
              text: err.response?.data?.message || 'Không thể tải danh sách người dùng',
            });
          }
        }
      } else if (tab === 'trips' || tab === 'vehicles' || tab === 'routes') {
        const loaded = await loadManagementData();
        if (active && loaded && tab === 'trips' && !editingTripId) {
          setTripForm((prev) => ({
            ...prev,
            routeId: prev.routeId || (loaded.rList[0] ? String(loaded.rList[0].id) : ''),
            vehicleId: prev.vehicleId || (loaded.vList[0] ? String(loaded.vList[0].id) : ''),
          }));
        }
      } else if (tab === 'seatmap') {
        try {
          const [vehiclesRes, tripsRes] = await Promise.all([
            adminApi.getVehicles(),
            adminApi.getTrips(),
          ]);
          if (!active) return;
          const vList = vehiclesRes.data?.data || [];
          const tList = tripsRes.data?.data || [];
          setVehicles(vList);
          setTrips(tList);
          if (vList.length > 0 && !selectedVehicleId) {
            const firstId = String(vList[0].id);
            setSelectedVehicleId(firstId);
            const seatRes = await adminApi.getSeatsByVehicle(firstId);
            if (active) setVehicleSeats(seatRes.data?.data || []);
          }
          if (tList.length > 0 && !selectedTripId) {
            const firstTripId = String(tList[0].id);
            setSelectedTripId(firstTripId);
            const mapRes = await tripSeatApi.getMapByTrip(firstTripId);
            if (active) setLiveSeatMap(mapRes.data?.data || null);
          }
        } catch (err) {
          if (active) {
            setSeatAdminMsg({
              type: 'error',
              text: err.response?.data?.message || 'Không thể tải danh sách phương tiện / chuyến đi',
            });
          }
        }
      }
    };
    syncTab();
    return () => {
      active = false;
    };
  }, [tab]); // eslint-disable-line react-hooks/exhaustive-deps

  const toggleStatus = async (id) => {
    await adminApi.toggleUserStatus(id);
    setUsers((prev) => prev.map((u) => (u.id === id ? { ...u, isActive: !u.isActive } : u)));
  };

  // ===== ROUTE HANDLERS =====
  const handleSubmitRoute = async (e) => {
    e.preventDefault();
    setSavingRoute(true);
    setAdminBanner({ type: '', text: '' });
    try {
      const payload = {
        origin: routeForm.origin.trim(),
        destination: routeForm.destination.trim(),
        durationMinutes: Number(routeForm.durationMinutes),
      };
      if (editingRouteId) {
        await adminApi.updateRoute(editingRouteId, payload);
        setAdminBanner({ type: 'success', text: 'Đã cập nhật tuyến đường.' });
      } else {
        await adminApi.createRoute(payload);
        setAdminBanner({ type: 'success', text: 'Đã thêm tuyến đường mới.' });
      }
      setEditingRouteId(null);
      setRouteForm(EMPTY_ROUTE_FORM);
      await loadManagementData();
    } catch (err) {
      setAdminBanner({
        type: 'error',
        text: err.response?.data?.message || 'Không thể lưu tuyến đường',
      });
    } finally {
      setSavingRoute(false);
    }
  };

  const handleEditRoute = (r) => {
    setEditingRouteId(r.id);
    setRouteForm({
      origin: r.origin || '',
      destination: r.destination || '',
      durationMinutes: String(r.durationMinutes ?? 60),
    });
    setAdminBanner({ type: '', text: '' });
  };

  const handleDeleteRoute = async (r) => {
    if (!window.confirm(`Xóa tuyến ${r.origin} → ${r.destination}?`)) return;
    setAdminBanner({ type: '', text: '' });
    try {
      await adminApi.deleteRoute(r.id);
      setAdminBanner({ type: 'success', text: `Đã xóa tuyến ${r.origin} → ${r.destination}.` });
      if (editingRouteId === r.id) {
        setEditingRouteId(null);
        setRouteForm(EMPTY_ROUTE_FORM);
      }
      await loadManagementData();
    } catch (err) {
      setAdminBanner({
        type: 'error',
        text: err.response?.data?.message || 'Không thể xóa tuyến đường',
      });
    }
  };

  // ===== VEHICLE HANDLERS =====
  const handleSubmitVehicle = async (e) => {
    e.preventDefault();
    setSavingVehicle(true);
    setAdminBanner({ type: '', text: '' });
    try {
      const payload = {
        name: vehicleForm.name.trim(),
        code: vehicleForm.code.trim().toUpperCase(),
        type: vehicleForm.type,
        totalSeats: Number(vehicleForm.totalSeats),
        columns: Number(vehicleForm.columns) || 4,
        vipRows: Number(vehicleForm.vipRows) || 0,
        vipExtraPrice: Number(vehicleForm.vipExtraPrice) || 0,
      };
      if (editingVehicleId) {
        await adminApi.updateVehicle(editingVehicleId, payload);
        setAdminBanner({ type: 'success', text: `Đã cập nhật phương tiện ${payload.code}.` });
      } else {
        await adminApi.createVehicle(payload);
        setAdminBanner({
          type: 'success',
          text: `Đã tạo phương tiện ${payload.code} và tự động sinh ${payload.totalSeats} ghế.`,
        });
      }
      setEditingVehicleId(null);
      setVehicleForm(EMPTY_VEHICLE_FORM);
      await loadManagementData();
    } catch (err) {
      setAdminBanner({
        type: 'error',
        text: err.response?.data?.message || 'Không thể lưu thông tin phương tiện',
      });
    } finally {
      setSavingVehicle(false);
    }
  };

  const handleEditVehicle = (v) => {
    setEditingVehicleId(v.id);
    setVehicleForm({
      name: v.name || '',
      code: v.code || '',
      type: v.type || 'BUS',
      totalSeats: String(v.totalSeats ?? 20),
      columns: '4',
      vipRows: '0',
      vipExtraPrice: '0',
    });
    setAdminBanner({ type: '', text: '' });
  };

  const handleDeleteVehicle = async (v) => {
    if (!window.confirm(`Xóa phương tiện ${v.name} (${v.code})?`)) return;
    setAdminBanner({ type: '', text: '' });
    try {
      await adminApi.deleteVehicle(v.id);
      setAdminBanner({ type: 'success', text: `Đã xóa phương tiện ${v.code}.` });
      if (editingVehicleId === v.id) {
        setEditingVehicleId(null);
        setVehicleForm(EMPTY_VEHICLE_FORM);
      }
      await loadManagementData();
    } catch (err) {
      setAdminBanner({
        type: 'error',
        text: err.response?.data?.message || 'Không thể xóa phương tiện',
      });
    }
  };

  // ===== TRIP HANDLERS =====
  const handleTripFieldChange = (field, value) => {
    setTripForm((prev) => {
      const next = { ...prev, [field]: value };
      if ((field === 'routeId' || field === 'departureTime') && !editingTripId) {
        const selectedRoute = routes.find((r) => String(r.id) === String(next.routeId));
        if (selectedRoute && next.departureTime) {
          next.arrivalTime = addMinutesToLocalInput(next.departureTime, selectedRoute.durationMinutes);
        }
      }
      return next;
    });
  };

  const handleSubmitTrip = async (e) => {
    e.preventDefault();
    setSavingTrip(true);
    setAdminBanner({ type: '', text: '' });
    try {
      const payload = {
        routeId: Number(tripForm.routeId),
        vehicleId: Number(tripForm.vehicleId),
        departureTime: tripForm.departureTime.length === 16 ? `${tripForm.departureTime}:00` : tripForm.departureTime,
        arrivalTime: tripForm.arrivalTime
          ? tripForm.arrivalTime.length === 16
            ? `${tripForm.arrivalTime}:00`
            : tripForm.arrivalTime
          : null,
        basePrice: Number(tripForm.basePrice),
        status: tripForm.status,
      };
      if (editingTripId) {
        await adminApi.updateTrip(editingTripId, payload);
        setAdminBanner({ type: 'success', text: `Đã cập nhật chuyến đi #${editingTripId}.` });
      } else {
        await adminApi.createTrip(payload);
        setAdminBanner({ type: 'success', text: 'Đã tạo chuyến đi mới và khởi tạo sơ đồ ghế.' });
      }
      setEditingTripId(null);
      setTripForm({
        ...EMPTY_TRIP_FORM,
        routeId: routes[0] ? String(routes[0].id) : '',
        vehicleId: vehicles[0] ? String(vehicles[0].id) : '',
      });
      await loadManagementData();
    } catch (err) {
      setAdminBanner({
        type: 'error',
        text: err.response?.data?.message || 'Không thể lưu thông tin chuyến đi',
      });
    } finally {
      setSavingTrip(false);
    }
  };

  const handleEditTrip = (t) => {
    setEditingTripId(t.id);
    setTripForm({
      routeId: String(t.routeId || ''),
      vehicleId: String(t.vehicleId || ''),
      departureTime: toDateTimeLocalValue(t.departureTime),
      arrivalTime: toDateTimeLocalValue(t.arrivalTime),
      basePrice: String(t.basePrice ?? 0),
      status: t.status || 'SCHEDULED',
    });
    setAdminBanner({ type: '', text: '' });
  };

  const handleDeleteTrip = async (t) => {
    if (!window.confirm(`Xóa chuyến #${t.id} (${t.origin} → ${t.destination})?`)) return;
    setAdminBanner({ type: '', text: '' });
    try {
      await adminApi.deleteTrip(t.id);
      setAdminBanner({ type: 'success', text: `Đã xóa chuyến #${t.id}.` });
      if (editingTripId === t.id) {
        setEditingTripId(null);
        setTripForm(EMPTY_TRIP_FORM);
      }
      await loadManagementData();
    } catch (err) {
      setAdminBanner({
        type: 'error',
        text: err.response?.data?.message || 'Không thể xóa chuyến đi',
      });
    }
  };

  const filteredTrips = useMemo(() => {
    return trips.filter((t) => {
      if (tripFilterStatus !== 'ALL' && t.status !== tripFilterStatus) return false;
      if (tripFilterKeyword.trim()) {
        const q = tripFilterKeyword.trim().toLowerCase();
        const hay = `${t.id} ${t.origin} ${t.destination} ${t.vehicleName} ${t.vehicleCode}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
  }, [trips, tripFilterStatus, tripFilterKeyword]);

  // ===== SEAT CONFIG HANDLERS =====
  const handleSelectVehicleSeat = (seat) => {
    setEditingSeat(seat);
    setSeatForm({
      seatType: seat.seatType || 'STANDARD',
      extraPrice: String(seat.extraPrice ?? 0),
    });
    setSeatAdminMsg({ type: '', text: '' });
  };

  const handleSaveSeatConfig = async (e) => {
    e.preventDefault();
    if (!editingSeat) return;
    const parsedExtra = Number(seatForm.extraPrice);
    if (Number.isNaN(parsedExtra) || parsedExtra < 0) {
      setSeatAdminMsg({ type: 'error', text: 'Phụ thu ghế phải lớn hơn hoặc bằng 0' });
      return;
    }

    setSavingSeat(true);
    setSeatAdminMsg({ type: '', text: '' });
    try {
      await adminApi.updateSeat(editingSeat.id, {
        seatType: seatForm.seatType,
        extraPrice: parsedExtra,
      });
      await Promise.all([loadVehicleSeatLayout(selectedVehicleId), loadManagementData()]);
      setSeatAdminMsg({
        type: 'success',
        text: `Đã cập nhật ghế ${editingSeat.seatNumber} (${seatForm.seatType}, phụ thu ${parsedExtra.toLocaleString('vi-VN')}₫) và đồng bộ giá cho các chuyến đang mở bán.`,
      });
    } catch (err) {
      setSeatAdminMsg({
        type: 'error',
        text: err.response?.data?.message || 'Lưu cấu hình ghế thất bại',
      });
    } finally {
      setSavingSeat(false);
    }
  };

  const currentVehicle = vehicles.find((v) => String(v.id) === String(selectedVehicleId));

  return (
    <div className="page">
      <h1>Quản trị hệ thống</h1>
      <div className="tab-bar" role="tablist" aria-label="Các mục quản trị">
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'stats'}
          className={tab === 'stats' ? 'tab active' : 'tab'}
          onClick={() => setTab('stats')}
        >
          <BarChart3 size={15} aria-hidden="true" /> Thống kê doanh thu
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'trips'}
          className={tab === 'trips' ? 'tab active' : 'tab'}
          onClick={() => setTab('trips')}
        >
          <CalendarClock size={15} aria-hidden="true" /> Quản lý chuyến đi
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'vehicles'}
          className={tab === 'vehicles' ? 'tab active' : 'tab'}
          onClick={() => setTab('vehicles')}
        >
          <Bus size={15} aria-hidden="true" /> Quản lý phương tiện
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'routes'}
          className={tab === 'routes' ? 'tab active' : 'tab'}
          onClick={() => setTab('routes')}
        >
          <MapPin size={15} aria-hidden="true" /> Tuyến đường
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'seatmap'}
          className={tab === 'seatmap' ? 'tab active' : 'tab'}
          onClick={() => setTab('seatmap')}
        >
          <Armchair size={15} aria-hidden="true" /> Sơ đồ ghế &amp; Trạng thái
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'users'}
          className={tab === 'users' ? 'tab active' : 'tab'}
          onClick={() => setTab('users')}
        >
          <Users size={15} aria-hidden="true" /> Người dùng
        </button>
      </div>

      {adminBanner.text && (
        <div
          role={adminBanner.type === 'error' ? 'alert' : 'status'}
          className={`seat-alert-banner ${adminBanner.type === 'error' ? 'conflict' : 'info'}`}
          style={{
            marginBottom: '1rem',
            ...(adminBanner.type === 'success'
              ? { background: '#e6f7ee', borderColor: '#86efac', color: '#007a41' }
              : {}),
          }}
        >
          <div className="seat-alert-content">
            {adminBanner.type === 'error' ? (
              <AlertCircle size={18} aria-hidden="true" />
            ) : (
              <CheckCircle2 size={18} aria-hidden="true" />
            )}
            <span>{adminBanner.text}</span>
          </div>
        </div>
      )}

      {tab === 'stats' && (
        <div>
          <div className="date-filter">
            <label>
              Từ:{' '}
              <input
                type="date"
                value={dateRange.from}
                onChange={(e) => setDateRange({ ...dateRange, from: e.target.value })}
              />
            </label>
            <label>
              Đến:{' '}
              <input
                type="date"
                value={dateRange.to}
                onChange={(e) => setDateRange({ ...dateRange, to: e.target.value })}
              />
            </label>
            <button type="button" className="btn-primary" onClick={loadStats}>
              Lọc
            </button>
          </div>
          {loading ? (
            <div className="loading">Đang tải...</div>
          ) : stats ? (
            <StatsDashboard stats={stats} payments={payments} />
          ) : null}
        </div>
      )}

      {tab === 'trips' && (
        <div className="admin-crud-layout">
          <form className="admin-form-panel" onSubmit={handleSubmitTrip}>
            <div className="admin-form-header">
              <h2>{editingTripId ? `Chỉnh sửa chuyến #${editingTripId}` : 'Tạo chuyến đi mới'}</h2>
              {editingTripId && (
                <button
                  type="button"
                  className="btn-secondary btn-compact"
                  onClick={() => {
                    setEditingTripId(null);
                    setTripForm({
                      ...EMPTY_TRIP_FORM,
                      routeId: routes[0] ? String(routes[0].id) : '',
                      vehicleId: vehicles[0] ? String(vehicles[0].id) : '',
                    });
                  }}
                >
                  <X size={14} aria-hidden="true" /> Hủy sửa
                </button>
              )}
            </div>

            <div className="admin-form-grid">
              <div className="admin-control-field">
                <label htmlFor="trip-route">Tuyến đường</label>
                <select
                  id="trip-route"
                  value={tripForm.routeId}
                  onChange={(e) => handleTripFieldChange('routeId', e.target.value)}
                  required
                >
                  <option value="">-- Chọn tuyến --</option>
                  {routes.map((r) => (
                    <option key={r.id} value={r.id}>
                      {r.origin} → {r.destination} ({r.durationMinutes} phút)
                    </option>
                  ))}
                </select>
              </div>

              <div className="admin-control-field">
                <label htmlFor="trip-vehicle">Phương tiện</label>
                <select
                  id="trip-vehicle"
                  value={tripForm.vehicleId}
                  onChange={(e) => handleTripFieldChange('vehicleId', e.target.value)}
                  required
                >
                  <option value="">-- Chọn phương tiện --</option>
                  {vehicles.map((v) => (
                    <option key={v.id} value={v.id}>
                      [{v.type}] {v.name} ({v.code}) · {v.totalSeats} ghế
                    </option>
                  ))}
                </select>
              </div>

              <div className="admin-control-field">
                <label htmlFor="trip-departure">Giờ khởi hành</label>
                <input
                  id="trip-departure"
                  type="datetime-local"
                  value={tripForm.departureTime}
                  onChange={(e) => handleTripFieldChange('departureTime', e.target.value)}
                  required
                />
              </div>

              <div className="admin-control-field">
                <label htmlFor="trip-arrival">Giờ đến dự kiến</label>
                <input
                  id="trip-arrival"
                  type="datetime-local"
                  value={tripForm.arrivalTime}
                  onChange={(e) => handleTripFieldChange('arrivalTime', e.target.value)}
                  required
                />
              </div>

              <div className="admin-control-field">
                <label htmlFor="trip-price">Giá vé cơ bản (VNĐ)</label>
                <input
                  id="trip-price"
                  type="number"
                  min={0}
                  step={10000}
                  value={tripForm.basePrice}
                  onChange={(e) => handleTripFieldChange('basePrice', e.target.value)}
                  required
                />
              </div>

              <div className="admin-control-field">
                <label htmlFor="trip-status">Trạng thái</label>
                <select
                  id="trip-status"
                  value={tripForm.status}
                  onChange={(e) => handleTripFieldChange('status', e.target.value)}
                >
                  <option value="SCHEDULED">SCHEDULED (Mở bán)</option>
                  <option value="DEPARTED">DEPARTED (Đã khởi hành)</option>
                  <option value="CANCELLED">CANCELLED (Đã hủy)</option>
                </select>
              </div>
            </div>

            <div className="admin-form-actions">
              <button type="submit" className="btn-primary" disabled={savingTrip}>
                {editingTripId ? <Save size={15} aria-hidden="true" /> : <Plus size={15} aria-hidden="true" />}
                {savingTrip ? 'Đang lưu...' : editingTripId ? 'Cập nhật chuyến' : 'Thêm chuyến đi'}
              </button>
            </div>
          </form>

          <div className="admin-list-panel">
            <div className="admin-list-toolbar">
              <input
                type="search"
                placeholder="Tìm theo tuyến, tên xe hoặc mã xe..."
                value={tripFilterKeyword}
                onChange={(e) => setTripFilterKeyword(e.target.value)}
              />
              <select
                aria-label="Lọc trạng thái chuyến"
                value={tripFilterStatus}
                onChange={(e) => setTripFilterStatus(e.target.value)}
              >
                <option value="ALL">Tất cả trạng thái</option>
                <option value="SCHEDULED">SCHEDULED</option>
                <option value="DEPARTED">DEPARTED</option>
                <option value="CANCELLED">CANCELLED</option>
              </select>
              <button type="button" className="cabin-refresh-btn" onClick={loadManagementData}>
                <RefreshCw size={14} aria-hidden="true" /> Làm mới
              </button>
            </div>

            <div className="users-table">
              <table>
                <thead>
                  <tr>
                    <th scope="col">ID</th>
                    <th scope="col">Tuyến đường</th>
                    <th scope="col">Phương tiện</th>
                    <th scope="col">Khởi hành / Đến</th>
                    <th scope="col">Giá cơ bản</th>
                    <th scope="col">Ghế trống</th>
                    <th scope="col">Trạng thái</th>
                    <th scope="col">Thao tác</th>
                  </tr>
                </thead>
                <tbody>
                  {filteredTrips.map((t) => (
                    <tr key={t.id}>
                      <td className="mono">#{t.id}</td>
                      <td>
                        <strong>{t.origin} → {t.destination}</strong>
                        <div className="table-sub">{t.durationMinutes} phút</div>
                      </td>
                      <td>
                        <div style={{ display: 'flex', alignItems: 'center', gap: '4px' }}>
                          {t.vehicleType === 'FLIGHT' ? <Plane size={14} aria-hidden="true" /> : <Bus size={14} aria-hidden="true" />}
                          <span>{t.vehicleName}</span>
                        </div>
                        <div className="table-sub mono">{t.vehicleCode}</div>
                      </td>
                      <td className="mono table-sub">
                        <div>Đi: {new Date(t.departureTime).toLocaleString('vi-VN')}</div>
                        <div>Đến: {new Date(t.arrivalTime).toLocaleString('vi-VN')}</div>
                      </td>
                      <td className="mono"><strong>{Number(t.basePrice || 0).toLocaleString('vi-VN')} ₫</strong></td>
                      <td className="mono">{t.availableSeats}/{t.totalSeats}</td>
                      <td>
                        <span
                          className={`badge ${
                            t.status === 'SCHEDULED'
                              ? 'active'
                              : t.status === 'CANCELLED'
                                ? 'inactive'
                                : 'pending'
                          }`}
                        >
                          {t.status}
                        </span>
                      </td>
                      <td>
                        <div className="table-actions">
                          <button
                            type="button"
                            className="btn-secondary btn-compact"
                            onClick={() => handleEditTrip(t)}
                          >
                            <Edit3 size={13} aria-hidden="true" /> Sửa
                          </button>
                          <button
                            type="button"
                            className="btn-danger btn-compact"
                            onClick={() => handleDeleteTrip(t)}
                          >
                            <Trash2 size={13} aria-hidden="true" /> Xóa
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                  {filteredTrips.length === 0 && (
                    <tr>
                      <td colSpan={8} style={{ textAlign: 'center', color: 'var(--muted)' }}>
                        Chưa có chuyến đi nào phù hợp.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}

      {tab === 'vehicles' && (
        <div className="admin-crud-layout">
          <form className="admin-form-panel" onSubmit={handleSubmitVehicle}>
            <div className="admin-form-header">
              <h2>{editingVehicleId ? `Sửa phương tiện #${editingVehicleId}` : 'Thêm phương tiện mới'}</h2>
              {editingVehicleId && (
                <button
                  type="button"
                  className="btn-secondary btn-compact"
                  onClick={() => {
                    setEditingVehicleId(null);
                    setVehicleForm(EMPTY_VEHICLE_FORM);
                  }}
                >
                  <X size={14} aria-hidden="true" /> Hủy sửa
                </button>
              )}
            </div>

            <div className="admin-form-grid">
              <div className="admin-control-field">
                <label htmlFor="veh-name">Tên phương tiện</label>
                <input
                  id="veh-name"
                  placeholder="VD: Airbus A320 / Limousine 34 chỗ"
                  value={vehicleForm.name}
                  onChange={(e) => setVehicleForm({ ...vehicleForm, name: e.target.value })}
                  required
                />
              </div>

              <div className="admin-control-field">
                <label htmlFor="veh-code">Mã phương tiện</label>
                <input
                  id="veh-code"
                  placeholder="VD: VN220, PT009"
                  value={vehicleForm.code}
                  onChange={(e) => setVehicleForm({ ...vehicleForm, code: e.target.value })}
                  required
                />
              </div>

              <div className="admin-control-field">
                <label htmlFor="veh-type">Loại hình</label>
                <select
                  id="veh-type"
                  value={vehicleForm.type}
                  onChange={(e) => setVehicleForm({ ...vehicleForm, type: e.target.value })}
                >
                  <option value="BUS">BUS (Xe khách)</option>
                  <option value="FLIGHT">FLIGHT (Máy bay)</option>
                </select>
              </div>

              <div className="admin-control-field">
                <label htmlFor="veh-seats">Tổng số ghế</label>
                <input
                  id="veh-seats"
                  type="number"
                  min={1}
                  max={200}
                  value={vehicleForm.totalSeats}
                  onChange={(e) => setVehicleForm({ ...vehicleForm, totalSeats: e.target.value })}
                  required
                />
              </div>

              <div className="admin-control-field">
                <label htmlFor="veh-cols">Số cột mỗi hàng (tạo sơ đồ)</label>
                <select
                  id="veh-cols"
                  value={vehicleForm.columns}
                  onChange={(e) => setVehicleForm({ ...vehicleForm, columns: e.target.value })}
                >
                  <option value="2">2 cột (1-1)</option>
                  <option value="3">3 cột (2-1)</option>
                  <option value="4">4 cột (2-2)</option>
                  <option value="6">6 cột (3-3)</option>
                </select>
              </div>

              <div className="admin-control-field">
                <label htmlFor="veh-vip-rows">Số hàng đầu là VIP</label>
                <input
                  id="veh-vip-rows"
                  type="number"
                  min={0}
                  max={20}
                  value={vehicleForm.vipRows}
                  onChange={(e) => setVehicleForm({ ...vehicleForm, vipRows: e.target.value })}
                />
              </div>

              <div className="admin-control-field">
                <label htmlFor="veh-vip-extra">Phụ thu ghế VIP (VNĐ)</label>
                <input
                  id="veh-vip-extra"
                  type="number"
                  min={0}
                  step={10000}
                  value={vehicleForm.vipExtraPrice}
                  onChange={(e) => setVehicleForm({ ...vehicleForm, vipExtraPrice: e.target.value })}
                />
              </div>
            </div>

            <div className="admin-form-actions">
              <button type="submit" className="btn-primary" disabled={savingVehicle}>
                {editingVehicleId ? <Save size={15} aria-hidden="true" /> : <Plus size={15} aria-hidden="true" />}
                {savingVehicle ? 'Đang lưu...' : editingVehicleId ? 'Cập nhật phương tiện' : 'Thêm phương tiện'}
              </button>
            </div>
          </form>

          <div className="users-table">
            <table>
              <thead>
                <tr>
                  <th scope="col">ID</th>
                  <th scope="col">Mã</th>
                  <th scope="col">Tên phương tiện</th>
                  <th scope="col">Loại</th>
                  <th scope="col">Tổng ghế (STD / VIP)</th>
                  <th scope="col">Số chuyến</th>
                  <th scope="col">Thao tác</th>
                </tr>
              </thead>
              <tbody>
                {vehicles.map((v) => (
                  <tr key={v.id}>
                    <td className="mono">#{v.id}</td>
                    <td className="mono"><strong>{v.code}</strong></td>
                    <td>{v.name}</td>
                    <td>
                      <span className={`badge ${v.type === 'FLIGHT' ? 'ADMIN' : 'USER'}`}>
                        {v.type}
                      </span>
                    </td>
                    <td className="mono">
                      {v.totalSeats} ({v.standardSeatCount} / {v.vipSeatCount})
                    </td>
                    <td className="mono">{v.tripCount ?? 0}</td>
                    <td>
                      <div className="table-actions">
                        <button
                          type="button"
                          className="btn-secondary btn-compact"
                          onClick={() => {
                            const id = String(v.id);
                            setSelectedVehicleId(id);
                            setSeatSubMode('vehicle');
                            setTab('seatmap');
                            loadVehicleSeatLayout(id);
                          }}
                        >
                          <Armchair size={13} aria-hidden="true" /> Sơ đồ ghế
                        </button>
                        <button
                          type="button"
                          className="btn-secondary btn-compact"
                          onClick={() => handleEditVehicle(v)}
                        >
                          <Edit3 size={13} aria-hidden="true" /> Sửa
                        </button>
                        <button
                          type="button"
                          className="btn-danger btn-compact"
                          onClick={() => handleDeleteVehicle(v)}
                        >
                          <Trash2 size={13} aria-hidden="true" /> Xóa
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {tab === 'routes' && (
        <div className="admin-crud-layout">
          <form className="admin-form-panel" onSubmit={handleSubmitRoute}>
            <div className="admin-form-header">
              <h2>{editingRouteId ? `Sửa tuyến đường #${editingRouteId}` : 'Thêm tuyến đường mới'}</h2>
              {editingRouteId && (
                <button
                  type="button"
                  className="btn-secondary btn-compact"
                  onClick={() => {
                    setEditingRouteId(null);
                    setRouteForm(EMPTY_ROUTE_FORM);
                  }}
                >
                  <X size={14} aria-hidden="true" /> Hủy sửa
                </button>
              )}
            </div>

            <div className="admin-form-grid">
              <div className="admin-control-field">
                <label htmlFor="route-origin">Điểm đi</label>
                <input
                  id="route-origin"
                  placeholder="VD: Hà Nội"
                  value={routeForm.origin}
                  onChange={(e) => setRouteForm({ ...routeForm, origin: e.target.value })}
                  required
                />
              </div>

              <div className="admin-control-field">
                <label htmlFor="route-dest">Điểm đến</label>
                <input
                  id="route-dest"
                  placeholder="VD: Đà Nẵng"
                  value={routeForm.destination}
                  onChange={(e) => setRouteForm({ ...routeForm, destination: e.target.value })}
                  required
                />
              </div>

              <div className="admin-control-field">
                <label htmlFor="route-duration">Thời gian di chuyển (phút)</label>
                <input
                  id="route-duration"
                  type="number"
                  min={1}
                  value={routeForm.durationMinutes}
                  onChange={(e) => setRouteForm({ ...routeForm, durationMinutes: e.target.value })}
                  required
                />
              </div>
            </div>

            <div className="admin-form-actions">
              <button type="submit" className="btn-primary" disabled={savingRoute}>
                {editingRouteId ? <Save size={15} aria-hidden="true" /> : <Plus size={15} aria-hidden="true" />}
                {savingRoute ? 'Đang lưu...' : editingRouteId ? 'Cập nhật tuyến' : 'Thêm tuyến đường'}
              </button>
            </div>
          </form>

          <div className="users-table">
            <table>
              <thead>
                <tr>
                  <th scope="col">ID</th>
                  <th scope="col">Điểm đi</th>
                  <th scope="col">Điểm đến</th>
                  <th scope="col">Thời lượng</th>
                  <th scope="col">Số chuyến</th>
                  <th scope="col">Thao tác</th>
                </tr>
              </thead>
              <tbody>
                {routes.map((r) => (
                  <tr key={r.id}>
                    <td className="mono">#{r.id}</td>
                    <td><strong>{r.origin}</strong></td>
                    <td><strong>{r.destination}</strong></td>
                    <td className="mono">{r.durationMinutes} phút</td>
                    <td className="mono">{r.tripCount ?? 0}</td>
                    <td>
                      <div className="table-actions">
                        <button
                          type="button"
                          className="btn-secondary btn-compact"
                          onClick={() => handleEditRoute(r)}
                        >
                          <Edit3 size={13} aria-hidden="true" /> Sửa
                        </button>
                        <button
                          type="button"
                          className="btn-danger btn-compact"
                          onClick={() => handleDeleteRoute(r)}
                        >
                          <Trash2 size={13} aria-hidden="true" /> Xóa
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {tab === 'users' && (
        <div className="users-table">
          <table>
            <thead>
              <tr>
                <th scope="col">ID</th>
                <th scope="col">Email</th>
                <th scope="col">Họ tên</th>
                <th scope="col">Vai trò</th>
                <th scope="col">Trạng thái</th>
                <th scope="col">Hành động</th>
              </tr>
            </thead>
            <tbody>
              {users.map((u) => (
                <tr key={u.id}>
                  <td>{u.id}</td>
                  <td>{u.email}</td>
                  <td>{u.fullName}</td>
                  <td>
                    <span className={`badge ${u.role}`}>{u.role}</span>
                  </td>
                  <td>
                    <span className={`badge ${u.isActive ? 'active' : 'inactive'}`}>
                      {u.isActive ? 'Hoạt động' : 'Bị khóa'}
                    </span>
                  </td>
                  <td>
                    <button type="button" className="btn-small" onClick={() => toggleStatus(u.id)}>
                      {u.isActive ? 'Khóa' : 'Mở khóa'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {tab === 'seatmap' && (
        <div>
          <div className="cabin-filter-pills" style={{ marginBottom: '1rem' }}>
            <button
              type="button"
              className="cabin-filter-btn"
              aria-pressed={seatSubMode === 'vehicle'}
              onClick={() => setSeatSubMode('vehicle')}
            >
              <Crown size={14} aria-hidden="true" /> Cấu hình ghế theo phương tiện
            </button>
            <button
              type="button"
              className="cabin-filter-btn"
              aria-pressed={seatSubMode === 'trip'}
              onClick={() => setSeatSubMode('trip')}
            >
              <Armchair size={14} aria-hidden="true" /> Giám sát ghế trực tiếp theo chuyến
            </button>
          </div>

          {seatAdminMsg.text && (
            <div
              role={seatAdminMsg.type === 'error' ? 'alert' : 'status'}
              className={`seat-alert-banner ${seatAdminMsg.type === 'error' ? 'conflict' : 'info'}`}
              style={{ marginBottom: '1rem' }}
            >
              <div className="seat-alert-content">
                {seatAdminMsg.type === 'success' && <CheckCircle2 size={18} aria-hidden="true" />}
                <span>{seatAdminMsg.text}</span>
              </div>
            </div>
          )}

          {seatSubMode === 'vehicle' ? (
            <>
              <div className="admin-seat-controls">
                <div className="admin-control-field">
                  <label htmlFor="admin-vehicle-select">Chọn phương tiện cần cấu hình ghế</label>
                  <select
                    id="admin-vehicle-select"
                    value={selectedVehicleId}
                    onChange={(e) => {
                      setSelectedVehicleId(e.target.value);
                      loadVehicleSeatLayout(e.target.value);
                    }}
                  >
                    {vehicles.map((v) => (
                      <option key={v.id} value={v.id}>
                        {v.name} ({v.code}) — {v.type} · {v.totalSeats} ghế ({v.vipSeatCount} VIP)
                      </option>
                    ))}
                  </select>
                </div>
                <button
                  type="button"
                  className="cabin-refresh-btn"
                  onClick={() => loadVehicleSeatLayout(selectedVehicleId)}
                >
                  <RefreshCw size={14} aria-hidden="true" /> Tải lại sơ đồ
                </button>
              </div>

              <div className="admin-seat-workspace">
                <div className="seatmap-cabin-panel">
                  <div className="cabin-toolbar">
                    <h2 className="cabin-toolbar-title">
                      {currentVehicle
                        ? `${currentVehicle.name} (${currentVehicle.code})`
                        : 'Sơ đồ phương tiện'}
                    </h2>
                    <span className="summary-count-pill">
                      {vehicleSeats.length} ghế
                    </span>
                  </div>
                  <SeatMap
                    seats={vehicleSeats}
                    selected={editingSeat ? [editingSeat] : []}
                    onToggle={handleSelectVehicleSeat}
                    vehicleType={currentVehicle?.type || 'FLIGHT'}
                    mode="admin-config"
                  />
                </div>

                <aside className="admin-seat-editor" aria-label="Chỉnh sửa thông tin ghế">
                  <h2 style={{ fontSize: '1.0625rem', fontWeight: 800 }}>Cấu hình ghế</h2>
                  {!editingSeat ? (
                    <div className="summary-empty">
                      Nhấn vào một ghế trên sơ đồ bên trái để thay đổi hạng ghế (STANDARD / VIP) và mức phụ thu.
                    </div>
                  ) : (
                    <form onSubmit={handleSaveSeatConfig} style={{ display: 'flex', flexDirection: 'column', gap: '0.85rem' }}>
                      <div className="selected-seat-row">
                        <div className="selected-seat-info">
                          <span className="selected-seat-code">Ghế {editingSeat.seatNumber}</span>
                          <span className="selected-seat-sub">
                            Vị trí lưới: Hàng {editingSeat.rowIndex + 1}, Cột {editingSeat.colIndex + 1}
                          </span>
                        </div>
                        <span className={`seat-tier-chip ${editingSeat.seatType}`}>
                          {editingSeat.seatType}
                        </span>
                      </div>

                      <div className="admin-control-field">
                        <label htmlFor="edit-seat-type">Hạng ghế</label>
                        <select
                          id="edit-seat-type"
                          value={seatForm.seatType}
                          onChange={(e) => setSeatForm({ ...seatForm, seatType: e.target.value })}
                        >
                          <option value="STANDARD">STANDARD (Phổ thông)</option>
                          <option value="VIP">VIP (Thương gia / Ưu tiên)</option>
                        </select>
                      </div>

                      <div className="admin-control-field">
                        <label htmlFor="edit-seat-extra">Phụ thu (VNĐ)</label>
                        <input
                          id="edit-seat-extra"
                          type="number"
                          min={0}
                          step={10000}
                          value={seatForm.extraPrice}
                          onChange={(e) => setSeatForm({ ...seatForm, extraPrice: e.target.value })}
                          required
                        />
                      </div>

                      <button type="submit" className="btn-seatmap-cta" disabled={savingSeat}>
                        <Save size={16} aria-hidden="true" />
                        {savingSeat ? 'Đang lưu...' : 'Lưu cấu hình ghế'}
                      </button>
                    </form>
                  )}
                </aside>
              </div>
            </>
          ) : (
            <>
              <div className="admin-seat-controls">
                <div className="admin-control-field">
                  <label htmlFor="admin-trip-select">Chọn chuyến đi cần giám sát sơ đồ ghế</label>
                  <select
                    id="admin-trip-select"
                    value={selectedTripId}
                    onChange={(e) => {
                      setSelectedTripId(e.target.value);
                      loadLiveTripSeatMap(e.target.value);
                    }}
                  >
                    {trips.map((t) => (
                      <option key={t.id} value={t.id}>
                        #{t.id} · {t.origin} → {t.destination} ({t.vehicleCode}) · {new Date(t.departureTime).toLocaleString('vi-VN')} [{t.status}]
                      </option>
                    ))}
                  </select>
                </div>
                <button
                  type="button"
                  className="cabin-refresh-btn"
                  onClick={() => loadLiveTripSeatMap(selectedTripId)}
                >
                  <RefreshCw size={14} aria-hidden="true" /> Làm mới trạng thái
                </button>
              </div>

              {liveSeatMap && (
                <div className="admin-seat-workspace">
                  <div className="seatmap-cabin-panel">
                    <div className="cabin-toolbar">
                      <h2 className="cabin-toolbar-title">
                        {liveSeatMap.trip.origin} → {liveSeatMap.trip.destination} ({liveSeatMap.trip.vehicleCode})
                      </h2>
                      <div style={{ display: 'flex', gap: '0.45rem', flexWrap: 'wrap' }}>
                        <span className="summary-count-pill">Trống: {liveSeatMap.availableCount}</span>
                        <span className="summary-count-pill" style={{ background: '#fff8e6', color: '#92400e', padding: '2px 8px', borderRadius: '6px' }}>
                          Đang giữ: {liveSeatMap.holdingCount}
                        </span>
                        <span className="summary-count-pill" style={{ background: '#fce8e6', color: '#8c1d18', padding: '2px 8px', borderRadius: '6px' }}>
                          Đã đặt: {liveSeatMap.bookedCount}
                        </span>
                      </div>
                    </div>

                    <SeatMap
                      seats={liveSeatMap.seats}
                      selected={inspectedTripSeat ? [inspectedTripSeat] : []}
                      onToggle={(seat) => setInspectedTripSeat(seat)}
                      vehicleType={liveSeatMap.trip.vehicleType}
                      aisleAfterCol={liveSeatMap.aisleAfterCol}
                      mode="admin-live"
                      basePrice={liveSeatMap.trip.basePrice}
                    />
                  </div>

                  <aside className="admin-seat-editor" aria-label="Chi tiết ghế trên chuyến">
                    <h2 style={{ fontSize: '1.0625rem', fontWeight: 800 }}>Chi tiết ghế chuyến đi</h2>
                    {!inspectedTripSeat ? (
                      <div className="summary-empty">
                        Nhấn vào bất kỳ ghế nào (trống, đang giữ hoặc đã đặt) để kiểm tra giá vé và người đang giữ chỗ.
                      </div>
                    ) : (
                      <div style={{ display: 'flex', flexDirection: 'column', gap: '0.65rem', fontSize: '0.9rem' }}>
                        <div>
                          <strong>Ghế:</strong> {inspectedTripSeat.seatNumber} ({inspectedTripSeat.seatType})
                        </div>
                        <div>
                          <strong>Trạng thái:</strong> {inspectedTripSeat.status}
                        </div>
                        <div>
                          <strong>Giá vé:</strong>{' '}
                          {Number(inspectedTripSeat.finalPrice || 0).toLocaleString('vi-VN')} VNĐ
                        </div>
                        {inspectedTripSeat.lockedByUserEmail && (
                          <div>
                            <strong>Đang giữ bởi:</strong> {inspectedTripSeat.lockedByUserEmail}
                          </div>
                        )}
                        {inspectedTripSeat.lockedUntil && (
                          <div>
                            <strong>Hết hạn giữ lúc:</strong>{' '}
                            {new Date(inspectedTripSeat.lockedUntil).toLocaleTimeString('vi-VN')}
                          </div>
                        )}
                      </div>
                    )}
                  </aside>
                </div>
              )}
            </>
          )}
        </div>
      )}
    </div>
  );
}
