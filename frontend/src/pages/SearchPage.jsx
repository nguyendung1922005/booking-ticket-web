import { useState } from 'react';
import { tripApi } from '../api/tripApi';
import TripCard from '../components/TripCard';

export default function SearchPage({ onSelectTrip }) {
  const [form, setForm] = useState({
    origin: '', destination: '', departureDate: '',
    vehicleType: '', minPrice: '', maxPrice: ''
  });
  const [results, setResults] = useState([]);
  const [loading, setLoading] = useState(false);
  const [searched, setSearched] = useState(false);

  const search = async (e) => {
    e.preventDefault();
    setLoading(true); setSearched(true);
    try {
      const payload = {
        origin: form.origin || null,
        destination: form.destination || null,
        departureDate: form.departureDate || null,
        vehicleType: form.vehicleType || null,
        minPrice: form.minPrice ? parseFloat(form.minPrice) : null,
        maxPrice: form.maxPrice ? parseFloat(form.maxPrice) : null,
      };
      const res = await tripApi.search(payload);
      setResults(res.data.data || []);
    } catch (err) {
      console.error(err);
    } finally { setLoading(false); }
  };

  return (
    <div className="page">
      <h2>🔍 Tìm kiếm chuyến đi</h2>
      <form className="search-form" onSubmit={search}>
        <div className="form-row">
          <input placeholder="Điểm đi (VD: Hà Nội)" value={form.origin}
            onChange={e => setForm({...form, origin: e.target.value})} />
          <input placeholder="Điểm đến (VD: TP.HCM)" value={form.destination}
            onChange={e => setForm({...form, destination: e.target.value})} />
          <input type="date" value={form.departureDate}
            onChange={e => setForm({...form, departureDate: e.target.value})} />
        </div>
        <div className="form-row">
          <select value={form.vehicleType} onChange={e => setForm({...form, vehicleType: e.target.value})}>
            <option value="">Tất cả loại</option>
            <option value="FLIGHT">Máy bay ✈</option>
            <option value="BUS">Xe khách 🚌</option>
          </select>
          <input type="number" placeholder="Giá tối thiểu (VNĐ)" value={form.minPrice}
            onChange={e => setForm({...form, minPrice: e.target.value})} />
          <input type="number" placeholder="Giá tối đa (VNĐ)" value={form.maxPrice}
            onChange={e => setForm({...form, maxPrice: e.target.value})} />
        </div>
        <button type="submit" className="btn-primary">🔍 Tìm kiếm</button>
      </form>

      {loading && <div className="loading">Đang tìm kiếm...</div>}

      {searched && !loading && (
        <div className="results">
          <p className="results-count">Tìm thấy <strong>{results.length}</strong> chuyến</p>
          {results.length === 0
            ? <div className="empty">Không tìm thấy chuyến đi phù hợp</div>
            : results.map(trip => (
                <TripCard key={trip.id} trip={trip} onSelect={() => onSelectTrip(trip)} />
              ))
          }
        </div>
      )}
    </div>
  );
}
