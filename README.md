# Servicio de turnos y reservas

Servicio Spring Boot del proyecto integrador de Programación II. Gestiona los **usuarios finales** (registro e inicio de sesión con JWT) y el **proceso completo de reserva de turnos**: disponibilidad, hold temporal, confirmación, intercambio del teléfono con la cátedra por Kafka, reservas propias, cancelación y recuperación de procesos pendientes.

Arquitectura **hexagonal**: `domain` (modelos, puertos y excepciones), `application/usecases` (casos de uso) e `infrastructure` (web, persistencia, clientes REST, mensajería, seguridad y tareas programadas).

## Requisitos
- Java 21
- Docker y Docker Compose (PostgreSQL)
- Conexión a la red de la cátedra mediante **ZeroTier** (API REST y Kafka)
- Servicio de catálogo en ejecución (puerto 8081 por defecto)

## Configuración
1. Copiar `.env.example` como `.env` y completar los valores. **El `.env` nunca se sube al repositorio.**

| Variable | Descripción |
|---|---|
| `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | Base de datos PostgreSQL propia del servicio (puerto 5434) |
| `JWT_SECRET` | Clave HS256 de los JWT. **Debe ser la misma que en el servicio de catálogo** |
| `CATALOGO_API_URL` | URL del servicio de catálogo |
| `CATEDRA_API_URL`, `CATEDRA_JWT` | API REST de la cátedra y JWT técnico de la cuenta del proyecto |
| `CATEDRA_GROUP_ID` | Identificador técnico del proyecto ante la cátedra |
| `KAFKA_BOOTSTRAP_SERVERS`, `KAFKA_CONSUMER_GROUP` | Kafka de la cátedra y consumer group asignado |
| `KAFKA_ACTIONS_TOPIC`, `KAFKA_PHONE_TOPIC` | Topics de acciones de turnos (entrada) y de teléfono (salida) |
| `CORS_ALLOWED_ORIGINS` | Orígenes permitidos (opcional) |

2. La zona horaria del servicio es **UTC**, conforme al contrato de la cátedra.

## Ejecución
```bash
docker compose up -d            # base de datos (las migraciones Flyway se aplican al iniciar)
./mvnw spring-boot:run          # servicio en http://localhost:8082
```

## Pruebas
```bash
./mvnw test
```
Las pruebas de contexto requieren la base de datos de Docker en ejecución. Las pruebas de casos de uso y la del flujo completo (`ReservationFlowTest`) no dependen del servicio central.

## Endpoints

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| POST | `/api/register` | Público | Registro de usuario |
| POST | `/api/authenticate` | Público | Inicio de sesión; devuelve el JWT |
| GET | `/api/account` | JWT | Datos del usuario autenticado |
| GET | `/api/professionals/{id}/availability?date=YYYY-MM-DD` | JWT | Turnos disponibles |
| POST | `/api/reservations` | JWT | Inicia una reserva (hold) |
| GET | `/api/reservations` | JWT | Reservas propias |
| GET | `/api/reservations/{id}` | JWT | Una reserva propia |
| POST | `/api/reservations/{id}/confirm` | JWT | Confirmación inicial del hold |
| POST | `/api/reservations/{id}/phone` | JWT | Envía el teléfono solicitado |
| POST | `/api/reservations/{id}/cancel` | JWT | Cancela una reserva confirmada propia |
| GET | `/actuator/health` | Público | Estado del servicio |

Los errores se devuelven como `application/problem+json` con un `code` estable.

## Documentación
- [Máquina de estados de las reservas](docs/maquina-estados-reservas.md)
- [Modelo de datos y propiedad de los datos](docs/modelo-de-datos.md)
- [Contrato con el servicio de catálogo](docs/contrato-catalogo.md)
- [Autenticación entre servicios](docs/autenticacion-entre-servicios.md)
- [Seguridad, autenticación y autorización](docs/seguridad.md)
- [Idempotencia y recuperación](docs/idempotencia-y-recuperacion.md)
- [Timeouts, reintentos y errores](docs/errores-timeouts-reintentos.md)