import { Bus, CalendarDays, Plane, ReceiptText, Ticket, Wallet, XCircle } from 'lucide-react';

function formatMoney(value) {
  return `${Number(value || 0).toLocaleString('vi-VN')} ₫`;
}

export default function StatsDashboard({ stats, payments = [] }) {
  if (!stats) return null;

  const byType = stats.revenueByVehicleType || {};
  const flightStats = byType.FLIGHT || { revenue: 0, bookingCount: 0 };
  const busStats = byType.BUS || { revenue: 0, bookingCount: 0 };
  const dailyStats = stats.dailyStats || [];
  const maxDailyRevenue = Math.max(
    1,
    ...dailyStats.map((d) => Number(d.revenue || 0))
  );

  return (
    <div className="stats-dashboard">
      <div className="stats-period">
        <CalendarDays size={16} strokeWidth={1.5} aria-hidden="true" /> Từ {stats.from} đến {stats.to}
      </div>

      <div className="stats-cards stats-cards-4">
        <div className="stat-card revenue">
          <div className="stat-icon"><Wallet size={18} strokeWidth={1.5} aria-hidden="true" /></div>
          <div className="stat-value">{formatMoney(stats.totalRevenue)}</div>
          <div className="stat-label">Tổng doanh thu</div>
        </div>
        <div className="stat-card bookings">
          <div className="stat-icon"><ReceiptText size={18} strokeWidth={1.5} aria-hidden="true" /></div>
          <div className="stat-value">{stats.paidBookingCount ?? 0}</div>
          <div className="stat-label">Đơn đặt đã thanh toán</div>
        </div>
        <div className="stat-card tickets">
          <div className="stat-icon"><Ticket size={18} strokeWidth={1.5} aria-hidden="true" /></div>
          <div className="stat-value">{stats.activeTicketCount ?? 0}</div>
          <div className="stat-label">Vé đã bán</div>
        </div>
        <div className="stat-card cancelled">
          <div className="stat-icon"><XCircle size={18} strokeWidth={1.5} aria-hidden="true" /></div>
          <div className="stat-value">{stats.cancelledTicketCount ?? 0}</div>
          <div className="stat-label">
            Vé đã hủy ({stats.pendingBookingCount ?? 0} đơn chờ)
          </div>
        </div>
      </div>

      <div className="stats-breakdown-grid">
        <section className="stats-panel" aria-label="Doanh thu theo loại phương tiện">
          <h2 className="stats-panel-title">Doanh thu theo loại phương tiện</h2>
          <div className="vehicle-type-stats">
            <div className="vt-stat-row">
              <div className="vt-stat-label">
                <Plane size={16} aria-hidden="true" /> Máy bay (FLIGHT)
                <span className="vt-stat-count">{flightStats.bookingCount} đơn</span>
              </div>
              <strong className="mono">{formatMoney(flightStats.revenue)}</strong>
            </div>
            <div className="vt-stat-row">
              <div className="vt-stat-label">
                <Bus size={16} aria-hidden="true" /> Xe khách (BUS)
                <span className="vt-stat-count">{busStats.bookingCount} đơn</span>
              </div>
              <strong className="mono">{formatMoney(busStats.revenue)}</strong>
            </div>
          </div>
        </section>

        <section className="stats-panel" aria-label="Doanh thu theo ngày">
          <h2 className="stats-panel-title">Biểu đồ doanh thu theo ngày</h2>
          {dailyStats.length === 0 ? (
            <div className="summary-empty">Chưa có giao dịch thanh toán thành công trong khoảng thời gian này.</div>
          ) : (
            <div className="daily-bars">
              {dailyStats.map((d) => {
                const pct = Math.max(4, Math.round((Number(d.revenue || 0) / maxDailyRevenue) * 100));
                return (
                  <div key={d.date} className="daily-bar-row">
                    <span className="daily-bar-date mono">{d.date}</span>
                    <div className="daily-bar-track">
                      <div className="daily-bar-fill" style={{ width: `${pct}%` }} />
                    </div>
                    <span className="daily-bar-val mono">
                      {formatMoney(d.revenue)} ({d.bookingCount})
                    </span>
                  </div>
                );
              })}
            </div>
          )}
        </section>
      </div>

      <section className="stats-panel" aria-label="Danh sách giao dịch thanh toán" style={{ marginTop: '20px' }}>
        <div className="stats-panel-header">
          <h2 className="stats-panel-title">Danh sách giao dịch ({payments.length})</h2>
        </div>
        {payments.length === 0 ? (
          <div className="summary-empty">Không có giao dịch nào trong khoảng thời gian đã chọn.</div>
        ) : (
          <div className="users-table">
            <table>
              <thead>
                <tr>
                  <th scope="col">Mã GD</th>
                  <th scope="col">Mã đơn</th>
                  <th scope="col">Khách hàng</th>
                  <th scope="col">Tuyến / Phương tiện</th>
                  <th scope="col">Phương thức</th>
                  <th scope="col">Số tiền</th>
                  <th scope="col">Trạng thái GD</th>
                  <th scope="col">Thời gian</th>
                </tr>
              </thead>
              <tbody>
                {payments.map((tx) => (
                  <tr key={tx.paymentId}>
                    <td className="mono">{tx.transactionRef || '—'}</td>
                    <td className="mono"><strong>{tx.bookingCode}</strong></td>
                    <td>
                      <div>{tx.userFullName}</div>
                      <div className="table-sub">{tx.userEmail}</div>
                    </td>
                    <td>
                      <div>{tx.origin} → {tx.destination}</div>
                      <div className="table-sub">
                        {tx.vehicleType} · {tx.vehicleCode} ({tx.activeTicketCount} vé)
                      </div>
                    </td>
                    <td><span className="badge">{tx.paymentMethod}</span></td>
                    <td className="mono"><strong>{formatMoney(tx.amount)}</strong></td>
                    <td>
                      <span
                        className={`badge ${
                          tx.paymentStatus === 'SUCCESS'
                            ? 'active'
                            : tx.paymentStatus === 'FAILED'
                              ? 'inactive'
                              : 'pending'
                        }`}
                      >
                        {tx.paymentStatus}
                      </span>
                    </td>
                    <td className="mono table-sub">
                      {new Date(tx.paidAt || tx.createdAt).toLocaleString('vi-VN')}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}
