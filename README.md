# Chalkin 🧗

[![Tests](https://github.com/mariorht/chalkin/actions/workflows/run-tests.yml/badge.svg)](https://github.com/mariorht/chalkin/actions/workflows/run-tests.yml)
[![Deploy](https://github.com/mariorht/chalkin/actions/workflows/deploy.yml/badge.svg)](https://github.com/mariorht/chalkin/actions/workflows/deploy.yml)
[![Android](https://img.shields.io/github/v/release/mariorht/chalkin?label=Android&color=FF6B35)](https://github.com/mariorht/chalkin/releases)
[![License](https://img.shields.io/badge/license-AGPL--3.0-blue)](LICENSE)

Chalkin registra sesiones de bloque, guarda tus avances y te compara con tus
amigos. Web y app Android nativa sobre la misma API.

- **Web:** [chalkin.es](https://chalkin.es)
- **Android:** [GitHub Releases](https://github.com/mariorht/chalkin/releases)
- **API:** FastAPI + SQLite + Docker
- **Licencia:** AGPL-3.0

## Qué incluye

- **Sesiones:** bloques, vías de cuerda, problemas de placas LED (Kilter,
  MoonBoard, Tension, Shiny Wall...), tipos de actividad, entrenamiento
  complementario, Chalkin Sense y tarjetas para compartir.
- **Progreso:** dashboard, estadísticas separadas por disciplina, calendario de
  actividad, gráfica de 8 semanas, grados máximos y Wrapped.
- **Social:** amigos, solicitudes, feed, perfiles públicos y ranking de amigos.
- **Gimnasios:** catálogo, mapas, sistemas de grados, cuerda y placas.
- **Competiciones:** ligas por gimnasio, ranking total/semanal y gráficas
  acumuladas por participante.
- **Administración:** usuarios, invitaciones, verificación de gimnasios y CRUD
  de ligas.
- **Android:** app nativa con sesiones offline, sincronización, Chalkin Sense
  por BLE y aviso de actualizaciones.
- **Strava:** conexión y subida de sesiones desde el servidor.
- **Web Push:** notificaciones si se configuran las claves VAPID.

## Stack

- **Backend:** FastAPI, SQLAlchemy, Alembic, Pydantic.
- **Web:** HTML, CSS y JavaScript sin framework; OpenStreetMap/Leaflet.
- **Base de datos:** SQLite por defecto; SQLAlchemy permite PostgreSQL.
- **Android:** Kotlin, Jetpack Compose, Hilt, Room, Retrofit/OkHttp,
  WorkManager y BLE.
- **Infraestructura:** Docker Compose, Nginx, GitHub Actions y backups de
  SQLite antes de cada deploy.

## Estructura

```text
.
├── src/
│   ├── app/
│   │   ├── core/          # configuración, seguridad y dependencias
│   │   ├── models/        # modelos SQLAlchemy
│   │   ├── routers/       # API y páginas
│   │   ├── schemas/       # esquemas Pydantic
│   │   ├── services/      # lógica de stats, wrapped, competiciones...
│   │   └── static/        # CSS, JS, iconos, SDK y plantillas web
│   ├── alembic/           # migraciones
│   └── requirements.txt
├── android/               # app nativa (ver android/README.md)
├── tests/                 # suite del backend
├── nginx/                 # configuración del proxy
├── docker-compose.yml     # desarrollo con Docker
├── docker-compose.prod.yml
└── .github/workflows/     # tests y deploy
```

## Desarrollo local

### Opción A: entorno virtual

```bash
./setup_venv.sh
cp .env.example src/.env
cd src
source ../venv/bin/activate
alembic upgrade head
uvicorn app.main:app --reload --host 0.0.0.0 --port 8001
```

También puedes usar `./start_venv.sh` después de configurar la base de datos.

- Web: http://localhost:8001
- Documentación de la API: http://localhost:8001/docs
- ReDoc: http://localhost:8001/redoc

### Opción B: Docker

```bash
cp .env.example .env
docker compose up -d --build
docker compose exec api alembic upgrade head
```

La web y la API quedan en http://localhost:8001.

### Variables de entorno

En local, el backend lee `src/.env`. Con Docker, Compose lee el `.env` de la raíz.

| Variable | Uso |
| --- | --- |
| `SECRET_KEY` | Firma de JWT y cifrado de tokens. Obligatoria en producción. |
| `DEBUG` | `true` en local, `false` en producción. |
| `DATABASE_URL` | `sqlite:///./chalkin.db` por defecto. |
| `ACCESS_TOKEN_EXPIRE_MINUTES` | Duración del access token (30 min). |
| `REFRESH_TOKEN_EXPIRE_DAYS` | Duración del refresh token (90 días). |
| `COOKIE_SECURE` | `true` en producción (HTTPS). |
| `STRAVA_CLIENT_ID` / `STRAVA_CLIENT_SECRET` | Integración con Strava. |
| `STRAVA_REDIRECT_URI` | Callback HTTPS de Strava. |
| `VAPID_PUBLIC_KEY` / `VAPID_PRIVATE_KEY` | Web Push. |
| `DATA_DIR` / `UPLOAD_DIR` | Datos persistentes y subidas. |

Puedes ver todas las claves en [`.env.example`](.env.example).

## Tests

```bash
./run_tests.sh
# o
source venv/bin/activate
PYTHONPATH=./src python -m pytest -q tests
```

La suite actual cubre autenticación, refresh tokens, sesiones, bloques,
ejercicios, sync, estadísticas, social, gimnasios, grados, competiciones,
invitaciones, admin, borrado de cuenta y Strava.

Android tiene su propio flujo de verificación en
[`android/README.md`](android/README.md): `assembleDebug` y `lintDebug`.

## API

La referencia completa está en `/docs`. Los grupos principales son:

- Autenticación, perfil, foto y borrado de cuenta.
- Gimnasios, grados y catálogo.
- Sesiones, bloques, ejercicios y reps de Sense.
- Sync offline (`POST /api/sync`).
- Estadísticas, calendario, Wrapped y ranking de amigos.
- Social, feed y perfiles públicos.
- Competiciones y ligas.
- Invitaciones, notificaciones y administración.
- Strava.

### Disciplinas y placas

Un gimnasio puede tener bloque, cuerda y varias placas LED (Kilter, MoonBoard,
Tension, Shiny Wall u Otra). La información de placas es solo descriptiva:
Chalkin no se conecta al hardware. Al añadir una placa o activar la cuerda, el
backend crea una escala editable por defecto (V-Scale/Font para placas y
francesa 4a–9a para cuerda). Una misma sesión puede mezclar las tres
disciplinas; las ligas siguen siendo solo de bloque. Las estadísticas y el feed
separan bloque, cuerda y placas, y `GET /api/gyms/{id}/grades` devuelve solo
bloque salvo que se pida `discipline=all` (compatibilidad con clientes
antiguos).

### Entrenamientos de fingerboard

Chalkin incluye rutinas de hangboard reutilizables. Cada rutina tiene bloques
con series, repeticiones, segundos de trabajo y descansos (entre reps, entre
series y entre bloques). Hay un catálogo de plantillas del sistema de solo
lectura y cada usuario puede duplicarlas o crear sus propias rutinas privadas.
El temporizador guiado guarda cada bloque completado como un ejercicio de la
sesión; si Chalkin Sense ya está conectado, captura automáticamente la fuerza de
cada intervalo de trabajo. Al terminar un bloque el temporizador se detiene y,
al pulsar play, hace una preparación de 10 segundos antes de empezar el
siguiente bloque. Las rutinas se gestionan en `/workouts` y la API expone
`/api/workouts` (CRUD y duplicado).

## Android

La app nativa está en [`android/`](android/README.md). Se distribuye como APK
firmado desde GitHub Releases y comprueba el manifiesto `version.json` para
avisar de nuevas versiones.

- Debug: **Chalkin Dev** (API local).
- Release: **Chalkin** (`https://www.chalkin.es/`).
- Instalación y firma: [`android/RELEASE.md`](android/RELEASE.md).

La web muestra un banner de descarga cuando se abre desde un navegador Android.

## Chalkin Sense

Chalkin Sense es el dinamómetro BLE de tracción del ecosistema: célula de carga
de 200 kg, ADC de 24 bits, ESP32-C3 y muestreo de 175/330 SPS. Mide fuerza
máxima, RFD y TUT, y se integra en las sesiones de Chalkin para registrar reps
de entrenamiento complementario.

Es un proyecto open source / open hardware: firmware y software bajo GPL-3.0,
PCB y mecánica bajo CERN-OHL-S-2.0. El proyecto, la documentación y sus propias
releases están en [mariorht/chalkin_sense](https://github.com/mariorht/chalkin_sense)
y [chalkin_sense/releases](https://github.com/mariorht/chalkin_sense/releases).

[Vídeo promocional de Chalkin Sense](https://github.com/mariorht/chalkin_sense/releases/download/hw-caja-mini-v3/chalkin_sense_promo.mp4).

## Deploy

El deploy es automático:

1. Se hace merge/push a `main`.
2. GitHub Actions ejecuta los tests.
3. El workflow de deploy copia el commit al servidor por SSH.
4. Se crea un backup de SQLite, se reconstruye Docker y se ejecutan las
   migraciones de Alembic.
5. Se comprueba `https://chalkin.es/health`.

El servidor no hace `git pull`: recibe el código desde el runner. `.env`,
certificados, base de datos y `data/` viven solo en el servidor.

Comandos útiles:

```bash
ssh usuario@servidor
cd ~/chalkin
docker compose -f docker-compose.prod.yml ps
docker compose -f docker-compose.prod.yml logs -f api
```

Los backups de la base de datos se guardan en `~/db_backup` y se conservan los
30 más recientes. Para una copia completa del volumen existe `backup.sh`.

## Licencia

Chalkin se distribuye bajo **AGPL-3.0**; consulta [`LICENSE`](LICENSE). El
cliente BLE y las métricas de Chalkin Sense se reutilizan de `chalkin_sense`
bajo **GPL-3.0**, conservando sus avisos en el código.
