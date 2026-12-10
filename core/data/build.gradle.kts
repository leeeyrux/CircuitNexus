plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.circuitnexus.core.data"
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

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(project(":core:strings"))
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    // Room 3.0.3 exige un driver SQLite explícito (AndroidSQLiteDriver).
    implementation(libs.androidx.sqlite.framework)
    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    // Koin: el módulo de datos (dataModule) usa androidContext().
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.core)
    implementation(libs.koin.android)

    testImplementation(libs.junit)
}

// Kotlin con AGP 9 (built-in): sin plugin kotlin-android, el compilador
// lo pone AGP. jvmTarget explícito con compilerOptions (guía oficial).
kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21
    }
}
