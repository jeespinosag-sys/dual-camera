# Dual Camera

App Android que hace dos fotos seguidas: primero con la cámara delantera (selfie) y luego con la trasera.
El selfie queda sobre la foto trasera, abajo a la izquierda; se puede arrastrar a cualquier sitio y cambiar de
tamaño (pellizcando o con la barra "Tamaño del selfie"). Después puedes aplicar un filtro, añadir accesorios
(orejas de animales, sombreros…) y guardar el resultado en la galería (carpeta Pictures/DualCamera).

También tiene modo **Vídeo**: graba un vídeo con la cámara delantera y luego otro con la trasera
(se guardan como dos archivos en Movies/DualCamera).

## Compilar el AAB con GitHub Actions
1. Sube los cambios a la rama `main` del repositorio.
2. En GitHub: pestaña **Actions** → **Build Release AAB** (se ejecuta con cada push, o con "Run workflow").
3. Cuando termine, abre la ejecución y descarga el artefacto **DualCamera-release-aab** (contiene el AAB para Google Play).

Si no están configurados los secrets de firma (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`),
el AAB sale sin firmar y Google Play lo rechazará.

## Anuncios (AdMob)
- ID de la app: ya está en `AndroidManifest.xml`.
- Los IDs de las unidades de anuncio están en `app/src/main/java/com/espinosag/dualcamera/AdsConfig.kt`.
- En depuración (`BuildConfig.DEBUG`) se usan anuncios de prueba de Google. En la build de publicación se usan los reales.
  Ojo: si instalas la versión de release en tu móvil, verás anuncios reales; no hagas clic en ellos.
- Anuncio de inicio (App open): al abrir la app. Banner: en la pantalla de la galería.

## Requisitos
Android 10 (API 29) o superior. Compilada con targetSdk 35.

## Icono
El icono (dos cámaras) está en `app/src/main/res/drawable/ic_launcher_foreground.xml`.
