import client from './client';

export const bookingApi = {
  create: (data) => client.post('/bookings', data),
  getById: (id) => client.get(`/bookings/${id}`),
  getByCode: (code) => client.get(`/bookings/code/${code}`),
  getMyBookings: () => client.get('/bookings/my'),
  cancel: (id) => client.delete(`/bookings/${id}/cancel`),
};

export const paymentApi = {
  pay: (data, idempotencyKey) =>
    client.post('/payments/process', data, {
      headers: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined,
    }),
  getByIdempotencyKey: (key) => client.get(`/payments/idempotency/${encodeURIComponent(key)}`),
};

export const ticketApi = {
  getMyTickets: () => client.get('/tickets/my'),
  getByBooking: (bookingId) => client.get(`/tickets/booking/${bookingId}`),
  getById: (id) => client.get(`/tickets/${id}`),
  getByCode: (code) => client.get(`/tickets/code/${encodeURIComponent(code)}`),
  downloadPdf: (id) => client.get(`/tickets/${id}/pdf`, { responseType: 'blob' }),
  downloadBookingPdf: (bookingId) =>
    client.get(`/tickets/booking/${bookingId}/pdf`, { responseType: 'blob' }),
  cancel: (id) => client.delete(`/tickets/${id}/cancel`),
};
