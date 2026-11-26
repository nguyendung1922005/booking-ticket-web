import client from './client';

export const adminApi = {
  getStats: (from, to) => client.get(`/admin/stats?from=${from}&to=${to}`),
  getUsers: () => client.get('/users'),
  toggleUserStatus: (id) => client.put(`/users/${id}/toggle-status`),
};
