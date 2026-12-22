plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.espinosag.dualcamera"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.espinosag.dualcamera"
        minSdk = 29
        targetSdk = 36
        versionCode = 10
        versionName = "1.4.5"
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    bundle {
        language {
            enableSplit = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    val camerax = "1.3.1"
    implementation("androidx.camera:camera-core:$camerax")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-view:$camerax")
    implementation("androidx.camera:camera-video:$camerax")

    // Compra "Quitar anuncios" (Google Play Billing; la versión 8 es la exigida ahora)
    implementation("com.android.billingclient:billing:8.0.0")

    // Vídeo final con el selfie y los accesorios superpuestos
    val media3 = "1.3.1"
    implementation("androidx.media3:media3-common:$media3")
    implementation("androidx.media3:media3-effect:$media3")
    implementation("androidx.media3:media3-transformer:$media3")

    // ListenableFuture (lo usa CameraX); los anuncios traen una versión vacía que lo hacía desaparecer
    implementation("com.google.guava:guava:31.1-android")

    // Anuncios (AdMob) y consentimiento de privacidad (obligatorio en la UE)
    implementation("com.google.android.gms:play-services-ads:23.3.0")
    implementation("com.google.android.ump:user-messaging-platform:2.2.0")
}
