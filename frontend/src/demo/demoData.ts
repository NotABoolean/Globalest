import type {
  BookedDeparture,
  Booking,
  Place,
  Review,
  Tour,
  TourOccurrence,
  User,
} from '../api';

// Datos de ejemplo para la demo interactiva de Globalest (EXPO_PUBLIC_DEMO_MODE=true).
// Las fechas de salida se generan siempre en el futuro para que la demo no caduque nunca.

export type DemoState = {
  user: User;
  signedOut: boolean;
  tours: Tour[];
  occurrencesByTour: Record<string, TourOccurrence[]>;
  reviewsByTour: Record<string, Review[]>;
  bookings: Booking[];
  idempotency: Record<string, string>;
  historyIds: string[];
};

export const DEMO_USER: User = {
  id: 'demo-user-1',
  username: 'alex_globalest',
  firstName: 'Alex',
  lastName: 'Navarro',
  secondLastName: null,
  email: 'demo@globalest.app',
  role: 'COMPANY',
  companyName: 'Globalest Studio',
  photo: null,
};

export const DEMO_PLACES: Place[] = [
  { name: 'Barcelona', lat: 41.3874, lon: 2.1686, radiusMeters: 9000 },
  { name: 'Madrid', lat: 40.4168, lon: -3.7038, radiusMeters: 10000 },
  { name: 'Sevilla', lat: 37.3891, lon: -5.9845, radiusMeters: 8000 },
  { name: 'Lisboa', lat: 38.7223, lon: -9.1393, radiusMeters: 8000 },
  { name: 'Niza', lat: 43.7102, lon: 7.262, radiusMeters: 12000 },
  { name: 'Costa Azul', lat: 43.7031, lon: 7.2661, radiusMeters: 18000 },
  { name: 'Roma', lat: 41.9028, lon: 12.4964, radiusMeters: 9000 },
  { name: 'París', lat: 48.8566, lon: 2.3522, radiusMeters: 10000 },
  { name: 'Tokio', lat: 35.6762, lon: 139.6503, radiusMeters: 12000 },
  { name: 'Nueva York', lat: 40.7128, lon: -74.006, radiusMeters: 12000 },
  { name: 'España', lat: 40.2, lon: -3.5, radiusMeters: 450000 },
  { name: 'Europa', lat: 46.2, lon: 6.5, radiusMeters: 1400000 },
];

export const DEMO_PLACEHOLDER_PHOTO =
  'https://images.unsplash.com/photo-1469854523086-cc02fe5d8800?auto=format&fit=crop&w=900&q=80';

const DAY_MS = 24 * 60 * 60 * 1000;
const pad = (n: number): string => String(n).padStart(2, '0');

function futureIsoDate(daysAhead: number): string {
  const d = new Date(Date.now() + daysAhead * DAY_MS);
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

function addMinutesToClock(startTime: string, durationMinutes: number): string {
  const [h, m] = startTime.split(':').map(Number);
  const total = (h * 60 + m + durationMinutes) % (24 * 60);
  return `${pad(Math.floor(total / 60))}:${pad(total % 60)}:00`;
}

export function buildOccurrence({
  id,
  tourId,
  daysAhead,
  startTime,
  durationMinutes,
  timeZone,
  capacity,
  availableSeats,
}: {
  id: string;
  tourId: string;
  daysAhead: number;
  startTime: string;
  durationMinutes: number;
  timeZone: string;
  capacity: number;
  availableSeats: number;
}): TourOccurrence {
  const date = futureIsoDate(daysAhead);
  const normalizedStart = startTime.length === 5 ? `${startTime}:00` : startTime;
  const endTime = addMinutesToClock(normalizedStart, durationMinutes);
  const startsAt = `${date}T${normalizedStart}Z`;
  return {
    id,
    tourId,
    date,
    startTime: normalizedStart,
    endTime,
    startsAt,
    timeZone,
    capacity,
    availableSeats,
  };
}

type RawDemoTour = Tour & {
  timeZone: string;
  reviews: Review[];
};

const RAW_TOURS: RawDemoTour[] = [
  {
    id: 'demo-bcn-gotic',
    name: 'Secretos del Barri Gòtic al atardecer',
    description:
      'Recorrido a pie por plazas escondidas, restos romanos y leyendas medievales de Barcelona cuando cae la luz y bajan las multitudes.',
    price: 18,
    durationMinutes: 120,
    capacity: 12,
    latitude: 41.3839,
    longitude: 2.1762,
    timeZone: 'Europe/Madrid',
    categories: ['historia', 'cultura'],
    promoted: true,
    authorId: 'demo-guide-marta',
    authorUsername: 'marta_bcn',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1583422409516-2895a77efded?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Plaça del Rei', description: null, latitude: 41.3842, longitude: 2.1774 },
      { position: 2, name: 'Temple d’August', description: null, latitude: 41.3834, longitude: 2.1772 },
      { position: 3, name: 'Plaça de Sant Felip Neri', description: null, latitude: 41.3834, longitude: 2.175 },
      { position: 4, name: 'Pont del Bisbe', description: null, latitude: 41.3832, longitude: 2.1763 },
    ],
    reviews: [
      {
        id: 'rev-bcn-1',
        authorUsername: 'laura_v',
        authorPhoto: null,
        rating: 5,
        comment: 'Marta conoce cada rincón y el ritmo es perfecto. Descubrimos patios que nunca habríamos visto solos.',
        createdAt: '2026-10-12T18:20:00Z',
      },
      {
        id: 'rev-bcn-2',
        authorUsername: 'marc_t',
        authorPhoto: null,
        rating: 5,
        comment: 'Muy bien estructurado y en grupo pequeño. Totalmente recomendable.',
        createdAt: '2026-11-04T19:10:00Z',
      },
    ],
  },
  {
    id: 'demo-bcn-born',
    name: 'Ruta de tapas y vermut por el Born',
    description:
      'Cuatro paradas en bodegas de barrio con producto local, historia del comercio marítimo catalán y maridaje de vermut artesanal.',
    price: 35,
    durationMinutes: 150,
    capacity: 10,
    latitude: 41.3852,
    longitude: 2.1833,
    timeZone: 'Europe/Madrid',
    categories: ['gastronomia', 'cultura'],
    promoted: false,
    authorId: 'demo-user-1',
    authorUsername: 'alex_globalest',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1515443961218-a51367888e4b?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Santa Maria del Mar', description: null, latitude: 41.3839, longitude: 2.182 },
      { position: 2, name: 'Passeig del Born', description: null, latitude: 41.3849, longitude: 2.1836 },
      { position: 3, name: 'Mercat del Born', description: null, latitude: 41.3855, longitude: 2.1844 },
    ],
    reviews: [
      {
        id: 'rev-born-1',
        authorUsername: 'sofia_r',
        authorPhoto: null,
        rating: 5,
        comment: 'Tapas auténticas lejos de los sitios turísticos. Salimos cenados.',
        createdAt: '2026-11-18T21:00:00Z',
      },
    ],
  },
  {
    id: 'demo-bcn-eixample',
    name: 'Modernismo oculto del Eixample',
    description:
      'Más allá de las fachadas famosas: interiores de manzana, farmacias modernistas y detalles de hierro forjado explicados paso a paso.',
    price: 22,
    durationMinutes: 120,
    capacity: 14,
    latitude: 41.3917,
    longitude: 2.1649,
    timeZone: 'Europe/Madrid',
    categories: ['arte', 'historia'],
    promoted: false,
    authorId: 'demo-guide-marta',
    authorUsername: 'marta_bcn',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1539037116277-4db20889f2d4?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Casa Batlló', description: null, latitude: 41.3917, longitude: 2.1649 },
      { position: 2, name: 'Casa Amatller', description: null, latitude: 41.3916, longitude: 2.1651 },
      { position: 3, name: 'La Pedrera', description: null, latitude: 41.3954, longitude: 2.162 },
    ],
    reviews: [
      {
        id: 'rev-eix-1',
        authorUsername: 'daniel_c',
        authorPhoto: null,
        rating: 4,
        comment: 'Muy interesante para entender cómo pensaban los arquitectos del Eixample.',
        createdAt: '2026-10-29T12:30:00Z',
      },
    ],
  },
  {
    id: 'demo-mad-austrias',
    name: 'Madrid de los Austrias y tabernas centenarias',
    description:
      'Paseo histórico entre la Plaza Mayor, la Cava Baja y los callejones del siglo XVI con parada opcional en una taberna clásica.',
    price: 20,
    durationMinutes: 120,
    capacity: 15,
    latitude: 40.4154,
    longitude: -3.7074,
    timeZone: 'Europe/Madrid',
    categories: ['historia', 'gastronomia'],
    promoted: true,
    authorId: 'demo-guide-carlos',
    authorUsername: 'carlos_mad',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1539037116277-4db20889f2d4?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Plaza Mayor', description: null, latitude: 40.4155, longitude: -3.7074 },
      { position: 2, name: 'Plaza de la Villa', description: null, latitude: 40.4153, longitude: -3.7104 },
      { position: 3, name: 'Cava Baja', description: null, latitude: 40.4126, longitude: -3.7095 },
    ],
    reviews: [
      {
        id: 'rev-mad-1',
        authorUsername: 'elena_m',
        authorPhoto: null,
        rating: 5,
        comment: 'Carlos cuenta anécdotas buenísimas y se nota que disfruta enseñando la ciudad.',
        createdAt: '2026-11-10T17:40:00Z',
      },
    ],
  },
  {
    id: 'demo-mad-retiro',
    name: 'Atardecer fotográfico por el Retiro y Cibeles',
    description:
      'Ruta gratuita para amantes de la fotografía urbana: encuadres en el Palacio de Cristal, luz dorada en el estanque y cierre en Cibeles.',
    price: 0,
    durationMinutes: 90,
    capacity: 16,
    latitude: 40.4153,
    longitude: -3.6845,
    timeZone: 'Europe/Madrid',
    categories: ['arte', 'naturaleza'],
    promoted: false,
    authorId: 'demo-guide-carlos',
    authorUsername: 'carlos_mad',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1543783207-ec64e4d95325?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Palacio de Cristal', description: null, latitude: 40.4136, longitude: -3.6821 },
      { position: 2, name: 'Estanque Grande', description: null, latitude: 40.4172, longitude: -3.6836 },
      { position: 3, name: 'Plaza de Cibeles', description: null, latitude: 40.4193, longitude: -3.6931 },
    ],
    reviews: [
      {
        id: 'rev-ret-1',
        authorUsername: 'pablo_foto',
        authorPhoto: null,
        rating: 5,
        comment: 'Ideal incluso si solo llevas móvil. Muy buenos trucos de composición.',
        createdAt: '2026-11-22T19:00:00Z',
      },
    ],
  },
  {
    id: 'demo-nice-dive',
    name: 'Bautismo de buceo en la Costa Azul',
    description:
      'Primera inmersión guiada en aguas cristalinas con instructor certificado, equipo completo incluido y briefing de seguridad en la cala.',
    price: 110,
    durationMinutes: 180,
    capacity: 6,
    latitude: 43.6961,
    longitude: 7.2856,
    timeZone: 'Europe/Paris',
    categories: ['aventura', 'naturaleza'],
    promoted: true,
    authorId: 'demo-guide-claire',
    authorUsername: 'claire_azur',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1544551763-46a013bb70d5?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Port Lympia', description: null, latitude: 43.6961, longitude: 7.2856 },
      { position: 2, name: 'Cap de Nice', description: null, latitude: 43.6889, longitude: 7.2951 },
      { position: 3, name: 'Baie de Villefranche', description: null, latitude: 43.6987, longitude: 7.3133 },
    ],
    reviews: [
      {
        id: 'rev-nice-1',
        authorUsername: 'julien_p',
        authorPhoto: null,
        rating: 5,
        comment: 'Era mi primera vez buceando y me sentí súper seguro desde el primer minuto.',
        createdAt: '2026-10-08T15:15:00Z',
      },
    ],
  },
  {
    id: 'demo-sev-triana',
    name: 'Triana auténtica: cerámica y patios',
    description:
      'Cruce del puente de Isabel II para conocer antiguos talleres alfareros, corrales de vecinos y la historia flamenca del barrio.',
    price: 16,
    durationMinutes: 120,
    capacity: 12,
    latitude: 37.3845,
    longitude: -6.0029,
    timeZone: 'Europe/Madrid',
    categories: ['cultura', 'arte'],
    promoted: false,
    authorId: 'demo-guide-carlos',
    authorUsername: 'carlos_mad',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1559564484-e48b3e040ff4?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Puente de Triana', description: null, latitude: 37.3863, longitude: -6.0022 },
      { position: 2, name: 'Calle Alfarería', description: null, latitude: 37.3852, longitude: -6.0056 },
      { position: 3, name: 'Calle Betis', description: null, latitude: 37.3822, longitude: -6.0005 },
    ],
    reviews: [
      {
        id: 'rev-sev-1',
        authorUsername: 'ana_g',
        authorPhoto: null,
        rating: 5,
        comment: 'Un paseo con muchísimo encanto y muy buena explicación de los talleres.',
        createdAt: '2026-11-01T13:20:00Z',
      },
    ],
  },
  {
    id: 'demo-lis-alfama',
    name: 'Miradores y callejones de Alfama',
    description:
      'Subida sin prisas entre azulejos, miradores sobre el Tajo y paradas para escuchar cómo nació el fado en los barrios altos.',
    price: 24,
    durationMinutes: 150,
    capacity: 12,
    latitude: 38.7117,
    longitude: -9.1303,
    timeZone: 'Europe/Lisbon',
    categories: ['cultura', 'historia'],
    promoted: false,
    authorId: 'demo-guide-tiago',
    authorUsername: 'tiago_lx',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1585208798174-6cedd86e019a?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Miradouro de Santa Luzia', description: null, latitude: 38.7117, longitude: -9.1303 },
      { position: 2, name: 'Portas do Sol', description: null, latitude: 38.7124, longitude: -9.1297 },
      { position: 3, name: 'Largo de São Miguel', description: null, latitude: 38.7109, longitude: -9.1286 },
    ],
    reviews: [
      {
        id: 'rev-lis-1',
        authorUsername: 'nuria_b',
        authorPhoto: null,
        rating: 5,
        comment: 'Vistas espectaculares y Tiago nos recomendó la mejor pastelería de Lisboa.',
        createdAt: '2026-10-19T16:45:00Z',
      },
    ],
  },
  {
    id: 'demo-rom-trastevere',
    name: 'Trastevere nocturno y plazas escondidas',
    description:
      'Paseo al caer la noche entre callejuelas empedradas, basílicas iluminadas y la Roma más viva lejos de las colas diurnas.',
    price: 28,
    durationMinutes: 120,
    capacity: 12,
    latitude: 41.8897,
    longitude: 12.4701,
    timeZone: 'Europe/Rome',
    categories: ['nocturno', 'historia'],
    promoted: true,
    authorId: 'demo-guide-giulia',
    authorUsername: 'giulia_roma',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1552832230-c0197dd311b5?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Piazza di Santa Maria', description: null, latitude: 41.8897, longitude: 12.4701 },
      { position: 2, name: 'Vicolo del Cinque', description: null, latitude: 41.8913, longitude: 12.4694 },
      { position: 3, name: 'Ponte Sisto', description: null, latitude: 41.8924, longitude: 12.4707 },
    ],
    reviews: [
      {
        id: 'rev-rom-1',
        authorUsername: 'hector_s',
        authorPhoto: null,
        rating: 5,
        comment: 'La mejor manera de ver Roma sin agobios. Ambiente increíble.',
        createdAt: '2026-11-15T22:00:00Z',
      },
    ],
  },
  {
    id: 'demo-par-montmartre',
    name: 'Montmartre de artistas y panaderías',
    description:
      'Talleres históricos, viñedos escondidos en la colina y parada en una boulangerie premiada para probar croissant recién hecho.',
    price: 26,
    durationMinutes: 120,
    capacity: 10,
    latitude: 48.8867,
    longitude: 2.3431,
    timeZone: 'Europe/Paris',
    categories: ['arte', 'gastronomia'],
    promoted: false,
    authorId: 'demo-guide-claire',
    authorUsername: 'claire_azur',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1502602898657-3e91760cbb34?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Place des Abbesses', description: null, latitude: 48.8844, longitude: 2.3385 },
      { position: 2, name: 'Clos Montmartre', description: null, latitude: 48.8876, longitude: 2.3399 },
      { position: 3, name: 'Sacré-Cœur', description: null, latitude: 48.8867, longitude: 2.3431 },
    ],
    reviews: [
      {
        id: 'rev-par-1',
        authorUsername: 'claudia_r',
        authorPhoto: null,
        rating: 5,
        comment: 'Nos llevó por calles tranquilísimas que no salen en las guías típicas.',
        createdAt: '2026-10-25T11:15:00Z',
      },
    ],
  },
  {
    id: 'demo-tyo-shinjuku',
    name: 'Callejones izakaya de Shinjuku de noche',
    description:
      'Exploración nocturna por Omoide Yokocho y Golden Gai con guía bilingüe para entender la etiqueta local y probar yakitori tradicional.',
    price: 45,
    durationMinutes: 180,
    capacity: 8,
    latitude: 35.6938,
    longitude: 139.7034,
    timeZone: 'Asia/Tokyo',
    categories: ['gastronomia', 'nocturno'],
    promoted: true,
    authorId: 'demo-guide-kenji',
    authorUsername: 'kenji_tokyo',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1540959733332-eab4deabeeaf?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Omoide Yokocho', description: null, latitude: 35.6929, longitude: 139.6995 },
      { position: 2, name: 'Kabukicho Gate', description: null, latitude: 35.6941, longitude: 139.7013 },
      { position: 3, name: 'Golden Gai', description: null, latitude: 35.694, longitude: 139.7047 },
    ],
    reviews: [
      {
        id: 'rev-tyo-1',
        authorUsername: 'david_k',
        authorPhoto: null,
        rating: 5,
        comment: 'Sin Kenji nunca nos habríamos atrevido a entrar en esas barras pequeñas. Experiencia de 10.',
        createdAt: '2026-11-28T14:00:00Z',
      },
    ],
  },
  {
    id: 'demo-nyc-brooklyn',
    name: 'Puente de Brooklyn y cafés de DUMBO',
    description:
      'Caminata matinal cruzando el puente hacia Brooklyn, arquitectura industrial reconvertida y las mejores vistas del skyline de Manhattan.',
    price: 30,
    durationMinutes: 150,
    capacity: 12,
    latitude: 40.7033,
    longitude: -73.9881,
    timeZone: 'America/New_York',
    categories: ['cultura', 'arte'],
    promoted: false,
    authorId: 'demo-guide-maya',
    authorUsername: 'maya_nyc',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1496442226666-8d4d0e62e6e9?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Brooklyn Bridge Promenade', description: null, latitude: 40.7061, longitude: -73.9969 },
      { position: 2, name: 'Washington Street', description: null, latitude: 40.7033, longitude: -73.9895 },
      { position: 3, name: 'Brooklyn Bridge Park', description: null, latitude: 40.7024, longitude: -73.9958 },
    ],
    reviews: [
      {
        id: 'rev-nyc-1',
        authorUsername: 'irene_l',
        authorPhoto: null,
        rating: 5,
        comment: 'Ritmo perfecto y muchísimas historias del puente que no conocía.',
        createdAt: '2026-11-12T16:00:00Z',
      },
    ],
  },
];

export function createInitialDemoState(): DemoState {
  const tours: Tour[] = [];
  const occurrencesByTour: Record<string, TourOccurrence[]> = {};
  const reviewsByTour: Record<string, Review[]> = {};

  for (const raw of RAW_TOURS) {
    const { reviews, timeZone, ...tour } = raw;
    tours.push(tour);
    reviewsByTour[tour.id] = reviews.map((r) => ({ ...r }));
    occurrencesByTour[tour.id] = [
      buildOccurrence({
        id: `${tour.id}-occ-1`,
        tourId: tour.id,
        daysAhead: 2,
        startTime: '10:00',
        durationMinutes: tour.durationMinutes,
        timeZone,
        capacity: tour.capacity,
        availableSeats: Math.max(2, tour.capacity - 3),
      }),
      buildOccurrence({
        id: `${tour.id}-occ-2`,
        tourId: tour.id,
        daysAhead: 4,
        startTime: '17:30',
        durationMinutes: tour.durationMinutes,
        timeZone,
        capacity: tour.capacity,
        availableSeats: Math.max(2, tour.capacity - 2),
      }),
      buildOccurrence({
        id: `${tour.id}-occ-3`,
        tourId: tour.id,
        daysAhead: 7,
        startTime: '10:30',
        durationMinutes: tour.durationMinutes,
        timeZone,
        capacity: tour.capacity,
        availableSeats: tour.capacity,
      }),
      buildOccurrence({
        id: `${tour.id}-occ-4`,
        tourId: tour.id,
        daysAhead: 11,
        startTime: '17:00',
        durationMinutes: tour.durationMinutes,
        timeZone,
        capacity: tour.capacity,
        availableSeats: tour.capacity,
      }),
    ];
  }

  const initialTour = tours[0];
  const initialOcc = occurrencesByTour[initialTour.id][1];
  const departure: BookedDeparture = {
    occurrenceId: initialOcc.id,
    date: initialOcc.date,
    startTime: initialOcc.startTime,
    endTime: initialOcc.endTime,
    timeZone: initialOcc.timeZone,
    startsAt: initialOcc.startsAt,
  };
  const cancellableUntil = new Date(Date.parse(initialOcc.startsAt) - DAY_MS).toISOString();

  return {
    user: { ...DEMO_USER },
    signedOut: false,
    tours,
    occurrencesByTour,
    reviewsByTour,
    bookings: [
      {
        id: 'demo-booking-1',
        tourId: initialTour.id,
        tourName: initialTour.name,
        tourRemoved: false,
        departure,
        seats: 2,
        totalPrice: initialTour.price * 2,
        status: 'CONFIRMED',
        cancellableUntil,
        createdAt: new Date().toISOString(),
      },
    ],
    idempotency: {},
    historyIds: [tours[0].id, tours[5].id],
  };
}
