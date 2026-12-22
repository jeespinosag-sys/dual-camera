package com.espinosag.dualcamera

/**
 * Configuración de los anuncios.
 *
 * En las builds de depuración (Android Studio, ejecutar en tu móvil) se usan los anuncios de
 * PRUEBA de Google, para no hacer clic en tus propios anuncios por error. En la build de
 * publicación (release, la que genera GitHub Actions para Google Play) se usan los REALES.
 */
object AdsConfig {
    val USE_TEST_ADS: Boolean = true
   /* val USE_TEST_ADS: Boolean = BuildConfig.DEBUG */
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
