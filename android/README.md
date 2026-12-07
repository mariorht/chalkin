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
- Mis sesiones agrupadas por mes, con acceso al detalle de cada sesión,
  descarga bajo demanda de las creadas en la web y borrado.
- Amigos: búsqueda, solicitudes, aceptar/rechazar, eliminar y acceso al perfil
  público desde el feed.
- Feed con amigos, fotos, detalle remoto de sesión y acceso al perfil.
- Gimnasios: crear, editar y gestionar grados (alta, edición y borrado).
- Ligas: lista y detalle con ranking total y por semana.
- Entrenamiento complementario: ejercicios con series, reps, peso y notas,
  incluidos en la sincronización offline.
- Sesiones con título, subtítulo y notas, y subida a Strava si está conectado.
- Borrado de cuenta con contraseña y confirmación escrita.
- Administración para usuarios admin: búsqueda de usuarios y enlaces de
  reseteo, invitaciones, verificación de gimnasios y CRUD de ligas.
- Edición de sesiones terminadas: reabrir, borrar/editar bloques y ejercicios,
  mostrar notas y etiquetar bloques de liga.
- Invitaciones para cualquier usuario, con copiar/compartir.
- Strava: estado, conexión, desconexión y subida de sesiones.
- Dashboard con gráfica de las últimas 8 semanas; feed paginado.
- Wrapped con año seleccionable desde el resumen del dashboard.
- Gimnasios: eliminar (admin) y archivar/restaurar grados.
- Enlace a soporte y ayuda.
- Tarjeta PNG 1080×1920 de Wrapped para compartir.
- Perfil editable: nombre, email, gimnasio, foto y cambio de contraseña.
- Refresh tokens: access de 30 minutos y refresh de 90 días cifrado; la web
  usa cookie HttpOnly + SameSite=Strict y acceso solo en memoria.
- Registro inline de bloques (color y estado) en la sesión activa, edición de
  título y borrado de sesión.
- Laboratorio Chalkin Sense con servicio en primer plano mientras el sensor
  está conectado.
- Notificación local cuando la sincronización deja sesiones pendientes.

Pendiente de las siguientes fases: perfil de cuenta y borrado, Strava,
admin/invitaciones y migraciones reales de Room.

## Requisitos

- JDK 21.
- Android SDK Platform 36 y Build Tools 36.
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
desde el emulador Android. La build de debug se llama **Chalkin Dev** para no
confundirla con la PWA de `chalkin.es` instalada en el mismo móvil.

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

- `compileSdk` y `targetSdk` están en 36.
- Room tiene migración 1→2 (subtítulo y ejercicios); el resto del esquema sigue
  usando migración destructiva en desarrollo.
- El servicio BLE en primer plano mantiene la conexión mientras la app está en
  segundo plano; el sensor sigue siendo el mismo cliente BLE de `chalkin_sense`.


## Publicar versiones

Consulta `RELEASE.md` para firmar el APK y publicarlo en GitHub Releases con el manifiesto de actualizaciones.
