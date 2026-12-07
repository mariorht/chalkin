# Chalkin Android

App nativa de Chalkin, en desarrollo en la rama `feat/android-native`.
Esta rama no despliega nada al servidor: el workflow de deploy solo actúa sobre `main`.

## Estado actual

Primera vertical funcional:

- Login contra la API de Chalkin.
- Catálogo de gimnasios y grados cacheado en Room para usar sin red.
- Inicio y reanudación de sesiones.
- Registro de bloques offline.
- Cola de sincronización con WorkManager y reintento al recuperar red.
- `POST /api/sync` idempotente con `client_uuid`.
- Historial y stats básicas locales.
- Dashboard, stats (total, año y amigos), feed, perfil, gyms, ligas y
  detalle de sesión con la estética web.
- Wrapped nativo con las mismas tarjetas que la web: portada, números,
  gimnasio, grados, estilo, meses, constancia, progresión, tribu, liga y cierre.
- Ranking de amigos por gimnasio con leyenda, barras por grado y totales.
- Mis sesiones agrupadas por mes, con acceso al detalle de cada sesión.
- Registro inline de bloques (color y estado) en la sesión activa.
- Laboratorio Chalkin Sense: permisos, escaneo, conexión y fuerza en vivo
  reutilizando el cliente BLE de `chalkin_sense`.

Pendiente de las siguientes fases: feed/amigos, ligas, Wrapped nativo,
perfil completo, notificaciones locales, servicio BLE en primer plano,
admin/invitaciones/Strava y refresh tokens.

## Requisitos

- JDK 21.
- Android SDK Platform 35 y Build Tools 35.
- Emulador o móvil Android 10+.

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_HOME=$HOME/Android/Sdk
cd android
```

## Backend local

Arranca Chalkin en el puerto 8001:

```bash
cd src
source ../venv/bin/activate
alembic upgrade head
uvicorn app.main:app --host 0.0.0.0 --port 8001
```

La app de debug apunta por defecto a `http://10.0.2.2:8001/`, que es el host
desde el emulador Android.

Para un móvil físico puedes:

- usar `adb reverse tcp:8001 tcp:8001` y compilar con
  `-PchalkinApiUrl=http://127.0.0.1:8001/`, o
- compilar con la IP LAN del ordenador:
  `-PchalkinApiUrl=http://192.168.x.x:8001/`.

```bash
./gradlew :app:assembleDebug -PchalkinApiUrl=http://192.168.1.50:8001/
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

El manifest permite HTTP en claro solo para esta fase de desarrollo local.

## Build

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_HOME=$HOME/Android/Sdk
./gradlew :app:assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.

## Notas

- `targetSdk` está en 35; antes de publicar en Play hay que subirlo a 36.
- Room usa migración destructiva en desarrollo; se sustituirá por migraciones
  reales antes de la release.
- El servicio BLE en primer plano, las notificaciones locales y el refresh
  token llegarán en las siguientes fases.
