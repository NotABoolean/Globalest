# Changelog

## 2026-12-28 — El aviso de la demo habla para todo el mundo

- **Archivos:** `DemoBanner.tsx` e `i18n/`
- **Antes:** decía «Backend real: Java 25 + PostGIS + Redis», lo primero que leía quien entraba.
- **Ahora:** «Es una demo: prueba lo que quieras, no se cobra nada», en los cinco idiomas. En el móvil sigue siendo «Modo demo».

## 2026-12-28 — Cancelar una salida, y 7 días de margen para quien ha reservado

- **Archivos:** `AuthorCancellationPolicy.java`, `CancelDepartureService.java`, `WithdrawTourService.java`, `V17__record_cancellations.sql`, `CancelDate.tsx`, `ForceMajeureForm.tsx`, `cancelText.ts`, `demoApi.ts`
- **Lo nuevo:** quien organiza puede cancelar una fecha sin retirar el tour entero: pulsa la fecha en su ficha.
- **La regla:** con gente apuntada, cancela hasta 7 días antes. Después, solo por causa mayor y diciendo el motivo. Vale también al retirar un tour. Si alguien está haciendo el tour, hay que esperar a que termine.
- **El viajero ve por qué** en «Mis reservas». La nota que escribe el autor no se le enseña: puede contener datos de salud. Tampoco se dice si el autor ha cerrado la cuenta.
- **Cerrar la cuenta** lo cancela todo al momento, también lo de esta semana.
- **Fallo corregido:** si dos autores con reservas cruzadas cerraban la cuenta a la vez, uno recibía un error 500. Ahora las cuentas se cierran de una en una.
- **API:** `DELETE /tours/{id}` pasa a ser `POST /tours/{id}/withdraw`. Una versión antigua de la app no podrá eliminar tours.
- **Demo:** sigue las mismas reglas y las salidas de ejemplo usan la hora de su lugar. Las que añadas tú, la de tu dispositivo. Quien ya la hubiera usado empieza de cero.
- **Lo que se paga:** la causa mayor no la comprueba nadie, y cerrar la cuenta se salta los 7 días. La app sigue sin avisar: quien reservó lo ve al abrir «Mis reservas».
- **Lo cancelado antes** de esta versión se queda sin motivo.

## 2026-12-27 — Las pruebas de carga miden lo que usa la app

- **Archivos:** `infra/load-tests/` (`smoke.js`, `load.js`, `stress.js` y `README.md`)
- **Qué pasaba:** los scripts medían `/tours/bbox`, `/nearby` y `/search`, que la app no llama. El mapa usa `/tours/map`, y no se medía.
- **Ahora:** `load.js` reparte el tráfico entre el mapa, la ficha con horarios y reseñas, `/places` y el login. `stress.js` mide `/tours/map`; con `TARGET_PATH` se puede medir otra ruta.
- **Fallos silenciosos:** sin `TEST_TOUR_ID` la ficha no se probaba; ahora se elige un tour solo. Y un `429` del limitador ya no cuenta como error.
- **README:** explica cómo arrancar el backend para medir. Con `dev.cmd all` el limitador sigue activo, y `spring-boot:run` recorta el compilador y se reinicia si alguien compila a la vez.
- **Medido:** el mapa aguanta 1.000 usuarios en un portátil, con unas 2.000 peticiones/s, p95 de 44 ms y ningún error. Son 68 tours: falta probar con miles.

## 2026-12-27 — Sin salidas duplicadas, copias con fotos y README al día

- **Archivos:** `V16__unique_tour_occurrences.sql`, `TourPostgresAdapter.java`, `DuplicateOccurrenceException.java`, `demoApi.ts`, `scripts/backup-db.sh`, `README.md`, `docs/despliegue-web.md`
- **Salidas:** un tour ya no puede tener dos el mismo día a la misma hora. La segunda responde 409 `DUPLICATE_OCCURRENCE`. Lo impide PostgreSQL, así que vale también para dos clics a la vez.
- **Si ya había repetidas:** la migración las une en la más antigua y conserva todas las reservas. Si juntas no caben, sube las plazas lo justo.
- **Lo que se paga:** quien tenga dos guías a la misma hora no puede crear dos salidas. Tiene que poner más plazas en una.
- **Copia de seguridad:** no llegaba a hacerse. El script abría `.env.prod` como si fuera de shell y fallaba. Ahora funciona, incluye las fotos y no deja archivos a medias.
- **README:** describe lo que hay. Fuera el módulo `chat/`, el feed y las empresas verificadas, que no existen.

## 2026-12-27 — Deslizar entre tours a pantalla completa ya no se queda sin respuesta

- **Archivos:** `MobileTourSheet.tsx`, `sheetSnap.ts`, `mobileSheet.test.js`
- **Qué pasaba:** en la web, si el tour tenía una sola foto, deslizar encima de ella no hacía nada. El carrusel de fotos se desactivaba con `scrollEnabled={false}`, y react-native-web añade entonces `touch-action: none`, que bloquea también el gesto vertical. En la demo eran 21 de 22 tours.
- **Ahora:** el carrusel se queda activo. Con una sola foto no hay nada que mover de lado.
- **Cabecera:** a pantalla completa, deslizarla hacia arriba pasa al siguiente tour. Hacia abajo sigue cerrando el panel.
- **Comprobado:** con toques simulados en Edge, en los 22 tours y en los dos sentidos. La rueda del ratón no sirve para probarlo: no le afecta `touch-action`.

## 2026-12-27 — Los tours a pantalla completa se adaptan a cada móvil

- **Archivos:** `MobileTourSheet.tsx`, `DemoBanner.tsx`, `reservas.tsx`, `cuenta.tsx`, `api.ts`
- **Más foto:** ahora llega hasta arriba y pasa por detrás de la cabecera. El texto se acorta en pantallas bajas y su fondo oscuro mide lo que él, así que se lee también en un móvil pequeño.
- **En horizontal:** el panel se dibujaba más alto que la pantalla y cortaba los botones y las tarjetas. Ya no.
- **Un tour por gesto:** en la web, un gesto rápido podía saltarse varios.
- **En 320 px:** «Cancelar reserva» se salía de su tarjeta y el menú del perfil quedaba cortado.
- **Fotos de la demo:** los pines y la lista descargaban fotos de 900 px; ahora, de 256.
- **Aviso de la demo:** en el móvil solo dice «Modo demo». El texto entero ya salía cortado y ocupaba dos líneas.
- **Página en blanco al publicar:** quien entraba en ese momento podía guardar una respuesta equivocada durante un año. Se quita la caché larga en `_headers`.
- **Límite conocido:** en horizontal, el panel de tours tapa los filtros del mapa hasta que se esconde.

## 2026-12-27 — La demo se publica con un comando

- **Archivos:** `frontend/scripts/publish-demo.js`, `frontend/package.json`, `docs/despliegue-web.md`
- **Qué hace:** `npm run demo:publish` compila la demo y la sube a https://globalest.pages.dev.
- **Por qué:** Cloudflare Pages no sube carpetas llamadas `node_modules`, y Expo deja ahí las fuentes. Siguiendo la guía anterior, la web salía sin tipografía ni iconos.
- **Lo que se paga:** la web no se actualiza sola. A cambio, no hay que guardar un token de Cloudflare en GitHub.

## 2026-12-27 — Spring Boot 4.1.4 y Bouncy Castle 1.87

- **Archivos:** `backend/pom.xml` y los documentos que citaban la versión
- **Por qué:** la auditoría señalaba avisos de seguridad en Spring Boot 4.1.2 y Bouncy Castle 1.80. Son versiones de mantenimiento: no ha hecho falta tocar código. Con Spring Boot suben también Spring Security, Tomcat, Hibernate y el driver de PostgreSQL.
- **Comprobado:** pasan las 412 pruebas. Una contraseña guardada con las versiones anteriores sigue valiendo con las nuevas, y al revés, así que se puede volver atrás.
- **Fuera de momento:** Spring Boot 4.2. Es un salto mayor que este y pide su propia revisión.

## 2026-12-27 — La demo, lista para enseñarla

- **Archivos:** `demoData.ts`, `demoApi.ts`, `DemoBanner.tsx`, `SeoHead.tsx`, `MobileTourSheet.tsx`
- **Más tours:** de 12 a 22. Barcelona pasa de 3 a 9 y se añaden Valencia y Granada.
- **Fotos que no eran del sitio:** Triana enseñaba la Puerta de Brandemburgo y el Eixample, la Gran Vía de Madrid. Se han cambiado seis.
- **Fechas:** se cuentan desde la primera visita. Quien volvía al cabo de dos semanas no encontraba ninguna; ahora la demo empieza de nuevo.
- **Buscadores:** en modo demo todas las páginas llevan `noindex`, porque los tours y las opiniones son inventados.
- **Idiomas:** el aviso y los errores de la demo se traducen. Los textos de los tours siguen en español.
- **Panel del móvil:** con el panel escondido sobraba un «·» delante de «5 tours». En pantalla completa, el dibujo de la ruta se veía debajo del precio.

## 2026-12-27 — Barra de seguridad de la contraseña y sitio para el correo

- **Archivos:** `passwordStrength.ts`, `PasswordField.tsx`, `cuenta.tsx`, `perfil.tsx`, `AccountMailer.java`, `NoAccountMailer.java`, `RegisterUserService.java`
- **La barra:** sale al crear la cuenta y al cambiar la contraseña. Cuenta la longitud y no si hay mayúsculas o símbolos, como pide el NIST (SP 800-63B-4). Las palabras muy usadas, las series y los datos de la cuenta casi no suman. Se llena a los 15 caracteres.
- **Qué frena:** el formulario no deja seguir con una contraseña corta o fácil de adivinar, y dice por qué. Es una ayuda para quien la elige: lo que manda sigue siendo el servidor, con su mínimo y su lista de prohibidas.
- **De paso:** al hacer visible la contraseña, el corrector del móvil o del navegador ya no la revisa ni la aprende.
- **Correo de confirmación:** el registro avisa a `AccountMailer` con la cuenta ya guardada. Hoy no envía nada. Para activarlo falta elegir proveedor, crear el enlace de un solo uso, guardar cuándo se confirmó y decidir qué no puede hacer una cuenta sin confirmar.
- **Límite conocido:** la barra no conoce el diccionario ni las contraseñas filtradas. Una librería como zxcvbn sabe más, pero pesa unos 400 KB ya comprimida.
- **El mínimo sube de 8 a 15**, lo que pide el NIST si la contraseña es la única protección. Solo afecta a las nuevas: con las de antes se sigue entrando. Con 15, la lista de prohibidas ya no coincidía con nada, así que ahora quita esas palabras y mira si queda algo: `passwordpassword` tampoco vale.
- **Lo que se paga:** registrarse en el móvil cuesta algo más. Habría que revisarlo si se añade un segundo factor o si la gente abandona el registro.

## 2026-12-27 — Italiano y alemán

- **Archivos:** `i18n/it.ts`, `i18n/de.ts`, `i18n/index.ts`, `components/ui.tsx` (`Dropdown`), `Settings.tsx`
- **Selector de idioma:** con cinco idiomas, los botones en fila no cabían bien en el móvil. Ahora hay un desplegable que abre la lista debajo y empuja el resto. No flota encima, así que funciona igual en el menú del ordenador y en el móvil.
- **Apariencia:** «Automático» pasa a llamarse «Sistema», que dice de dónde sale el color.
- **Límite conocido:** las dos traducciones están hechas con IA y falta que las lea alguien nativo.

## 2026-12-27 — Repaso de la demo, los avisos y el mapa

- **Archivos:** `demoApi.ts`, `toast.tsx`, `reservas.tsx`, `mapFrameAndBridge.test.js`, `toast.test.js`, `demoApi.test.js`
- **Demo:** cambiar el nombre de usuario no se guardaba. Ahora llega también a tus tours y opiniones, como con el backend.
- **Avisos:** un fallo que no era un `Error` salía como si todo hubiera ido bien. Ahora sale en rojo, dura 8 segundos y el lector de pantalla lo lee como alerta.
- **Mapa en la web:** un test comprueba que la aplicación solo escucha a su propio mapa y que este sigue sin acceso a la sesión.

## 2026-12-27 — El frontend pasa a TypeScript estricto

- **Archivos:** todo `frontend/src/` (de `.js` a `.ts` y `.tsx`), `tsconfig.json`, `package.json`, `.github/workflows/ci.yml`
- **Por qué:** Expo lo admite de serie, y el compilador avisa de fallos que antes solo se veían usando la aplicación. `npm run typecheck` se ejecuta también en CI. Un `.js` nuevo en `src/` hace fallar el lint, porque TypeScript no lo revisaría.
- **Fallos que salieron al migrar:** «Mis reservas» se rompía con una reserva antigua sin salida. Al cerrar sesión en una pestaña, otra podía seguir creyendo que estaba abierta. `Field` ignoraba el `onFocus` y el `onBlur` que recibía.
- **Lo que se paga:** los tipos de `api.ts` se escriben a mano a partir de los DTO de Java. Si un DTO cambia y nadie toca `api.ts`, el compilador no se entera.
- **Fuera de momento:** los tests y `functions/_middleware.js` siguen en JavaScript. Pasarlos pide otra dependencia y hoy no arregla nada.

## 2026-12-26 — Demo sin backend

- **Archivos:** `frontend/src/demo/`, `DemoBanner.tsx`, `api.ts`, `session.tsx`, `safeId.ts`, `docs/despliegue-web.md`
- **Por qué:** Para enseñar Globalest sin pagar un servidor. Con `EXPO_PUBLIC_DEMO_MODE=true` al compilar, `api.ts` responde con 22 tours de ejemplo y guarda los cambios en el navegador. Se puede reservar, cancelar, opinar y publicar.
- **De paso:** el filtro de identificadores de las direcciones solo aceptaba UUID, y ninguna ficha de la demo se abría. Ahora está en `safeId.ts` y admite letras, números, guiones y guiones bajos.
- **Lo que se paga:** `demoApi.ts` repite a mano las reglas del backend y puede quedarse atrás. Además, los datos de ejemplo viajan también en la web normal, unos 53 KB sin comprimir. Y un enlace mal escrito puede llegar al backend, que lo rechaza.

## 2026-12-26 — La foto ya no cambia de tamaño al subir el panel del móvil

- **Archivos:** `MobileTourSheet.js`, `sheetSnap.ts`, `TourCard.js`
- **Por qué:** Al arrastrar el panel se animaba su altura, y la foto se recortaba otra vez en cada fotograma. Ahora el panel mide siempre la pantalla entera y se desplaza: la foto solo se destapa. Al subir aparece desde el principio, donde antes había un panel vacío hasta soltar.
- **De paso:** el panel sigue la velocidad del dedo y se puede coger a medio camino. La pantalla completa se abre por la tarjeta elegida, también si está lejos en la lista.
- **Lo que se paga:** mientras se arrastra están dibujadas a la vez las tarjetas y las fotos grandes, y la primera foto grande empieza a descargarse aunque al final no se suba el panel.

## 2026-12-26 — Cambiar entre claro y oscuro sin destello

- **Archivos:** `frontend/src/theme.js`, `ThemeFade.js`, `Settings.js`, `_layout.js`, `restart.js`, `frontend/src/map/` y las piezas que metían colores dentro de un texto o un SVG
- **Por qué:** El destello era la aplicación entera volviendo a abrirse, mapa incluido, porque los colores se decidían una vez al arrancar. Ahora los estilos no cambian, cambia lo que significa cada color: en la web son variables CSS que pasan de un tema a otro en 300 ms, y en el iPhone colores dinámicos del sistema, con un velo breve del color del tema nuevo. El mapa recibe el tema por mensaje y no se recarga.
- **De paso:** en «Automático», la aplicación sigue al sistema aunque ya esté abierta.
- **Lo que se paga:** `colors.x` ya no es siempre un texto hexadecimal. Para bordes con sombra está `ring()`, para SVG `useSvgColors()` y para el mapa `palettes`.
- **Límite:** Android no tiene colores dinámicos equivalentes en React Native, así que allí se sigue reiniciando, con el velo por delante. El idioma ya no reinicia en ningún sitio: cambia debajo del mismo velo.

## 2026-12-26 — Eliminar la cuenta

- **Archivos:** `DeleteAccountService.java`, `DeleteAuthorToursService.java`, `UserToursPort.java`, `V15__allow_account_deletion.sql`, `UserController.java`, `frontend/src/app/perfil.js`, `Reviews.js`
- **Qué hace:** `POST /api/v1/users/me/delete`, con la contraseña. Borra la fila del usuario, sus reservas, sus fotos y su historial, y cierra sus sesiones. Sus reseñas se quedan como «Cuenta eliminada», para no cambiar la nota de los tours.
- **Sus tours:** se borran. Si otra persona los había reservado, la fila se queda oculta, sin autor, descripción, fotos ni paradas: el viajero solo ve qué reservó. Las reservas próximas se cancelan.
- **Lo que se paga:** la aplicación no envía avisos. Quien tenía una reserva solo lo sabe si abre «Reservas».
- **Descartado:** impedir el borrado mientras haya reservas futuras. Habría que revisarlo cuando existan avisos o pagos.

## 2026-12-26 — Margen de 10 segundos al renovar la sesión

- **Archivos:** `RedisRefreshTokenStore.java`, `RedisRefreshTokenStoreTest.java`, `AuthIntegrationTest.java`
- **Por qué:** Dos renovaciones a la vez con el mismo token cerraban la sesión, aunque fuera un accidente. Ahora, si el token se repite en los 10 segundos siguientes a gastarse, se rechaza con 401 pero la sesión sigue. Pasado ese margen se cierra entera, como antes.
- **Lo que se paga:** si un ladrón renueva primero y el dueño lo intenta dentro del margen, el robo no se detecta en ese momento y el ladrón conserva la sesión.
- **Descartado:** cerrar siempre la sesión (más estricto) y aceptar las dos peticiones (cubre también una respuesta perdida, pero un token robado serviría durante el margen).

## 2026-12-26 — Del globo al mapa

### Copias reducidas de las fotos
- **Archivos:** `PhotoSize.java`, `ImageSanitizer.java`, `TourMediaController.java`, `frontend/src/api.js`, `TourCard.js`, `Gallery.js`
- **Por qué:** Hasta ahora cada tarjeta descargaba la foto original, de hasta 5 MB. Al subirla se crean dos copias JPG, `mini` (256 px, cuadrada) y `media` (1200 px), que se piden con `?size=mini` o `?size=media`. Si no existe la copia, porque la foto es antigua o ya era pequeña, se sirve la original.

### Consulta ligera para los pines: `GET /api/v1/tours/map`
- **Archivos:** `TourPin.java`, `TourPins.java`, `TourMapResponseDto.java`, `FindToursByRegionService.java`, `TourPostgresAdapter.java`, `TourController.java`
- **Por qué:** `/bbox` devolvía tours enteros y hacía varias consultas. Esta trae solo lo que se dibuja, en una consulta, hasta 300 tours, y dice cuántos hay en total: si han llegado todos, la aplicación no vuelve a preguntar al mover el mapa. Con texto se filtra en Java sobre 200 tours como mucho, igual que en las demás búsquedas.

### MapLibre en lugar de Leaflet, y el mapa como pantalla de Explorar
- **Archivos:** `frontend/src/map/` (`mapPage.js`, `mapStyle.js`, `useMapTours.js`, `box.js`), `MapSearch.js`, `src/app/(tabs)/index.js`; se eliminan `leafletPage.js` y `SearchBar.js`
- **Por qué:** El globo se convierte en mapa al acercarse, y con el zoom aparecen más tours y más filtros. Se usa también en las rutas y en el editor, para no mantener dos librerías. Las teselas pasan de OpenStreetMap, que puede bloquear sin avisar, a OpenFreeMap, que permite uso comercial pero no garantiza el servicio.
- **Lo que se paga:** la librería pesa 277 KB en vez de 43, y el nivel de calles más detallado solo se descarga en las rutas.

### Granate, logo «La salida» e iconos nuevos
- **Archivos:** `frontend/src/theme.js`, `Logo.js`, `TourCard.js`, `NavBar.js`, `frontend/app.json`, `frontend/assets/`, `marca/`
- **Por qué:** El naranja pasa a granate (`#7B1126`) sobre blanco y negro, y solo en lo que importa: el punto del logo, los pines, las rutas y la acción principal. Es mucho más oscuro que el naranja, así que los números que iban en negro sobre el color de marca pasan a blanco. El logo se dibuja con trazos, sin descargar otra letra, y se deja de cargar la variante ExtraBold, que solo usaba el logo anterior.

### Cielo de estrellas y modo oscuro
- **Archivos:** `frontend/src/map/skyScript.js`, `mapPage.js`, `mapStyle.js`, `frontend/src/theme.js`, `app.json` y las pantallas que fijaban blanco o negro
- **Por qué:** El globo flotaba en un blanco vacío. Ahora detrás hay un cielo que se mueve al girarlo, con la Osa Mayor, Casiopea, Orión y la Cruz del Sur en su forma real; las demás estrellas son inventadas. Es de noche en los dos modos: unas estrellas negras sobre blanco parecían motas de polvo.
- **Modo oscuro:** sigue al móvil o al navegador. `colors.white` queda solo para lo que es blanco siempre; los fondos usan `page` y `surface`. En oscuro el granate sube de tono, porque `#7B1126` no se distingue sobre negro.
- **Límite conocido:** el modo se mira al abrir la aplicación. Si se cambia mientras está abierta, se nota al volver a abrirla.

### Pantalla de arranque y modo oscuro en Android
- **Archivos:** `frontend/package.json`, `app.json`, `src/app/_layout.js`, `assets/splash-icon.png`, `public/index.html`
- **Por qué:** Dos dependencias de Expo. `expo-splash-screen` pone el logo sobre el color del cielo (`#060607`) hasta que la letra está lista; antes había un hueco vacío. Es igual en claro y en oscuro porque lo primero que se ve después es el globo, y en los dos modos es de noche. `expo-system-ui` hace que Android siga el modo del móvil y pinta el fondo de detrás de las pantallas, que por defecto es blanco.
- **En la web:** Expo solo usa `src/app/+html.js` cuando exporta páginas estáticas, y aquí se exporta una sola (`"output": "single"`). El idioma y el fondo oscuro que declaraba no llegaban al navegador. Ahora el idioma sale de `web.lang` y el fondo, de `public/index.html`.
- **Límite conocido:** Expo Go enseña su propia pantalla de arranque. Esto se ve en una app compilada, y todavía no se ha compilado ninguna.

### Panel de tours sin botón del globo ni hueco inferior
- **Archivos:** `MobileTourSheet.js`, `sheetSnap.js`, `src/app/(tabs)/index.js`
- **Por qué:** El logo ya vuelve a la vista inicial, así que el botón del globo sobraba. El panel tenía una altura fija mayor que sus tarjetas; ahora se ajusta a su contenido, también con letra grande.

### Varias fotos por tour a pantalla completa
- **Archivos:** `MobileTourSheet.js`, `tourCache.js`
- **Por qué:** Si el tour tiene más de una foto, se pasan deslizando hacia la izquierda, con puntos que indican cuál se ve. `/tours/map` sigue trayendo solo la portada para no pesar más: el resto se pide a la ficha solo para el tour que se ve y sus vecinos.

### 20 tours de ejemplo en ciudades populares
- **Archivos:** `DevDataSeeder.java`
- **Por qué:** Faltaban ciudades muy buscadas, como Barcelona, Roma o Nueva York. Son datos de desarrollo: se cargan con `.\dev.cmd seed`, que no duplica los que ya existen.

### Eliminar un tour
- **Archivos:** `DeleteTourService.java`, `TourBookingsPort.java`, `CancelTourBookingsService.java`, `BookedTour.java`, `V14__add_tours_deleted_at.sql`, `frontend/src/tour/DeleteTour.js`, `reservas.js`
- **Por qué:** Su autor puede eliminarlo desde la ficha. Se cancelan las reservas próximas, sin el plazo de 24 horas: ese plazo protege al autor, y aquí es él quien se va. Las ya hechas se quedan en el historial del viajero.
- **Por dentro:** La fila no se borra, se marca con `deleted_at`, porque las reservas apuntan a ella y así el viajero ve qué tour era y que lo han retirado. Toda consulta nueva sobre `tours` escrita a mano tiene que llevar `deleted_at IS NULL`.
- **Reservar mientras se elimina:** la reserva toma `FOR SHARE` sobre el tour. O entra antes, y se cancela con las demás, o encuentra el tour retirado y recibe un 404.
- **Límite conocido:** la aplicación no avisa a los viajeros; lo ven al abrir Mis reservas. Las fotos del tour siguen en el disco.
- **De paso:** Explorar vuelve a pedir los tours al publicar o eliminar uno. Antes, un tour recién publicado no salía en el mapa hasta recargar.

### Globo claro
- **Archivos:** `frontend/src/theme.js`, `map/skyScript.js`, `map/mapPage.js`, `map/mapStyle.js`, `app.json`, `assets/splash-icon*.png`
- **Por qué:** En modo claro el globo seguía siendo de noche. Ahora el espacio es blanco y las estrellas negras, como en una carta estelar de papel: las cuatro constelaciones van unidas con una línea fina. Las estrellas más débiles no se dibujan, porque sobre blanco son puntos grises que parecen polvo. La pantalla de arranque también tiene versión clara, para que no haya un salto de negro a claro.

### Perfil, foto y ajustes
- **Archivos (backend):** `user/` (`UpdateProfileService`, `ChangePasswordService`, `ProfilePhotoService`, `UserController`), `V13__add_users_photo.sql`, módulo nuevo `media/`, `TourAuthor.java`, `ReviewAuthor.java`, `RedisRefreshTokenStore.java`
- **Archivos (frontend):** `components/Settings.js`, `Avatar.js`, `NavBar.js`, `src/app/ajustes.js`, `perfil.js`, `informacion.js`
- **Por qué:** Se puede poner foto, cambiar los datos y la contraseña, y elegir tema e idioma. En el ordenador sale todo al pulsar el botón del menú; en el móvil, en una pantalla con la misma lista.
- **Seguridad:** Cambiar el correo pide la contraseña, porque es la llave de la cuenta. Cambiar la contraseña cierra todas las sesiones. La foto se borra del disco al quitarla, y su nombre lo pone el servidor: si lo eligiera el cliente, alguien podría borrar la foto de otro.
- **Módulo `media`:** Guardar y limpiar fotos estaba dentro de `tour`. Como `tour` ya depende de `user`, usarlo desde `user` habría creado un ciclo entre módulos.
- **La foto es pública:** sale en las fichas y en las opiniones, que ahora llevan también el nombre de usuario. Antes eran anónimas.

### Tema e idioma a elegir
- **Archivos:** `frontend/src/prefs.js`, `restart.js`, `i18n/`, `theme.js`, `public/index.html` y todas las pantallas con texto
- **Por qué:** Español, catalán e inglés. Los textos se escriben en español dentro de `tr()` y ese texto es la clave de su traducción, así que el código se sigue leyendo igual. `i18n.test.js` falla si a un texto le falta traducción. No hace falta ninguna librería nueva.
- **Cómo se aplica:** El tema y el idioma se leen al arrancar, y al cambiarlos la aplicación se recarga. La alternativa era rehacer los estilos de todas las pantallas.
- **Límite conocido:** Los tours y las opiniones se quedan en el idioma en que se escribieron. En el iPhone, los permisos del sistema siguen saliendo en español.

## 2026-12-20 — Rama `perf/concurrency-and-k6-load-tests`

### Virtual Threads (Java 25) y ajuste de HikariCP / Tomcat
- **Archivos:** `backend/src/main/resources/application.properties`, `backend/src/test/resources/application.properties`
- **Por qué:** Activa `spring.threads.virtual.enabled=true` para que las peticiones HTTP concurrentes no bloqueen hilos del sistema operativo en I/O. Además, acota el pool HikariCP (`30` conexiones por defecto, configurable por `DB_POOL_MAX_SIZE`) para no saturar PostgreSQL/PostGIS y fija límites explícitos en Tomcat (`max-connections=10000`, `accept-count=1000`).

### Suite reproducible de pruebas de carga con Grafana k6
- **Archivos:** `infra/load-tests/README.md`, `infra/load-tests/smoke.js`, `infra/load-tests/load.js`, `infra/load-tests/stress.js`
- **Por qué:** Permite medir el techo real de una instancia (RPS sostenidos, `p95`/`p99`, tasa de errores y presión en HikariCP/JVM desde Grafana) con tres escenarios: smoke (5 VUs), carga mixta realista (hasta 100 VUs con login opcional) y estrés escalonado (50 → 200 → 500 → 1000 VUs).

## 2026-12-20 — Rama `security/frontend-hardening`

### WebView y puente de mensajes del mapa endurecidos
- **Archivos:** `frontend/src/map/MapFrame.js`, `frontend/src/map/MapFrame.web.js`, `frontend/src/map/leafletPage.js`
- **Por qué:** Limita `originWhitelist` del `WebView` móvil a `https://globalest.invalid`, permite cargar dentro solo la página base y valida `https:` más una lista blanca de dominios (`openstreetmap.org`, `routing.openstreetmap.de`) antes de llamar a `Linking.openURL`. Además, protege `JSON.parse` con `try/catch`, comprueba `Object.hasOwn(handlers, message.type)` y añade `rel="noopener noreferrer"` a los enlaces externos.

### Guardia HTTPS, prevención de path traversal y filtrado de imágenes en la API
- **Archivos:** `frontend/src/api.js`, `frontend/src/app/tour/[id].js`, `frontend/src/app/(tabs)/cuenta.js`, `frontend/src/__tests__/api.test.js`, `frontend/.gitignore`
- **Por qué:** En producción (`!IS_DEV`), falla cerrado si falta `EXPO_PUBLIC_API_URL` o no usa `https://`. Codifica todos los identificadores de ruta con `encodeURIComponent`, normaliza y valida `id`/`volver` en las pantallas de Expo Router, bloquea esquemas peligrosos (`javascript:`, `data:`, `http://` externo) en `imageUrl()` y añade `.env` a `frontend/.gitignore`.

### Cierre de sesión completo en web y rollback si falla `getMe()`
- **Archivos:** `frontend/src/session.js`
- **Por qué:** En web, `signOut()` llama ahora a `/api/v1/auth/logout` aunque falte el marcador de `localStorage` (para revocar siempre la cookie `HttpOnly`). Y en `signIn()`, si `getMe()` falla tras un login válido, se limpian los tokens en memoria y la cookie de sesión antes de propagar el error.

## 2026-12-20 — Rama `security/backend-session-media-hardening`

### Detección de reutilización de refresh tokens (revocación por familia)
- **Archivos:** `RefreshTokenStore.java`, `RedisRefreshTokenStore.java`, `RefreshTokenService.java`, `RedisRefreshTokenStoreTest.java`, `RefreshTokenServiceTest.java`
- **Por qué:** Si un atacante robaba y rotaba un refresh token, antes la sesión del atacante seguía viva hasta 7 días. Ahora cada inicio de sesión abre una familia (`familyId`), cada token consumido se marca como usado (`globalest:auth:refresh:used:<hash>`) y, si vuelve a presentarse, se revoca inmediatamente el token activo de toda esa familia.

### Almacenamiento hexagonal de imágenes, semáforo y streaming
- **Archivos:** `MediaStoragePort.java`, `LocalDiskMediaStorageAdapter.java`, `TourMediaController.java`, `TourMediaControllerTest.java`
- **Por qué:** Desacopla el disco local detrás de un puerto hexagonal (listo para añadir Cloudflare R2 / S3 / MinIO sin tocar el controlador). Además, limita a 4 las recodificaciones simultáneas con un semáforo (evita picos de RAM/OOM con imágenes de 12 MP) y sirve los archivos en streaming (`InputStreamResource`) en lugar de cargarlos enteros en memoria.

### Límites superiores de validación y bloqueo de auto-reseñas
- **Archivos:** `TourRequestDto.java`, `TourSearchFilter.java`, `SelfReviewNotAllowedException.java`, `ReviewRepository.java`, `ReviewPostgresAdapter.java`, `ReviewService.java`, `ProblemDetailExceptionHandler.java`, `ReviewServiceTest.java`
- **Por qué:** Añade cotas superiores a precio (`100.000`), duración (`43.200` min = 30 días) y capacidad (`10.000`), limita la longitud de `category` (`60`) y `author` (`80`), e impide que el autor de un tour se deje reseñas a sí mismo (`422 SELF_REVIEW_NOT_ALLOWED`).

## 2026-12-20 — Rama `security/infra-secrets-rate-limit`

### Secretos fail-closed, Redis con contraseña y puertos locales
- **Archivos:** `backend/src/main/resources/application.properties`, `backend/src/main/resources/application-dev.properties` (local, gitignored), `backend/src/test/resources/application.properties`, `docker-compose.yml`, `infra/observability/prometheus/prometheus.yml`, `.env.example`, `backend/pom.xml`
- **Por qué:** Antes `JWT_SECRET` y `METRICS_SCRAPE_TOKEN` tenían valores por defecto escritos en el código (si faltaban en producción, la app arrancaba con claves públicas del repositorio). Ahora fallan cerrados, el token de Prometheus se inyecta por archivo en tiempo de ejecución, Redis exige contraseña (`--requirepass`) con límite de memoria (`256mb`, `allkeys-lru`), PostgreSQL y Redis solo escuchan en `127.0.0.1` en local, Grafana exige `GRAFANA_ADMIN_PASSWORD` y `spring-boot-devtools` queda marcado como `<optional>true</optional>`.

### Rate limiting en Redis y endurecimiento HTTP
- **Archivos:** `RateLimitFilter.java`, `SecurityConfig.java`, `RateLimitFilterTest.java`, `ActuatorSecurityTest.java`
- **Por qué:** Protege los endpoints costosos o sensibles (`login`, `register`, `refresh`, `places` y subida de imágenes) con un contador atómico Lua en Redis y respuesta `429 ProblemDetail` + `Retry-After`. Además, Swagger/OpenAPI solo se expone en perfil `dev`, los orígenes CORS salen de configuración, se activa `server.forward-headers-strategy=framework` (para cookies `Secure` y HSTS detrás de proxy), se añaden `Referrer-Policy` y HSTS explícitos, y `writeProblemDetail` protege `URI.create()` frente a rutas malformadas.

## 2026-12-20 — Rama `feat/place-search`

### La búsqueda de lugares pasa por el backend
- **Archivos:** módulo `place` (`Place.java`, `FindPlaceService.java`, `NominatimPlaceProvider.java`, `PlaceController.java`), `SecurityConfig.java`, `frontend/src/api.js`. Se elimina `frontend/src/places.js`.
- **Por qué:** Antes el navegador de cada persona llamaba directamente a Nominatim. Ahora pregunta a `GET /api/v1/places?q=`, y Nominatim ya no ve quién busca. Cambiar de servicio es escribir otro adaptador.

### Memoria y turnos en Redis
- **Archivos:** `RedisPlaceCache.java`, `RedisPlaceSearchTurn.java`
- **Por qué:** Nominatim admite una petición por segundo entre todos los usuarios. Los lugares encontrados se recuerdan 30 días y los que no existen, uno. Lo nuevo espera su turno, como mucho 5 segundos; después se avisa de que pruebe más tarde.

### Nombre con el que nos identificamos
- **Archivos:** `application.properties`, `.env.example`
- **Por qué:** Nominatim exige que cada aplicación se identifique. Por defecto se envía un nombre genérico; antes de publicar hay que poner uno propio en `PLACES_USER_AGENT`.

## 2026-12-20 — Rama `feat/session-cookie`

### La web guarda el refresh token en una cookie HttpOnly
- **Archivos:** `RefreshTokenCookie.java`, `AuthController.java`, `AuthTokensResponseDto.java`, `SecurityConfig.java`, `frontend/src/api.js`, `frontend/src/session.js`, `frontend/src/tokenStore.web.js`
- **Por qué:** Antes el token se guardaba donde cualquier código de la página podía leerlo. Ahora solo lo manejan el navegador y el backend. La web se identifica con la cabecera `X-Globalest-Client: web`; sin ella la cookie no se acepta, lo que evita el ataque CSRF. Los móviles no cambian: envían el token en el JSON y lo guardan cifrado.

### La sesión de la web dura hasta 7 días y es la misma en todas las pestañas
- **Archivos:** `frontend/src/session.js`, `frontend/src/tokenStore.web.js`, `frontend/src/app/(tabs)/cuenta.js`
- **Por qué:** Ya no hay que entrar de nuevo al cerrar la pestaña. Salir en una pestaña cierra todas, y varias pueden renovar la sesión a la vez sin estorbarse. Si no hay conexión al salir, se avisa: la cookie solo la puede borrar el backend.

## 2026-12-20 — Rama `feat/booking-occurrences`

### Cada reserva es de una salida concreta
- **Archivos:** `V10__book_tour_occurrences.sql`, `Booking.java`, `Departure.java`, `TourBookingTarget.java`, `CreateBookingService.java`, `BookingPostgresAdapter.java`, `BookingResponseDto.java`, `CreateBookingRequestDto.java`
- **Por qué:** Antes se reservaba el tour sin fecha y sus plazas se gastaban para siempre. Ahora se envía `occurrenceId` en lugar de `tourId`, y las plazas se cuentan y se bloquean por salida. **La migración cancela las reservas anteriores**, porque no tienen fecha; siguen en el historial como canceladas.

### Cancelar hasta 24 horas antes
- **Archivos:** `Booking.java`, `BookingCancellationNotAllowedException.java`
- **Por qué:** Dar al autor un día para volver a vender la plaza. El plazo es igual para todos los tours y la API lo devuelve en `cancellableUntil`.

### Cada salida sabe en qué zona horaria está
- **Archivos:** `TourOccurrence.java`, `TimeZoneResolver.java`, `TimeshapeTimeZoneResolver.java`, `V11__fill_occurrence_time_zones.java`, `ManageTourOccurrencesService.java`, `pom.xml`
- **Por qué:** Las 10:00 de Kioto no son las de Madrid. La zona se deduce del lugar de encuentro con la librería Timeshape, sin llamar a ningún servicio. Se guarda en la salida, que es donde se usa. Ese mapa ocupa unos 200 MB de memoria, así que solo se carga al añadir una fecha. Ya no se pueden publicar salidas en el pasado.

### Elegir fecha al reservar
- **Archivos:** `frontend/src/tour/BookingPanel.js`, `frontend/src/tour/Dates.js`, `frontend/src/tour/departures.js`, `frontend/src/app/tour/[id].js`, `frontend/src/app/(tabs)/reservas.js`
- **Por qué:** La ficha enseña las plazas libres de cada salida y "Mis reservas" separa las próximas, las ya hechas y las canceladas.

## 2026-12-20 — Rama `test/frontend-logic`

### Pruebas automáticas de la lógica del frontend
- **Archivos:** `frontend/src/__tests__/`, `frontend/package.json`, `frontend/eslint.config.js`
- **Por qué:** Hasta ahora todo se comprobaba a mano. `npm test` revisa en unos segundos los precios, las fechas, la renovación del token y la clave que evita reservar dos veces. No cubren las pantallas.

### Clave de reserva fuera de la pantalla
- **Archivos:** `frontend/src/tour/bookingAttempt.js`, `frontend/src/tour/BookingPanel.js`
- **Por qué:** Poder probarla sola. Mientras pidas lo mismo la clave no cambia; al cambiar algo se crea otra. El comportamiento es el mismo que antes.

## 2026-12-20 — Rama `feat/frontend-redesign`

### Frontend nuevo para web, Android e iPhone
- **Archivos:** `frontend/src/app/` (una pantalla por archivo), `frontend/src/components/`, `frontend/src/theme.js`, `frontend/app.json`, `frontend/package.json`. Se eliminan `frontend/App.js` e `frontend/index.js`.
- **Por qué:** Tener un diseño limpio y fluido, con el buscador en la cabecera, tarjetas, mapa siempre a la vista y tarjeta de reserva fija, como en las webs de viajes. El archivo único de 1600 líneas pasa a pantallas pequeñas con Expo Router, que además da a cada tour su propia dirección (`/tour/<id>`). Los colores y tamaños están en un solo archivo, `theme.js`. El menú va arriba en pantallas anchas y abajo en el móvil.

### Un solo mapa para todas las plataformas
- **Archivos:** `frontend/src/map/`. Se eliminan `InteractiveMap.js` y `RouteMap.js`.
- **Por qué:** Antes el mapa solo funcionaba en el navegador. Ahora la misma página de Leaflet se muestra en un iframe en la web y en un WebView en el móvil, sin claves de pago. Va aislada del resto de la aplicación y escribe los nombres como texto, así que un nombre de tour con código dentro ya no se ejecuta.

### La ruta como protagonista
- **Archivos:** `frontend/src/components/RouteSketch.js`, `frontend/src/tour/RouteSection.js`, `frontend/src/publish/RouteEditor.js`, `frontend/src/walkingRoute.js`
- **Por qué:** Cada tarjeta dibuja la forma real de su ruta, y ese dibujo es la portada si no hay fotos. En la ficha, "Recorrer" lleva el mapa de parada en parada. Publicar se hace en tres pasos: ruta, descripción, y precio y fotos.

### Búsqueda por lugar y por zona del mapa
- **Archivos:** `frontend/src/places.js`, `frontend/src/app/(tabs)/index.js`
- **Por qué:** Se escribe una ciudad en lugar de latitud y longitud, o se mueve el mapa y se pulsa "Buscar en esta zona". Los lugares se buscan en Nominatim (OpenStreetMap), gratuito y limitado a una petición por segundo: recibe el texto escrito en "Dónde".

### Sesión, reservas y fotos más fiables
- **Archivos:** `frontend/src/api.js`, `frontend/src/session.js`, `frontend/src/tokenStore.js`, `frontend/src/tokenStore.web.js`, `frontend/src/photos.js`, `frontend/src/tour/BookingPanel.js`
- **Por qué:** El token caducado se renueva solo. La sesión aguanta al recargar: en el móvil se guarda cifrada y en la web dura hasta cerrar la pestaña. Pulsar dos veces "Reservar" hace una sola reserva. Las fotos se reducen y se giran antes de subirlas, de modo que las de 12 megapíxeles ya no se rechazan. El precio admite coma decimal. Se quitan los botones de demostración "Refrescar JWT" y "Simular doble clic".

### Revisión automática del código del frontend
- **Archivos:** `frontend/eslint.config.js`
- **Por qué:** `npx expo lint` avisa de errores antes de ejecutar la aplicación.

## 2026-12-19 — Rama `feat/route-map-ui`

### Mapa de ruta a pie con paradas numeradas (interfaz temporal)
- **Archivos:** `frontend/src/RouteMap.js`, `frontend/src/RouteEditor.js`, `frontend/src/walkingRoute.js`, `frontend/App.js`, `frontend/src/InteractiveMap.js`
- **Por qué:** Crear la ruta directamente sobre un único mapa, al estilo de Google Maps: clic para añadir una parada, arrastrar un número para moverla y arrastrar la línea para cambiar el camino, lo que inserta una parada nueva en ese tramo. Las paradas se numeran del 1 al X y la primera es el lugar de encuentro. El camino sigue calles reales y muestra distancia y tiempo a pie, también en la ficha del tour. La ruta se calcula en un servidor público de OSRM (FOSSGIS), válido solo para desarrollo: recibe las coordenadas de las paradas y admite una petición por segundo. Si falla, se dibujan líneas rectas. El backend no cambia.

### Avisos siempre visibles
- **Archivos:** `frontend/App.js`, `frontend/src/InteractiveMap.js`
- **Por qué:** El botón "Añadir parada" parecía no responder porque su aviso salía al principio de la página, fuera de la vista. Ahora los avisos quedan fijos arriba, se pueden cerrar y desaparecen al seguir trabajando. Se corrige además un error del mapa de Explorar al cambiar de pestaña muy rápido.

## 2026-12-19 — Rama `feat/tour-stops`

### Tours con varias paradas ordenadas (máximo 20)
- **Archivos:** `V9__create_tour_stops_table.sql`, `TourStop.java`, `Tour.java`, `TourSearchFilter.java`, `CreateTourCommand.java`, `CreateTourService.java`, `TourRequestDto.java`, `TourResponseDto.java`, `TourStopRequestDto.java`, `TourStopResponseDto.java`, `TourStopJpaEntity.java`, `SpringDataTourStopRepository.java`, `SpringDataTourRepository.java`, `TourPostgresAdapter.java`
- **Por qué:** Un tour puede pasar por varios lugares. Cada parada tiene nombre, descripción opcional, punto en el mapa y un número de orden del 1 al 20, que PostgreSQL hace cumplir (`chk_tour_stops_position` y `uk_tour_stops_tour_position`). `tours.location` sigue siendo el lugar de encuentro, así que los tours existentes no cambian. Las búsquedas por radio y por recuadro encuentran un tour por cualquiera de sus puntos, una sola vez y con la distancia del más cercano; el buscador de texto también mira los nombres de las paradas. El campo `stops` de la API es opcional.

### Formulario y ficha con paradas
- **Archivos:** `frontend/App.js`
- **Por qué:** Añadir, ordenar y quitar paradas al publicar un tour, y verlas numeradas en su ficha.

### Pruebas de las paradas
- **Archivos:** `TourTest.java`, `TourControllerTest.java`, `TourPostgresAdapterIntegrationTest.java`, `TourExtrasAndReviewsIntegrationTest.java`
- **Por qué:** Cubrir el orden, el límite de 20, los datos inválidos y las búsquedas con PostGIS real.

## 2026-12-19 — Rama `docs/simple-code-comments`

### Comentarios en lenguaje sencillo en backend y frontend
- **Archivos:** todas las clases de `backend/src/main/java/com/sebas/globalest` (módulos `user`, `tour`, `booking`, `review` y `shared`), `frontend/App.js`, `frontend/src/api.js`, `frontend/src/ImageDropBox.js`, `frontend/src/InteractiveMap.js`
- **Por qué:** Poder entender el proyecto leyendo el código: cada clase explica qué es, para qué sirve y, cuando aporta, cómo funciona por dentro; los pasos delicados (bloqueo de plazas, idempotencia, hash de contraseñas, saneado de imágenes, búsquedas PostGIS) llevan su propia explicación. Solo se añaden comentarios: no cambia ninguna instrucción. Las migraciones V1 a V7 no se comentan porque Flyway detecta cualquier cambio en las ya aplicadas.

## 2026-12-19 — Rama `feat/unique-company-name`

### Nombre de empresa obligatorio en las cuentas COMPANY
- **Archivos:** `V7__add_users_company_name.sql`, `User.java`, `RegisterUserCommand.java`, `RegisterUserService.java`, `RegisterUserRequestDto.java`, `UserResponseDto.java`, `UserJpaEntity.java`, `UserPersistenceMapper.java`, `UserTestDataBuilder.java`, `frontend/App.js`
- **Por qué:** Guardar el nombre comercial de cada empresa: es obligatorio para `COMPANY` y no se permite en `TRAVELER`, tanto en el dominio como en PostgreSQL.

### Nombre de empresa único, sin distinguir mayúsculas ni espacios
- **Archivos:** `V8__unique_users_company_name.sql`, `User.java`, `DuplicateCompanyNameException.java`, `DuplicateUserDataException.java`, `UserJpaEntity.java`, `UserPostgresAdapter.java`, `ProblemDetailExceptionHandler.java`
- **Por qué:** Impedir dos empresas con el mismo nombre. `User` quita caracteres invisibles y espacios sobrantes y pasa el nombre a minúsculas ("Llama" y "  LLAMA " se guardan como `llama`), y la restricción `uk_users_company_name` de PostgreSQL rechaza el repetido aunque lleguen dos registros a la vez (`409 DUPLICATE_COMPANY_NAME`). Las tildes sí distinguen nombres. Si ya hay empresas repetidas, la V8 falla a propósito para que una persona decida cuál conserva el nombre.

### Pruebas del nombre de empresa único
- **Archivos:** `UserTest.java`, `RegisterUserServiceTest.java`, `UserControllerTest.java`, `UserPersistenceMapperTest.java`, `UserRegistrationConcurrencyTest.java`, `BookingConcurrencyIntegrationTest.java`, `BookingPostgresAdapterIntegrationTest.java`, `TourExtrasAndReviewsIntegrationTest.java`, `TourIntegrationTest.java`, `TourPostgresAdapterIntegrationTest.java`
- **Por qué:** Cubrir las variantes de un mismo nombre, el error 409 y dos registros simultáneos, y dar un nombre de empresa distinto a cada cuenta de prueba, porque antes compartían "Test Company".

## 2026-12-17 — Rama `feat/private-grafana-observability`

### Métricas de Redis en Prometheus y Grafana (`redis_exporter`)
- **Archivos:** `docker-compose.yml`, `infra/observability/prometheus/prometheus.yml`, `infra/observability/grafana/dashboards/globalest-overview.json`
- **Por qué:** Incorporar `oliver006/redis_exporter` en la red interna de Docker (sin puertos expuestos al host) para monitorizar memoria RAM de Redis, clientes conectados, comandos/s, claves activas y hits/misses en el dashboard privado.

### Higiene del repositorio: fuera secretos locales y herramientas de desarrollo
- **Archivos:** `.gitignore`, `.env.example`, `docker-compose.yml`
- **Por qué:** Ignorar el seeder de datos de prueba (`DevDataSeeder`), su perfil `application-dev.properties`, el script local `scripts/dev.ps1` y `dev.cmd` para que nunca se publiquen; además, reemplazar la contraseña por defecto del admin de Grafana por un placeholder explícito en `.env.example` y `docker-compose.yml` para no versionar credenciales reales.

### Observabilidad privada con Spring Boot Actuator, Prometheus y Grafana (solo loopback)
- **Archivos:** `backend/pom.xml`, `backend/src/main/resources/application.properties`, `backend/src/main/java/com/sebas/globalest/shared/infrastructure/security/SecurityConfig.java`, `.env.example`, `docker-compose.yml`, `infra/observability/prometheus/prometheus.yml`, `infra/observability/grafana/provisioning/datasources/datasource.yml`, `infra/observability/grafana/provisioning/dashboards/dashboard.yml`, `infra/observability/grafana/dashboards/globalest-overview.json`, `backend/src/test/java/com/sebas/globalest/shared/infrastructure/security/ActuatorSecurityTest.java`
- **Por qué:** Exponer `/actuator/prometheus` con histogramas/percentiles HTTP (`p50`, `p95`, `p99`), métricas JVM/CPU/HikariCP protegidas mediante cadena `@Order(1)` y validación en tiempo constante (`MessageDigest.isEqual`) del `METRICS_SCRAPE_TOKEN`, junto con Prometheus y Grafana pre-aprovisionados escuchando exclusivamente en `127.0.0.1` sin acceso anónimo.

## 2026-12-17 — Rama `feat/login-search-media-map`

### UI de mapa interactivo (Leaflet/OSM), búsqueda global, login por usuario y drag-and-drop CDR
- **Archivos:** `frontend/src/api.js`, `frontend/src/InteractiveMap.js`, `frontend/src/ImageDropBox.js`, `frontend/App.js`
- **Por qué:** Permitir login con usuario o email, añadir mapa interactivo con pin arrastrable y círculo de radio dinámico + chips de distancia, conmutador entre búsqueda geográfica (`/nearby`) y mundial (`/search`) con operadores estilo Google y filtro por `@authorUsername`, además de subida local de imágenes mediante drag-and-drop al endpoint CDR (`/api/v1/media/tours`) y selector de coordenadas en el mapa al publicar tours.

### Subida segura de imágenes con CDR (Content Disarm & Reconstruction)
- **Archivos:** `application.properties`, `InvalidImageException.java`, `ProblemDetailExceptionHandler.java`, `SecurityConfig.java`, `ImageSanitizer.java`, `UploadedImageResponseDto.java`, `TourMediaController.java`, `ImageSanitizerTest.java`, `TourMediaControllerTest.java`
- **Por qué:** Validar imágenes reales por magic bytes (PNG, JPEG y WebP con TwelveMonkeys), frenar bombas de píxeles antes de decodificar (`<= 4096px`, `<= 12 MP`, `<= 5 MB`), reconstruir cada imagen píxel a píxel eliminando troyanos/políglotas y metadatos EXIF/XMP/GPS, almacenar con nombre UUIDv7 aleatorio y servir con cabeceras `X-Content-Type-Options: nosniff` y `Content-Security-Policy: default-src 'none'`.

### Búsqueda avanzada estilo Google, normalización segura y `authorUsername` en respuestas
- **Archivos:** `SearchTextNormalizer.java`, `TourSearchFilter.java`, `Tour.java`, `TourRepository.java`, `TourPostgresAdapter.java`, `FindToursByRegionUseCase.java`, `FindToursByRegionService.java`, `TourResponseDto.java`, `NearbyTourResponseDto.java`, `TourController.java`, `TourSearchFilterTest.java`, `TourControllerTest.java`
- **Por qué:** Normalizar categorías y textos sin tildes/mayúsculas rechazando caracteres de control inseguros, añadir parser sin regex vulnerable a ReDoS (`AND`, `"frase exacta"`, `-exclusión`, `@username`, `user:`, `cat:`, wildcard `*`), exponer `GET /api/v1/tours/search` y parámetros `?q=`/`?category=` en `/nearby` y `/bbox`, e incluir `authorUsername` cargado en batch (1 sola query) en los DTOs de tours.

### Login por username o email manteniendo timing guard y retrocompatibilidad
- **Archivos:** `LoginCommand.java`, `UserRepository.java`, `SpringDataUserRepository.java`, `UserPostgresAdapter.java`, `LoginService.java`, `LoginRequestDto.java`, `AuthTokensTest.java`, `LoginServiceTest.java`, `AuthControllerTest.java`, `AuthIntegrationTest.java`
- **Por qué:** Permitir iniciar sesión con `identifier` (nombre de usuario case-insensitive o correo electrónico) conservando compatibilidad con payloads previos mediante `@JsonAlias("email")`, validación de formato `@` y defensa anti-enumeración por tiempos con `dummyHash`.

## 2026-12-17 — Rama `feat/frontend-mvp-ui`

### Interfaz MVP funcional en React Native / Expo Web
- **Archivos:** `frontend/src/api.js`, `frontend/App.js`
- **Por qué:** Construir una UI ligera sin dependencias externas nuevas conectada a todos los endpoints del backend (`register`, `login`, `refresh`, `logout`, `/users/me`, búsqueda `/nearby`, detalle e historial por cookie `globalest_guest_id`, horarios, reseñas, creación de tours, reservas con `Idempotency-Key` y botón para simular doble clic concurrente).

## 2026-12-17 — Rama `refactor/ponytail-cleanup`

### Simplificación de arquitectura (Ponytail cleanup)
- **Archivos:** `pom.xml`, `V6__drop_users_remember_token.sql`, `CreateTourService.java`, `GetTourDetailService.java`, `PasswordHasher.java`, `Argon2PasswordHasher.java`, `LoginService.java`, `User.java`, `UserJpaEntity.java`, `UserPersistenceMapper.java`, `UserRepository.java`, `SpringDataUserRepository.java`, `UserPostgresAdapter.java`, `RegisterUserService.java`, `UserTestDataBuilder.java`, `UserControllerTest.java`, `UserPersistenceMapperTest.java`, `RegisterUserServiceTest.java`, `LoginServiceTest.java`, `Argon2PasswordHasherTest.java`, `CreateTourServiceTest.java`, `GetTourDetailServiceTest.java`, `TourRedisIntegrationTest.java`, `TourIntegrationTest.java` (eliminados `TourCachePort.java`, `TourRedisAdapter.java`, `CachedTourSnapshot.java`, `TourCreatedEvent.java`, `TourCacheCommitListener.java`, `TourRedisAdapterTest.java`)
- **Por qué:** Eliminar la caché Redis redundante de detalle de tours (conservando Redis para Refresh Tokens e historial ZSET), unificar `PasswordHasher` en un único método `matches`, retirar la columna/campo sin uso `remember_token` mediante migración V6, suprimir las consultas previas `existsByEmail`/`existsByUsername` en registro confiando en las restricciones únicas de PostgreSQL y quitar `hibernate-core` duplicado en `pom.xml`.

## 2026-12-17 — Rama `feat/deprecated-extras`

### Extras de Tours: categorías, imágenes, horarios, `GET /mine`, CORS y OpenAPI JWT
- **Archivos:** `V5__add_tour_extras_and_reviews.sql`, `OpenApiConfig.java`, `SecurityConfig.java`, `TourOccurrence.java`, `Tour.java`, `CreateTourCommand.java`, `TourRepository.java`, `FindToursByRegionUseCase.java`, `ManageTourOccurrencesUseCase.java`, `TourOccurrenceJpaEntity.java`, `SpringDataTourOccurrenceRepository.java`, `SpringDataTourRepository.java`, `TourPostgresAdapter.java`, `CachedTourSnapshot.java`, `CreateTourService.java`, `FindToursByRegionService.java`, `ManageTourOccurrencesService.java`, `TourRequestDto.java`, `TourResponseDto.java`, `CreateOccurrenceRequestDto.java`, `OccurrenceResponseDto.java`, `TourController.java`, `TourTest.java`, `TourControllerTest.java`
- **Por qué:** Añadir tablas SQL para categorías, imágenes, horarios (`tour_occurrences`) y reseñas (`reviews`), exponer `GET /api/v1/tours/mine`, filtrado opcional `?category=` en `/nearby` y `/bbox`, gestión de horarios por el autor, configuración CORS con credenciales para desarrollo Expo Web y esquema `bearerAuth` en Swagger UI / OpenAPI.

### Módulo de reseñas y tests E2E de extras de Tours
- **Archivos:** `DuplicateReviewException.java`, `Review.java`, `TourReviewsSummary.java`, `ReviewUseCase.java`, `ReviewRepository.java`, `ReviewService.java`, `ReviewJpaEntity.java`, `SpringDataReviewRepository.java`, `ReviewPostgresAdapter.java`, `CreateReviewRequestDto.java`, `ReviewResponseDto.java`, `TourReviewsResponseDto.java`, `ReviewController.java`, `ProblemDetailExceptionHandler.java`, `ReviewTest.java`, `TourExtrasAndReviewsIntegrationTest.java`
- **Por qué:** Permitir valorar tours (`1..5`) con una reseña única por `(tour_id, user_id)` (`409 DUPLICATE_REVIEW` en duplicado) y consultar su resumen agregado (`averageRating`, `totalReviews`, listado reciente), cubriendo la lógica de dominio y el flujo E2E completo de extras, horarios y reseñas.

## 2026-12-17 — Rama `feat/booking-module`

### Dominio puro y puertos de reservas
- **Archivos:** `Booking.java`, `BookingStatus.java`, `TourBookingTarget.java`, `BookingNotFoundException.java`, `InsufficientCapacityException.java`, `SelfBookingNotAllowedException.java`, `BookingCancellationNotAllowedException.java`, `CreateBookingCommand.java`, `CreateBookingUseCase.java`, `CancelBookingUseCase.java`, `GetMyBookingsUseCase.java`, `BookingRepository.java`, `BookingTest.java`
- **Por qué:** Modelar el agregado `Booking` desacoplado del dominio `tour` mediante `TourBookingTarget`, aplicando en dominio el cálculo de precio total, el bloqueo de auto-reservas, el límite de plazas disponibles y la cancelación idempotente solo por el titular.

### Migración Flyway V4, persistencia FOR UPDATE e idempotencia anti-doble clic
- **Archivos:** `IdempotencyConflictException.java`, `Booking.java`, `CreateBookingCommand.java`, `BookingRepository.java`, `V4__create_bookings_table.sql`, `BookingJpaEntity.java`, `BookingPersistenceMapper.java`, `SpringDataBookingRepository.java`, `BookingPostgresAdapter.java`, `BookingTest.java`, `BookingPersistenceMapperTest.java`, `BookingPostgresAdapterIntegrationTest.java`
- **Por qué:** Crear la tabla `bookings` con FK a `tours`/`users`, bloqueo pesimista `SELECT ... FOR UPDATE` sobre `tours` para evitar overbooking y el índice único parcial `uk_bookings_user_idempotency` sobre `(user_id, idempotency_key)` para garantizar que un doble clic rápido nunca duplique una reserva.

### Casos de uso de reservas, API REST con Idempotency-Key y errores RFC 9457
- **Archivos:** `CreateBookingService.java`, `CancelBookingService.java`, `GetMyBookingsService.java`, `CreateBookingRequestDto.java`, `BookingResponseDto.java`, `BookingController.java`, `ProblemDetailExceptionHandler.java`, `BookingServicesTest.java`, `BookingControllerTest.java`
- **Por qué:** Exponer `POST /api/v1/bookings` (con soporte de cabecera `Idempotency-Key` que devuelve la reserva existente en doble clic y `409 IDEMPOTENCY_CONFLICT` si se reutiliza con otros datos), `GET /api/v1/bookings/me` y `POST /api/v1/bookings/{id}/cancel`, junto con el mapeo RFC 9457 de errores de capacidad, auto-reserva y cancelación.

### Tests E2E de concurrencia anti-overbooking y doble clic idempotente
- **Archivos:** `BookingConcurrencyIntegrationTest.java`
- **Por qué:** Verificar de extremo a extremo contra PostgreSQL/PostGIS real que un doble clic simultáneo con la misma `Idempotency-Key` devuelve una única reserva sin duplicar plazas, que 5 peticiones concurrentes sobre un tour de 5 plazas jamás producen overbooking (`2 x 201`, `3 x 409`), que la cancelación libera cupo y que la auto-reserva devuelve `422`.

## 2026-12-17 — Rama `feat/tour-module`

### Comentarios de flujo de datos en el backend y frontend
- **Archivos:** 41 archivos en `shared/`, `user/`, `tour/` y `frontend/App.js`
- **Por qué:** Documentar en cada función relevante de qué clases se nutre y qué tipo de dato envía hacia su consumidor, sin modificar ninguna línea de código ejecutable.

### Dominio puro de Tours, reglas de promoción y puertos geoespaciales/historial
- **Archivos:** `Tour.java`, `AuthorRole.java`, `GeoRadiusQuery.java`, `GeoBoundingBox.java`, `TourWithDistance.java`, `ViewerId.java`, `TourNotFoundException.java`, `TourPromotionNotAllowedException.java`, `CreateTourCommand.java`, `CreateTourUseCase.java`, `FindToursByRegionUseCase.java`, `GetTourDetailUseCase.java`, `GetTourHistoryUseCase.java`, `TourRepository.java`, `TourCachePort.java`, `TourHistoryPort.java`, `HexagonalArchitectureTest.java`, `TourTest.java`, `GeoQueryModelsTest.java`
- **Por qué:** Unificar los identificadores de `Tour` a `UUID` (`UuidV7`), modelar la regla estilo Wikiloc/empresas (tanto `TRAVELER` como `COMPANY` pueden publicar tours con precio y capacidad, pero solo `COMPANY` puede marcar `promoted = true`), definir modelos puros para búsquedas por radio/Bounding Box e identidad sellada de visitante (`ViewerId` autenticado o invitado), convertir los puertos a interfaces reales y prohibir JTS en `domain` vía ArchUnit.

### Migración PostGIS V3 y adaptador de persistencia geoespacial
- **Archivos:** `V3__create_tours_table.sql`, `TourJpaEntity.java`, `TourPersistenceMapper.java`, `SpringDataTourRepository.java`, `TourPostgresAdapter.java`, `TourPersistenceMapperTest.java`, `TourPostgresAdapterIntegrationTest.java`
- **Por qué:** Crear la tabla `tours` con integridad referencial a `users(id)`, restricciones `CHECK` en BD (incluyendo que solo `COMPANY` pueda tener `promoted = true`) y doble índice GiST (`geometry` para Bounding Box con `ST_MakeEnvelope`/`ST_Intersects` y `geography` para búsqueda esferoidal exacta en metros con `ST_DWithin`/`ST_Distance`, priorizando tours promocionados).

### Adaptadores Redis de caché de Tours e historial ZSET (usuarios e invitados)
- **Archivos:** `application.properties`, `CachedTourSnapshot.java`, `TourRedisAdapter.java`, `RedisTourHistoryAdapter.java`, `TourRedisAdapterTest.java`, `RedisTourHistoryAdapterTest.java`, `TourRedisIntegrationTest.java`
- **Por qué:** Implementar caché *cache-aside* JSON (Jackson 3) con TTL + jitter anti-stampede y fallback resiliente en lectura (`TourRedisAdapter`), además del historial de tours visitados mediante Sorted Sets (`ZSET`) en Redis diferenciando usuarios autenticados (90 días) y perfiles invitados por cookie (30 días), deduplicado por recencia y acotado a los últimos 50 tours.

### Casos de uso de creación, detalle cache-aside, búsqueda espacial e historial
- **Archivos:** `TourCreatedEvent.java`, `TourCacheCommitListener.java`, `CreateTourService.java`, `GetTourDetailService.java`, `FindToursByRegionService.java`, `GetTourHistoryService.java`, `CreateTourServiceTest.java`, `GetTourDetailServiceTest.java`, `FindToursByRegionServiceTest.java`, `GetTourHistoryServiceTest.java` (eliminado stub vacío `TourBeanConfig.java`)
- **Por qué:** Orquestar la creación de tours poblando Redis únicamente tras el commit SQL (`AFTER_COMMIT`), la lectura *cache-aside* que registra visitas para usuarios e invitados, las búsquedas espaciales con límites acotados (`1..100`) y la recuperación del historial en una sola consulta `IN` por lotes (evitando N+1 y preservando el orden de recencia).

### Endpoints REST de Tours, perfil invitado por cookie HttpOnly y tests E2E PostGIS + Redis
- **Archivos:** `TourRequestDto.java`, `TourResponseDto.java`, `NearbyTourResponseDto.java`, `GuestViewerSupport.java`, `TourController.java`, `SecurityConfig.java`, `ProblemDetailExceptionHandler.java`, `TourControllerTest.java`, `TourIntegrationTest.java`
- **Por qué:** Exponer la API REST de creación autenticada (`POST /api/v1/tours`), exploración pública geoespacial (`/nearby`, `/bbox`), detalle (`/{id}`) e historial (`/history`) creando automáticamente un perfil de invitado en segundo plano mediante cookie `HttpOnly` (`globalest_guest_id`), unificar errores RFC 9457 (`403 TOUR_PROMOTION_NOT_ALLOWED`, `404 TOUR_NOT_FOUND`) y validar todo el flujo E2E contra PostGIS y Redis reales.

## 2026-12-17 — Rama `feat/user-auth-jwt`

### Modelos de dominio y puertos de autenticación (JWT + Refresh Token)
- **Archivos:** `IssuedToken.java`, `AuthTokens.java`, `InvalidCredentialsException.java`, `InvalidRefreshTokenException.java`, `LoginCommand.java`, `LoginUseCase.java`, `RefreshTokenUseCase.java`, `LogoutUseCase.java`, `GetUserProfileUseCase.java`, `AccessTokenIssuer.java`, `RefreshTokenStore.java`, `PasswordHasher.java`, `Argon2PasswordHasher.java`, `UserRepository.java`, `SpringDataUserRepository.java`, `UserPostgresAdapter.java`, `AuthTokensTest.java`, `Argon2PasswordHasherTest.java`
- **Por qué:** Definir el contrato puro de dominio para login por email, emisión de Access Token JWT, almacenamiento/rotación/revocación de Refresh Tokens y consulta de perfil autenticado, ocultando secretos en `toString()` y manteniendo cero acoplamiento a frameworks en `domain`.

### Adaptadores Nimbus JWT (HS256) y almacén Redis de Refresh Tokens
- **Archivos:** `pom.xml`, `.env.example`, `application.properties`, `JwtProperties.java`, `JwtCodecConfig.java`, `NimbusAccessTokenIssuer.java`, `RedisRefreshTokenStore.java`, `NimbusAccessTokenIssuerTest.java`, `RedisRefreshTokenStoreTest.java`
- **Por qué:** Incorporar el soporte oficial de Spring Security OAuth2 Resource Server (Nimbus JOSE+JWT) para firmar y validar Access Tokens HS256 con clave de >= 256 bits, e implementar el almacén de Refresh Tokens en Redis guardando únicamente el digest SHA-256 con TTL y consumo atómico (`GETDEL`) para rotación segura de un solo uso.

### Casos de uso de login, rotación de refresh token, logout y perfil
- **Archivos:** `LoginService.java`, `RefreshTokenService.java`, `LogoutService.java`, `GetUserProfileService.java`, `LoginServiceTest.java`, `RefreshTokenServiceTest.java`, `LogoutServiceTest.java`, `GetUserProfileServiceTest.java`
- **Por qué:** Implementar login por email con mitigación de ataques de timing (hash Argon2id señuelo cuando el correo no existe) y límite DoS de longitud, rotación de un solo uso de Refresh Tokens, revocación idempotente en logout (sin ocupar conexión SQL) y consulta de perfil autenticado con `@Transactional(readOnly = true)`.

### Endpoints REST de autenticación, filtro OAuth2 Resource Server JWT y errores RFC 9457
- **Archivos:** `LoginRequestDto.java`, `RefreshTokenRequestDto.java`, `AuthTokensResponseDto.java`, `AuthController.java`, `UserController.java`, `SecurityConfig.java`, `ProblemDetailExceptionHandler.java`, `AuthControllerTest.java`, `UserControllerTest.java`
- **Por qué:** Exponer `/api/v1/auth/login`, `/refresh`, `/logout` y `GET /api/v1/users/me`, activar validación stateless de Bearer JWT en Spring Security mapeando el claim `role` a `ROLE_*`, y unificar respuestas RFC 9457 para `401` (`INVALID_CREDENTIALS`, `INVALID_REFRESH_TOKEN`, `UNAUTHORIZED`) y `503` fail-closed si Redis cae sin filtrar IPs internas.

### Integración Testcontainers (PostGIS + Redis) y tests anti-replay concurrentes
- **Archivos:** `TestcontainersConfiguration.java`, `AuthIntegrationTest.java`
- **Por qué:** Incorporar contenedor efímero `redis:7-alpine` en Testcontainers y verificar de extremo a extremo el ciclo completo (`register -> login -> /me -> refresh -> logout`), el almacenamiento exclusivo en SHA-256 en Redis, la resistencia a replay concurrente con hilos virtuales (`200`/`401`) y la respuesta idéntica anti-enumeración en fallos de login.

## 2026-12-17 — Rama `feat/user-registration`

### Dominio y puertos de usuario
- **Archivos:** `Password.java`, `PasswordHash.java`, `User.java`, `DuplicateEmailException.java`, `DuplicateUsernameException.java`, `RegisterUserCommand.java`, `RegisterUserUseCase.java`, `PasswordHasher.java`, `UserTestDataBuilder.java`, `UserTest.java`, `PasswordTest.java`
- **Por qué:** Separar la contraseña en claro (`Password`, siguiendo NIST SP 800-63B-4) del hash persistido (`PasswordHash`) para evitar filtraciones por tipos, corregir `equals`/`hashCode` en `User` basándolo en su `id`, abrir los constructores de las excepciones de duplicado y definir los puertos de entrada (`RegisterUserUseCase`) y salida (`PasswordHasher`) manteniendo el dominio 100% puro.

### Migración Flyway y persistencia JPA de usuario
- **Archivos:** `V2__create_users_table.sql`, `application.properties`, `UserJpaEntity.java`, `SpringDataUserRepository.java`, `UserPersistenceMapper.java`, `UserPostgresAdapter.java`, `UserPersistenceMapperTest.java`
- **Por qué:** Crear la tabla `users` con restricciones únicas nombradas (`uk_users_email`, `uk_users_username`) y columna `version` para bloqueo optimista y detección de entidades nuevas con `UuidV7`. El adaptador `UserPostgresAdapter` usa `saveAndFlush` para traducir colisiones de unicidad concurrentes directamente a excepciones de dominio (`DuplicateEmailException` / `DuplicateUsernameException`).

### Caso de uso de registro y hashing Argon2id
- **Archivos:** `pom.xml`, `ClockConfig.java`, `RegisterUserService.java`, `Argon2PasswordHasher.java`, `RegisterUserServiceTest.java`, `Argon2PasswordHasherTest.java`
- **Por qué:** Implementar la lógica de registro transaccional (`RegisterUserService`) con validación temprana de duplicados y reloj UTC inyectable (`Clock`) para tests deterministas, y conectar el puerto `PasswordHasher` con `Argon2PasswordEncoder` (Argon2id vía BouncyCastle) siguiendo las recomendaciones modernas de OWASP/NIST.

### Adaptador web REST, errores RFC 9457 y seguridad inicial
- **Archivos:** `pom.xml`, `application.properties`, `RegisterUserRequestDto.java`, `UserResponseDto.java`, `UserController.java`, `ProblemDetailExceptionHandler.java`, `SecurityConfig.java`, `UserControllerTest.java`
- **Por qué:** Exponer el endpoint `POST /api/v1/users/register` con validación en frontera (DTOs sin exponer `passwordHash`), estandarizar todos los errores HTTP con RFC 9457 (`ProblemDetail`, incluyendo `409 Conflict` para duplicados con pattern matching sobre la jerarquía sellada) y configurar Spring Security en modo stateless con respuestas Problem Details en filtros (`401`/`403`).

### Suite de tests de errores, concurrencia e integración PostGIS
- **Archivos:** `UserControllerTest.java`, `UserRegistrationConcurrencyTest.java`
- **Por qué:** Reforzar la validación del contrato de errores RFC 9457 (JSON malformado, enum inválido, 405, 403, 500 sin fugas de información interna) y verificar de extremo a extremo contra PostgreSQL/PostGIS real (Testcontainers) la concurrencia por email y username duplicados (`201`/`409`), la persistencia del hash Argon2id y el versionado optimista.
