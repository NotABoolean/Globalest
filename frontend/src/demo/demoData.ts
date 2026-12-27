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
  { name: 'Valencia', lat: 39.4699, lon: -0.3763, radiusMeters: 8000 },
  { name: 'Granada', lat: 37.1773, lon: -3.5986, radiusMeters: 6000 },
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

/**
 * El momento exacto de una hora escrita en el reloj de otro lugar. Intl solo sabe ir en el otro sentido, así que
 * se prueba, se mira cuánto se desvía y se corrige. La segunda vuelta es por si hay un cambio de hora ese día.
 */
export function zonedInstant(date: string, time: string, timeZone: string): string {
  const wanted = Date.parse(`${date}T${time}Z`);
  const format = new Intl.DateTimeFormat('en-US', {
    timeZone, hourCycle: 'h23', year: 'numeric', month: 'numeric', day: 'numeric', hour: 'numeric', minute: 'numeric', second: 'numeric',
  });
  const offsetAt = (instant: number): number => {
    const parts = Object.fromEntries(format.formatToParts(instant).map(({ type, value }) => [type, Number(value)]));
    return Date.UTC(parts.year, parts.month - 1, parts.day, parts.hour, parts.minute, parts.second) - instant;
  };
  return new Date(wanted - offsetAt(wanted - offsetAt(wanted))).toISOString();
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
  const startsAt = zonedInstant(date, normalizedStart, timeZone);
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
      'https://images.unsplash.com/photo-1562861844-763c4ae2e696?auto=format&fit=crop&w=900&q=80',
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
      'Tres paradas en bodegas de barrio con producto local, historia del comercio marítimo catalán y maridaje de vermut artesanal.',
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
      'https://images.unsplash.com/photo-1579282240050-352db0a14c21?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Casa Batlló', description: null, latitude: 41.3917, longitude: 2.1649 },
      { position: 2, name: 'La Pedrera', description: null, latitude: 41.3954, longitude: 2.162 },
      { position: 3, name: 'Casa de les Punxes', description: null, latitude: 41.3992, longitude: 2.1647 },
      { position: 4, name: 'Sagrada Família', description: null, latitude: 41.4036, longitude: 2.1744 },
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
      'https://images.unsplash.com/photo-1636060959386-9721ca321697?auto=format&fit=crop&w=900&q=80',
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
      'https://images.unsplash.com/photo-1569230516306-5a8cb5586399?auto=format&fit=crop&w=900&q=80',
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
      'https://images.unsplash.com/photo-1623009070764-45002990256e?auto=format&fit=crop&w=900&q=80',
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
      'https://images.unsplash.com/photo-1467521335787-2f0fc0f0e9a0?auto=format&fit=crop&w=900&q=80',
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
  {
    id: 'demo-bcn-guell',
    name: 'Park Güell y los búnkeres del Carmel',
    description:
      'De los dragones de trencadís de Gaudí al mejor mirador de la ciudad, subiendo por escaleras que casi nadie usa. Acaba con toda Barcelona a tus pies.',
    price: 26,
    durationMinutes: 150,
    capacity: 14,
    latitude: 41.4136,
    longitude: 2.1531,
    timeZone: 'Europe/Madrid',
    categories: ['arquitectura', 'miradores'],
    promoted: true,
    authorId: 'demo-guide-barna',
    authorUsername: 'barna_a_pie',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1523531294919-4bcd7c65e216?auto=format&fit=crop&w=900&q=80',
      'https://images.unsplash.com/photo-1630219694734-fe47ab76b15e?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Entrada del Park Güell', description: null, latitude: 41.4136, longitude: 2.1531 },
      { position: 2, name: 'Plaça de la Natura', description: null, latitude: 41.4141, longitude: 2.1521 },
      { position: 3, name: 'Turó de les Tres Creus', description: null, latitude: 41.4129, longitude: 2.1501 },
      { position: 4, name: 'Búnkeres del Carmel', description: null, latitude: 41.4193, longitude: 2.1617 },
    ],
    reviews: [
      {
        id: 'rev-bcn-guell-1',
        authorUsername: 'nuria_b',
        authorPhoto: null,
        rating: 5,
        comment: 'Llegar a los búnkeres justo cuando se encienden las luces no se olvida.',
        createdAt: '2026-11-15T17:30:00Z',
      },
      {
        id: 'rev-bcn-guell-2',
        authorUsername: 'david_k',
        authorPhoto: null,
        rating: 4,
        comment: 'Hay cuestas, pero avisan antes y se hacen paradas.',
        createdAt: '2026-10-21T17:30:00Z',
      },
    ],
  },
  {
    id: 'demo-bcn-montjuic',
    name: 'De Montjuïc al mar pasando por Poble-sec',
    description:
      'Bajada tranquila desde los miradores de Montjuïc hasta las calles animadas de Poble-sec, terminando con pintxos al caer la tarde.',
    price: 12,
    durationMinutes: 180,
    capacity: 12,
    latitude: 41.3686,
    longitude: 2.1536,
    timeZone: 'Europe/Madrid',
    categories: ['miradores', 'senderismo', 'gastronomia'],
    promoted: false,
    authorId: 'demo-guide-lucia',
    authorUsername: 'lucia_viajera',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1529551739587-e242c564f727?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Mirador del MNAC', description: null, latitude: 41.3686, longitude: 2.1536 },
      { position: 2, name: 'Fundació Joan Miró', description: null, latitude: 41.3688, longitude: 2.1604 },
      { position: 3, name: 'Mirador de l’Alcalde', description: null, latitude: 41.3672, longitude: 2.1668 },
      { position: 4, name: 'Carrer de Blai', description: null, latitude: 41.3736, longitude: 2.1636 },
    ],
    reviews: [
      {
        id: 'rev-bcn-montjuic-1',
        authorUsername: 'ana_g',
        authorPhoto: null,
        rating: 5,
        comment: 'Vistas, sombra y pintxos. El plan perfecto para una tarde de otoño.',
        createdAt: '2026-10-30T17:30:00Z',
      },
    ],
  },
  {
    id: 'demo-bcn-barceloneta',
    name: 'En bici de la Barceloneta al Poblenou',
    description:
      'Pedaleo suave junto al mar, del antiguo barrio de pescadores a las fábricas reconvertidas del Poblenou. Bici y casco incluidos.',
    price: 29,
    durationMinutes: 120,
    capacity: 10,
    latitude: 41.3808,
    longitude: 2.1858,
    timeZone: 'Europe/Madrid',
    categories: ['ciclismo', 'playa'],
    promoted: false,
    authorId: 'demo-guide-barna',
    authorUsername: 'barna_a_pie',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1590758351375-6a95b47f98d3?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Palau de Mar', description: null, latitude: 41.3808, longitude: 2.1858 },
      { position: 2, name: 'Platja de la Barceloneta', description: null, latitude: 41.3784, longitude: 2.1925 },
      { position: 3, name: 'Port Olímpic', description: null, latitude: 41.3873, longitude: 2.1996 },
      { position: 4, name: 'Rambla del Poblenou', description: null, latitude: 41.4003, longitude: 2.2021 },
    ],
    reviews: [
      {
        id: 'rev-bcn-barceloneta-1',
        authorUsername: 'julien_p',
        authorPhoto: null,
        rating: 5,
        comment: 'Todo llano y por carril bici. Fuimos con mi madre sin problema.',
        createdAt: '2026-09-27T17:30:00Z',
      },
    ],
  },
  {
    id: 'demo-bcn-ciutadella',
    name: 'De l’Arc de Triomf a la Ciutadella en familia',
    description:
      'Un paseo corto con pistas y retos para buscar dragones, un mamut y una cascada escondida. Pensado para ir con niños a partir de 5 años.',
    price: 14,
    durationMinutes: 90,
    capacity: 16,
    latitude: 41.3911,
    longitude: 2.1806,
    timeZone: 'Europe/Madrid',
    categories: ['familia', 'historia'],
    promoted: false,
    authorId: 'demo-guide-marta',
    authorUsername: 'marta_bcn',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1603911377262-5ed1830bdb59?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Arc de Triomf', description: null, latitude: 41.3911, longitude: 2.1806 },
      { position: 2, name: 'Cascada de la Ciutadella', description: null, latitude: 41.3899, longitude: 2.1869 },
      { position: 3, name: 'El mamut', description: null, latitude: 41.3886, longitude: 2.1876 },
      { position: 4, name: 'El Born Centre Cultural', description: null, latitude: 41.3857, longitude: 2.1838 },
    ],
    reviews: [
      {
        id: 'rev-bcn-ciutadella-1',
        authorUsername: 'elena_m',
        authorPhoto: null,
        rating: 5,
        comment: 'Los niños no preguntaron ni una vez cuánto faltaba. Con eso lo digo todo.',
        createdAt: '2026-11-08T17:30:00Z',
      },
    ],
  },
  {
    id: 'demo-bcn-gracia',
    name: 'Gràcia: plazas, vermut y vida de barrio',
    description:
      'El antiguo pueblo que Barcelona se tragó sin que perdiera el carácter: plazas con vida, talleres abiertos y un vermut de grifo al final.',
    price: 21,
    durationMinutes: 120,
    capacity: 12,
    latitude: 41.4035,
    longitude: 2.1507,
    timeZone: 'Europe/Madrid',
    categories: ['gastronomia', 'cultura'],
    promoted: false,
    authorId: 'demo-guide-marta',
    authorUsername: 'marta_bcn',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1724668639161-26d4a382dbe2?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Casa Vicens', description: null, latitude: 41.4035, longitude: 2.1507 },
      { position: 2, name: 'Plaça del Sol', description: null, latitude: 41.4014, longitude: 2.1567 },
      { position: 3, name: 'Plaça de la Virreina', description: null, latitude: 41.4041, longitude: 2.1573 },
      { position: 4, name: 'Plaça de la Vila de Gràcia', description: null, latitude: 41.3997, longitude: 2.1577 },
    ],
    reviews: [
      {
        id: 'rev-bcn-gracia-1',
        authorUsername: 'hector_s',
        authorPhoto: null,
        rating: 4,
        comment: 'Muy buen ambiente. El vermut del final, de los que se repiten.',
        createdAt: '2026-10-18T17:30:00Z',
      },
    ],
  },
  {
    id: 'demo-bcn-tibidabo',
    name: 'Collserola y el Tibidabo a primera hora',
    description:
      'Caminata por el bosque que hay encima de la ciudad, desde Vallvidrera hasta el templo del Tibidabo. Hay que llevar agua y calzado cómodo.',
    price: 0,
    durationMinutes: 210,
    capacity: 15,
    latitude: 41.4147,
    longitude: 2.1066,
    timeZone: 'Europe/Madrid',
    categories: ['senderismo', 'naturaleza', 'miradores'],
    promoted: false,
    authorId: 'demo-guide-lucia',
    authorUsername: 'lucia_viajera',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1558642084-fd07fae5282e?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Vallvidrera', description: null, latitude: 41.4147, longitude: 2.1066 },
      { position: 2, name: 'Torre de Collserola', description: null, latitude: 41.4173, longitude: 2.1143 },
      { position: 3, name: 'Temple del Tibidabo', description: null, latitude: 41.4225, longitude: 2.1187 },
      { position: 4, name: 'Observatori Fabra', description: null, latitude: 41.4184, longitude: 2.1242 },
    ],
    reviews: [
      {
        id: 'rev-bcn-tibidabo-1',
        authorUsername: 'pablo_foto',
        authorPhoto: null,
        rating: 5,
        comment: 'Niebla abajo y sol arriba. Las mejores fotos que he hecho en Barcelona.',
        createdAt: '2026-11-22T17:30:00Z',
      },
    ],
  },
  {
    id: 'demo-mad-debod',
    name: 'Atardecer en el Templo de Debod',
    description:
      'Un templo egipcio de más de dos mil años en mitad de Madrid, y la historia de cómo cruzó el Mediterráneo piedra a piedra.',
    price: 10,
    durationMinutes: 75,
    capacity: 20,
    latitude: 40.4233,
    longitude: -3.7122,
    timeZone: 'Europe/Madrid',
    categories: ['historia', 'miradores'],
    promoted: false,
    authorId: 'demo-guide-carlos',
    authorUsername: 'carlos_mad',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1668089419686-747e094e8d71?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Plaza de España', description: null, latitude: 40.4233, longitude: -3.7122 },
      { position: 2, name: 'Jardines de Sabatini', description: null, latitude: 40.4197, longitude: -3.7139 },
      { position: 3, name: 'Templo de Debod', description: null, latitude: 40.424, longitude: -3.7178 },
    ],
    reviews: [
      {
        id: 'rev-mad-debod-1',
        authorUsername: 'irene_l',
        authorPhoto: null,
        rating: 5,
        comment: 'Plan sencillo y precioso. Las fotos del atardecer salieron solas.',
        createdAt: '2026-10-25T17:30:00Z',
      },
    ],
  },
  {
    id: 'demo-sev-santacruz',
    name: 'La Giralda y los patios de Santa Cruz',
    description:
      'Callejones donde caben dos personas justas, naranjos y leyendas de la antigua judería, con la Giralda apareciendo en cada esquina.',
    price: 17,
    durationMinutes: 105,
    capacity: 14,
    latitude: 37.3861,
    longitude: -5.9925,
    timeZone: 'Europe/Madrid',
    categories: ['historia', 'arquitectura'],
    promoted: false,
    authorId: 'demo-guide-carlos',
    authorUsername: 'carlos_mad',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1509840841025-9088ba78a826?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'La Giralda', description: null, latitude: 37.3861, longitude: -5.9925 },
      { position: 2, name: 'Patio de Banderas', description: null, latitude: 37.3849, longitude: -5.9914 },
      { position: 3, name: 'Plaza de Santa Cruz', description: null, latitude: 37.3846, longitude: -5.9885 },
      { position: 4, name: 'Jardines de Murillo', description: null, latitude: 37.3836, longitude: -5.9873 },
    ],
    reviews: [
      {
        id: 'rev-sev-santacruz-1',
        authorUsername: 'claudia_r',
        authorPhoto: null,
        rating: 5,
        comment: 'Nos contaron la ciudad como si fuera un cotilleo de vecinos. Genial.',
        createdAt: '2026-11-02T17:30:00Z',
      },
    ],
  },
  {
    id: 'demo-val-mercado',
    name: 'Mercado Central y horchata en Valencia',
    description:
      'Desayuno entre puestos bajo la gran cúpula del Mercado Central, la Lonja de la Seda y una horchata con fartons para terminar.',
    price: 19,
    durationMinutes: 120,
    capacity: 12,
    latitude: 39.4736,
    longitude: -0.379,
    timeZone: 'Europe/Madrid',
    categories: ['mercados', 'gastronomia'],
    promoted: false,
    authorId: 'demo-guide-lucia',
    authorUsername: 'lucia_viajera',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1529686398651-b8112f4bb98c?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Mercado Central', description: null, latitude: 39.4736, longitude: -0.379 },
      { position: 2, name: 'Lonja de la Seda', description: null, latitude: 39.4744, longitude: -0.3784 },
      { position: 3, name: 'Plaza Redonda', description: null, latitude: 39.4738, longitude: -0.3761 },
      { position: 4, name: 'El Miguelete', description: null, latitude: 39.4753, longitude: -0.3755 },
    ],
    reviews: [
      {
        id: 'rev-val-mercado-1',
        authorUsername: 'sofia_r',
        authorPhoto: null,
        rating: 5,
        comment: 'Ve con hambre. En serio.',
        createdAt: '2026-10-11T17:30:00Z',
      },
    ],
  },
  {
    id: 'demo-gra-albaicin',
    name: 'Albaicín al anochecer, con la Alhambra enfrente',
    description:
      'Subida sin prisa por las cuestas del Albaicín hasta el mirador de San Nicolás, para ver cómo se ilumina la Alhambra.',
    price: 18,
    durationMinutes: 120,
    capacity: 14,
    latitude: 37.1773,
    longitude: -3.5959,
    timeZone: 'Europe/Madrid',
    categories: ['miradores', 'historia'],
    promoted: false,
    authorId: 'demo-guide-barna',
    authorUsername: 'barna_a_pie',
    authorPhoto: null,
    imageUrls: [
      'https://images.unsplash.com/photo-1620677368158-32b1293fac36?auto=format&fit=crop&w=900&q=80',
    ],
    stops: [
      { position: 1, name: 'Plaza Nueva', description: null, latitude: 37.1773, longitude: -3.5959 },
      { position: 2, name: 'Paseo de los Tristes', description: null, latitude: 37.1789, longitude: -3.5903 },
      { position: 3, name: 'Mirador de San Nicolás', description: null, latitude: 37.1811, longitude: -3.5926 },
      { position: 4, name: 'Plaza Larga', description: null, latitude: 37.1826, longitude: -3.5943 },
    ],
    reviews: [
      {
        id: 'rev-gra-albaicin-1',
        authorUsername: 'laura_v',
        authorPhoto: null,
        rating: 5,
        comment: 'Se hizo un silencio en el mirador cuando se encendió la Alhambra. Piel de gallina.',
        createdAt: '2026-11-18T17:30:00Z',
      },
    ],
  },
];

// Solo las empresas pueden promocionar tours, como en el backend.
const COMPANIES = new Set([DEMO_USER.id, ...RAW_TOURS.filter((tour) => tour.promoted).map((tour) => tour.authorId)]);

export function createInitialDemoState(): DemoState {
  const tours: Tour[] = [];
  const occurrencesByTour: Record<string, TourOccurrence[]> = {};
  const reviewsByTour: Record<string, Review[]> = {};

  for (const raw of RAW_TOURS) {
    const { reviews, timeZone, ...tour } = raw;
    tours.push({ ...tour, authorRole: COMPANIES.has(tour.authorId) ? 'COMPANY' : 'TRAVELER' });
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
