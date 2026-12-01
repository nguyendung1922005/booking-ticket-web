export const FLIGHT_TYPES = {
  oneway: 'Một chiều',
  roundtrip: 'Khứ hồi',
  multicity: 'Nhiều thành phố',
};

export const EMPTY_FLIGHT_LEG = { origin: '', destination: '', date: '' };

export function readFlightItinerary(params, vehicleType) {
  const type = params.get('flightType');
  const flightType = vehicleType === 'FLIGHT' && Object.hasOwn(FLIGHT_TYPES, type) ? type : 'oneway';
  const extraLegs = flightType === 'multicity'
    ? params.getAll('leg').map((value) => {
        const [origin = '', destination = '', date = ''] = value.split('\n');
        return { origin, destination, date };
      })
    : [];

  return {
    flightType,
    returnDate: flightType === 'roundtrip' ? params.get('returnDate') || '' : '',
    extraLegs: extraLegs.length ? extraLegs : [EMPTY_FLIGHT_LEG],
    activeLeg: Math.min(
      flightType === 'roundtrip' ? 1 : extraLegs.length,
      Math.max(0, Number.parseInt(params.get('activeLeg'), 10) || 0)
    ),
  };
}

export function getFlightLegs(criteria) {
  if (criteria.vehicleType !== 'FLIGHT' || criteria.flightType === 'oneway') return [];

  const outbound = {
    origin: criteria.origin.trim(),
    destination: criteria.destination.trim(),
    date: criteria.departureDateFrom,
  };
  if (criteria.flightType === 'roundtrip') {
    return [outbound, {
      origin: outbound.destination,
      destination: outbound.origin,
      date: criteria.returnDate,
    }];
  }
  return [outbound, ...criteria.extraLegs];
}

export function getLegLabel(flightType, index) {
  if (flightType === 'roundtrip') return index === 0 ? 'Chiều đi' : 'Chiều về';
  return `Chặng ${index + 1}`;
}

export function validateFlightItinerary(criteria) {
  const legs = getFlightLegs(criteria);
  for (const [index, leg] of legs.entries()) {
    const label = getLegLabel(criteria.flightType, index);
    const origin = leg.origin.trim();
    const destination = leg.destination.trim();
    if (!origin || !destination) return `${label} cần có điểm khởi hành và điểm đến.`;
    if (origin.localeCompare(destination, 'vi', { sensitivity: 'base' }) === 0) {
      return `${label} cần có điểm khởi hành khác điểm đến.`;
    }
    const date = new Date(`${leg.date}T00:00:00Z`);
    if (Number.isNaN(date.getTime()) || date.toISOString().slice(0, 10) !== leg.date) {
      return `${label} cần có ngày bay hợp lệ.`;
    }
    if (index > 0 && leg.date < legs[index - 1].date) {
      return `${label} không được khởi hành trước ${getLegLabel(criteria.flightType, index - 1).toLowerCase()}.`;
    }
  }
  return '';
}
