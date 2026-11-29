# Máquina de estados del proceso de reserva

Estados por los que atraviesa un proceso de reserva en el servicio de turnos, qué evento REST o Kafka provoca cada transición y qué reglas garantizan que el estado local converja con el de la cátedra sin duplicar reservas ni retroceder un proceso finalizado.

Implementación: `ReservationStatus` (estados) y `ReservationProcess` (transiciones, cada una valida su estado de origen).

## Diagrama

```mermaid
stateDiagram-v2
    [*] --> CREATED : usuario elige turno
    CREATED --> HELD : POST hold → 201
    CREATED --> FAILED : POST hold → 409 / 400, o proceso interrumpido
    HELD --> AWAITING_PHONE_REQUEST : POST confirm → 202
    HELD --> EXPIRED : HOLD_EXPIRED / HOLD_NOT_FOUND
    HELD --> PHONE_REQUESTED : AdditionalInformationRequested
    AWAITING_PHONE_REQUEST --> PHONE_REQUESTED : AdditionalInformationRequested
    PHONE_REQUESTED --> PHONE_SUBMITTED : se publica el teléfono
    PHONE_SUBMITTED --> PHONE_REQUESTED : AdditionalInformationRejected
    PHONE_SUBMITTED --> CONFIRMED : AppointmentConfirmed
    AWAITING_PHONE_REQUEST --> EXPIRED : AppointmentProcessExpired / recuperación
    PHONE_REQUESTED --> EXPIRED : AppointmentProcessExpired / recuperación
    PHONE_SUBMITTED --> EXPIRED : AppointmentProcessExpired / recuperación
    PHONE_SUBMITTED --> INVALID : AppointmentProcessInvalid
    CONFIRMED --> CANCELLED : cancelación (REST 200 o AppointmentCancelled)
    FAILED --> [*]
    EXPIRED --> [*]
    INVALID --> [*]
    CANCELLED --> [*]
```

## Estados

| Estado | Significado | ¿Final? |
|---|---|---|
| `CREATED` | El usuario eligió profesional, fecha y horario; el proceso existe pero aún no hay hold | No |
| `HELD` | La cátedra creó el hold; se conservan `holdId`, `reservationProcessId` y `expiresAt` | No |
| `AWAITING_PHONE_REQUEST` | La confirmación inicial fue aceptada (`202`); se espera el pedido de teléfono por Kafka | No |
| `PHONE_REQUESTED` | Llegó `AdditionalInformationRequested`; se guarda su `eventId` como `requestEventId` | No |
| `PHONE_SUBMITTED` | Se publicó `AdditionalInformationSubmitted`; se espera el resultado | No |
| `CONFIRMED` | La cátedra confirmó la reserva | Estable (solo puede pasar a `CANCELLED`) |
| `CANCELLED` | La reserva confirmada fue cancelada | Sí |
| `EXPIRED` | El hold o el proceso venció antes de completarse | Sí |
| `INVALID` | La cátedra informó un proceso inconsistente | Sí |
| `FAILED` | No se pudo crear el hold o el proceso quedó interrumpido | Sí |

## Transiciones

| Desde | Hacia | Provocada por | Origen |
|---|---|---|---|
| — | `CREATED` | El usuario inicia la reserva (`POST /api/reservations`) | REST propio |
| `CREATED` | `HELD` | `POST /api/appointment-holds` → `201` | REST cátedra |
| `CREATED` | `FAILED` | `409 SLOT_ALREADY_HELD` / `SLOT_ALREADY_RESERVED`, `400 PROFESSIONAL_DISABLED` / `INVALID_SLOT`, o reinicio del servicio (`INTERRUPTED`) | REST cátedra / recuperación |
| `HELD` | `AWAITING_PHONE_REQUEST` | `POST /api/appointment-holds/{holdId}/confirm` → `202` (o `RESERVATION_PROCESS_ALREADY_CONFIRMED`) | REST cátedra |
| `HELD` | `EXPIRED` | `HOLD_EXPIRED` / `HOLD_NOT_FOUND` al confirmar | REST cátedra |
| `HELD` o `AWAITING_PHONE_REQUEST` | `PHONE_REQUESTED` | `AdditionalInformationRequested` | Kafka |
| `PHONE_REQUESTED` | `PHONE_SUBMITTED` | El usuario informa el teléfono y se publica `AdditionalInformationSubmitted` | Kafka (salida) |
| `PHONE_SUBMITTED` | `PHONE_REQUESTED` | `AdditionalInformationRejected` (reintento hasta `expiresAt`) | Kafka |
| En curso | `CONFIRMED` | `AppointmentConfirmed`, o reconciliación con la cátedra | Kafka / recuperación |
| En curso | `EXPIRED` | `AppointmentProcessExpired`, o `expiresAt` vencido sin reserva confirmada | Kafka / recuperación |
| En curso | `INVALID` | `AppointmentProcessInvalid` | Kafka |
| `CONFIRMED` | `CANCELLED` | `POST /api/appointments/{id}/cancel` → `200` o `AppointmentCancelled` | REST cátedra / Kafka |

## Reglas

1. **Los estados finales no retroceden.** Un evento para un proceso en `CANCELLED`, `EXPIRED`, `INVALID` o `FAILED` se registra y se ignora. Una reserva `CONFIRMED` tampoco vence ni se invalida.
2. **Idempotencia por `eventId`.** Cada evento Kafka se registra en `processed_event`; si se recibe por segunda vez, no produce efectos.
3. **REST y Kafka pueden llegar en distinto orden.** Por eso `AdditionalInformationRequested` se acepta en `HELD` y en `AWAITING_PHONE_REQUEST`.
4. **El único retroceso permitido** es `PHONE_SUBMITTED → PHONE_REQUESTED` ante un rechazo del teléfono, mientras no venza `expiresAt`.
5. **Vencimiento y recuperación.** Una tarea periódica revisa los procesos en curso con `expiresAt` vencido y los reconcilia con la cátedra (`GET /api/appointments`) antes de marcarlos como `EXPIRED`. Al iniciar, los procesos en `CREATED` se cierran como `FAILED`.
6. **Timeouts.** Si una llamada REST no responde, no se asume que falló: el estado se conserva y se reconcilia antes de reintentar.
7. **Teléfono sin validación local.** El backend no valida el formato del teléfono: la validación definitiva es de la cátedra. Ante `AdditionalInformationRejected`, el proceso vuelve a `PHONE_REQUESTED` y el usuario puede reintentar hasta `expiresAt`.
8. **Propiedad por usuario.** Cada proceso queda asociado al usuario autenticado que lo inició; ningún usuario puede consultar ni modificar procesos ajenos.