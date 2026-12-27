import {
  addOccurrence,
  cancelBooking,
  cancelOccurrence,
  createBooking,
  createReview,
  createTour,
  deleteMyAccount,
  findPlace,
  getMapTours,
  getMe,
  getMyBookings,
  getMyTours,
  getOccurrences,
  getReviews,
  loginUser,
  resetDemoState,
  updateMe,
  withdrawTour,
} from '../demo/demoApi';
import { zonedInstant } from '../demo/demoData';

describe('demoApi (modo demo estático)', () => {
  beforeEach(() => {
    resetDemoState();
  });

  test('getMapTours filtra por recuadro, categoría y texto', async () => {
    const world = await getMapTours({ box: [-90, -180, 90, 180] });
    expect(world.total).toBeGreaterThanOrEqual(10);

    const bcn = await getMapTours({ box: [41.3, 2.0, 41.5, 2.3] });
    expect(bcn.total).toBe(9);

    const gastro = await getMapTours({ box: [41.3, 2.0, 41.5, 2.3], category: 'gastronomia' });
    expect(gastro.tours.map((tour) => tour.id).sort()).toEqual(['demo-bcn-born', 'demo-bcn-gracia', 'demo-bcn-montjuic']);

    const byAuthor = await getMapTours({ box: [-90, -180, 90, 180], q: '@marta_bcn' });
    expect(byAuthor.total).toBe(4);
  });

  test('los tours de ejemplo cumplen las reglas del backend', async () => {
    const { tours } = await getMapTours({ box: [-90, -180, 90, 180] });
    expect(new Set(tours.map((tour) => tour.id)).size).toBe(tours.length);
    for (const tour of tours) {
      if (tour.promoted) expect([tour.id, tour.authorRole]).toEqual([tour.id, 'COMPANY']);
      for (const stop of tour.stops) expect(Math.hypot(stop.latitude - tour.latitude, stop.longitude - tour.longitude)).toBeLessThan(0.1);
      expect(tour.imageUrls.length).toBeGreaterThan(0);
    }
  });

  test('quien vuelve cuando ya han pasado todas las fechas empieza de nuevo; antes, conserva lo suyo', async () => {
    const saved = {};
    const before = Object.getOwnPropertyDescriptor(globalThis, 'localStorage');
    Object.defineProperty(globalThis, 'localStorage', {
      configurable: true,
      value: { getItem: (key) => saved[key] ?? null, setItem: (key, value) => { saved[key] = value; } },
    });
    const visit = () => {
      jest.resetModules();
      return require('../demo/demoApi');
    };
    try {
      jest.useFakeTimers({ now: new Date('2027-01-10T09:00:00Z') });
      const first = visit();
      await first.updateMe({ ...(await first.getMe()), username: 'alex_nuevo' });

      jest.setSystemTime(new Date('2027-01-15T09:00:00Z'));
      expect((await visit().getMe()).username).toBe('alex_nuevo');

      jest.setSystemTime(new Date('2027-02-10T09:00:00Z'));
      const later = visit();
      expect((await later.getMe()).username).toBe('alex_globalest');
      expect((await later.getOccurrences('demo-bcn-gotic'))[0].date > '2027-02-10').toBe(true);
    } finally {
      jest.useRealTimers();
      if (before) Object.defineProperty(globalThis, 'localStorage', before);
      else delete globalThis.localStorage;
    }
  });

  test('findPlace busca ciudades ignorando tildes y mayúsculas', async () => {
    const paris = await findPlace('paris');
    expect(paris?.name).toBe('París');

    const bcn = await findPlace('BARCELONA');
    expect(bcn?.name).toBe('Barcelona');

    const missing = await findPlace('Atlántida');
    expect(missing).toBeNull();
  });

  test('createBooking descuenta plazas, respeta idempotencia y cancelBooking devuelve plazas', async () => {
    const occs = await getOccurrences('demo-bcn-gotic');
    const occ = occs[0];
    const before = occ.availableSeats;

    const first = await createBooking({ occurrenceId: occ.id, seats: 2 }, 'idem-demo-1');
    expect(first.departure?.occurrenceId).toBe(occ.id);
    const duplicate = await createBooking({ occurrenceId: occ.id, seats: 2 }, 'idem-demo-1');
    expect(duplicate.id).toBe(first.id);

    const afterBook = (await getOccurrences('demo-bcn-gotic')).find((o) => o.id === occ.id);
    expect(afterBook.availableSeats).toBe(before - 2);

    await cancelBooking(first.id);
    const afterCancel = (await getOccurrences('demo-bcn-gotic')).find((o) => o.id === occ.id);
    expect(afterCancel.availableSeats).toBe(before);

    const mine = await getMyBookings();
    expect(mine.find((b) => b.id === first.id)?.status).toBe('CANCELLED');
  });

  test('las horas de una salida son las del lugar del tour', async () => {
    expect(zonedInstant('2027-06-01', '10:00:00', 'Europe/Madrid')).toBe('2027-06-01T08:00:00.000Z');
    expect(zonedInstant('2027-01-10', '10:00:00', 'Asia/Tokyo')).toBe('2027-01-10T01:00:00.000Z');
    // Madrid adelanta el reloj el 28 de marzo de 2027 a las 02:00.
    expect(zonedInstant('2027-03-28', '10:00:00', 'Europe/Madrid')).toBe('2027-03-28T08:00:00.000Z');

    const occ = (await getOccurrences('demo-bcn-gotic'))[0];
    expect(occ.startsAt).toBe(zonedInstant(occ.date, occ.startTime, occ.timeZone));
  });

  describe('cancelar', () => {
    const at = (iso, hoursBefore) =>
      jest.spyOn(Date, 'now').mockReturnValue(Date.parse(iso) - hoursBefore * 60 * 60 * 1000);
    afterEach(() => jest.restoreAllMocks());
    const bookingOf = async (occ) => (await getMyBookings()).find((b) => b.departure.occurrenceId === occ.id);

    test('el viajero, hasta 24 horas antes', async () => {
      const [occ] = await getOccurrences('demo-bcn-gotic');
      const booking = await createBooking({ occurrenceId: occ.id, seats: 1 }, 'plazo');
      at(occ.startsAt, 23);
      await expect(cancelBooking(booking.id)).rejects.toMatchObject({ status: 409, code: 'BOOKING_CANCELLATION_NOT_ALLOWED' });
      at(occ.startsAt, 24);
      expect(await cancelBooking(booking.id)).toMatchObject({ status: 'CANCELLED', cancelReason: 'TRAVELER_CANCELLED' });
    });

    test('una salida cercana con plazas reservadas pide causa mayor', async () => {
      const [occ, , empty] = await getOccurrences('demo-bcn-gotic');
      await createBooking({ occurrenceId: occ.id, seats: 1 }, 'salida');

      await expect(cancelOccurrence('demo-bcn-gotic', occ.id)).rejects.toMatchObject({ status: 409, code: 'FORCE_MAJEURE_REQUIRED' });
      expect((await bookingOf(occ)).status).toBe('CONFIRMED');

      await cancelOccurrence('demo-bcn-gotic', occ.id, { category: 'WEATHER' });
      expect(await bookingOf(occ)).toMatchObject({
        status: 'CANCELLED', cancelReason: 'FORCE_MAJEURE', cancelCategory: 'WEATHER', tourRemoved: false,
      });
      await cancelOccurrence('demo-bcn-gotic', empty.id); // nadie apuntado: no hace falta motivo
      const left = (await getOccurrences('demo-bcn-gotic')).map((o) => o.id);
      expect(left).not.toContain(occ.id);
      expect(left).not.toContain(empty.id);
    });

    test('retirar un tour no toca lo que ya se hizo', async () => {
      const [first, second] = await getOccurrences('demo-bcn-gotic');
      await createBooking({ occurrenceId: first.id, seats: 1 }, 'hecha');
      await createBooking({ occurrenceId: second.id, seats: 1 }, 'próxima');
      at(first.startsAt, -12); // la primera ya terminó

      await expect(withdrawTour('demo-bcn-gotic')).rejects.toMatchObject({ code: 'FORCE_MAJEURE_REQUIRED' });
      await withdrawTour('demo-bcn-gotic', { category: 'SAFETY' });

      expect(await bookingOf(first)).toMatchObject({ status: 'CONFIRMED', tourRemoved: true });
      expect(await bookingOf(second)).toMatchObject({ status: 'CANCELLED', cancelReason: 'FORCE_MAJEURE', tourRemoved: true });
    });

    test('cerrar la cuenta retira sus tours y borra sus reservas, sin esperar', async () => {
      const mine = (await getMyTours()).map((tour) => tour.id);
      expect(mine.length).toBeGreaterThan(0);

      await deleteMyAccount();

      const { tours } = await getMapTours({ box: [-90, -180, 90, 180] });
      expect(tours.filter((tour) => mine.includes(tour.id))).toEqual([]);
      await loginUser('alex_globalest', 'gato-negro-2026!');
      expect(await getMyBookings()).toEqual([]);
    });
  });

  test('cambiar el nombre de usuario llega a la cuenta, a sus tours y a sus opiniones, y a nadie más', async () => {
    await createReview('demo-bcn-gotic', { rating: 5, comment: 'Mía.' });
    const { username, ...rest } = await getMe();

    expect((await updateMe({ ...rest, username: ' alex_nuevo ' })).username).toBe('alex_nuevo');

    expect((await getMe()).username).toBe('alex_nuevo');
    const mine = await getMyTours();
    expect(mine.length).toBeGreaterThan(0);
    expect(mine.every((tour) => tour.authorUsername === 'alex_nuevo')).toBe(true);
    const authors = (await getReviews('demo-bcn-gotic')).reviews.map((review) => review.authorUsername);
    expect(authors).toEqual(['alex_nuevo', 'laura_v', 'marc_t']);
    const { tours } = await getMapTours({ box: [-90, -180, 90, 180], q: '@' + username });
    expect(tours).toEqual([]);
  });

  test('createTour, addOccurrence y createReview actualizan estado y nota media', async () => {
    const created = await createTour({
      name: 'Ruta de prueba en Valencia',
      description: 'Paseo por el centro histórico.',
      price: 15,
      durationMinutes: 90,
      capacity: 8,
      latitude: 39.4699,
      longitude: -0.3763,
      categories: ['cultura'],
      stops: [
        { name: 'Plaza de la Virgen', latitude: 39.4765, longitude: -0.3752 },
        { name: 'Torres de Serranos', description: 'Mirador', latitude: 39.4793, longitude: -0.3761 },
      ],
      imageUrls: [],
    });

    expect(created.stops).toEqual([
      { position: 1, name: 'Plaza de la Virgen', description: null, latitude: 39.4765, longitude: -0.3752 },
      { position: 2, name: 'Torres de Serranos', description: 'Mirador', latitude: 39.4793, longitude: -0.3761 },
    ]);

    const added = await addOccurrence(created.id, {
      date: '2027-05-10',
      startTime: '10:30',
      endTime: '12:15',
      capacity: 8,
    });
    expect(added.endTime).toBe('12:15:00');
    const occs = await getOccurrences(created.id);
    expect(occs.length).toBeGreaterThanOrEqual(2);

    await expect(
      addOccurrence(created.id, { date: '2027-05-10', startTime: '10:30:00', endTime: '12:15:00', capacity: 8 }),
    ).rejects.toMatchObject({ status: 409, code: 'DUPLICATE_OCCURRENCE' });
    expect(await getOccurrences(created.id)).toHaveLength(occs.length);

    await createReview(created.id, { rating: 4, comment: 'Muy bien.' });
    await createReview(created.id, { rating: 5, comment: 'Genial.' });
    const summary = await getReviews(created.id);
    expect(summary.totalReviews).toBe(2);
    expect(summary.averageRating).toBe(4.5);
  });
});
