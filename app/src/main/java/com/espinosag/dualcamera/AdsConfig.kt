package com.espinosag.dualcamera

/**
 * Configuración de los anuncios.
 *
 * Mientras USE_TEST_ADS sea true se usan los anuncios de PRUEBA de Google (seguros para
 * desarrollar). Cuando la app esté publicada en Google Play y vinculada en AdMob:
 *   1) pega abajo los IDs REALES de cada unidad de anuncio (llevan una "/" en medio,
 *      por ejemplo ca-app-pub-8946275601166136/1234567890; NO son el ID de la app, que lleva "~"),
 *   2) cambia USE_TEST_ADS a false.
 */
object AdsConfig {
    const val USE_TEST_ADS = false

    private const val TEST_APP_OPEN = "ca-app-pub-3940256099942544/9257395921"
    private const val TEST_BANNER = "ca-app-pub-3940256099942544/6300978111"
    private const val TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"

    private const val REAL_APP_OPEN = "ca-app-pub-8946275601166136/3695006185"
    private const val REAL_BANNER = "ca-app-pub-8946275601166136/8947332868"
    private const val REAL_INTERSTITIAL = "ca-app-pub-8946275601166136/4127386490"

    val appOpenUnit: String
        get() = if (USE_TEST_ADS) TEST_APP_OPEN else REAL_APP_OPEN

    val bannerUnit: String
        get() = if (USE_TEST_ADS) TEST_BANNER else REAL_BANNER

    /** Anuncio a pantalla completa que sale al guardar una foto o un vídeo. */
    val interstitialUnit: String
        get() = if (USE_TEST_ADS) TEST_INTERSTITIAL else REAL_INTERSTITIAL
}
