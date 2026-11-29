# Timeouts, reintentos y errores — servicio de turnos

## Timeouts por integración

| Integración | Conexión | Respuesta | Dónde |
|---|---|---|---|
| Servicio de catálogo (REST) | 3 s | 5 s | `CatalogClientConfig` / `catalogo.api.*` |
| API de la cátedra (REST) | 5 s | 10 s | `CatedraClientConfig` / `catedra.api.*` |
| Kafka — publicación del teléfono | 5 s (`max.block.ms`) | 10 s (`delivery.timeout.ms`) | `spring.kafka.producer.properties` + espera de confirmación en `KafkaPhoneSubmissionPublisher` |
| Kafka — consumo de eventos | — | — | `ack-mode: record`: el offset se confirma al terminar de procesar cada evento |

## Reintentos

Los reintentos son **limitados** y nunca se repite automáticamente una operación que no es idempotente.

| Situación | Estrategia |
|---|---|
| Timeout al crear el hold | El proceso queda en `CREATED`; al reiniciar se cierra como `FAILED` (`INTERRUPTED`). El usuario puede iniciar otra reserva. |
| Timeout al confirmar el hold | El proceso sigue en `HELD`; reintentar es seguro: `RESERVATION_PROCESS_ALREADY_CONFIRMED` se trata como éxito. |
| Kafka no disponible al enviar el teléfono | `503`; el estado sigue en `PHONE_REQUESTED` y el usuario puede reintentar hasta `expiresAt`. |
| Evento de Kafka perdido o proceso vencido | La recuperación periódica (cada 60 s) reconcilia con `GET /api/appointments`. Un intento por proceso y por pasada; los fallos se registran. |
| Cancelación con la cátedra no disponible | La reserva sigue `CONFIRMED`; reintentar es seguro (la cancelación es idempotente). |

## Traducción de errores (`problem+json` con `code`)

| Situación | HTTP | `code` |
|---|---|---|
| Datos o parámetros inválidos | 400 | `VALIDATION_ERROR` / `MALFORMED_REQUEST` |
| Profesional deshabilitado, slot inválido | 400 | `PROFESSIONAL_DISABLED`, `INVALID_SLOT` |
| Credenciales inválidas / sin token | 401 | `INVALID_CREDENTIALS` |
| Proceso inexistente o ajeno | 404 | `RESERVATION_PROCESS_NOT_FOUND` |
| Profesional inexistente, hold vencido | 404 | `PROFESSIONAL_NOT_FOUND`, `HOLD_EXPIRED` |
| Turno ocupado, estado que no admite la operación | 409 | `SLOT_ALREADY_HELD`, `SLOT_ALREADY_RESERVED`, `INVALID_RESERVATION_STATE` |
| Respuesta inesperada de la cátedra | 502 | `UNEXPECTED` |
| Catálogo, cátedra o Kafka no disponibles | 503 | `CATALOG_UNAVAILABLE`, `UNAVAILABLE`, `MESSAGING_UNAVAILABLE` |
| Error no previsto | 500 | `INTERNAL_ERROR` (sin detalles internos) |

Ante la caída del catálogo siguen disponibles las operaciones que usan solo datos propios: consultar las reservas propias, confirmar un hold, enviar el teléfono y cancelar.