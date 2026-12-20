# Dual Camera

App Android que hace dos fotos seguidas: primero con la cámara delantera (selfie) y luego con la trasera.
El selfie queda sobre la foto trasera, abajo a la izquierda; se puede arrastrar a cualquier sitio y cambiar de
tamaño (pellizcando o con la barra "Tamaño del selfie"). Después puedes aplicar un filtro, añadir accesorios
(orejas de animales, sombreros…) y guardar el resultado en la galería (carpeta Pictures/DualCamera).

También tiene modo **Vídeo**: graba un vídeo con la cámara delantera y luego otro con la trasera
(se guardan como dos archivos en Movies/DualCamera).

## Compilar el APK con GitHub Actions
1. Sube todo el contenido de este proyecto a la rama `main` del repositorio.
2. En GitHub: pestaña **Actions** → **Build APK** (se ejecuta solo con cada push, o con "Run workflow").
3. Cuando termine, abre la ejecución y descarga el artefacto **DualCamera-debug-apk** (contiene el APK).

## Anuncios (AdMob)
- ID de la app: ya está en `AndroidManifest.xml`.
- Los IDs de las unidades de anuncio están en `app/src/main/java/com/dualcamera/app/AdsConfig.kt`.
  Mientras `USE_TEST_ADS = true` se usan anuncios de prueba de Google.
- Antes de publicar: pega los IDs reales de las unidades (llevan "/" en medio) y pon `USE_TEST_ADS = false`.
- Anuncio de inicio (App open): al abrir la app. Banner: en la pantalla de la galería.

## Requisitos
Android 10 (API 29) o superior.

## Icono
El icono (dos cámaras) está en `app/src/main/res/drawable/ic_launcher_foreground.xml`.
