# Contrato con el servicio de catálogo

## Operación
`GET {CATALOGO_API_URL}/api/professionals/{id}`

Devuelve un profesional con su categoría y sus horarios semanales vigentes, a partir de la copia local del catálogo.

## Autenticación
`Authorization: Bearer <JWT de servicio>`, emitido por `ServiceTokenProvider`:
- HS256 con el `JWT_SECRET` compartido por ambos servicios.
- `sub = turnos-service`, rol `ROLE_SERVICE` en el claim `auth`.
- Vigencia de 5 minutos; se reutiliza y se renueva 30 s antes de vencer.

Detalle y justificación: [autenticacion-entre-servicios.md](autenticacion-entre-servicios.md).

## Datos utilizados (`CatalogProfessionalResponse` → `ProfessionalAgenda`)
- Identificador, nombre completo y categoría del profesional.
- `enabled`: un profesional deshabilitado no admite nuevas reservas.
- Horarios semanales: `dayOfWeek`, `startTime`, `endTime`, `slotDurationMinutes`, `enabled`.

## Errores y timeouts (`CatalogRestAdapter`)
| Respuesta del catálogo | Resultado en turnos |
|---|---|
| `200` | Información vigente del profesional |
| `404` | `ProfessionalNotFoundException` → `404 PROFESSIONAL_NOT_FOUND` |
| Otro estado, timeout o conexión rechazada | `CatalogUnavailableException` → `503 CATALOG_UNAVAILABLE` |

Timeouts: 3 s de conexión y 5 s de respuesta. Si el catálogo no está disponible, no se inicia ninguna operación que requiera información vigente; las operaciones que usan solo datos propios siguen disponibles.