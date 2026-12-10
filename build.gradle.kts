// Top-level build file — Circuit Nexus Fase 0
// Sin kotlin-android: AGP 9 trae Kotlin integrado (built-in). Los plugins
// compose y serialization (2.5.0) fijan KGP 2.5.0 automáticamente.
// Los plugins se declaran aquí con apply false; cada módulo aplica los suyos.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
}
