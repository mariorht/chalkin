# Chalkin Android nativa — plan de trabajo

Estado: en desarrollo en la rama `feat/android-native`.
No se despliega nada a producción desde esta rama.

## Decisiones cerradas

- App en `android/`, paquete `es.chalkin.app`, nombre visible **Chalkin**.
- Kotlin + Jetpack Compose + Room + WorkManager + Retrofit/OkHttp +
  kotlinx.serialization + Hilt. Monolito modular.
- `minSdk 29`, `targetSdk 36`.
- Licencia AGPL-3.0; se reutiliza el módulo BLE GPL-3.0 de `chalkin_sense`
  manteniendo atribución.
- La PWA sigue existiendo para iOS/escritorio. La app nativa es la vía Android.
- Distribución inicial por APK/GitHub Releases y actualización manual.
  Se reutiliza el keystore de Chalkin Sense.
- Sin CI de Android por ahora. El deploy de `main` excluirá `android/`.
- Español e inglés. Diseño Chalkin flat/editorial + componentes de Sense.
- 5 pestañas como la web: Inicio, Yo, Feed, Stats, Gyms. Entrenar desde Inicio.
  Sense se conecta dentro de la sesión; el laboratorio queda en Perfil/Ajustes.

## Alcance

### Entrenamiento offline

- Sesiones de gimnasio y de casa.
- Bloques, ejercicios y reps de Chalkin Sense.
- Catálogo completo de gimnasios y grados cacheado.
- Sesión activa persistida y reanudable.
- Se puede crear una sesión offline y añadir operaciones aditivas a una sesión
  ya existente en el servidor.
- No se editan ni borran offline sesiones ya sincronizadas en v1.

### Online

- Feed, amigos, solicitudes, stats, Wrapped y ligas requieren red.
- Etiquetado de bloques de liga solo online.
- Perfil completo con foto.
- Borrado de cuenta duro con contraseña y confirmación escrita.
- Strava: conectar/desconectar y subir sesión.
- Admin, invitaciones y edición de gimnasios: paridad con la web.

### Notificaciones

- Sin FCM ni push remoto.
- Solo notificaciones locales:
  - servicio Sense en primer plano;
  - error de sincronización.
- Solicitudes/feed se actualizan al abrir la app.
- Se retira el push web actual (está desactivado).

## Sincronización

- IDs de cliente (`client_uuid`) por sesión, bloque, ejercicio y rep.
- `POST /api/sync` acepta varias sesiones por llamada (límite 50).
- Transaccional por sesión: una sesión inválida no tumba el resto.
- Cada sesión nueva puede traer sus bloques, ejercicios y reps.
- Operaciones aditivas sobre sesiones existentes mediante `session_id`.
- Reintentos idempotentes.
- Horas de inicio/fin enviadas por el cliente en UTC, validadas.
- Política de conflicto: last-write-wins en ediciones online.
- Bajada de datos bajo demanda con los endpoints actuales; cursor incremental
  más adelante.
- Logout conserva datos locales bloqueados; aviso y opción de sincronizar.
- Token caducado: se puede seguir grabando offline; login para sincronizar.

## Auth

- Refresh tokens para web y móvil: access 30 min, refresh 90 días, cookie
  HttpOnly + SameSite=Strict + Origin en web y token cifrado en la app.
- Access 30 min, refresh 90 días, rotado y revocable.
- Web: refresh en cookie HttpOnly + Secure + SameSite=Strict; access en memoria.
  Endpoints de refresh/logout con comprobación de Origin.
- Móvil: login con `client=mobile`; refresh en el body y almacenado cifrado.
- Migración web: forzar un login una vez.
- Room normal; tokens cifrados con Android Keystore. Backup Android desactivado.

## Chalkin Sense

- Reutilizar `SenseProtocol`, `SenseBleClient` y `ForceMetrics`.
- Servicio en primer plano para grabar con pantalla apagada.
- Reps ligadas a ejercicio local y sincronizadas.
- Laboratorio local en v1 (sin sincronizar medidas sueltas).
- Auto-conexión al último sensor y calibración TARA/CAL/GETCAL.
- No se pide exclusión de optimización de batería.

## Fases

1. Backend: `client_uuid`, timestamps, `/api/sync`, refresh tokens y tests.
2. Esqueleto Android: Gradle, Hilt, Room, red, auth, catálogo.
3. Núcleo offline: sesión, bloques, ejercicios, sync, historial.
4. Sense nativo y servicio en primer plano.
5. Stats, Wrapped nativo, feed/amigos, ligas y gimnasios.
6. Perfil completo, borrado de cuenta, notificaciones locales.
7. Admin, invitaciones, edición de gimnasios y Strava.
8. QA en Pixel/Nothing, APK y release interna.

La release 1.0 pública se hará cuando esté todo lo acordado; habrá builds
internas por fase.

## Estado de la primera base

Implementado en esta rama:

- Migración `018_add_client_uuids` y `client_uuid` en sesiones, bloques,
  ejercicios y reps.
- `started_at`/`ended_at` reales en el alta de sesiones.
- Creación idempotente en los endpoints existentes.
- `POST /api/sync` por lotes, transaccional por sesión, con creación y
  operaciones aditivas; actualiza `ended_at` de sesiones ya sincronizadas.
- Tests de sync e idempotencia (8 casos nuevos; suite completa en verde).
- Proyecto Android `es.chalkin.app` con Compose, Hilt, Room, Retrofit,
  WorkManager y DataStore cifrado.
- Login, catálogo de gimnasios/grados cacheado, sesiones offline, bloques,
  historial, sync automático y pantalla de laboratorio Sense.
- CI de deploy excluye `android/` y artefactos.

Estado actual (paridad con la web):

- Servicio BLE en primer plano, notificaciones locales y sesión Sense.
- Admin (usuarios, invitaciones, gimnasios y ligas), invitaciones y CRUD de
  gimnasios con presets Básico/Extendido/V-Scale/Font/Circuito, verificación y
  coordenadas.
- Target SDK 36, minSdk 29 y migraciones Room reales (1→2).
- Calendario con `/stats/activity-calendar`, racha real y navegación mensual.
- Puntos de liga al editar, acumulado semanal por participante y detalle con
  restricciones.
- Ubicación de gimnasios con mapa OpenStreetMap, además de geocodificación.
- Tarjeta PNG compartible de sesión, campos avanzados de ejercicios (mano,
  agarre, canto, lastre) y captura de reps de Chalkin Sense (guarda y sincroniza,
  con peso automático en levantamiento).
- Feed y perfil abren la sesión editable propia; amigos abren su perfil.
- Sync aplica ediciones offline por `client_uuid` sin romper la idempotencia.

Pendiente inmediato:

- Pruebas en dispositivo real; el emulador está verificado.
- Revisar el mapa en un móvil real (WebView + Leaflet).

