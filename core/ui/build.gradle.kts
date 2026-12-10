plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.circuitnexus.core.ui"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    // Miuix 0.9.4: puerta de verificación de Fase 0.
    // Está como dependencia para probar que resuelve junto a Compose 1.13.1,
    // pero todavía no se usa ninguna API de Miuix en código (llega en Fase 2/6).
    // Si la resolución falla: plan B = BOM 2026.09.00, plan C = Miuix 0.9.5 estable.
    implementation(libs.miuix.ui)
    implementation(libs.miuix.squircle)
}

// Toolchain Java 21 (Kotlin 2.5.0 / AGP 9.4.1). Va a nivel de módulo.
kotlin {
    jvmToolchain(21)
}
