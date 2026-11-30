import client from './client';

export const adminApi = {
  getStats: (from, to) => client.get(`/admin/stats?from=${from}&to=${to}`),
  getUsers: () => client.get('/users'),
  toggleUserStatus: (id) => client.put(`/users/${id}/toggle-status`),
  getVehicles: () => client.get('/admin/vehicles'),
  getSeatsByVehicle: (vehicleId) => client.get(`/seats/vehicle/${vehicleId}`),
  updateSeat: (seatId, data) => client.put(`/admin/seats/${seatId}`, data),
};
