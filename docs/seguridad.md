# Seguridad, autenticación y autorización

## Usuarios finales
- Registro público; la contraseña se guarda como **hash BCrypt** y nunca aparece en respuestas ni en logs.
- Inicio de sesión: JWT **HS256** firmado con `JWT_SECRET`, vigencia de 24 h, identidad en `sub` y roles en el claim `auth` (formato JHipster).
- Credenciales incorrectas responden siempre el mismo `401`, sin revelar si falló el usuario o la contraseña.

## Autorización
- Spring Security como *resource server*: todo endpoint, salvo registro, login y `/actuator/health`, exige un JWT válido (firma y vigencia); si no, `401`.
- **La identidad sale siempre del token**, nunca de un identificador enviado por el cliente.
- **Propiedad por usuario:** cada proceso de reserva guarda su `user_id`; consultar, confirmar, enviar el teléfono o cancelar un proceso ajeno responde `404`, igual que uno inexistente, sin revelar su existencia.

## Integraciones
- **Catálogo:** JWT de servicio (`ROLE_SERVICE`, 5 min). Ver [autenticacion-entre-servicios.md](autenticacion-entre-servicios.md).
- **Cátedra:** JWT técnico (`CATEDRA_JWT`), agregado por `CatedraClientConfig`. Nunca se expone a la aplicación móvil ni se registra en logs.
- El `.env` con secretos no se versiona; `.env.example` documenta las variables sin valores sensibles.

## Respuestas de error
Formato `problem+json` con `code`; los errores no previstos responden `500 INTERNAL_ERROR` sin detalles internos.   