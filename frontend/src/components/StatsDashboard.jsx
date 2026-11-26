export default function StatsDashboard({ stats }) {
  if (!stats) return null;
  return (
    <div className="stats-dashboard">
      <div className="stats-period">
        📅 Từ {stats.from} đến {stats.to}
      </div>
      <div className="stats-cards">
        <div className="stat-card revenue">
          <div className="stat-icon">💰</div>
          <div className="stat-value">{Number(stats.totalRevenue).toLocaleString('vi-VN')} VNĐ</div>
          <div className="stat-label">Tổng doanh thu</div>
        </div>
        <div className="stat-card bookings">
          <div className="stat-icon">📋</div>
          <div className="stat-value">{stats.paidBookingCount}</div>
          <div className="stat-label">Đơn đặt đã thanh toán</div>
        </div>
        <div className="stat-card tickets">
          <div className="stat-icon">🎫</div>
          <div className="stat-value">{stats.activeTicketCount}</div>
          <div className="stat-label">Vé đã bán</div>
        </div>
      </div>
    </div>
  );
}
