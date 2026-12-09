import client from './client';

export const adminApi = {
  getStats: (from, to) => client.get(`/admin/stats?from=${from}&to=${to}`),
  getBookings: (status) =>
    client.get('/admin/bookings', { params: status ? { status } : undefined }),
  getPayments: (from, to) =>
    client.get('/admin/payments', {
      params: from && to ? { from, to } : undefined,
    }),
  getUsers: () => client.get('/users'),
  toggleUserStatus: (id) => client.put(`/users/${id}/toggle-status`),

  // Routes CRUD
  getRoutes: () => client.get('/admin/routes'),
  createRoute: (data) => client.post('/admin/routes', data),
  updateRoute: (id, data) => client.put(`/admin/routes/${id}`, data),
  deleteRoute: (id) => client.delete(`/admin/routes/${id}`),

  // Vehicles CRUD
  getVehicles: () => client.get('/admin/vehicles'),
  createVehicle: (data) => client.post('/admin/vehicles', data),
  updateVehicle: (id, data) => client.put(`/admin/vehicles/${id}`, data),
  deleteVehicle: (id) => client.delete(`/admin/vehicles/${id}`),

  // Trips CRUD
  getTrips: () => client.get('/admin/trips'),
  createTrip: (data) => client.post('/admin/trips', data),
  updateTrip: (id, data) => client.put(`/admin/trips/${id}`, data),
  deleteTrip: (id) => client.delete(`/admin/trips/${id}`),

  // Seat configuration
  getSeatsByVehicle: (vehicleId) => client.get(`/seats/vehicle/${vehicleId}`),
  updateSeat: (seatId, data) => client.put(`/admin/seats/${seatId}`, data),
};
