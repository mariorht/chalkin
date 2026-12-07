# Publicar una versión de Chalkin Android

La app se distribuye como APK en GitHub Releases. La propia app consulta un
manifiesto (`version.json`) y avisa cuando hay una versión nueva, con un enlace
para descargarla. No usa Obtainium ni instala nada en silencio.

## Requisitos

- GitHub CLI autenticado: `gh auth login`.
- JDK 21 y Android SDK 36.
- Una vez: keystore de release y `android/keystore.properties`.

## 1. Crear el keystore (solo la primera vez)

```bash
keytool -genkeypair -v \
  -keystore android/chalkin-release.jks \
  -alias chalkin \
  -keyalg RSA -keysize 4096 -validity 10000
```

Copia `android/keystore.properties.example` a `android/keystore.properties` y
rellena las contraseñas. No subas ninguno de los dos al repositorio.

**Guarda el `.jks` y las contraseñas en un sitio seguro.** Si se pierden, no se
podrán publicar actualizaciones instalables sobre la app existente.

## 2. Publicar

```bash
cd android
./release.sh 1.0.0 1
```

Opcionalmente, con notas:

```bash
./release.sh 1.0.1 2 ../RELEASE_NOTES.md
```

El script:

1. Compila `assembleRelease` contra `https://www.chalkin.es/`.
2. Comprueba que el APK esté firmado.
3. Genera `dist/android/chalkin.apk` y `dist/android/version.json`.
4. Crea la release `android-v<versión>-<versionCode>`.
5. Sube los assets con nombres estables:
   - `chalkin.apk`
   - `version.json`

## 3. Cómo avisa la app

La app pide:

```
https://github.com/mariorht/chalkin/releases/latest/download/version.json
```

y compara `versionCode` con el de la app instalada. Si es mayor, muestra un
diálogo con las novedades y un botón **Descargar** que abre el APK en el
navegador. El usuario instala el APK manualmente.

- Comprobación automática: al arrancar, como máximo una vez cada 6 horas, solo
  en builds release.
- Comprobación manual: **Editar perfil → Versión → Buscar actualización**.
- “Más tarde” no vuelve a mostrar el aviso para esa misma versión; la siguiente
  versión sí avisa.
- El manifiesto se sirve como asset de la release, así que **no consume la API
  de GitHub** ni depende de sus límites de peticiones.

## Contrato de la release

- La release debe estar marcada como **Latest**; `release.sh` usa `--latest`.
- No marcar como prerelease.
- Los assets deben llamarse exactamente `chalkin.apk` y `version.json`.
- `versionCode` debe ser mayor que el de la versión publicada anteriormente.
- El `applicationId` y la clave de firma deben ser siempre los mismos.

## Probar una instalación

La build debug (`Chalkin Dev`) y la release (`Chalkin`) usan el mismo
`applicationId` pero distinta firma. Para pasar de una a otra hay que
desinstalar la primera. Antes de desinstalar, sincroniza las sesiones locales.

## Seguridad

- El APK se descarga por HTTPS desde GitHub Releases.
- El manifiesto también se sirve por HTTPS.
- La app no instala nada automáticamente: abre el enlace y Android pide
  confirmación.
- No cambies la clave de firma entre releases.
