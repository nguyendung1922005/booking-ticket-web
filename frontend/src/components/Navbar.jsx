import { CircleUser, Search, Settings, Ticket } from 'lucide-react';

/** Dấu hiệu: một cuống vé phẳng, một màu, có răng cưa ở giữa. */
function BrandMark() {
  return (
    <svg className="nav-mark" width="20" height="20" viewBox="0 0 20 20" aria-hidden="true">
      <path
        fill="currentColor"
        d="M3 4h14a1 1 0 0 1 1 1v3a2 2 0 0 0 0 4v3a1 1 0 0 1-1 1H3a1 1 0 0 1-1-1v-3a2 2 0 0 0 0-4V5a1 1 0 0 1 1-1Zm9 2.5v1.5h1.5V6.5H12Zm0 3v1.5h1.5V9.5H12Zm0 3V14h1.5v-1.5H12Z"
      />
    </svg>
  );
}

export default function Navbar({ user, onNavigate, currentPage, onLogout }) {
  const navClass = (page) => (currentPage === page ? 'nav-btn active' : 'nav-btn');

  return (
    <nav className="navbar">
      <button type="button" className="nav-brand" onClick={() => onNavigate('search')}>
        <BrandMark />
        Traveloke
      </button>
      <div className="nav-links">
        <button type="button" className={navClass('search')} onClick={() => onNavigate('search')}>
          <Search size={16} strokeWidth={1.5} aria-hidden="true" />
          <span>Tìm chuyến</span>
        </button>
        {user && (
          <button type="button" className={navClass('tickets')} onClick={() => onNavigate('tickets')}>
            <Ticket size={16} strokeWidth={1.5} aria-hidden="true" />
            <span>Vé của tôi</span>
          </button>
        )}
        {user?.role === 'ADMIN' && (
          <button type="button" className={navClass('admin')} onClick={() => onNavigate('admin')}>
            <Settings size={16} strokeWidth={1.5} aria-hidden="true" />
            <span>Quản trị</span>
          </button>
        )}
      </div>
      <div className="nav-user">
        {user ? (
          <>
            <span className="nav-username">
              <CircleUser size={16} strokeWidth={1.5} aria-hidden="true" />
              <span>{user.fullName}</span>
            </span>
            <button type="button" className="nav-text-btn" onClick={onLogout}>Đăng xuất</button>
          </>
        ) : (
          <button type="button" className="nav-login-btn" onClick={() => onNavigate('login')}>Đăng nhập</button>
        )}
      </div>
    </nav>
  );
}
