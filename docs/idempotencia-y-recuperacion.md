# Idempotencia y recuperación

## Mensajes duplicados
Kafka entrega **al menos una vez**. Cada evento de acciones de turnos se identifica por su `eventId`:
- `HandleAppointmentEventUseCaseImpl` consulta la tabla `processed_event`; si el `eventId` ya está, el evento se ignora.
- El `eventId` se registra **después** de persistir el resultado.
- Además, una segunda confirmación sobre una reserva ya `CONFIRMED` (o una cancelación sobre una `CANCELLED`) no produce cambios.

## Mensajes fuera de orden o tardíos
Cada transición de `ReservationProcess` valida su estado de origen. Si llega un evento que no corresponde al estado actual (por ejemplo, un vencimiento después de la confirmación), la transición se rechaza, el estado se conserva y el evento se registra como procesado. **Un proceso finalizado nunca retrocede.**

`AdditionalInformationRequested` se acepta tanto en `HELD` como en `AWAITING_PHONE_REQUEST`, porque puede llegar antes de que se procese la respuesta `202` de la confirmación.

## Mensajes perdidos, vencimientos y reinicios
`ReservationRecoveryScheduler` ejecuta `RecoverPendingReservationsUseCaseImpl`:
- **Al iniciar:** los procesos en `CREATED` quedaron interrumpidos → `FAILED`.
- **Cada 60 s:** los procesos en curso con `expiresAt` vencido se reconcilian con `GET /api/appointments`: `CONFIRMED` o `CANCELLED` según la cátedra; si no hay reserva, `EXPIRED`.
- Un intento por proceso y por pasada; los fallos se registran y se reintentan en la siguiente.

## Mensajes malformados
`AppointmentActionsKafkaListener` recibe el valor como texto: un JSON inválido o incompleto se registra y se descarta sin interrumpir el consumo. Los campos desconocidos se ignoran. Con `ack-mode: record`, el offset se confirma al terminar de procesar cada evento.

## Operaciones REST seguras de reintentar
- Confirmar el hold: `RESERVATION_PROCESS_ALREADY_CONFIRMED` se trata como éxito.
- Cancelar: la cátedra trata la cancelación repetida como idempotente.
- Enviar el teléfono: cada envío lleva un `eventId` nuevo y responde al mismo `requestEventId`.