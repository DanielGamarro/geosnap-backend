# GeoSnap Attendance Backend

## Fichajes protegidos

El inicio de sesión usa `POST /api/v1/auth/login` con email y contraseña. Las contraseñas almacenadas deben tener hash BCrypt; BCrypt solo procesa los primeros 72 bytes UTF-8 y el backend rechaza contraseñas que excedan ese límite. La respuesta contiene un JWT de tipo Bearer, válido durante 15 minutos. Las rutas privadas requieren la cabecera `Authorization: Bearer <token>`. No hay registro público: las cuentas y sus membresías deben ser provisionadas por un proceso administrativo de confianza.

El backend necesita `JWT_SECRET` en el archivo `.env` (no se debe guardar en Git). Debe ser una clave aleatoria de al menos 32 bytes codificada en Base64; por ejemplo, puede generarse con `openssl rand -base64 32`. El servicio falla al arrancar si falta la clave, no es Base64 válido o es demasiado corta. En producción, guarda el secreto en un gestor de secretos y usa HTTPS.

Ejemplo de petición para registrar un fichaje:

```json
{
  "companyId": "UUID de la empresa",
  "workLocationId": "UUID de la ubicación de trabajo",
  "clientRequestId": "identificador estable generado por la app",
  "type": "CHECK_IN",
  "occurredAt": "2026-11-27T08:00:00Z",
  "latitude": 37.2831,
  "longitude": -5.925,
  "accuracyMeters": 4.5
}
```

`POST /api/v1/attendance` obtiene el usuario del JWT, no de un ID enviado por el móvil. Comprueba que usuario y empresa estén activos, que exista una membresía activa y que la ubicación pertenezca a esa empresa. Calcula la distancia Haversine respecto a la ubicación y su radio configurado, y guarda tanto los fichajes aceptados como los intentos fuera del radio. Responde `201` para `VALID` y `422` para `OUTSIDE_RADIUS`.

La app debe reutilizar el mismo `clientRequestId` al reintentar una sincronización. Una repetición con el mismo contenido devuelve el resultado persistido sin duplicarlo; reutilizar el identificador con datos diferentes devuelve `409`. La restricción única de la base de datos sigue siendo la última defensa frente a peticiones concurrentes.

`occurredAt`, coordenadas y precisión proceden del dispositivo y no son prueba criptográfica de hora o ubicación. `recordedAt` lo genera el servidor. La comprobación de membresía y el geofence son controles del servidor, pero la detección de GPS simulado, captura de cámara, verificación de evidencias S3, limitación de intentos de login, renovación/revocación de tokens y aprovisionamiento administrativo requieren trabajo adicional antes de producción.
