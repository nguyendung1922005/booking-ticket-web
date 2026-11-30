import { useState } from 'react';
import { authApi } from '../api/authApi';

export default function LoginPage({ onLogin, notice = '' }) {
  const [mode, setMode] = useState('login'); // 'login' | 'register'
  const [form, setForm] = useState({ email: '', password: '', fullName: '', phone: '' });
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const handle = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const res =
        mode === 'login'
          ? await authApi.login({ email: form.email, password: form.password })
          : await authApi.register(form);
      const { token, email, fullName, role } = res.data.data;
      localStorage.setItem('token', token);
      localStorage.setItem('user', JSON.stringify({ email, fullName, role }));
      onLogin({ email, fullName, role });
    } catch (err) {
      setError(err.response?.data?.message || 'Đã xảy ra lỗi');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-container">
      <div className="auth-card">
        <h1>{mode === 'login' ? 'Đăng nhập' : 'Đăng ký'}</h1>
        {notice && (
          <div
            role="status"
            style={{
              background: '#ebf5ff',
              border: '1px solid #b6dcfe',
              color: '#023e7d',
              borderRadius: '8px',
              padding: '0.75rem 0.9rem',
              fontSize: '0.875rem',
              marginBottom: '1rem',
            }}
          >
            {notice}
          </div>
        )}
        {error && (
          <div className="error-msg" role="alert">
            {error}
          </div>
        )}
        <form onSubmit={handle}>
          {mode === 'register' && (
            <>
              <input
                placeholder="Họ và tên"
                value={form.fullName}
                autoComplete="name"
                onChange={(e) => setForm({ ...form, fullName: e.target.value })}
                required
              />
              <input
                placeholder="Số điện thoại"
                type="tel"
                autoComplete="tel"
                value={form.phone}
                onChange={(e) => setForm({ ...form, phone: e.target.value })}
              />
            </>
          )}
          <input
            type="email"
            placeholder="Email"
            autoComplete="email"
            value={form.email}
            onChange={(e) => setForm({ ...form, email: e.target.value })}
            required
          />
          <input
            type="password"
            placeholder="Mật khẩu"
            autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
            value={form.password}
            onChange={(e) => setForm({ ...form, password: e.target.value })}
            required
          />
          <button type="submit" className="btn-primary" disabled={loading}>
            {loading ? 'Đang xử lý...' : mode === 'login' ? 'Đăng nhập' : 'Đăng ký'}
          </button>
        </form>
        <p className="auth-toggle">
          {mode === 'login' ? 'Chưa có tài khoản?' : 'Đã có tài khoản?'}
          <button
            type="button"
            className="link-btn"
            onClick={() => setMode(mode === 'login' ? 'register' : 'login')}
          >
            {mode === 'login' ? ' Đăng ký' : ' Đăng nhập'}
          </button>
        </p>
      </div>
    </div>
  );
}
