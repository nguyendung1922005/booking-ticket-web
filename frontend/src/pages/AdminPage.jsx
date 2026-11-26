import { useState, useEffect } from 'react';
import { adminApi } from '../api/adminApi';
import StatsDashboard from '../components/StatsDashboard';

export default function AdminPage() {
  const [stats, setStats] = useState(null);
  const [users, setUsers] = useState([]);
  const [dateRange, setDateRange] = useState({
    from: new Date(Date.now() - 30 * 86400000).toISOString().split('T')[0],
    to: new Date().toISOString().split('T')[0],
  });
  const [tab, setTab] = useState('stats');
  const [loading, setLoading] = useState(false);

  const loadStats = async () => {
    setLoading(true);
    try {
      const res = await adminApi.getStats(dateRange.from, dateRange.to);
      setStats(res.data.data);
    } catch(e) {
      console.error(e);
    } finally {
      setLoading(false);
    }
  };

  const loadUsers = async () => {
    try {
      const res = await adminApi.getUsers();
      setUsers(res.data.data || []);
    } catch(e) { console.error(e); }
  };

  useEffect(() => {
    if (tab === 'stats') loadStats();
    else if (tab === 'users') loadUsers();
  }, [tab]);

  const toggleStatus = async (id) => {
    await adminApi.toggleUserStatus(id);
    setUsers(prev => prev.map(u => u.id === id ? { ...u, isActive: !u.isActive } : u));
  };

  return (
    <div className="page">
      <h2>⚙️ Quản trị hệ thống</h2>
      <div className="tab-bar">
        <button className={tab === 'stats' ? 'tab active' : 'tab'} onClick={() => setTab('stats')}>
          📊 Thống kê doanh thu
        </button>
        <button className={tab === 'users' ? 'tab active' : 'tab'} onClick={() => setTab('users')}>
          👥 Quản lý người dùng
        </button>
      </div>

      {tab === 'stats' && (
        <div>
          <div className="date-filter">
            <label>Từ: <input type="date" value={dateRange.from}
              onChange={e => setDateRange({...dateRange, from: e.target.value})} /></label>
            <label>Đến: <input type="date" value={dateRange.to}
              onChange={e => setDateRange({...dateRange, to: e.target.value})} /></label>
            <button className="btn-primary" onClick={loadStats}>Lọc</button>
          </div>
          {loading ? <div className="loading">Đang tải...</div>
            : stats ? <StatsDashboard stats={stats} /> : null}
        </div>
      )}

      {tab === 'users' && (
        <div className="users-table">
          <table>
            <thead>
              <tr><th>ID</th><th>Email</th><th>Họ tên</th><th>Vai trò</th><th>Trạng thái</th><th>Hành động</th></tr>
            </thead>
            <tbody>
              {users.map(u => (
                <tr key={u.id}>
                  <td>{u.id}</td><td>{u.email}</td><td>{u.fullName}</td>
                  <td><span className={`badge ${u.role}`}>{u.role}</span></td>
                  <td><span className={`badge ${u.isActive ? 'active' : 'inactive'}`}>
                    {u.isActive ? '✅ Hoạt động' : '🔒 Bị khóa'}
                  </span></td>
                  <td><button className="btn-small" onClick={() => toggleStatus(u.id)}>
                    {u.isActive ? 'Khóa' : 'Mở khóa'}
                  </button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
