export default function SeatMap({ seats, selected, onToggle }) {
  if (!seats || seats.length === 0) return <div className="empty">Không có dữ liệu ghế</div>;

  // Tổ chức ghế theo row_index và col_index
  const maxRow = Math.max(...seats.map(s => s.rowIndex || 0));
  const maxCol = Math.max(...seats.map(s => s.colIndex || 0));
  const grid = {};
  seats.forEach(s => {
    const key = `${s.rowIndex}-${s.colIndex}`;
    grid[key] = s;
  });

  const isSelected = (s) => selected.some(sel => sel.id === s.id);

  const getSeatClass = (s) => {
    if (isSelected(s)) return 'seat selected-seat';
    if (s.status === 'BOOKED') return 'seat booked';
    if (s.status === 'HOLDING') return 'seat holding';
    return `seat available ${s.seatType === 'VIP' ? 'vip' : ''}`;
  };

  return (
    <div className="seat-map">
      <div className="seat-grid" style={{ gridTemplateColumns: `repeat(${maxCol + 1}, 1fr)` }}>
        {Array.from({ length: maxRow + 1 }, (_, row) =>
          Array.from({ length: maxCol + 1 }, (_, col) => {
            const s = grid[`${row}-${col}`];
            if (!s) return <div key={`${row}-${col}`} className="seat-empty" />;
            return (
              <div key={s.id} className={getSeatClass(s)}
                onClick={() => onToggle(s)} title={`${s.seatNumber} - ${s.seatType}`}>
                <span className="seat-num">{s.seatNumber}</span>
                {s.seatType === 'VIP' && <span className="seat-badge">V</span>}
              </div>
            );
          })
        )}
      </div>
    </div>
  );
}
