import { StatusBar } from 'expo-status-bar';
import { useEffect, useState } from 'react';
import {
  Image,
  Pressable,
  ScrollView,
  StyleSheet,
  Switch,
  Text,
  TextInput,
  View,
} from 'react-native';
import {
  addOccurrence,
  cancelBooking,
  createBooking,
  createReview,
  createTour,
  getMe,
  getMyBookings,
  getMyTours,
  getNearbyTours,
  getOccurrences,
  getReviews,
  getTourDetail,
  getTourHistory,
  loginUser,
  logoutUser,
  newIdempotencyKey,
  refreshTokens,
  registerUser,
  searchToursGlobal,
} from './src/api';
import ImageDropBox from './src/ImageDropBox';
import InteractiveMap from './src/InteractiveMap';

const MAX_STOPS = 20;
const TABS = ['Explorar', 'Publicar', 'Reservas', 'Cuenta'];
const RADIUS_PRESETS = [
  { label: '1 km', meters: '1000' },
  { label: '3 km', meters: '3000' },
  { label: '5 km', meters: '5000' },
  { label: '10 km', meters: '10000' },
  { label: '25 km', meters: '25000' },
  { label: '50 km', meters: '50000' },
];

/**
 * La aplicación entera: cabecera, pestañas y pantallas.
 *
 * <p>Cada useState guarda un dato de la pantalla. Cuando ese dato cambia, React vuelve a pintar lo
 * necesario. Las funciones "handle..." responden a los botones: llaman al backend y actualizan esos
 * datos.
 */
export default function App() {
  const [activeTab, setActiveTab] = useState('Explorar');
  const [feedback, setFeedback] = useState(null);

  // Sesión JWT
  const [session, setSession] = useState(null); // { accessToken, refreshToken, user }

  // Explorar
  const [searchMode, setSearchMode] = useState('nearby'); // 'nearby' | 'global'
  const [lat, setLat] = useState('40.416775');
  const [lon, setLon] = useState('-3.703790');
  const [radiusMeters, setRadiusMeters] = useState('10000');
  const [searchQuery, setSearchQuery] = useState('');
  const [categoryFilter, setCategoryFilter] = useState('');
  const [exploreResults, setExploreResults] = useState([]);
  const [historyTours, setHistoryTours] = useState([]);

  // Detalle de tour seleccionado
  const [selectedTour, setSelectedTour] = useState(null);
  const [occurrences, setOccurrences] = useState([]);
  const [reviewsSummary, setReviewsSummary] = useState(null);
  const [bookingSeats, setBookingSeats] = useState('2');
  const [doubleClickIds, setDoubleClickIds] = useState(null);

  // Nuevo horario
  const [occDate, setOccDate] = useState('2026-12-22');
  const [occStart, setOccStart] = useState('10:00:00');
  const [occEnd, setOccEnd] = useState('12:00:00');
  const [occCapacity, setOccCapacity] = useState('12');

  // Nueva reseña
  const [reviewRating, setReviewRating] = useState('5');
  const [reviewComment, setReviewComment] = useState('');

  // Publicar tour
  const [tourName, setTourName] = useState('');
  const [tourDesc, setTourDesc] = useState('');
  const [tourPrice, setTourPrice] = useState('25.00');
  const [tourDuration, setTourDuration] = useState('120');
  const [tourLat, setTourLat] = useState('40.416775');
  const [tourLon, setTourLon] = useState('-3.703790');
  const [tourCapacity, setTourCapacity] = useState('15');
  const [tourCategories, setTourCategories] = useState('cultura, gastronomia');
  const [tourImageUrls, setTourImageUrls] = useState([]);
  const [manualImageUrl, setManualImageUrl] = useState('');
  const [tourStops, setTourStops] = useState([]); // el orden de la lista es el orden de la ruta
  const [stopName, setStopName] = useState('');
  const [stopDesc, setStopDesc] = useState('');
  const [stopLat, setStopLat] = useState('40.416775');
  const [stopLon, setStopLon] = useState('-3.703790');
  const [tourPromoted, setTourPromoted] = useState(false);
  const [myTours, setMyTours] = useState([]);

  // Reservas
  const [myBookings, setMyBookings] = useState([]);

  // Cuenta (Login / Registro)
  const [authMode, setAuthMode] = useState('login');
  const [loginIdentifier, setLoginIdentifier] = useState('');
  const [loginPassword, setLoginPassword] = useState('');
  const [regUsername, setRegUsername] = useState('');
  const [regFirstName, setRegFirstName] = useState('');
  const [regLastName, setRegLastName] = useState('');
  const [regSecondLastName, setRegSecondLastName] = useState('');
  const [regEmail, setRegEmail] = useState('');
  const [regPassword, setRegPassword] = useState('');
  const [regRole, setRegRole] = useState('TRAVELER');
  const [regCompanyName, setRegCompanyName] = useState('');

  // Token de la sesión actual, o null si eres invitado. La sesión vive solo en memoria: al recargar la
  // página hay que volver a entrar.
  const token = session?.accessToken || null;

  function showSuccess(message) {
    setFeedback({ type: 'success', message, violations: [] });
  }

  /**
   * Muestra un error en la barra de avisos, con el código que envía el backend. Por aquí sale, por
   * ejemplo, DUPLICATE_COMPANY_NAME al registrar una empresa repetida.
   */
  function showError(err) {
    const code = err?.code ? ` · ${err.code}` : '';
    const status = err?.status ? `[${err.status}${code}] ` : '';
    setFeedback({
      type: 'error',
      message: `${status}${err?.detail || err?.message || 'Error inesperado'}`,
      violations: err?.violations || [],
    });
  }

  /**
   * Corrige el radio escrito: como máximo 100000 metros, y si no es un número o es menor que 1 usa 10
   * km.
   */
  function clampRadius(raw) {
    const parsed = Number(raw);
    if (!Number.isFinite(parsed) || parsed < 1) return 10000;
    return Math.min(100000, Math.round(parsed));
  }

  /**
   * Busca tours y carga el historial a la vez. Los parámetros "next..." existen porque un useState no
   * cambia al instante: si acabas de pulsar "5 km", radiusMeters todavía tiene el valor anterior, así
   * que el nuevo se pasa a mano.
   */
  async function runExplore({
    mode = searchMode,
    nextLat = lat,
    nextLon = lon,
    nextRadius = radiusMeters,
    nextQ = searchQuery,
    nextCategory = categoryFilter,
    activeToken = token,
  } = {}) {
    try {
      const clampedRadius = clampRadius(nextRadius);
      const [results, history] = await Promise.all([
        mode === 'global'
          ? searchToursGlobal({
              q: nextQ,
              category: nextCategory,
              token: activeToken,
            })
          : getNearbyTours({
              lat: Number(nextLat),
              lon: Number(nextLon),
              radiusMeters: clampedRadius,
              category: nextCategory,
              q: nextQ,
              token: activeToken,
            }),
        getTourHistory(activeToken),
      ]);
      setExploreResults(results || []);
      setHistoryTours(history || []);
    } catch (err) {
      showError(err);
    }
  }

  async function loadHistoryOnly(activeToken = token) {
    try {
      const history = await getTourHistory(activeToken);
      setHistoryTours(history || []);
    } catch (err) {
      showError(err);
    }
  }

  /**
   * Al pulsar un nombre de usuario, salta a Explorar y busca sus tours.
   */
  async function searchByAuthorUsername(username) {
    if (!username) return;
    const nextQ = `@${username}`;
    setActiveTab('Explorar');
    setSearchMode('global');
    setSearchQuery(nextQ);
    setCategoryFilter('');
    await runExplore({
      mode: 'global',
      nextQ,
      nextCategory: '',
    });
  }

  /**
   * Abre la ficha de un tour: pide a la vez sus datos, horarios y reseñas.
   */
  async function openTourDetail(tourId) {
    try {
      setDoubleClickIds(null);
      const [detail, occs, revs] = await Promise.all([
        getTourDetail(tourId, token),
        getOccurrences(tourId),
        getReviews(tourId),
      ]);
      setSelectedTour(detail);
      setOccurrences(occs || []);
      setReviewsSummary(revs);
      await loadHistoryOnly();
    } catch (err) {
      showError(err);
    }
  }

  /**
   * Reserva plazas. Cada pulsación usa una clave nueva, o sea, un intento distinto.
   */
  async function handleBookSingle() {
    if (!selectedTour) return;
    try {
      const booking = await createBooking(
        { tourId: selectedTour.id, seats: Number(bookingSeats) },
        newIdempotencyKey(),
        token
      );
      setDoubleClickIds(null);
      showSuccess(`Reserva confirmada (${booking.id}) · Total: ${booking.totalPrice}€`);
    } catch (err) {
      showError(err);
    }
  }

  /**
   * Demostración: envía la misma reserva dos veces con la misma clave. Las dos respuestas deben traer
   * el mismo id, señal de que solo se reservó una vez.
   */
  async function handleSimulateDoubleClick() {
    if (!selectedTour) return;
    try {
      const key = newIdempotencyKey();
      const payload = { tourId: selectedTour.id, seats: Number(bookingSeats) };
      const [first, second] = await Promise.all([
        createBooking(payload, key, token),
        createBooking(payload, key, token),
      ]);
      setDoubleClickIds([first.id, second.id]);
      showSuccess(`Doble clic idempotente con clave ${key}: ambas respuestas devolvieron el mismo ID.`);
    } catch (err) {
      showError(err);
    }
  }

  /**
   * Añade un horario y vuelve a cargar la lista. El backend solo lo permite al autor del tour.
   */
  async function handleAddOccurrence() {
    if (!selectedTour) return;
    try {
      await addOccurrence(
        selectedTour.id,
        {
          date: occDate,
          startTime: occStart,
          endTime: occEnd,
          capacity: Number(occCapacity),
        },
        token
      );
      const occs = await getOccurrences(selectedTour.id);
      setOccurrences(occs || []);
      showSuccess('Horario añadido al tour.');
    } catch (err) {
      showError(err);
    }
  }

  /**
   * Publica una reseña y vuelve a cargar las opiniones.
   */
  async function handleCreateReview() {
    if (!selectedTour) return;
    try {
      await createReview(
        selectedTour.id,
        { rating: Number(reviewRating), comment: reviewComment },
        token
      );
      setReviewComment('');
      const revs = await getReviews(selectedTour.id);
      setReviewsSummary(revs);
      showSuccess('Reseña publicada.');
    } catch (err) {
      showError(err);
    }
  }

  function handleAddManualImageUrl() {
    const trimmed = manualImageUrl.trim();
    if (!trimmed) return;
    setTourImageUrls((prev) => [...prev, trimmed]);
    setManualImageUrl('');
  }

  /**
   * Añade una parada al final de la ruta. Comprueba lo básico para avisar rápido; las reglas de
   * verdad las aplica el backend al publicar.
   */
  function handleAddStop() {
    const name = stopName.trim();
    const latitude = Number(stopLat);
    const longitude = Number(stopLon);
    if (tourStops.length >= MAX_STOPS) {
      showError(new Error('Un tour no puede tener más de 20 paradas.'));
      return;
    }
    if (!name) {
      showError(new Error('Escribe el nombre de la parada.'));
      return;
    }
    if (
      !stopLat.trim() || !stopLon.trim() ||
      !(Math.abs(latitude) <= 90) || !(Math.abs(longitude) <= 180)
    ) {
      showError(new Error('Las coordenadas de la parada no son válidas.'));
      return;
    }
    setTourStops((prev) => [
      ...prev,
      { name, description: stopDesc.trim() || null, latitude, longitude },
    ]);
    setStopName('');
    setStopDesc('');
  }

  /**
   * Sube o baja una parada un puesto, intercambiándola con su vecina.
   */
  function moveStop(index, step) {
    setTourStops((prev) => {
      const target = index + step;
      if (target < 0 || target >= prev.length) return prev;
      const next = [...prev];
      [next[index], next[target]] = [next[target], next[index]];
      return next;
    });
  }

  /**
   * Publica un tour. Convierte los textos del formulario en números y las categorías separadas por
   * comas en una lista.
   */
  async function handleCreateTour() {
    try {
      const categories = tourCategories
        .split(',')
        .map((s) => s.trim())
        .filter(Boolean);
      const extraUrl = manualImageUrl.trim();
      const imageUrls = extraUrl ? [...tourImageUrls, extraUrl] : [...tourImageUrls];

      const created = await createTour(
        {
          name: tourName,
          description: tourDesc,
          price: Number(tourPrice),
          durationMinutes: Number(tourDuration),
          latitude: Number(tourLat),
          longitude: Number(tourLon),
          capacity: Number(tourCapacity),
          promoted: tourPromoted,
          categories,
          imageUrls,
          stops: tourStops,
        },
        token
      );
      setTourName('');
      setTourDesc('');
      setTourImageUrls([]);
      setManualImageUrl('');
      setTourStops([]);
      showSuccess(`Tour creado: ${created.name}`);
      await loadMyTours();
    } catch (err) {
      showError(err);
    }
  }

  async function loadMyTours(activeToken = token) {
    if (!activeToken) return;
    try {
      const list = await getMyTours(activeToken);
      setMyTours(list || []);
    } catch (err) {
      showError(err);
    }
  }

  async function loadMyBookings(activeToken = token) {
    if (!activeToken) return;
    try {
      const list = await getMyBookings(activeToken);
      setMyBookings(list || []);
    } catch (err) {
      showError(err);
    }
  }

  async function handleCancelBooking(id) {
    try {
      await cancelBooking(id, token);
      showSuccess(`Reserva ${id} cancelada.`);
      await loadMyBookings();
    } catch (err) {
      showError(err);
    }
  }

  /**
   * Inicia sesión: pide los tokens y, con ellos, los datos del usuario.
   */
  async function handleLogin() {
    try {
      const tokens = await loginUser(loginIdentifier, loginPassword);
      const me = await getMe(tokens.accessToken);
      setSession({
        accessToken: tokens.accessToken,
        refreshToken: tokens.refreshToken,
        user: me,
      });
      setLoginPassword('');
      setActiveTab('Explorar');
      showSuccess(`Sesión iniciada como @${me.username} (${me.role})`);
      await loadHistoryOnly(tokens.accessToken);
    } catch (err) {
      showError(err);
    }
  }

  /**
   * Crea una cuenta. Aquí solo se comprueba que una empresa lleve nombre. Que no esté repetido lo
   * decide el backend, que es el único que conoce todas las empresas.
   */
  async function handleRegister() {
    const isCompany = regRole === 'COMPANY';
    const companyName = regCompanyName.trim();
    if (isCompany && !companyName) {
      showError(new Error('El nombre de la empresa es obligatorio para cuentas COMPANY.'));
      return;
    }
    try {
      const created = await registerUser({
        username: regUsername,
        firstName: regFirstName,
        lastName: regLastName,
        secondLastName: regSecondLastName.trim() || null,
        email: regEmail,
        password: regPassword,
        role: regRole,
        companyName: isCompany ? companyName : null,
      });
      setLoginIdentifier(created.username || created.email);
      setRegPassword('');
      setAuthMode('login');
      showSuccess(`Cuenta @${created.username} creada. Ya puedes iniciar sesión.`);
    } catch (err) {
      showError(err);
    }
  }

  /**
   * Renueva la sesión: guarda los tokens nuevos en lugar de los viejos.
   */
  async function handleRefreshJwt() {
    if (!session?.refreshToken) return;
    try {
      const rotated = await refreshTokens(session.refreshToken);
      setSession((prev) => ({
        ...prev,
        accessToken: rotated.accessToken,
        refreshToken: rotated.refreshToken,
      }));
      showSuccess('Access Token y Refresh Token rotados correctamente.');
    } catch (err) {
      showError(err);
    }
  }

  /**
   * Cierra la sesión. Aunque el servidor falle, se borra de este dispositivo.
   */
  async function handleLogout() {
    try {
      if (session?.refreshToken) {
        await logoutUser(session.refreshToken);
      }
    } catch {
      // Limpiamos la sesión local igualmente
    } finally {
      setSession(null);
      setMyTours([]);
      setMyBookings([]);
      showSuccess('Sesión cerrada.');
      await loadHistoryOnly(null);
    }
  }

  useEffect(() => {
    runExplore();
  }, []);

  useEffect(() => {
    // Al entrar en una pestaña, carga los datos que necesita.
    if (activeTab === 'Publicar' && token) {
      loadMyTours();
    } else if (activeTab === 'Reservas' && token) {
      loadMyBookings();
    }
  }, [activeTab, token]);

  return (
    <View style={styles.page}>
      <StatusBar style="dark" />
      <ScrollView contentContainerStyle={styles.container}>
        {/* Header */}
        <View style={styles.header}>
          <View>
            <Text style={styles.brand}>Globalest</Text>
            <Text style={styles.subtitle}>MVP · Tours, Mapa, Reservas y Reseñas</Text>
          </View>
          <View style={styles.sessionBox}>
            <View style={[styles.pill, session ? styles.pillAuth : styles.pillGuest]}>
              <Text style={styles.pillText}>
                {session
                  ? `@${session.user.username} · ${session.user.role}`
                  : 'Invitado (cookie)'}
              </Text>
            </View>
            {session && (
              <View style={styles.rowGap}>
                <Pressable style={styles.smallBtn} onPress={handleRefreshJwt}>
                  <Text style={styles.smallBtnText}>Refrescar JWT</Text>
                </Pressable>
                <Pressable style={styles.smallBtnDanger} onPress={handleLogout}>
                  <Text style={styles.smallBtnText}>Salir</Text>
                </Pressable>
              </View>
            )}
          </View>
        </View>

        {/* Tabs */}
        <View style={styles.tabs}>
          {TABS.map((tab) => (
            <Pressable
              key={tab}
              style={[styles.tab, activeTab === tab && styles.tabActive]}
              onPress={() => setActiveTab(tab)}
            >
              <Text style={[styles.tabText, activeTab === tab && styles.tabTextActive]}>
                {tab}
              </Text>
            </Pressable>
          ))}
        </View>

        {/* Feedback banner */}
        {feedback && (
          <View
            style={[
              styles.banner,
              feedback.type === 'error' ? styles.bannerError : styles.bannerSuccess,
            ]}
          >
            <Text style={styles.bannerText}>{feedback.message}</Text>
            {feedback.violations?.map((v, idx) => (
              <Text key={idx} style={styles.violationText}>
                • {v.field}: {v.message}
              </Text>
            ))}
          </View>
        )}

        {/* EXPLORAR */}
        {activeTab === 'Explorar' && (
          <View style={styles.section}>
            <Text style={styles.sectionTitle}>Explorar experiencias</Text>

            {/* Modo de búsqueda */}
            <View style={styles.tabs}>
              <Pressable
                style={[styles.tab, searchMode === 'nearby' && styles.tabActive]}
                onPress={() => {
                  setSearchMode('nearby');
                  runExplore({ mode: 'nearby' });
                }}
              >
                <Text style={[styles.tabText, searchMode === 'nearby' && styles.tabTextActive]}>
                  Por Pin y Radio en Mapa
                </Text>
              </Pressable>
              <Pressable
                style={[styles.tab, searchMode === 'global' && styles.tabActive]}
                onPress={() => {
                  setSearchMode('global');
                  runExplore({ mode: 'global' });
                }}
              >
                <Text style={[styles.tabText, searchMode === 'global' && styles.tabTextActive]}>
                  Búsqueda Global (todo el mundo)
                </Text>
              </Pressable>
            </View>

            {/* Búsqueda estilo Google + categoría */}
            <TextInput
              style={styles.input}
              value={searchQuery}
              onChangeText={setSearchQuery}
              placeholder='Ej: tapas "casco antiguo" @empresa -caro o gastro*'
              autoCapitalize="none"
            />

            <View style={styles.gridRow}>
              <TextInput
                style={[styles.input, styles.flex1]}
                value={categoryFilter}
                onChangeText={setCategoryFilter}
                placeholder="Categoría (ej. Gastronomía)"
              />
              <Pressable style={styles.primaryBtn} onPress={() => runExplore()}>
                <Text style={styles.primaryBtnText}>Buscar</Text>
              </Pressable>
            </View>

            {searchMode === 'nearby' && (
              <View style={styles.section}>
                <InteractiveMap
                  lat={lat}
                  lon={lon}
                  radiusMeters={radiusMeters}
                  tours={exploreResults}
                  onChangePin={(newLat, newLon) => {
                    setLat(newLat);
                    setLon(newLon);
                  }}
                  onSelectTour={(tour) => openTourDetail(tour.id)}
                  height={320}
                />
                <Text style={styles.muted}>
                  Haz clic en el mapa o arrastra el pin rojo para mover el centro de búsqueda.
                </Text>

                <View style={styles.gridRow}>
                  <TextInput
                    style={[styles.input, styles.flex1]}
                    value={lat}
                    onChangeText={setLat}
                    placeholder="Latitud"
                  />
                  <TextInput
                    style={[styles.input, styles.flex1]}
                    value={lon}
                    onChangeText={setLon}
                    placeholder="Longitud"
                  />
                  <TextInput
                    style={[styles.input, styles.flex1]}
                    value={radiusMeters}
                    onChangeText={setRadiusMeters}
                    placeholder="Radio (1..100000 m)"
                  />
                </View>

                <View style={styles.tagRow}>
                  {RADIUS_PRESETS.map((preset) => (
                    <Pressable
                      key={preset.meters}
                      style={[
                        styles.chip,
                        String(radiusMeters) === preset.meters && styles.chipActive,
                      ]}
                      onPress={() => {
                        setRadiusMeters(preset.meters);
                        runExplore({ mode: 'nearby', nextRadius: preset.meters });
                      }}
                    >
                      <Text
                        style={[
                          styles.chipText,
                          String(radiusMeters) === preset.meters && styles.chipTextActive,
                        ]}
                      >
                        {preset.label}
                      </Text>
                    </Pressable>
                  ))}
                </View>
              </View>
            )}

            {exploreResults.length === 0 ? (
              <Text style={styles.muted}>No se encontraron tours con los criterios actuales.</Text>
            ) : (
              exploreResults.map((item) => {
                // La búsqueda por cercanía devuelve { tour, distanceMeters } y la global devuelve el
                // tour directamente. Esta línea acepta las dos formas.
                const tour = item.tour || item;
                const distanceMeters = item.distanceMeters;
                return (
                  <View key={tour.id} style={styles.card}>
                    <View style={styles.cardHeader}>
                      <View style={styles.flex1}>
                        {tour.promoted && (
                          <Text style={styles.badgePromoted}>PROMOCIONADO</Text>
                        )}
                        <Text style={styles.cardTitle}>{tour.name}</Text>
                        <View style={styles.metaRow}>
                          <Text style={styles.meta}>
                            {tour.price}€ · {tour.durationMinutes} min · Cap. {tour.capacity}
                            {typeof distanceMeters === 'number'
                              ? ` · ${Math.round(distanceMeters)} m`
                              : ''}
                          </Text>
                          {tour.authorUsername && (
                            <Pressable onPress={() => searchByAuthorUsername(tour.authorUsername)}>
                              <Text style={styles.authorBadge}>@{tour.authorUsername}</Text>
                            </Pressable>
                          )}
                        </View>
                      </View>
                      {tour.imageUrls?.length > 0 && (
                        <Image source={{ uri: tour.imageUrls[0] }} style={styles.thumb} />
                      )}
                    </View>
                    {tour.categories?.length > 0 && (
                      <View style={styles.tagRow}>
                        {tour.categories.map((cat) => (
                          <Text key={cat} style={styles.tag}>
                            #{cat}
                          </Text>
                        ))}
                      </View>
                    )}
                    <Pressable
                      style={styles.secondaryBtn}
                      onPress={() => openTourDetail(tour.id)}
                    >
                      <Text style={styles.secondaryBtnText}>Ver detalle</Text>
                    </Pressable>
                  </View>
                );
              })
            )}

            {/* Detalle inline */}
            {selectedTour && (
              <View style={styles.detailCard}>
                <View style={styles.cardHeader}>
                  <Text style={styles.detailTitle}>{selectedTour.name}</Text>
                  <Pressable onPress={() => setSelectedTour(null)}>
                    <Text style={styles.closeText}>Cerrar</Text>
                  </Pressable>
                </View>
                <Text style={styles.bodyText}>{selectedTour.description}</Text>
                <View style={styles.metaRow}>
                  <Text style={styles.meta}>
                    Autor: {selectedTour.authorRole}
                  </Text>
                  {selectedTour.authorUsername && (
                    <Pressable
                      onPress={() => searchByAuthorUsername(selectedTour.authorUsername)}
                    >
                      <Text style={styles.authorBadge}>@{selectedTour.authorUsername}</Text>
                    </Pressable>
                  )}
                  <Text style={styles.meta}>
                    · Precio: {selectedTour.price}€ · Capacidad: {selectedTour.capacity}
                  </Text>
                </View>

                {selectedTour.imageUrls?.length > 0 && (
                  <ScrollView horizontal style={styles.photoStrip}>
                    {selectedTour.imageUrls.map((url, idx) => (
                      <Image key={idx} source={{ uri: url }} style={styles.detailPhoto} />
                    ))}
                  </ScrollView>
                )}

                {selectedTour.categories?.length > 0 && (
                  <View style={styles.tagRow}>
                    {selectedTour.categories.map((c) => (
                      <Text key={c} style={styles.tag}>
                        #{c}
                      </Text>
                    ))}
                  </View>
                )}

                {/* Paradas */}
                {selectedTour.stops?.length > 0 && (
                  <>
                    <Text style={styles.subTitle}>Paradas de la ruta</Text>
                    {selectedTour.stops.map((stop) => (
                      <Text key={stop.position} style={styles.bodyText}>
                        {stop.position}. {stop.name}
                        {stop.description ? ` — ${stop.description}` : ''}
                      </Text>
                    ))}
                  </>
                )}

                {/* Horarios */}
                <Text style={styles.subTitle}>Horarios disponibles</Text>
                {occurrences.length === 0 ? (
                  <Text style={styles.muted}>Sin horarios específicos publicados.</Text>
                ) : (
                  occurrences.map((occ) => (
                    <Text key={occ.id} style={styles.bodyText}>
                      • {occ.date} · {occ.startTime} - {occ.endTime} (plazas: {occ.capacity})
                    </Text>
                  ))
                )}

                {session && (
                  <View style={styles.subBox}>
                    <Text style={styles.label}>Añadir horario (solo autor del tour)</Text>
                    <View style={styles.gridRow}>
                      <TextInput
                        style={[styles.input, styles.flex1]}
                        value={occDate}
                        onChangeText={setOccDate}
                        placeholder="YYYY-MM-DD"
                      />
                      <TextInput
                        style={[styles.input, styles.flex1]}
                        value={occStart}
                        onChangeText={setOccStart}
                        placeholder="10:00:00"
                      />
                      <TextInput
                        style={[styles.input, styles.flex1]}
                        value={occEnd}
                        onChangeText={setOccEnd}
                        placeholder="12:00:00"
                      />
                      <TextInput
                        style={[styles.input, styles.w70]}
                        value={occCapacity}
                        onChangeText={setOccCapacity}
                        placeholder="Cap"
                      />
                    </View>
                    <Pressable style={styles.secondaryBtn} onPress={handleAddOccurrence}>
                      <Text style={styles.secondaryBtnText}>Añadir horario</Text>
                    </Pressable>
                  </View>
                )}

                {/* Reservas */}
                <Text style={styles.subTitle}>Reservar plazas</Text>
                <View style={styles.gridRow}>
                  <TextInput
                    style={[styles.input, styles.w90]}
                    value={bookingSeats}
                    onChangeText={setBookingSeats}
                    placeholder="Plazas"
                  />
                  <Pressable style={styles.primaryBtn} onPress={handleBookSingle}>
                    <Text style={styles.primaryBtnText}>Reservar</Text>
                  </Pressable>
                  <Pressable style={styles.accentBtn} onPress={handleSimulateDoubleClick}>
                    <Text style={styles.primaryBtnText}>Simular doble clic</Text>
                  </Pressable>
                </View>
                {doubleClickIds && (
                  <Text style={styles.idempotencyNote}>
                    Respuesta 1: {doubleClickIds[0]}
                    {'\n'}Respuesta 2: {doubleClickIds[1]}
                  </Text>
                )}

                {/* Reseñas */}
                <Text style={styles.subTitle}>
                  Reseñas ({reviewsSummary?.totalReviews ?? 0} · Media:{' '}
                  {(reviewsSummary?.averageRating ?? 0).toFixed(1)}★)
                </Text>
                {reviewsSummary?.reviews?.map((r) => (
                  <View key={r.id} style={styles.reviewItem}>
                    <Text style={styles.reviewRating}>{r.rating} ★</Text>
                    {r.comment ? <Text style={styles.bodyText}>{r.comment}</Text> : null}
                  </View>
                ))}
                {session && (
                  <View style={styles.subBox}>
                    <View style={styles.gridRow}>
                      <TextInput
                        style={[styles.input, styles.w70]}
                        value={reviewRating}
                        onChangeText={setReviewRating}
                        placeholder="1-5"
                      />
                      <TextInput
                        style={[styles.input, styles.flex1]}
                        value={reviewComment}
                        onChangeText={setReviewComment}
                        placeholder="Tu comentario..."
                      />
                      <Pressable style={styles.secondaryBtn} onPress={handleCreateReview}>
                        <Text style={styles.secondaryBtnText}>Valorar</Text>
                      </Pressable>
                    </View>
                  </View>
                )}
              </View>
            )}

            {/* Historial reciente */}
            <View style={styles.historyBox}>
              <View style={styles.cardHeader}>
                <Text style={styles.sectionTitle}>Historial reciente</Text>
                <Pressable style={styles.smallBtn} onPress={() => loadHistoryOnly()}>
                  <Text style={styles.smallBtnText}>Actualizar</Text>
                </Pressable>
              </View>
              {historyTours.length === 0 ? (
                <Text style={styles.muted}>
                  Aún no has visitado ningún tour (se guarda en cookie o usuario).
                </Text>
              ) : (
                historyTours.map((t) => (
                  <View key={t.id} style={styles.historyItem}>
                    <Text style={styles.bodyText}>
                      • {t.name} ({t.price}€)
                      {t.authorUsername ? ` · @${t.authorUsername}` : ''}
                    </Text>
                    <Pressable onPress={() => openTourDetail(t.id)}>
                      <Text style={styles.linkText}>Abrir</Text>
                    </Pressable>
                  </View>
                ))
              )}
            </View>
          </View>
        )}

        {/* PUBLICAR */}
        {activeTab === 'Publicar' && (
          <View style={styles.section}>
            <Text style={styles.sectionTitle}>Publicar nuevo tour</Text>
            {!session && (
              <Text style={styles.muted}>Inicia sesión en Cuenta para publicar tours.</Text>
            )}
            <TextInput
              style={styles.input}
              value={tourName}
              onChangeText={setTourName}
              placeholder="Nombre del tour"
            />
            <TextInput
              style={[styles.input, styles.multiline]}
              value={tourDesc}
              onChangeText={setTourDesc}
              placeholder="Descripción"
              multiline
            />
            <View style={styles.gridRow}>
              <TextInput
                style={[styles.input, styles.flex1]}
                value={tourPrice}
                onChangeText={setTourPrice}
                placeholder="Precio"
              />
              <TextInput
                style={[styles.input, styles.flex1]}
                value={tourDuration}
                onChangeText={setTourDuration}
                placeholder="Duración (min)"
              />
              <TextInput
                style={[styles.input, styles.flex1]}
                value={tourCapacity}
                onChangeText={setTourCapacity}
                placeholder="Capacidad"
              />
            </View>

            <View style={styles.cardHeader}>
              <Text style={styles.label}>Lugar de encuentro en el mapa</Text>
              <Pressable
                style={styles.secondaryBtn}
                onPress={() => {
                  setTourLat(lat);
                  setTourLon(lon);
                  showSuccess('Coordenadas copiadas del Pin actual del mapa.');
                }}
              >
                <Text style={styles.secondaryBtnText}>
                  Usar coordenadas actuales del Pin del mapa
                </Text>
              </Pressable>
            </View>

            <InteractiveMap
              lat={tourLat}
              lon={tourLon}
              radiusMeters={0}
              tours={[]}
              onChangePin={(newLat, newLon) => {
                setTourLat(newLat);
                setTourLon(newLon);
              }}
              height={200}
            />

            <View style={styles.gridRow}>
              <TextInput
                style={[styles.input, styles.flex1]}
                value={tourLat}
                onChangeText={setTourLat}
                placeholder="Latitud"
              />
              <TextInput
                style={[styles.input, styles.flex1]}
                value={tourLon}
                onChangeText={setTourLon}
                placeholder="Longitud"
              />
            </View>
            <TextInput
              style={styles.input}
              value={tourCategories}
              onChangeText={setTourCategories}
              placeholder="Categorías separadas por coma (ej. cultura, Gastronomía)"
            />

            <View style={styles.subBox}>
              <Text style={styles.label}>
                Paradas de la ruta ({tourStops.length}/{MAX_STOPS}, opcional)
              </Text>
              {tourStops.map((stop, idx) => (
                <View key={idx} style={styles.gridRow}>
                  <Text style={[styles.bodyText, styles.flex1]}>
                    {idx + 1}. {stop.name}
                  </Text>
                  <Pressable style={styles.smallBtn} onPress={() => moveStop(idx, -1)}>
                    <Text style={styles.smallBtnText}>Subir</Text>
                  </Pressable>
                  <Pressable style={styles.smallBtn} onPress={() => moveStop(idx, 1)}>
                    <Text style={styles.smallBtnText}>Bajar</Text>
                  </Pressable>
                  <Pressable
                    style={styles.smallBtnDanger}
                    onPress={() => setTourStops((prev) => prev.filter((_, i) => i !== idx))}
                  >
                    <Text style={styles.smallBtnText}>Quitar</Text>
                  </Pressable>
                </View>
              ))}
              <InteractiveMap
                lat={stopLat}
                lon={stopLon}
                radiusMeters={0}
                tours={[]}
                onChangePin={(newLat, newLon) => {
                  setStopLat(newLat);
                  setStopLon(newLon);
                }}
                height={200}
              />
              <View style={styles.gridRow}>
                <TextInput
                  style={[styles.input, styles.flex1]}
                  value={stopLat}
                  onChangeText={setStopLat}
                  placeholder="Latitud de la parada"
                />
                <TextInput
                  style={[styles.input, styles.flex1]}
                  value={stopLon}
                  onChangeText={setStopLon}
                  placeholder="Longitud de la parada"
                />
              </View>
              <TextInput
                style={styles.input}
                value={stopName}
                onChangeText={setStopName}
                placeholder="Nombre de la parada"
                maxLength={150}
              />
              <TextInput
                style={styles.input}
                value={stopDesc}
                onChangeText={setStopDesc}
                placeholder="Descripción de la parada (opcional)"
                maxLength={1000}
              />
              <Pressable style={styles.secondaryBtn} onPress={handleAddStop}>
                <Text style={styles.secondaryBtnText}>Añadir parada</Text>
              </Pressable>
            </View>

            <Text style={styles.label}>Imágenes del tour</Text>
            <ImageDropBox
              token={token}
              imageUrls={tourImageUrls}
              onChangeUrls={setTourImageUrls}
              onError={showError}
              onInfo={showSuccess}
            />
            <View style={styles.gridRow}>
              <TextInput
                style={[styles.input, styles.flex1]}
                value={manualImageUrl}
                onChangeText={setManualImageUrl}
                placeholder="O añadir URL externa opcional (https://...)"
              />
              <Pressable style={styles.secondaryBtn} onPress={handleAddManualImageUrl}>
                <Text style={styles.secondaryBtnText}>Añadir URL</Text>
              </Pressable>
            </View>

            <View style={styles.switchRow}>
              <Text style={styles.bodyText}>Promocionar (solo COMPANY)</Text>
              <Switch value={tourPromoted} onValueChange={setTourPromoted} />
            </View>
            <Pressable style={styles.primaryBtn} onPress={handleCreateTour}>
              <Text style={styles.primaryBtnText}>Crear tour</Text>
            </Pressable>

            <View style={styles.cardHeader}>
              <Text style={styles.subTitle}>Mis tours publicados</Text>
              <Pressable style={styles.smallBtn} onPress={() => loadMyTours()}>
                <Text style={styles.smallBtnText}>Recargar</Text>
              </Pressable>
            </View>
            {myTours.length === 0 ? (
              <Text style={styles.muted}>No tienes tours publicados aún.</Text>
            ) : (
              myTours.map((t) => (
                <View key={t.id} style={styles.card}>
                  <Text style={styles.cardTitle}>
                    {t.name} {t.promoted ? '· [PROMOCIONADO]' : ''}
                  </Text>
                  <Text style={styles.meta}>
                    {t.price}€ · Cap. {t.capacity} · {t.categories?.join(', ') || 'sin categorías'}
                  </Text>
                </View>
              ))
            )}
          </View>
        )}

        {/* RESERVAS */}
        {activeTab === 'Reservas' && (
          <View style={styles.section}>
            <View style={styles.cardHeader}>
              <Text style={styles.sectionTitle}>Mis reservas</Text>
              <Pressable style={styles.smallBtn} onPress={() => loadMyBookings()}>
                <Text style={styles.smallBtnText}>Recargar</Text>
              </Pressable>
            </View>
            {!session ? (
              <Text style={styles.muted}>Inicia sesión en Cuenta para ver tus reservas.</Text>
            ) : myBookings.length === 0 ? (
              <Text style={styles.muted}>No tienes reservas registradas.</Text>
            ) : (
              myBookings.map((b) => (
                <View key={b.id} style={styles.card}>
                  <View style={styles.cardHeader}>
                    <Text style={styles.cardTitle}>Tour {b.tourId.slice(0, 8)}…</Text>
                    <Text
                      style={[
                        styles.statusBadge,
                        b.status === 'CANCELLED' ? styles.statusCancelled : styles.statusConfirmed,
                      ]}
                    >
                      {b.status}
                    </Text>
                  </View>
                  <Text style={styles.meta}>
                    Plazas: {b.seats} · Total: {b.totalPrice}€
                  </Text>
                  {b.status === 'CONFIRMED' && (
                    <Pressable
                      style={styles.smallBtnDanger}
                      onPress={() => handleCancelBooking(b.id)}
                    >
                      <Text style={styles.smallBtnText}>Cancelar</Text>
                    </Pressable>
                  )}
                </View>
              ))
            )}
          </View>
        )}

        {/* CUENTA */}
        {activeTab === 'Cuenta' && (
          <View style={styles.section}>
            <View style={styles.tabs}>
              <Pressable
                style={[styles.tab, authMode === 'login' && styles.tabActive]}
                onPress={() => setAuthMode('login')}
              >
                <Text style={[styles.tabText, authMode === 'login' && styles.tabTextActive]}>
                  Iniciar sesión
                </Text>
              </Pressable>
              <Pressable
                style={[styles.tab, authMode === 'register' && styles.tabActive]}
                onPress={() => setAuthMode('register')}
              >
                <Text style={[styles.tabText, authMode === 'register' && styles.tabTextActive]}>
                  Registro
                </Text>
              </Pressable>
            </View>

            {authMode === 'login' ? (
              <View style={styles.section}>
                <Text style={styles.label}>Usuario o correo electrónico</Text>
                <TextInput
                  style={styles.input}
                  value={loginIdentifier}
                  onChangeText={setLoginIdentifier}
                  placeholder="Usuario o correo electrónico"
                  autoCapitalize="none"
                />
                <TextInput
                  style={styles.input}
                  value={loginPassword}
                  onChangeText={setLoginPassword}
                  placeholder="Contraseña"
                  secureTextEntry
                />
                <Pressable style={styles.primaryBtn} onPress={handleLogin}>
                  <Text style={styles.primaryBtnText}>Entrar</Text>
                </Pressable>
              </View>
            ) : (
              <View style={styles.section}>
                <TextInput
                  style={styles.input}
                  value={regUsername}
                  onChangeText={setRegUsername}
                  placeholder="Usuario (ej. sebas_travel)"
                  autoCapitalize="none"
                />
                <View style={styles.gridRow}>
                  <TextInput
                    style={[styles.input, styles.flex1]}
                    value={regFirstName}
                    onChangeText={setRegFirstName}
                    placeholder="Nombre"
                  />
                  <TextInput
                    style={[styles.input, styles.flex1]}
                    value={regLastName}
                    onChangeText={setRegLastName}
                    placeholder="Primer apellido"
                  />
                </View>
                <TextInput
                  style={styles.input}
                  value={regSecondLastName}
                  onChangeText={setRegSecondLastName}
                  placeholder="Segundo apellido (opcional)"
                />
                <TextInput
                  style={styles.input}
                  value={regEmail}
                  onChangeText={setRegEmail}
                  placeholder="Correo electrónico"
                  autoCapitalize="none"
                />
                <TextInput
                  style={styles.input}
                  value={regPassword}
                  onChangeText={setRegPassword}
                  placeholder="Contraseña (8-128 caracteres)"
                  secureTextEntry
                />
                <View style={styles.gridRow}>
                  {['TRAVELER', 'COMPANY'].map((role) => (
                    <Pressable
                      key={role}
                      style={[styles.tab, regRole === role && styles.tabActive]}
                      onPress={() => setRegRole(role)}
                    >
                      <Text style={[styles.tabText, regRole === role && styles.tabTextActive]}>
                        {role}
                      </Text>
                    </Pressable>
                  ))}
                </View>
                {regRole === 'COMPANY' && (
                  <TextInput
                    style={styles.input}
                    value={regCompanyName}
                    onChangeText={setRegCompanyName}
                    placeholder="Nombre de la empresa"
                    maxLength={150}
                  />
                )}
                <Pressable style={styles.primaryBtn} onPress={handleRegister}>
                  <Text style={styles.primaryBtnText}>Crear cuenta</Text>
                </Pressable>
              </View>
            )}
          </View>
        )}
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  page: {
    flex: 1,
    backgroundColor: '#f8fafc',
  },
  container: {
    width: '100%',
    maxWidth: 760,
    alignSelf: 'center',
    padding: 16,
    paddingTop: 28,
    gap: 12,
  },
  header: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    flexWrap: 'wrap',
    gap: 8,
  },
  brand: {
    fontSize: 24,
    fontWeight: '700',
    color: '#0f172a',
  },
  subtitle: {
    fontSize: 12,
    color: '#64748b',
  },
  sessionBox: {
    alignItems: 'flex-end',
    gap: 6,
  },
  pill: {
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: 999,
  },
  pillAuth: {
    backgroundColor: '#dcfce7',
  },
  pillGuest: {
    backgroundColor: '#e2e8f0',
  },
  pillText: {
    fontSize: 12,
    fontWeight: '600',
    color: '#0f172a',
  },
  rowGap: {
    flexDirection: 'row',
    gap: 6,
  },
  tabs: {
    flexDirection: 'row',
    gap: 8,
    flexWrap: 'wrap',
  },
  tab: {
    paddingHorizontal: 14,
    paddingVertical: 8,
    borderRadius: 8,
    backgroundColor: '#e2e8f0',
  },
  tabActive: {
    backgroundColor: '#0f172a',
  },
  tabText: {
    fontSize: 13,
    fontWeight: '600',
    color: '#334155',
  },
  tabTextActive: {
    color: '#ffffff',
  },
  banner: {
    padding: 12,
    borderRadius: 8,
    borderWidth: 1,
  },
  bannerSuccess: {
    backgroundColor: '#f0fdf4',
    borderColor: '#86efac',
  },
  bannerError: {
    backgroundColor: '#fef2f2',
    borderColor: '#fca5a5',
  },
  bannerText: {
    fontSize: 13,
    fontWeight: '600',
    color: '#0f172a',
  },
  violationText: {
    fontSize: 12,
    color: '#991b1b',
    marginTop: 2,
  },
  section: {
    gap: 10,
  },
  sectionTitle: {
    fontSize: 17,
    fontWeight: '700',
    color: '#0f172a',
  },
  subTitle: {
    fontSize: 15,
    fontWeight: '700',
    color: '#0f172a',
    marginTop: 8,
  },
  gridRow: {
    flexDirection: 'row',
    gap: 8,
    alignItems: 'center',
  },
  metaRow: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    alignItems: 'center',
    gap: 6,
  },
  flex1: {
    flex: 1,
  },
  w70: {
    width: 70,
  },
  w90: {
    width: 90,
  },
  input: {
    backgroundColor: '#ffffff',
    borderWidth: 1,
    borderColor: '#cbd5e1',
    borderRadius: 8,
    paddingHorizontal: 10,
    paddingVertical: 8,
    fontSize: 14,
    color: '#0f172a',
  },
  multiline: {
    minHeight: 72,
    textAlignVertical: 'top',
  },
  primaryBtn: {
    backgroundColor: '#2563eb',
    paddingHorizontal: 14,
    paddingVertical: 10,
    borderRadius: 8,
    alignItems: 'center',
  },
  accentBtn: {
    backgroundColor: '#7c3aed',
    paddingHorizontal: 12,
    paddingVertical: 10,
    borderRadius: 8,
    alignItems: 'center',
  },
  primaryBtnText: {
    color: '#ffffff',
    fontWeight: '600',
    fontSize: 13,
  },
  secondaryBtn: {
    backgroundColor: '#e2e8f0',
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 8,
    alignItems: 'center',
    alignSelf: 'flex-start',
  },
  secondaryBtnText: {
    color: '#0f172a',
    fontWeight: '600',
    fontSize: 13,
  },
  smallBtn: {
    backgroundColor: '#334155',
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: 6,
    alignSelf: 'flex-start',
  },
  smallBtnDanger: {
    backgroundColor: '#dc2626',
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: 6,
    alignSelf: 'flex-start',
  },
  smallBtnText: {
    color: '#ffffff',
    fontSize: 12,
    fontWeight: '600',
  },
  chip: {
    backgroundColor: '#e2e8f0',
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: 999,
  },
  chipActive: {
    backgroundColor: '#2563eb',
  },
  chipText: {
    fontSize: 12,
    fontWeight: '600',
    color: '#334155',
  },
  chipTextActive: {
    color: '#ffffff',
  },
  authorBadge: {
    backgroundColor: '#f1f5f9',
    color: '#2563eb',
    fontSize: 12,
    fontWeight: '700',
    paddingHorizontal: 8,
    paddingVertical: 2,
    borderRadius: 999,
  },
  card: {
    backgroundColor: '#ffffff',
    borderRadius: 10,
    padding: 12,
    borderWidth: 1,
    borderColor: '#e2e8f0',
    gap: 6,
  },
  detailCard: {
    backgroundColor: '#ffffff',
    borderRadius: 10,
    padding: 14,
    borderWidth: 1,
    borderColor: '#94a3b8',
    gap: 8,
  },
  cardHeader: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    gap: 8,
    flexWrap: 'wrap',
  },
  cardTitle: {
    fontSize: 15,
    fontWeight: '700',
    color: '#0f172a',
  },
  detailTitle: {
    fontSize: 18,
    fontWeight: '700',
    color: '#0f172a',
    flex: 1,
  },
  closeText: {
    color: '#2563eb',
    fontWeight: '600',
    fontSize: 13,
  },
  badgePromoted: {
    alignSelf: 'flex-start',
    backgroundColor: '#fef3c7',
    color: '#92400e',
    fontSize: 10,
    fontWeight: '700',
    paddingHorizontal: 6,
    paddingVertical: 2,
    borderRadius: 4,
    marginBottom: 4,
  },
  thumb: {
    width: 64,
    height: 64,
    borderRadius: 8,
    backgroundColor: '#e2e8f0',
  },
  photoStrip: {
    flexDirection: 'row',
    marginVertical: 4,
  },
  detailPhoto: {
    width: 140,
    height: 96,
    borderRadius: 8,
    marginRight: 8,
    backgroundColor: '#e2e8f0',
  },
  tagRow: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: 6,
  },
  tag: {
    backgroundColor: '#eff6ff',
    color: '#1d4ed8',
    fontSize: 12,
    paddingHorizontal: 8,
    paddingVertical: 2,
    borderRadius: 999,
  },
  meta: {
    fontSize: 12,
    color: '#475569',
  },
  bodyText: {
    fontSize: 13,
    color: '#1e293b',
  },
  muted: {
    fontSize: 13,
    color: '#64748b',
  },
  label: {
    fontSize: 12,
    fontWeight: '600',
    color: '#334155',
  },
  subBox: {
    backgroundColor: '#f8fafc',
    padding: 10,
    borderRadius: 8,
    gap: 8,
  },
  idempotencyNote: {
    fontSize: 12,
    color: '#5b21b6',
    backgroundColor: '#f5f3ff',
    padding: 8,
    borderRadius: 6,
  },
  reviewItem: {
    paddingVertical: 6,
    borderBottomWidth: 1,
    borderBottomColor: '#f1f5f9',
  },
  reviewRating: {
    fontSize: 12,
    fontWeight: '700',
    color: '#d97706',
  },
  historyBox: {
    backgroundColor: '#ffffff',
    borderRadius: 10,
    padding: 12,
    borderWidth: 1,
    borderColor: '#e2e8f0',
    gap: 6,
    marginTop: 6,
  },
  historyItem: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  linkText: {
    color: '#2563eb',
    fontSize: 12,
    fontWeight: '600',
  },
  switchRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    paddingVertical: 4,
  },
  statusBadge: {
    fontSize: 11,
    fontWeight: '700',
    paddingHorizontal: 8,
    paddingVertical: 2,
    borderRadius: 999,
  },
  statusConfirmed: {
    backgroundColor: '#dcfce7',
    color: '#166534',
  },
  statusCancelled: {
    backgroundColor: '#fee2e2',
    color: '#991b1b',
  },
});
