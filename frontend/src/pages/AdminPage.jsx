import { useState, useEffect, useCallback } from 'react';
import { Armchair, CheckCircle2, Crown, RefreshCw, Save, Users, BarChart3 } from 'lucide-react';
import { adminApi } from '../api/adminApi';
import { tripApi, tripSeatApi } from '../api/tripApi';
import StatsDashboard from '../components/StatsDashboard';
import SeatMap from '../components/SeatMap';
import '../styles/seatmap.css';

export default function AdminPage() {
  const [stats, setStats] = useState(null);
  const [users, setUsers] = useState([]);
  const [dateRange, setDateRange] = useState(() => ({
    from: new Date(Date.now() - 30 * 86400000).toISOString().split('T')[0],
    to: new Date().toISOString().split('T')[0],
  }));
  const [tab, setTab] = useState('stats');
  const [loading, setLoading] = useState(false);

  // Admin Seat Map State
  const [seatSubMode, setSeatSubMode] = useState('vehicle'); // 'vehicle' | 'trip'
  const [vehicles, setVehicles] = useState([]);
  const [selectedVehicleId, setSelectedVehicleId] = useState('');
  const [vehicleSeats, setVehicleSeats] = useState([]);
  const [editingSeat, setEditingSeat] = useState(null);
  const [seatForm, setSeatForm] = useState({ seatType: 'STANDARD', extraPrice: '0' });
  const [savingSeat, setSavingSeat] = useState(false);

  const [trips, setTrips] = useState([]);
  const [selectedTripId, setSelectedTripId] = useState('');
  const [liveSeatMap, setLiveSeatMap] = useState(null);
  const [inspectedTripSeat, setInspectedTripSeat] = useState(null);
  const [seatAdminMsg, setSeatAdminMsg] = useState({ type: '', text: '' });

  const loadStats = async () => {
    setLoading(true);
    try {
      const res = await adminApi.getStats(dateRange.from, dateRange.to);
      setStats(res.data.data);
    } catch (e) {
      console.error(e);
    } finally {
      setLoading(false);
    }
  };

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

  const bootstrapSeatAdminData = useCallback(async () => {
    try {
      const [vehiclesRes, tripsRes] = await Promise.all([
        adminApi.getVehicles(),
        tripApi.getAll(),
      ]);
      const vList = vehiclesRes.data?.data || [];
      const tList = tripsRes.data?.data || [];
      setVehicles(vList);
      setTrips(tList);
      if (vList.length > 0 && !selectedVehicleId) {
        const firstId = String(vList[0].id);
        setSelectedVehicleId(firstId);
        loadVehicleSeatLayout(firstId);
      }
      if (tList.length > 0 && !selectedTripId) {
        const firstTripId = String(tList[0].id);
        setSelectedTripId(firstTripId);
        loadLiveTripSeatMap(firstTripId);
      }
    } catch (err) {
      setSeatAdminMsg({
        type: 'error',
        text: err.response?.data?.message || 'Không thể tải danh sách phương tiện / chuyến đi',
      });
    }
  }, [selectedVehicleId, selectedTripId, loadVehicleSeatLayout, loadLiveTripSeatMap]);

  useEffect(() => {
    let active = true;
    const syncTab = async () => {
      if (tab === 'stats') {
        try {
          const res = await adminApi.getStats(dateRange.from, dateRange.to);
          if (active) setStats(res.data.data);
        } catch (e) {
          console.error(e);
        }
      } else if (tab === 'users') {
        try {
          const res = await adminApi.getUsers();
          if (active) setUsers(res.data.data || []);
        } catch (e) {
          console.error(e);
        }
      } else if (tab === 'seatmap') {
        try {
          const [vehiclesRes, tripsRes] = await Promise.all([
            adminApi.getVehicles(),
            tripApi.getAll(),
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
      await Promise.all([loadVehicleSeatLayout(selectedVehicleId), bootstrapSeatAdminData()]);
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
          <BarChart3 size={15} aria-hidden="true" style={{ verticalAlign: 'text-bottom', marginRight: '4px' }} />
          Thống kê doanh thu
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'users'}
          className={tab === 'users' ? 'tab active' : 'tab'}
          onClick={() => setTab('users')}
        >
          <Users size={15} aria-hidden="true" style={{ verticalAlign: 'text-bottom', marginRight: '4px' }} />
          Quản lý người dùng
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'seatmap'}
          className={tab === 'seatmap' ? 'tab active' : 'tab'}
          onClick={() => setTab('seatmap')}
        >
          <Armchair size={15} aria-hidden="true" style={{ verticalAlign: 'text-bottom', marginRight: '4px' }} />
          Sơ đồ ghế &amp; Trạng thái
        </button>
      </div>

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
            <StatsDashboard stats={stats} />
          ) : null}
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
                        <span className="summary-count-pill" style={{ background: '#fff8e6', color: '#92400e' }}>
                          Đang giữ: {liveSeatMap.holdingCount}
                        </span>
                        <span className="summary-count-pill" style={{ background: '#fce8e6', color: '#8c1d18' }}>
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
