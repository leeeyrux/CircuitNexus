# Circuit Nexus — Fase 0: Cimientos

**Estado:** Fase 0 (plan maestro: `plan-circuit-nexus-desde-cero.md`, 9 dic 2026).
**Entrega:** app vacía que compila en verde, con la estructura de módulos y el sistema de diseño. Nada de funciones todavía.

## Qué hay en esta fase

- Carpeta nueva, Gradle + catálogo de versiones (`gradle/libs.versions.toml`).
- Estructura de módulos: `app`, `core/ui`, `core/data`, `core/simulation`, `core/common`, `feature/home`, `feature/workbench`, `feature/instruments`, `feature/learn`, `feature/parts`, `feature/settings`, `baselineprofile`.
- CI: workflows de Build y de Lint & Test (`.github/workflows/`).
- Sistema de diseño en `core/ui`: colores OLED, formas, tipografía, `CircuitCard`, `InfoRow`, `IosSwitch` (estilo iOS, verde al activar), `SegmentedPills` (selector como el de GPU/CPU), `GlassBar` (barra flotante tipo píldora, estilo ReSukiSU/BakaSU) y `SparkleButton`.
- `MainActivity` con una pantalla de demostración del sistema de diseño (se reemplaza en Fase 1 por el Home real).
- Inventario completo de funciones del proyecto viejo: `INVENTARIO-FUNCIONES.md`.

## Stack (verificado 9 dic 2026)

| Pieza | Versión |
|---|---|
| Kotlin | 2.5.0 |
| AGP / Gradle | 9.4.1 / 9.6.0 |
| Compose BOM | 2026.12.00 (Compose 1.13.1, Material 3 1.5.0) |
| Koin BOM | 4.2.2 |
| Room | 3.0.3 (`androidx.room3`, KSP) |
| Navigation Compose | 2.10.2 |
| DataStore Preferences | 1.1.1 |
| Miuix | 0.9.4 (estable) |
| ProfileInstaller | 1.4.1 |
| compileSdk / targetSdk / minSdk | 37 / 37 / 26 |
| Java | 21 |

Fuentes: notas de Kotlin 2.5.0 (2 dic 2026), post oficial de Compose noviembre '26 (BOM 2026.11.01/2026.12.00), Koin 4.2.2, Room 3.0.3, Navigation 2.10.2, Miuix en Maven Central, ProfileInstaller 1.4.1 (docs oficiales). Compatibilidad cruzada con la tabla oficial de Kotlin/AGP/Gradle.

## Cómo se verifica (en GitHub, sin PC)

1. Sube esta carpeta a un repo nuevo en GitHub (rama `main`).
2. Ve a la pestaña **Actions**: deben salir en verde los dos workflows (`Build` y `Lint & Test`).
3. El workflow `Build` deja el APK debug como artefacto (`CircuitNexus-fase0-debug`).
4. Si algo sale en rojo, copia el log y pásamelo: no se toca nada a ciegas.

No hay `gradlew` ni `gradle-wrapper.jar` en este zip a propósito: los workflows usan `gradle/actions/setup-gradle` con Gradle 9.6.0 directamente. Para compilar en un PC, genera el wrapper con `gradle wrapper --gradle-version 9.6.0`.

## Puertas de verificación de esta fase (lo que puede salir rojo)

- **Miuix 0.9.4 + Compose 1.13.1:** Miuix está como dependencia en `core/ui` para probar que resuelve junto a Compose 1.13.1, pero todavía no se usa ninguna API de Miuix en código (a propósito). Si la resolución falla: plan B = BOM 2026.09.00 (Compose 1.12.1, conjunto probado de BakaSU); plan C = Miuix 0.9.5 estable cuando salga. El blur progresivo de Compose 1.13 cubre lo básico aunque Miuix falle.
- **Kotlin integrado de AGP 9 (built-in) — CORREGIDO en v2.** La v1 falló en Actions porque `org.jetbrains.kotlin.android` ya NO se puede aplicar con AGP 9.4.1 (no era un aviso, es un error). La v2 lo quita de todos los módulos, de la raíz y del catálogo, y usa `kotlin { compilerOptions { jvmTarget = JVM_21 } }` + `compileSdk { version = release(37) }`, según la guía oficial de migración de Google. Los plugins de Compose y de serialización (2.5.0) siguen declarándose y son los que fijan KGP 2.5.0.
- **KSP 2.3.12:** KSP 2.x ya no va atado a la versión de Kotlin; 2.3.12 es la versión que se usa con Kotlin 2.5.0.
- **compileSdk 37.1 — CORREGIDO en v3.** Compose 1.13.1 exige compilar contra API 37.1 o superior (lo comprueba `checkAarMetadata`). Todos los módulos usan `compileSdk { version = release(37) { minorApiLevel = 1 } }`. targetSdk se queda en 37 y minSdk en 26. AGP instala la plataforma 37.1 en CI automáticamente.
- **Iconos extendidos — CORREGIDO en v3.** Folder, GridView, School y Speed no están en material-icons-core sino en material-icons-extended (añadido al catálogo y a app; versión gestionada por el BOM). Además, `IosSwitchRow` tiene `modifier` como último parámetro, así que sus llamadas deben pasar `onCheckedChange` nombrado, no como lambda final.

## Checklist de Fase 0

- [ ] Los dos workflows en verde.
- [ ] El APK debug se descarga del artefacto.
- [ ] La app abre en el teléfono y se ve la pantalla de demostración (barra flotante, tarjetas, switches verdes).
- [ ] Inventario de funciones revisado (nada del proyecto viejo perdido de vista).
