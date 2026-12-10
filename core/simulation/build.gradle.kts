plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.circuitnexus.core.simulation"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

// Toolchain Java 21 (Kotlin 2.5.0 / AGP 9.4.1). Va a nivel de módulo.
kotlin {
    jvmToolchain(21)
}
