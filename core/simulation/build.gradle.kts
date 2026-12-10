plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.circuitnexus.core.simulation"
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
}

// Kotlin con AGP 9 (built-in): sin plugin kotlin-android, el compilador
// lo pone AGP. jvmTarget explícito con compilerOptions (guía oficial).
kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21
    }
}
