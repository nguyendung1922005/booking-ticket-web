export default function Navbar({ user, onNavigate, currentPage, onLogout }) {
  return (
    <nav className="navbar">
      <div className="nav-brand">🎫 TicketBooking</div>
      <div className="nav-links">
        <button className={currentPage === 'search' ? 'nav-btn active' : 'nav-btn'}
          onClick={() => onNavigate('search')}>🔍 Tìm chuyến</button>
        {user && (
          <button className={currentPage === 'tickets' ? 'nav-btn active' : 'nav-btn'}
            onClick={() => onNavigate('tickets')}>🎫 Vé của tôi</button>
        )}
        {user?.role === 'ADMIN' && (
          <button className={currentPage === 'admin' ? 'nav-btn active' : 'nav-btn'}
            onClick={() => onNavigate('admin')}>⚙️ Quản trị</button>
        )}
      </div>
      <div className="nav-user">
        {user ? (
          <>
            <span className="nav-username">👤 {user.fullName}</span>
            <button className="btn-small" onClick={onLogout}>Đăng xuất</button>
          </>
        ) : (
          <button className="btn-small" onClick={() => onNavigate('login')}>Đăng nhập</button>
        )}
      </div>
    </nav>
  );
}
