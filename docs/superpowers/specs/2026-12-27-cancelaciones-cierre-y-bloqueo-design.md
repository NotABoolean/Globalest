# Cancelaciones, cierre de cuenta y bloqueo

**Estado:** aprobado por Sebastián el 2026-12-27. No hay código escrito.
**Fecha:** 2026-12-27

## Por qué

Hoy un autor puede retirar un tour una hora antes de la salida. El viajero solo se entera si abre «Mis reservas». El viajero, en cambio, no puede cancelar con menos de 24 horas.

**Objetivo:** que quien reserva pueda fiarse de la reserva, que la empresa pueda cancelar con margen y que nadie se entere tarde.

**Sería un fracaso si:** un viajero descubriera en la calle que su tour se canceló, la app prometiera devoluciones que no hace, o un aviso revelara que alguien ha sido bloqueado.

## Reglas

«Autor» es quien publica el tour, sea empresa o viajero: hoy pueden publicar los dos.

| Quién | Cuándo | Qué pasa |
|---|---|---|
| Autor cancela una salida o retira un tour | 7 días antes o más | Puede. Se avisa a los viajeros |
| Autor | Menos de 7 días, con reservas | Solo por causa mayor. Elige un motivo y queda registrado |
| Autor | Salida sin reservas | Puede siempre |
| Viajero | 24 horas antes o más | Puede cancelar, como hoy |
| Viajero | Menos de 24 horas | Puede liberar la plaza, tras confirmarlo |
| Cierra la cuenta un viajero | Siempre | Se cancelan sus reservas próximas y se avisa a los autores |
| Cierra la cuenta un autor | Siempre | Se cancela al momento todo lo que no haya empezado, también lo de esta semana. Se avisa y se cierra |
| Cuenta bloqueada | Siempre | Se cancela al momento todo lo que no haya empezado y se avisa |

- El límite son 168 horas antes de la salida, calculadas en el servidor.
- Una salida en curso no se cancela. Hasta que termine, su autor no puede retirar ese tour. Cerrar la cuenta y el bloqueo no esperan: esas reservas se quedan como están.
- **No hay pagos.** Se guarda quién canceló, cuándo y por qué. La app no habla de devoluciones.
- La causa mayor la declara el autor y nadie la comprueba. Queda registrada para detectar abusos.

## Decidido: cerrar la cuenta lo cancela todo al momento

Lo decidió Sebastián el 2026-12-27.

- **Por qué:** quien quiere irse se va, sin esperas. Es más simple y respeta mejor el derecho a borrar la cuenta.
- **Lo que se paga:** cerrar la cuenta permite saltarse la regla de los 7 días. Alguien puede quedarse sin tour el día antes.
- **Cómo se reduce:** la pantalla enseña antes cuántas plazas se cancelan y cuándo sale la primera. El viajero recibe el aviso.
- **Descartado:** hacer esperar al autor, y el cierre automático tras la última salida.
- **Cuándo revisarlo:** cuando haya pagos, o si hay autores que cierran la cuenta para cancelar y vuelven a registrarse.

## Decisión pendiente

**Correo antes de abrir a usuarios reales.** No bloquea las tres primeras entregas.

- **Obligatorio (recomendada):** es el único aviso que llega a quien no abre la app o está bloqueado. Pesa más ahora que un cierre puede cancelar la salida de mañana. Pide elegir proveedor y verificar las direcciones.
- **Solo avisos en la app:** sale antes. A cambio, alguien puede presentarse a un tour cancelado.

## Enfoques

| Enfoque | A favor | En contra |
|---|---|---|
| **A. Plazo para salida y tour; cierre inmediato** (elegido) | Simple. Sin tareas programadas ni cuentas a medio cerrar | El cierre se salta el plazo |
| **B. El mismo plazo también para la cuenta** | Sin atajos | El autor espera hasta una semana, o hace falta un cierre automático |
| **C. Solo avisar** | Muy barato | No protege a quien sale mañana |

B se puede añadir después sobre A sin rehacer nada.

## Cómo funciona

```mermaid
flowchart TD
    A[Cancelar salida o retirar tour] --> B{¿Hay una salida en curso?}
    B -- Sí --> C[409: espera a que termine]
    B -- No --> D{¿Reservas en menos de 7 días?}
    D -- No --> E[Cancelar, registrar y avisar]
    D -- Sí --> F{¿Causa mayor con motivo?}
    F -- Sí --> E
    F -- No --> G[409: plazas afectadas y desde cuándo se puede]
    H[Cerrar o bloquear cuenta] --> I[Cancelar lo no empezado, registrar y avisar]
```

### Lo que ve cada persona

**Autor, al cancelar una salida cercana**

> **¿Cancelar la salida del sáb 3 ene, 10:00?**
> Hay 6 plazas reservadas y faltan menos de 7 días. Solo se puede por causa mayor. El motivo quedará registrado.
> ( ) Mal tiempo ( ) Seguridad ( ) Orden de una autoridad ( ) Imprevisto personal ( ) Otro
> [Sí, cancelar la salida] [Mantener]

**Autor, al cerrar la cuenta con reservas**

> **¿Cerrar tu cuenta?**
> Se cancelarán 11 plazas reservadas. La primera salida es mañana, a las 10:00. Avisaremos a los viajeros.
> No se puede deshacer.
> [Sí, cerrar y cancelar] [Mantener]

**Viajero**

> **Tu salida se ha cancelado**
> Barrio Gótico · sáb 3 ene, 10:00 (hora del lugar). No se realizará.
> [Buscar otro tour] [Ver mi reserva]

**Autor, cuando se va un viajero**

> **Se han liberado 2 plazas** en Barrio Gótico, sáb 3 ene, 10:00.

**Persona bloqueada, al entrar con su contraseña correcta**

> **Tu cuenta está bloqueada.** Tus tours y reservas próximos se han cancelado. Si crees que es un error, escribe a [contacto por definir].

### Privacidad

- El viajero ve el mismo texto si el tour se retira, el autor cierra o lo bloquean. El JSON tampoco lo distingue.
- El autor ve el mismo texto si el viajero cancela, cierra o es bloqueado. No se dice quién era.
- El viajero ve la categoría de la causa mayor. La nota libre es interna: puede contener datos de salud.

## Contrato

Bajo `/api/v1`, salvo el bloqueo.

| Endpoint | Cuerpo | Respuesta |
|---|---|---|
| `POST /tours/{id}/occurrences/{occId}/cancel` | `{category?, note?}` | 204 |
| `POST /tours/{id}/withdraw` (sustituye a `DELETE /tours/{id}`) | `{category?, note?}` | 204 |
| `GET /users/me/delete` | | `{bookedSeats, firstDeparture}`: lo que se va a cancelar |
| `POST /users/me/delete` | `{currentPassword}`, como hoy | 204 |
| `POST /bookings/{id}/cancel` | `{acceptLate?}` | Reserva |
| `GET /notices/me`, `POST /notices/me/read` | | 200 / 204 |
| `POST /internal/users/{id}/block` y `/unblock` | `{reason}` | 204 |

- **Categorías:** `WEATHER`, `SAFETY`, `AUTHORITY`, `PERSONAL`, `OTHER`. Con `OTHER`, la nota es obligatoria.
- **Reserva:** `cancelledAt`, `cancelCategory` y `cancelReason`: `TRAVELER_CANCELLED`, `DEPARTURE_CANCELLED`, `FORCE_MAJEURE`, `TOUR_UNAVAILABLE` o vacío en las antiguas. Cierre y bloqueo salen como `TOUR_UNAVAILABLE`.
- **Salida:** `cancelled`.
- **Avisos:** `BOOKING_CANCELLED` y `SEATS_RELEASED`. Llevan tipo y datos, no texto, para traducirlos en la app a los cinco idiomas.
- **Errores 409:** `FORCE_MAJEURE_REQUIRED` con `{bookedSeats, availableFrom}`, `DEPARTURE_IN_PROGRESS`, `LATE_CANCELLATION_CONFIRMATION_REQUIRED`, `OCCURRENCE_ALREADY_CANCELLED`.
- **Error 403:** `ACCOUNT_BLOCKED`. En el login, solo tras validar la contraseña.

## Datos

La siguiente migración libre es V17. Una por entrega.

Desde V16, un tour no puede tener dos salidas el mismo día a la misma hora. Al añadir `cancelled_at`, ese índice único tiene que ignorar las canceladas; si no, no se podría volver a crear una.

- `bookings`: `cancelled_at`, `cancelled_by`, motivo real y categoría.
- `tour_occurrences`: `cancelled_at`, motivo, categoría y nota.
- `users`: `blocked_at`, `block_reason`.
- `notices`: destinatario, tipo, copia del nombre del tour, fecha, zona horaria y plazas, `created_at`, `read_at`. **Sin claves foráneas:** los avisos sobreviven a lo que se borra y no se crean esperas entre cuentas. Los de una cuenta se borran a mano al cerrarla.

Al cerrar un viajero se borran sus reservas, y con ellas su registro. Queda el aviso del autor, sin datos personales.

## Backend

- La regla de los plazos vive en el dominio, en Java puro, y la usan salida y tour. Cerrar y bloquear comparten otra: cancelar todo lo no empezado.
- `notification` es un módulo nuevo que no depende de los demás. Si dependiera de `user`, fallaría el test de ciclos de ArchUnit.
- El aviso se guarda en la misma transacción que la cancelación. No hace falta un Outbox. Con correo, esta tabla puede servir de cola.
- **Bloqueo:** no se añade `ADMIN` a `Role`, porque el registro acepta el rol desde el JSON. El endpoint usa un secreto propio, distinto del de métricas, y queda fuera de `/api/*`, que es lo que Caddy publica.
- **Sesiones al bloquear:** no se revocan. Al renovar, el servidor responde `ACCOUNT_BLOCKED` y la app lo explica. El token de acceso dura hasta 15 minutos, así que cada escritura comprueba el estado de la cuenta.
- **Desbloquear** devuelve el acceso, no las reservas ni los tours. Antes de bloquear conviene ver cuántas reservas afecta.

### Concurrencia

Sale de leer el código. Hay que confirmarlo con tests de integración.

- **Posible fallo actual:** dos autores con reservas cruzadas cierran a la vez, se esperan mutuamente y uno recibe un 500. Un `pg_advisory_xact_lock` común a cierres y bloqueos lo evita.
- **Un viajero cancela mientras el autor retira:** hoy puede deshacer toda la retirada. Se evita leyendo las reservas con `FOR UPDATE ORDER BY id`.
- **Alguien reserva mientras se bloquea su cuenta:** crear una reserva comprueba antes el estado de la cuenta con `FOR SHARE`.
- Los fallos de bloqueo de PostgreSQL pasan a responder 409.

## Entregas

| # | Qué | Tamaño |
|---|---|---|
| 1 | Cancelar una salida y plazo de 7 días, también al retirar un tour. Registro de quién, cuándo y por qué. «Mis reservas» lo muestra | Mediano |
| 2 | Avisos en la app, también al cerrar la cuenta. Liberar plaza con menos de 24 horas | Mediano |
| 3 | Bloqueo de cuentas | Mediano |
| 4 | Correo: proveedor, verificación y envío | Mediano |

- Hasta la 2 se mantiene el texto «la app no avisa».
- Cada entrega actualiza la demo. Hoy no sigue estas reglas: cancela sin mirar las 24 horas, cancela reservas pasadas, cierra la cuenta sin retirar tours y guarda la hora local como UTC.

## Tests

- Límites exactos de 7 días y 24 horas. Causa mayor sin categoría. Salida en curso.
- Cierres cruzados, y reservar mientras se bloquea o se retira.
- El aviso sobrevive a los borrados y se deshace si falla la transacción.
- Cierre, bloqueo y retirada dan la misma respuesta al viajero.
- Cada tipo de aviso y de error tiene traducción. El test actual de idiomas solo ve textos literales.

## Fuera de este trabajo

Pagos y devoluciones, push, panel de administración, comprobar la causa mayor y contacto entre viajero y empresa.

**Visto de paso:** se puede opinar sin haber reservado, y retirar un tour y volver a publicarlo borra sus malas opiniones.

## Por revisar antes de abrir al público

Con alguien que sepa de leyes: cuánto guardar los avisos y las notas, y cómo se comunica y se reclama un bloqueo.
