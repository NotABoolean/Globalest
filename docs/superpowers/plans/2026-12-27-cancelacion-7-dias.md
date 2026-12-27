# Cancelación con 7 días — Plan de la primera entrega

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** que un autor pueda cancelar una salida, que cancelar o retirar un tour respete los 7 días salvo causa mayor, y que quede escrito quién canceló, cuándo y por qué.

**Architecture:** la regla vive en el dominio de `tour`, en Java puro. Los servicios bloquean la salida, comprueban la regla y piden a `booking` que cancele las reservas de esas salidas, todo en una transacción. Cerrar la cuenta usa el mismo camino sin mirar el plazo.

**Tech Stack:** Java 25, Spring Boot 4.1.4, PostgreSQL 15 + Flyway, Testcontainers; Expo 58 y React Native en TypeScript, Jest.

**Spec:** [`docs/superpowers/specs/2026-12-27-cancelaciones-cierre-y-bloqueo-design.md`](../specs/2026-12-27-cancelaciones-cierre-y-bloqueo-design.md), solo la entrega 1.

## Mapa

```mermaid
flowchart LR
    T1[1. La regla] --> T3[3. Cancelar una salida]
    T2[2. Las reservas guardan el porqué] --> T3
    T3 --> T4[4. Retirar tour y cerrar cuenta]
    T4 --> T5[5. API y demo]
    T5 --> T6[6. Pantallas]
    T6 --> T7[7. Comprobar y documentar]
```

## Diferencias con el diseño

Al bajar al código sobran tres cosas. Sebastián las aprueba o las devuelve al revisar este plan.

1. **Sin columna `cancelled_by`.** El motivo ya lo dice: `TRAVELER_CANCELLED` es del viajero y los demás, del autor. Dos datos iguales pueden contradecirse.
2. **Las salidas canceladas dejan de salir en la lista**, en vez de llegar con `cancelled: true`. Así ninguna pantalla puede ofrecerlas por olvido. Cancelar dos veces responde 404, como retirar dos veces un tour, y no hace falta `OCCURRENCE_ALREADY_CANCELLED`. El viajero la sigue viendo en «Mis reservas».
3. **El error 409 no lleva `bookedSeats` ni `availableFrom`.** Ninguna pantalla los usaría: la app ya tiene las fechas y las plazas.

## Global Constraints

- El límite son 168 horas exactas antes de la salida, con el reloj del servidor. Justo 168 horas antes todavía se puede.
- Solo cuentan las salidas con plazas reservadas. Sin reservas se cancela siempre, si no ha empezado.
- Categorías: `WEATHER`, `SAFETY`, `AUTHORITY`, `PERSONAL`, `OTHER`. Con `OTHER`, la nota es obligatoria. Máximo 500 caracteres.
- La nota es interna: no sale en ninguna respuesta ni en los logs. El viajero solo ve la categoría.
- El JSON no distingue si el tour se retiró o si el autor cerró la cuenta: los dos salen como `TOUR_UNAVAILABLE`.
- La app no habla de devoluciones ni promete avisos. Hasta la entrega 2 se mantiene «La app no avisa a esas personas».
- `domain` sin Spring ni JPA. `tour` no puede depender de `booking`: hay un test de ArchUnit.
- Todo texto nuevo del frontend va como literal dentro de `tr()` y en `ca.ts`, `en.ts`, `it.ts` y `de.ts`. Solo `.ts` y `.tsx` en `src/`.
- No se modifica ninguna migración ya creada. Esta entrega usa la `V17`.
- Comentarios con el estilo del proyecto: «Qué es», «Para qué sirve», «Por dentro».

## Review Focus

1. **Alguien reserva justo mientras el autor cancela la salida:** nunca queda una reserva confirmada (tarea 3).
2. **El viajero cancela a la vez que el autor retira el tour:** el tour se retira igualmente (tarea 4).
3. **El autor cancela y vuelve a crear la misma fecha y hora:** funciona; el índice único ignora las canceladas (tarea 3).
4. **El cambio de hora cae dentro de los 7 días:** el límite son 168 horas reales, no «el mismo día de la semana pasada» (tarea 1).
5. **Alguien reserva mientras el autor tiene abierta la pantalla de cancelar:** el servidor responde 409 y la pantalla pide el motivo, sin perder lo escrito (tarea 6).

## Antes de empezar

- [ ] Crear la rama `feat/cancelacion-7-dias` desde el commit actual. El PR de la rama de ahora ya está fusionado.
- [ ] Docker en marcha. Los commits se quedan en local: no se sube nada.

Pruebas de backend, desde `backend/`: `./mvnw test -B -Dtest=NombreDelTest`. De frontend, desde `frontend/`: `npx jest nombre`.

---

### Task 1: La regla de los 7 días

**Files** (base `backend/src/main/java/com/sebas/globalest/tour/domain/`):
- Create: `model/CancellationCategory.java`, `model/CancellationReason.java`, `model/ForceMajeure.java`, `model/AuthorCancellationPolicy.java`
- Create: `exception/ForceMajeureRequiredException.java`, `exception/DepartureInProgressException.java`
- Modify: `model/TourOccurrence.java`
- Test: `backend/src/test/java/com/sebas/globalest/tour/domain/model/AuthorCancellationPolicyTest.java`, `ForceMajeureTest.java`

**Interfaces — Produces:**
- `enum CancellationCategory { WEATHER, SAFETY, AUTHORITY, PERSONAL, OTHER }`
- `enum CancellationReason { TRAVELER_CANCELLED, DEPARTURE_CANCELLED, TOUR_WITHDRAWN, ACCOUNT_CLOSED }`
- `record ForceMajeure(CancellationCategory category, String note)`; quita espacios de la nota y la deja en `null` si queda vacía. Lanza `IllegalArgumentException` si falta la categoría, si es `OTHER` sin nota o si pasa de `MAX_NOTE_LENGTH = 500`
- `Instant TourOccurrence.endsAt()`
- `final class AuthorCancellationPolicy`, con `static final Duration NOTICE = Duration.ofDays(7)` y:
  - `static void checkDeparture(TourOccurrence departure, int reservedSeats, ForceMajeure forceMajeure, Instant now)`
  - `static void checkWithdrawal(List<TourOccurrenceAvailability> departures, ForceMajeure forceMajeure, Instant now)`
- `forceMajeure` es `null` cuando no se alega.
- `ForceMajeureRequiredException(int bookedSeats)`: «Faltan menos de 7 días y hay {n} plazas reservadas. Solo se puede cancelar por causa mayor.»
- `DepartureInProgressException()`: «Hay una salida que ya ha empezado. Espera a que termine.»

- [ ] **Step 1: Escribir los tests que fallan.** Salida de ejemplo: 1 de junio de 2027, 10:00–12:00, `Europe/Madrid`; `start = Instant.parse("2027-06-01T08:00:00Z")`, `limit = start.minus(Duration.ofHours(168))`.

```java
// checkDeparture
assertThatCode(() -> checkDeparture(departure, 3, null, limit)).doesNotThrowAnyException();
assertThatThrownBy(() -> checkDeparture(departure, 3, null, limit.plusSeconds(1)))
        .isInstanceOf(ForceMajeureRequiredException.class).hasMessageContaining("3");
assertThatCode(() -> checkDeparture(departure, 0, null, start.minusSeconds(1))).doesNotThrowAnyException();
assertThatCode(() -> checkDeparture(departure, 3, weather, start.minusSeconds(1))).doesNotThrowAnyException();
// Ya empezada: ni con causa mayor ni sin reservas.
assertThatThrownBy(() -> checkDeparture(departure, 0, weather, start)).isInstanceOf(DepartureInProgressException.class);

// Cambio de hora: Madrid adelanta el reloj el 28-03-2027. Salida el 31-03 a las 10:00 (08:00Z);
// 168 horas antes son las 09:00 del 24-03 en Madrid, no las 10:00.
Instant sameClockTime = Instant.parse("2027-03-24T09:00:00Z"); // 10:00 en Madrid
assertThatThrownBy(() -> checkDeparture(afterDst, 1, null, sameClockTime)).isInstanceOf(ForceMajeureRequiredException.class);
assertThatCode(() -> checkDeparture(afterDst, 1, null, sameClockTime.minusSeconds(3600))).doesNotThrowAnyException();

// checkWithdrawal, con now = start.minus(Duration.ofDays(2))
// - suma solo las reservadas dentro del plazo: 3 en esta + 2 en otra a 5 días + 4 en otra a 20 días -> mensaje con "5"
// - con causa mayor pasa
// - lista vacía, o solo salidas terminadas con reservas -> pasa
// - en curso con reservas -> DepartureInProgressException, también con causa mayor; en curso sin reservas -> pasa
```

`ForceMajeureTest`: `OTHER` con `null`, `""` y `"   "` falla; `WEATHER` sin nota pasa; 500 caracteres pasan y 501 no; `" lluvia "` queda en `"lluvia"`.

- [ ] **Step 2: Ver que fallan.** `-Dtest='AuthorCancellationPolicyTest,ForceMajeureTest'`. Esperado: no compila, faltan las clases.
- [ ] **Step 3: Implementar** las clases de *Interfaces*. En curso significa `startsAt <= now < endsAt`. En `checkWithdrawal`, una salida en curso con reservas se comprueba antes que el plazo.
- [ ] **Step 4: Ver que pasan**, junto con `HexagonalArchitectureTest`.
- [ ] **Step 5: Commit** — `feat(tour): add the 7-day cancellation rule`

---

### Task 2: Las reservas guardan por qué se cancelaron

**Files** (base `backend/src/main/java/com/sebas/globalest/`):
- Create: `backend/src/main/resources/db/migration/V17__record_cancellations.sql`
- Create: `booking/domain/model/Cancellation.java`
- Modify: `booking/domain/model/Booking.java`, `booking/domain/port/out/BookingRepository.java`, `booking/application/service/CancelTourBookingsService.java`
- Modify, en `booking/infrastructure/adapter/`: `out/persistence/entity/BookingJpaEntity.java`, `out/persistence/mapper/BookingPersistenceMapper.java`, `out/persistence/BookingPostgresAdapter.java`, `out/persistence/repository/SpringDataBookingRepository.java`, `in/web/dto/BookingResponseDto.java`
- Modify: `tour/domain/port/out/TourBookingsPort.java`, `tour/application/service/DeleteTourService.java`
- Test: `BookingTest`, `BookingServicesTest`, `BookingPersistenceMapperTest`, `DeleteTourServiceTest`, `DeleteTourIntegrationTest`; crear `BookingResponseDtoTest`

**Interfaces**
- Consumes: `CancellationReason`, `CancellationCategory` (tarea 1).
- Produces:
  - `record Cancellation(Instant at, CancellationReason reason, CancellationCategory category)`; `category` puede ser `null`
  - `Booking`: último parámetro nuevo del constructor, `Cancellation cancellation` (`null` si está activa o es antigua); `Cancellation getCancellation()`; `void cancelByAuthor(CancellationReason reason, CancellationCategory category, Instant now)`, que sustituye a `cancelBecauseTourWasRemoved`
  - `TourBookingsPort`: `void cancelBookingsOf(Collection<UUID> occurrenceIds, CancellationReason reason, CancellationCategory category, Instant now)`, que sustituye a `cancelUpcoming`. Quien llama decide qué salidas; con una lista vacía no hace nada
  - `BookingRepository`: `List<Booking> lockConfirmedByOccurrenceIds(Collection<UUID> occurrenceIds)`, que sustituye a `findConfirmedByTourId`
  - JSON de la reserva: `cancelledAt`, `cancelReason` (`TRAVELER_CANCELLED`, `DEPARTURE_CANCELLED`, `FORCE_MAJEURE`, `TOUR_UNAVAILABLE` o `null`), `cancelCategory`

- [ ] **Step 1: Escribir la migración.** El índice de la `V16` tiene que ignorar las canceladas, o no se podría volver a crear una salida.

```sql
ALTER TABLE bookings
    ADD COLUMN cancelled_at    TIMESTAMPTZ,
    ADD COLUMN cancel_reason   VARCHAR(32),
    ADD COLUMN cancel_category VARCHAR(16);

ALTER TABLE tour_occurrences
    ADD COLUMN cancelled_at    TIMESTAMPTZ,
    ADD COLUMN cancel_reason   VARCHAR(32),
    ADD COLUMN cancel_category VARCHAR(16),
    ADD COLUMN cancel_note     VARCHAR(500);

DROP INDEX uk_tour_occurrences_tour_date_start;
CREATE UNIQUE INDEX uk_tour_occurrences_tour_date_start
    ON tour_occurrences (tour_id, occurrence_date, start_time) WHERE cancelled_at IS NULL;
```

- [ ] **Step 2: Escribir los tests que fallan.**

```java
// BookingTest
booking.cancel(travelerId, now);
assertThat(booking.getCancellation()).isEqualTo(new Cancellation(now, CancellationReason.TRAVELER_CANCELLED, null));

booking.cancelByAuthor(CancellationReason.DEPARTURE_CANCELLED, CancellationCategory.WEATHER, oneHourBeforeStart);
assertThat(booking.getCancellation().category()).isEqualTo(CancellationCategory.WEATHER);

// BookingResponseDtoTest, parametrizado: (motivo, categoría) -> cancelReason
// (TRAVELER_CANCELLED, null)      -> TRAVELER_CANCELLED
// (DEPARTURE_CANCELLED, null)     -> DEPARTURE_CANCELLED
// (DEPARTURE_CANCELLED, WEATHER)  -> FORCE_MAJEURE
// (TOUR_WITHDRAWN, SAFETY)        -> FORCE_MAJEURE
// (TOUR_WITHDRAWN, null)          -> TOUR_UNAVAILABLE
// (ACCOUNT_CLOSED, null)          -> TOUR_UNAVAILABLE
// reserva cancelada sin Cancellation -> los tres campos a null

// DeleteTourIntegrationTest, en la reserva del viajero tras retirar el tour
assertThat(booking.get("cancelReason").asString()).isEqualTo("TOUR_UNAVAILABLE");
assertThat(booking.get("cancelledAt").isNull()).isFalse();
```

`BookingPersistenceMapperTest`: los tres datos sobreviven a la ida y vuelta. `BookingServicesTest`: `cancelBookingsOf` cancela y guarda lo que devuelve `lockConfirmedByOccurrenceIds`; sustituye al test de la línea 167. `DeleteTourServiceTest`: pasa solo los ids de las salidas que no han empezado, con `TOUR_WITHDRAWN`.

- [ ] **Step 3: Ver que fallan.** Esperado: no compila, falta `Cancellation`.
- [ ] **Step 4: Implementar.** `lockConfirmedByOccurrenceIds` usa `@Lock(PESSIMISTIC_WRITE)` y ordena por `id`: si el viajero cancela a la vez, se espera en vez de fallar por `@Version`. `DeleteTourService` filtra las salidas por `startsAt().isAfter(now)`; de momento también para el cierre de cuenta.
- [ ] **Step 5: Ver que pasan** todos los tests de `booking` y `tour`.
- [ ] **Step 6: Commit** — `feat(booking): record when and why a booking was cancelled`

---

### Task 3: Cancelar una salida

**Files** (base `backend/src/main/java/com/sebas/globalest/`):
- Create: `tour/domain/port/in/CancelDepartureUseCase.java`, `tour/application/service/CancelDepartureService.java`, `tour/infrastructure/adapter/in/web/dto/ForceMajeureRequestDto.java`
- Modify: `tour/domain/port/out/TourRepository.java`, `tour/infrastructure/adapter/out/persistence/TourPostgresAdapter.java`, `.../entity/TourOccurrenceJpaEntity.java`, `.../repository/SpringDataTourOccurrenceRepository.java`, `tour/infrastructure/adapter/in/web/TourController.java`, `booking/infrastructure/adapter/out/persistence/BookingPostgresAdapter.java` (`LOCK_OCCURRENCE_SQL`), `shared/infrastructure/web/ProblemDetailExceptionHandler.java`
- Test: crear `tour/application/service/CancelDepartureServiceTest.java` y `tour/infrastructure/adapter/in/web/CancelDepartureIntegrationTest.java`; modificar `TourControllerTest`

**Interfaces**
- Consumes: `AuthorCancellationPolicy.checkDeparture`, `TourBookingsPort.cancelBookingsOf`.
- Produces:
  - `void CancelDepartureUseCase.cancel(UUID tourId, UUID occurrenceId, UUID requesterId, ForceMajeure forceMajeure)`
  - `TourRepository`: `Optional<TourOccurrence> lockOccurrence(UUID tourId, UUID occurrenceId)`, vacío si no existe, es de otro tour o ya está cancelada; `void cancelOccurrences(Collection<UUID> occurrenceIds, CancellationReason reason, ForceMajeure forceMajeure, Instant now)`
  - `findOccurrencesByTourId` deja de devolver las canceladas
  - `record ForceMajeureRequestDto(CancellationCategory category, @Size(max = 500) String note)` con `ForceMajeure toDomain()`, `null` si no hay categoría
  - `POST /api/v1/tours/{id}/occurrences/{occurrenceId}/cancel`, cuerpo opcional, responde 204
  - 409 `FORCE_MAJEURE_REQUIRED` y 409 `DEPARTURE_IN_PROGRESS`

- [ ] **Step 1: Escribir los tests que fallan.** En `CancelDepartureIntegrationTest`, con los ayudantes de `DeleteTourIntegrationTest` y un parámetro para elegir cuántos días faltan:

```java
// A 30 días, con reserva: sin sesión 401, otro usuario 403, el autor sin cuerpo 204.
// Después: GET /occurrences ya no la trae; la reserva sale CANCELLED con cancelReason DEPARTURE_CANCELLED
// y tourRemoved false; reservarla da 404; cancelarla otra vez da 404 OCCURRENCE_NOT_FOUND.

// A 3 días, con reserva:
assertThat(cancel(author, tourId, departure, null).body()).contains("FORCE_MAJEURE_REQUIRED"); // 409
assertThat(cancel(author, tourId, departure, "{\"category\":\"OTHER\",\"note\":\"  \"}").statusCode()).isEqualTo(400);
assertThat(cancel(author, tourId, departure, "{\"category\":\"PERSONAL\",\"note\":\"gripe del guía\"}").statusCode()).isEqualTo(204);
// La reserva: cancelReason FORCE_MAJEURE, cancelCategory PERSONAL, y el cuerpo entero no contiene "gripe".
// En la base: tour_occurrences.cancel_note = 'gripe del guía'.

// A 3 días, sin reservas: 204 sin motivo.
// Con el id de una salida de otro tour del mismo autor: 404.
// Cancelar y volver a crear la misma fecha y hora: 201.
// Carrera: 15 rondas de reservar y cancelar a la vez (CyclicBarrier, como en DeleteTourIntegrationTest);
// cancelar siempre 204, reservar 201 o 404, y al final ninguna reserva CONFIRMED.
```

`CancelDepartureServiceTest`: un ajeno no llega a bloquear la salida; el orden es `lockOccurrence` → `countReservedSeatsByOccurrence` → `cancelOccurrences` → `cancelBookingsOf`.

- [ ] **Step 2: Ver que fallan.** Esperado: no compila, falta el caso de uso.
- [ ] **Step 3: Implementar.** Todo en una transacción. Las plazas se cuentan después de bloquear la salida. `LOCK_OCCURRENCE_SQL` añade `AND o.cancelled_at IS NULL`: PostgreSQL lo vuelve a mirar al terminar la espera.
- [ ] **Step 4: Ver que pasan**, con `BookingConcurrencyIntegrationTest` y `HexagonalArchitectureTest`.
- [ ] **Step 5: Commit** — `feat(tour): let authors cancel a single departure`

---

### Task 4: Retirar un tour y cerrar la cuenta

**Files** (base `backend/src/main/java/com/sebas/globalest/`):
- Rename: `tour/domain/port/in/DeleteTourUseCase.java` → `WithdrawTourUseCase.java`; `tour/application/service/DeleteTourService.java` → `WithdrawTourService.java`; sus tests igual (`WithdrawTourServiceTest`, `WithdrawTourIntegrationTest`)
- Modify: `tour/application/service/DeleteAuthorToursService.java`, `TourRepository`, `TourPostgresAdapter`, `TourController`, `user/infrastructure/adapter/out/persistence/UserPostgresAdapter.java`, `ProblemDetailExceptionHandler`
- Test: los renombrados, `DeleteAccountIntegrationTest`, `TourControllerTest`

**Interfaces**
- Consumes: `AuthorCancellationPolicy.checkWithdrawal`, `cancelOccurrences`, `cancelBookingsOf`.
- Produces:
  - `void WithdrawTourUseCase.withdraw(UUID tourId, UUID requesterId, ForceMajeure forceMajeure)`
  - `void TourRepository.lockOccurrences(UUID tourId)`
  - `POST /api/v1/tours/{id}/withdraw`, cuerpo opcional `ForceMajeureRequestDto`, 204. Desaparece `DELETE /api/v1/tours/{id}`

- [ ] **Step 1: Escribir los tests que fallan.**

```java
// WithdrawTourIntegrationTest: los tests actuales pasan de DELETE a POST .../withdraw. Además:
// - Reserva a 3 días: 409 FORCE_MAJEURE_REQUIRED y el tour sigue publicado y reservable.
// - La misma con {"category":"SAFETY"}: 204; la reserva sale FORCE_MAJEURE / SAFETY.
// - Salida en curso con reserva (se mueve con jdbc a hoy, 00:00–23:59, zona UTC): 409 DEPARTURE_IN_PROGRESS.
// - 15 rondas en que el viajero cancela mientras el autor retira: retirar siempre 204.

// DeleteAccountIntegrationTest:
// - Autor con una reserva a 1 día: cerrar la cuenta da 204 sin motivo. La reserva queda CANCELLED con
//   cancelReason TOUR_UNAVAILABLE, y en la base bookings.cancel_reason = 'ACCOUNT_CLOSED'.
// - Una salida cancelada antes con nota: tras cerrar la cuenta, tour_occurrences.cancel_note es NULL.
// - Cierres cruzados: A reserva en el tour de B y B en el de A; cierran a la vez, 10 rondas. Siempre 204 y 204.
```

- [ ] **Step 2: Ver que fallan.** El de cierres cruzados debe dar algún 500 con el código actual. Si no lo da en 10 rondas, anotarlo: el fallo del diseño seguiría siendo una suposición.
- [ ] **Step 3: Implementar.**
  - Orden al retirar: `lockOccurrences` → `markDeleted` → contar → regla → `cancelOccurrences` → `cancelBookingsOf`. Primero las salidas y después el tour, el mismo orden que usa una reserva: al revés podrían esperarse mutuamente. `lockOccurrences` bloquea por orden de `id`.
  - `DeleteAuthorToursService` hace lo mismo sin la regla, con `ACCOUNT_CLOSED`.
  - `purgeDeletedByAuthor` borra también `cancel_note`: puede contener datos de salud de quien se va.
  - `lockForDeletion` pide antes `pg_advisory_xact_lock` con una constante propia, para que los cierres vayan de uno en uno.
  - El manejador de `OptimisticLockingFailureException` pasa a `ConcurrencyFailureException`, su clase padre: un interbloqueo responde 409 `CONCURRENT_MODIFICATION` y no 500.
- [ ] **Step 4: Ver que pasa toda la suite** de backend: `./mvnw test -B`.
- [ ] **Step 5: Commit** — `feat(tour): apply the 7-day rule when withdrawing a tour`

---

### Task 5: API del frontend y demo

**Files** (base `frontend/src/`):
- Modify: `api.ts`, `tour/departures.ts`, `demo/demoApi.ts`, `demo/demoData.ts`, `i18n/{ca,en,it,de}.ts`, `tour/DeleteTour.tsx` (solo la llamada)
- Test: `__tests__/api.test.js`, `departures.test.js`, `demoApi.test.js`, `i18n.test.js`, `tourAndPublish.test.js`

**Interfaces — Produces:**
- `type CancellationCategory = 'WEATHER' | 'SAFETY' | 'AUTHORITY' | 'PERSONAL' | 'OTHER'`
- `type ForceMajeureInput = { category: CancellationCategory; note?: string }`
- `cancelOccurrence(tourId: string, occurrenceId: string, forceMajeure?: ForceMajeureInput): Promise<null>`
- `withdrawTour(id: string, forceMajeure?: ForceMajeureInput): Promise<null>`, que sustituye a `deleteTour`
- `Booking`: `cancelledAt?: string | null`, `cancelReason?: string | null`, `cancelCategory?: string | null`. Son `string` a propósito: el servidor puede añadir motivos
- `departures.ts`: `needsForceMajeure(departure: Pick<TourOccurrence, 'startsAt' | 'capacity' | 'availableSeats'>, now?: number): boolean`
- `demoData.ts`: `zonedInstant(date: string, time: string, timeZone: string): string`

- [ ] **Step 1: Escribir los tests que fallan.**

```js
// departures.test.js — salida 2027-06-08T08:00:00Z
expect(needsForceMajeure(booked, Date.parse('2027-06-01T08:00:00Z'))).toBe(false); // justo 168 h
expect(needsForceMajeure(booked, Date.parse('2027-06-01T08:00:01Z'))).toBe(true);
expect(needsForceMajeure(empty, Date.parse('2027-06-07T08:00:00Z'))).toBe(false);  // sin reservas

// demoApi.test.js
expect(zonedInstant('2027-06-01', '10:00:00', 'Europe/Madrid')).toBe('2027-06-01T08:00:00.000Z');
expect(zonedInstant('2027-01-10', '10:00:00', 'Asia/Tokyo')).toBe('2027-01-10T01:00:00.000Z');
// - cancelBooking con menos de 24 h: 409 BOOKING_CANCELLATION_NOT_ALLOWED
// - cancelOccurrence y withdrawTour a 3 días con plazas: 409 FORCE_MAJEURE_REQUIRED; con categoría, se cancela
// - withdrawTour no cambia las reservas de salidas ya pasadas
// - deleteMyAccount retira los tours del usuario y borra sus reservas

// api.test.js: withdrawTour hace POST a /tours/{id}/withdraw; el cuerpo solo va si hay causa mayor.
// i18n.test.js: FORCE_MAJEURE_REQUIRED y DEPARTURE_IN_PROGRESS están en ca, en, it y de.
```

- [ ] **Step 2: Ver que fallan.**
- [ ] **Step 3: Implementar.** `STORAGE_KEY` pasa a `globalest_demo_v3`, porque las horas guardadas están mal calculadas: quien ya usó la demo empieza de cero. `zonedInstant` usa `Intl`, sin dependencias nuevas.
- [ ] **Step 4: Ver que pasan** con `npm test`, `npm run typecheck` y `npx eslint .`.
- [ ] **Step 5: Commit** — `feat(frontend): call the new cancellation endpoints and align the demo`

---

### Task 6: Pantallas

**Files** (base `frontend/src/`):
- Create: `tour/ForceMajeureForm.tsx`, `tour/CancelDate.tsx`, `tour/cancelText.ts`
- Modify: `tour/Dates.tsx`, `tour/DeleteTour.tsx`, `app/(tabs)/reservas.tsx`, `i18n/{ca,en,it,de}.ts`
- Test: crear `__tests__/cancelDate.test.js` y `cancelText.test.js`; modificar `tourAndPublish.test.js`

**Interfaces**
- Consumes: todo lo de la tarea 5.
- Produces:
  - `type ForceMajeureDraft = { category: CancellationCategory | null; note: string }`
  - `<ForceMajeureForm value={ForceMajeureDraft} onChange={(next) => void} />`, con `Choice` y `Field` de `components/ui.tsx`
  - `toForceMajeure(draft: ForceMajeureDraft): ForceMajeureInput | null`, `null` si falta la categoría o si es `OTHER` sin nota
  - `<CancelDate tourId date onCancelled={(dates: TourOccurrence[]) => void} onClose />`
  - `cancelText(booking: Booking): string | null`

Textos exactos:

| Dónde | Texto |
|---|---|
| `CancelDate`, título | ¿Cancelar la salida del {date}? |
| Con reservas | Plazas reservadas que se cancelarán: {n}. La app no avisa a esas personas: lo verán al abrir Mis reservas. |
| Dentro de los 7 días | Faltan menos de 7 días. Solo se puede cancelar por causa mayor, y el motivo queda registrado. |
| Categorías | Mal tiempo · Seguridad · Orden de una autoridad · Imprevisto personal · Otro motivo |
| Nota | Cuéntalo en una frase. Esta nota no se enseña a los viajeros. |
| Botones | Sí, cancelar la salida · Mantener |
| `reservas`, `FORCE_MAJEURE` | Se canceló por causa mayor: {reason}. |
| `DEPARTURE_CANCELLED` | Quien lo organiza canceló esta salida. |
| `TOUR_UNAVAILABLE`, o tour retirado | Este tour ya no está disponible. |
| `TRAVELER_CANCELLED` | La cancelaste tú. |
| Motivo que la app no conoce | Esta salida se canceló. |

- [ ] **Step 1: Escribir los tests que fallan.**

```js
// cancelText.test.js: cada fila de la tabla. Una reserva CONFIRMED da null; una cancelada antigua, sin motivo
// y con el tour publicado, da null; un motivo desconocido da «Esta salida se canceló.».

// cancelDate.test.js
// - A 30 días: no hay formulario; confirmar llama a cancelOccurrence('tour-42', 'd1', undefined).
// - A 3 días con plazas: el botón está desactivado hasta elegir motivo; con «Otro motivo», hasta escribir la nota.
// - A 30 días, si el servidor responde 409 FORCE_MAJEURE_REQUIRED: aparece el formulario y no se cierra.
// - Si falla con el formulario abierto, el motivo y la nota siguen ahí.

// tourAndPublish.test.js, DeleteTour: con plazas a 2 días pide el motivo y llama a
// withdrawTour('tour-42', { category: 'WEATHER' }).
```

- [ ] **Step 2: Ver que fallan.**
- [ ] **Step 3: Implementar.** El autor pulsa una fecha, hoy desactivada para él, y `CancelDate` se abre debajo de la lista. Al cancelar, se vuelve a pedir la lista. El texto del motivo en `reservas` va fuera del 60 % de opacidad de las canceladas: es lo que hay que poder leer.
- [ ] **Step 4: Ver que pasan** con `npm test`, `npm run typecheck` y `npx eslint .`.
- [ ] **Step 5: Mirarlo en el navegador** a 375 px y en escritorio, en claro y oscuro, con la demo: cancelar una fecha lejana, otra cercana con motivo, retirar un tour y ver «Mis reservas». Los botones caben en alemán.
- [ ] **Step 6: Commit** — `feat(frontend): cancel a departure and show why a booking was cancelled`

---

### Task 7: Comprobar y documentar

**Files:** Modify `CHANGELOG.md`, `README.md`, `docs/arquitectura-y-flujos.md`, el diseño (contrato y datos, con las tres diferencias de arriba)

- [ ] **Step 1:** Con el backend real y el seed, repetir el recorrido de la tarea 6 y comprobar en la respuesta de red que la nota no aparece.
- [ ] **Step 2:** `./mvnw test -B`, `npm test`, `npm run typecheck`, `npx eslint .` y `npx expo export --platform web`. Todo en verde.
- [ ] **Step 3:** CHANGELOG con lo que se paga: la causa mayor no la comprueba nadie, cerrar la cuenta se salta el plazo y la app aún no avisa.
- [ ] **Step 4: Commit** — `docs: describe the 7-day cancellation rule`

No se publica la demo ni se sube la rama: eso lo decide Sebastián.

## Fuera de esta entrega

Avisos en la app, liberar plaza con menos de 24 horas, la pantalla que resume qué se cancela al cerrar la cuenta (entrega 2), bloqueo (3) y correo (4).
