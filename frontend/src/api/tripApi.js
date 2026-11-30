import client from './client';

export const tripApi = {
  getAll: () => client.get('/trips'),
  getById: (id) => client.get(`/trips/${id}`),
  search: (params) => client.post('/trips/search', params),
  searchPaged: (params) => client.post('/trips/search/paged', params),
  getSearchOptions: () => client.get('/trips/search-options'),
  create: (data) => client.post('/trips', data),
  update: (id, data) => client.put(`/trips/${id}`, data),
  delete: (id) => client.delete(`/trips/${id}`),
};

export const tripSeatApi = {
  getByTrip: (tripId) => client.get(`/trip-seats/trip/${tripId}`),
  getMapByTrip: (tripId) => client.get(`/trip-seats/trip/${tripId}/map`),
  hold: (data) => client.post('/trip-seats/hold', data),
  release: (ids) => client.post('/trip-seats/release', ids),
  releaseMyHoldsByTrip: (tripId) => client.delete(`/trip-seats/trip/${tripId}/my-holds`),
};
