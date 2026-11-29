# Modelo de datos y propiedad de los datos

## Tablas (PostgreSQL propio, migraciones Flyway)

| Migración | Tabla | Contenido |
|---|---|---|
| `V1` | usuarios, autoridades y su relación | Modelo de usuario compatible con JHipster; contraseña como hash BCrypt |
| `V2` | `reservation_process` | Un proceso de reserva por fila, con su estado y su dueño |
| `V2` | `processed_event` | `eventId` de los eventos de Kafka ya procesados (idempotencia) |

### `reservation_process`
| Columna | Significado |
|---|---|
| `user_id` | **Dueño del proceso** (FK al usuario) |
| `professional_id`, `appointment_date`, `start_time` | Turno elegido (el profesional pertenece al catálogo, sin FK) |
| `status` | Estado de la máquina de estados |
| `hold_id`, `reservation_process_id` | Identificadores asignados por la cátedra |
| `request_event_id` | `eventId` del pedido de teléfono, para responderlo |
| `reservation_id` | Reserva confirmada en la cátedra |
| `expires_at` | Plazo del hold o del proceso |
| `failure_reason` | `code` o motivo de rechazo, vencimiento o cancelación |

Un proceso en estado `CONFIRMED` representa la reserva confirmada: no se duplica en otra tabla.

## Propiedad de los datos
- **Turnos es dueño** de los usuarios finales y de los procesos de reserva locales con su asociación al usuario.
- **El catálogo es dueño** de profesionales y horarios: turnos **no guarda una réplica**; los consulta en cada operación.
- **La cátedra es la fuente autoritativa** de holds y reservas. Ante dudas (timeouts, eventos perdidos) se reconcilia por REST.
- La cátedra identifica a todos los pacientes con la cuenta técnica del proyecto; la **propiedad por usuario** la aplica este servicio mediante `user_id` y el identificador estable `user-{id}`.