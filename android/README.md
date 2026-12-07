# Chalkin Android

App nativa de Chalkin para Android. Es un cliente de la API de Chalkin y
comparte datos, cuentas y sesiones con la web.

- Paquete: `es.chalkin.app`
- `minSdk 29`, `compileSdk/targetSdk 36`
- Kotlin + Jetpack Compose (Material 3)
- Distribución mediante **GitHub Releases**; la app avisa cuando hay una
  versión nueva.

## Funcionalidad

### Entrenamiento

- Inicio, reanudación y cierre de sesiones, con título, subtítulo y notas.
- Bloques con grado, estado, intentos, notas y etiquetado de liga.
- Entrenamiento complementario: series, reps, peso, protocolo, canto, mano,
  agarre, lastre y peso corporal.
- Reps de Chalkin Sense capturadas con el sensor BLE y sincronizadas.
- Tarjeta PNG de sesión para compartir.
- Historial agrupado por mes y edición/reborrado de sesiones terminadas.

### Progreso y social

- Dashboard con resumen, calendario, actividad de 8 semanas y Wrapped.
- Estadísticas totales, anuales y ranking de amigos.
- Feed de amigos, fotos, perfiles públicos y solicitudes de amistad.
- Calendario de actividad con racha de semanas.
- Wrapped nativo con las mismas tarjetas que la web y tarjeta para compartir.

### Gimnasios, ligas y administración

- Catálogo de gimnasios y grados, cacheado para usar sin red.
- Creación y edición de gimnasios, con mapa OpenStreetMap y geocodificación.
- Presets de grados: Básico, Extendido, V-Scale, Font y Circuito.
- Archivar/restaurar grados y conservar los archivados para bloques antiguos.
- Ligas: listado, detalle, ranking total/semanal y gráfica acumulada por
  participante.
- Administración: usuarios y enlaces de reseteo, invitaciones, verificación de
  gimnasios y CRUD de ligas.

### Cuenta y Strava

- Login con access token de 30 minutos y refresh token de 90 días.
- Los tokens se guardan cifrados con `EncryptedSharedPreferences`.
- Perfil editable: nombre, email, gimnasio, foto y contraseña.
- Borrado de cuenta con contraseña y confirmación escrita.
- Strava: conectar/desconectar y subir sesiones desde el servidor.
- Registro y recuperación de contraseña se hacen en la web.

### Chalkin Sense

- Laboratorio de conexión BLE y servicio en primer plano.
- Captura de fuerza, pico, RFD, TUT y duración de cada rep.
- Las reps se guardan en Room y se sincronizan con la sesión.
- El cliente BLE y las métricas se reutilizan de `chalkin_sense` (GPL-3.0).

## Arquitectura

- **UI**: Compose, navegación por pestañas y pantallas de detalle.
- **DI**: Hilt.
- **Datos locales**: Room (gimnasios, grados, sesiones, bloques, ejercicios y
  reps de Sense).
- **Red**: Retrofit/OkHttp con `kotlinx.serialization`.
- **Sincronización**: WorkManager, `POST /api/sync` transaccional por sesión e
  idempotente mediante `client_uuid`.
- **Sesión**: access token en memoria/almacén cifrado y refresh token cifrado.
- **BLE**: `SenseBleClient`, `SenseConnectionManager` y
  `SenseForegroundService`.
- **Actualizaciones**: manifiesto `version.json` de la última release de GitHub.

## Requisitos

- JDK 21.
- Android SDK Platform 36 y Build Tools 36.
- Emulador o dispositivo Android 10+.

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_HOME=$HOME/Android/Sdk
export ANDROID_SDK_ROOT=$ANDROID_HOME
cd android
```

## Desarrollo local

### Backend

```bash
cd src
source ../venv/bin/activate
alembic upgrade head
uvicorn app.main:app --host 0.0.0.0 --port 8001
```

La build de debug apunta por defecto a `http://10.0.2.2:8001/`, el host del
ordenador desde el emulador. La app de debug se llama **Chalkin Dev** para no
confundirla con la PWA de `chalkin.es`.

### Emulador

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Móvil físico

Con `adb reverse`:

```bash
adb reverse tcp:8001 tcp:8001
./gradlew :app:assembleDebug -PchalkinApiUrl=http://127.0.0.1:8001/
```

O usando la IP LAN del ordenador:

```bash
./gradlew :app:assembleDebug -PchalkinApiUrl=http://192.168.x.x:8001/
```

La build de release usa `https://www.chalkin.es/` por defecto. Se puede
sobreescribir con `-PchalkinApiUrl=...`.

## Compilar y verificar

```bash
./gradlew :app:assembleDebug
./gradlew :app:lintDebug
```

No hay suite de tests unitarios Android propia; la verificación actual es
compilación, lint y pruebas manuales. El backend tiene su propia suite.

## Release y actualizaciones

La release se firma con la misma clave que `chalkin_sense`. El keystore y
`android/keystore.properties` no se suben al repositorio. El proceso completo
está en [`RELEASE.md`](RELEASE.md).

Contrato de cada release:

- Tag `android-v<versión>-<versionCode>`.
- Assets `chalkin.apk` y `version.json`.
- Release marcada como **Latest**.
- `versionCode` siempre mayor que el anterior.
- Misma clave de firma.

La comprobación automática se hace cada 15 minutos en builds release y también
se puede forzar desde **Editar perfil → Versión → Buscar actualización**. Si hay
una versión nueva muestra las novedades y un enlace de descarga. La instalación
la confirma Android; no se instala nada en silencio.

La build de debug y la release usan el mismo `applicationId` pero distinta
firma. Para pasar de una a otra hay que desinstalar la primera.

## Offline y sincronización

- Funciona sin red para el catálogo, sesiones, bloques, ejercicios y reps de
  Sense.
- Los datos nuevos se guardan con `client_uuid` y se envían al recuperar la
  conexión.
- El pull de sesiones se hace bajo demanda al abrir el historial o el feed.
- Social, feed, estadísticas y ligas necesitan conexión.
- Las fotos de perfil y de actividad no se guardan para uso offline.

Room usa las migraciones 1→2 y 2→3. Para versiones de esquema no contempladas
sigue activo `fallbackToDestructiveMigration`.

## Permisos

- Internet y estado de red.
- Bluetooth LE: escaneo y conexión; en Android 10/11 también ubicación para el
  escaneo BLE.
- Notificaciones y servicio en primer plano para mantener el sensor conectado.
- No se usa FCM: las notificaciones son locales.

## Estructura

```text
android/app/src/main/java/es/chalkin/app/
├── data/          # repositorios, API, Room, sesión y sincronización
├── di/            # módulos de Hilt
├── notifications/ # notificaciones locales
├── sense/         # BLE, métricas y servicio en primer plano
├── sync/          # WorkManager
└── ui/            # pantallas, componentes y tema
```

## Licencia

Chalkin está bajo **AGPL-3.0** (ver [`../LICENSE`](../LICENSE)). El cliente BLE
y las métricas de Chalkin Sense se reutilizan de `chalkin_sense` bajo GPL-3.0;
sus avisos de licencia se conservan en el código.
