plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.circuitnexus.core.ui"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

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

// Kotlin con AGP 9 (built-in): sin plugin kotlin-android, el compilador
// lo pone AGP. jvmTarget explícito con compilerOptions (guía oficial).
kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21
    }
}
