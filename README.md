# Circuit Nexus — Fase 1: Núcleo + Home

**Estado:** Fase 1 (plan maestro: `plan-circuit-nexus-desde-cero.md`, 9 dic 2026).
**Entrega:** la app abre, muestra tus circuitos y guarda. Home real, base de datos, ajustes guardados y código CN1: para compartir.

## Qué hay en esta fase

- **Logo nuevo:** los íconos launcher se regeneraron desde el logo CN nuevo (`1000120829_108_jxyf.png`: monograma crema sobre fondo oscuro), en las 5 densidades, cuadrado y redondo.
- **Capa de datos (`core/data`):** Room 3.0.3 (`androidx.room3`, KSP) con `CircuitEntity` (id, nombre, creadoEn, modificadoEn, favorito, datosJson), `CircuitDao` (insertar, actualizar, borrar, todos, favoritos, buscar), `CircuitDatabase` y `CircuitRepository`. DataStore Preferences para los ajustes (sonidos, vibración, cuadrícula). Codec CN1: (`"CN1:"` + base64 del JSON del modelo) con modelos `@Serializable` y tests unitarios.
- **Home real (`feature/home`):** "Mis Circuitos" con búsqueda, estrella de favorito, menú por circuito (duplicar, compartir código, borrar), botón esmeralda "+ Empezar Nuevo Circuito", y detalle de cada circuito con su información y acciones. Los 3 ejemplos (LED que parpadea, Alarma con 555, Semáforo) se siembran la primera vez que se abre la app.
- **Pestañas:** Mesa = Mis Circuitos. Circuitos = galería de ejemplos (tocar uno lo copia a Mis Circuitos). Instrumentos y Aprender = tarjetas de demostración de Fase 0 (contenido real en Fase 4/5). Ajustes = los 3 interruptores, ahora guardados de verdad.
- **Navegación + DI (`app`):** NavHost con rutas con tipos (Navigation Compose 2.10.2); la GlassBar cambia de pestaña. Koin con módulos por capa (`dataModule`, `homeModule`, `settingsModule`). La pantalla de demostración de Fase 0 (DemoScreen) está borrada.
- La mesa de trabajo (canvas) es la Fase 2: el detalle del circuito lo dice claro por ahora.

## Fase 1 v2 (9 dic 2026): Koin BOM + módulo de textos

- **Koin BOM en `core:data` — CORREGIDO.** La v1 falló en Actions (`Could not find io.insert-koin:koin-core:.` y `koin-android:.`, versión vacía): `core:data` declaraba `koin-core` y `koin-android` sin la plataforma del BOM de Koin, y esas entradas del catálogo no llevan versión (la versión la pone el BOM). Se añadió `implementation(platform(libs.koin.bom))` en `core:data`, y se auditó el resto: todos los módulos que usan artefactos Koin o Compose ya declaran su plataforma.
- **Nuevo módulo `core:strings` (regla desde ahora).** TODOS los textos que ve el usuario viven en `core/strings/src/main/res/values/strings.xml` (español, 92 claves): pantallas, pestañas, Toasts, nombres y descripciones de los ejemplos, errores del código CN1: y `app_name`. Las pantallas usan `stringResource(...)` con el alias `import com.circuitnexus.core.strings.R as StringsR`; fuera de un Composable se usa `getString()`. Los ejemplos apuntan a claves (`EjemploDef.nombreRes/descripcionRes`) y el codec solo dice QUÉ falló (`CodecError`); el texto lo resuelve la pantalla (`codecErrorStringRes`, Fase 6). No se tocó el flag `nonTransitiveRClass`: se usa el alias.
- **Idioma (decisión 9 dic 2026).** El selector de idioma vive en Ajustes. En esta v2 es solo una fila "Idioma" que muestra "Español": al tocarla avisa "Más idiomas próximamente" (todavía no hay selector porque solo existe ES). Las traducciones (EN/PT/FR, modelo HyperNexus) llegan después como `values-en/`, `values-pt/` y `values-fr/` en `core:strings`, con LAS MISMAS claves.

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
| compileSdk / targetSdk / minSdk | 37.1 / 37 / 26 |
| Java | 21 |

Fuentes: notas de Kotlin 2.5.0 (2 dic 2026), post oficial de Compose noviembre '26 (BOM 2026.11.01/2026.12.00), Koin 4.2.2, Room 3.0.3, Navigation 2.10.2, Miuix en Maven Central, ProfileInstaller 1.4.1 (docs oficiales). Compatibilidad cruzada con la tabla oficial de Kotlin/AGP/Gradle.

## Cómo se verifica (en GitHub, sin PC)

1. Sube esta carpeta a un repo nuevo en GitHub (rama `main`).
2. Ve a la pestaña **Actions**: deben salir en verde los dos workflows (`Build` y `Lint & Test`).
3. El workflow `Build` deja el APK debug como artefacto (`CircuitNexus-fase1-debug`).
4. Si algo sale en rojo, copia el log y pásamelo: no se toca nada a ciegas.

Para probar la Fase 1 en el teléfono (con el APK del artefacto):
- Al abrir, "Mis Circuitos" trae los 3 ejemplos.
- Crear un circuito con el botón verde, duplicarlo, marcarlo favorito y borrarlo: todo persiste al cerrar y abrir la app.
- Cambiar los 3 interruptores de Ajustes y volver a abrir: siguen como los dejaste.
- Compartir código copia un texto que empieza por `CN1:`.

No hay `gradlew` ni `gradle-wrapper.jar` en este zip a propósito: los workflows usan `gradle/actions/setup-gradle` con Gradle 9.6.0 directamente. Para compilar en un PC, genera el wrapper con `gradle wrapper --gradle-version 9.6.0`.

## Puertas de verificación de esta fase (lo que puede salir rojo)

- **Room 3.0.3 exige un driver SQLite explícito.** `Room.databaseBuilder(...).setDriver(AndroidSQLiteDriver())` con `androidx.sqlite:sqlite-framework:2.7.1`. Sin `setDriver`, la app se cae al abrir la base de datos (no es un error de compilación, es en el teléfono). Room 3 no tiene `room-ktx`: los Flow viven en `room3-runtime`.
- **Koin 4.x: el DSL de ViewModel cambió de paquete.** Se usa `org.koin.core.module.dsl.viewModel` (de koin-core), NO `org.koin.androidx.viewmodel.dsl.viewModel` (en desuso). Y `koinViewModel()` es `org.koin.compose.viewmodel.koinViewModel` (viene con koin-androidx-compose).
- **Rutas con tipos:** `NavDestination.hasRoute` se importa como `androidx.navigation.NavDestination.Companion.hasRoute` y se usa con la clase (`hasRoute(RutaMesa::class)`).
- **Miuix 0.9.4 + Compose 1.13.1:** Miuix está como dependencia en `core/ui` para probar que resuelve junto a Compose 1.13.1, pero todavía no se usa ninguna API de Miuix en código (a propósito). Si la resolución falla: plan B = BOM 2026.09.00 (Compose 1.12.1, conjunto probado de BakaSU); plan C = Miuix 0.9.5 estable cuando salga. El blur progresivo de Compose 1.13 cubre lo básico aunque Miuix falle.
- **Kotlin integrado de AGP 9 (built-in) — CORREGIDO en v2.** La v1 falló en Actions porque `org.jetbrains.kotlin.android` ya NO se puede aplicar con AGP 9.4.1 (no era un aviso, es un error). La v2 lo quita de todos los módulos, de la raíz y del catálogo, y usa `kotlin { compilerOptions { jvmTarget = JVM_21 } }` + `compileSdk { version = release(37) }`, según la guía oficial de migración de Google. Los plugins de Compose y de serialización (2.5.0) siguen declarándose y son los que fijan KGP 2.5.0.
- **KSP 2.3.12:** KSP 2.x ya no va atado a la versión de Kotlin; 2.3.12 es la versión que se usa con Kotlin 2.5.0.
- **compileSdk 37.1 — CORREGIDO en v3.** Compose 1.13.1 exige compilar contra API 37.1 o superior (lo comprueba `checkAarMetadata`). Todos los módulos usan `compileSdk { version = release(37) { minorApiLevel = 1 } }`. targetSdk se queda en 37 y minSdk en 26. AGP instala la plataforma 37.1 en CI automáticamente.
- **Koin BOM: cada módulo que usa Koin o Compose debe declarar su plataforma.** Las entradas `koin-core`, `koin-android`, `koin-androidx-compose` y los artefactos de Compose no llevan versión en el catálogo: la versión la pone el BOM (`platform(...)`). Si un módulo declara el artefacto sin la plataforma, Gradle resuelve versión vacía y el build falla (`Could not find io.insert-koin:koin-core:.`). Le pasó a `core:data` en la Fase 1 v1; auditado en v2: todos los módulos la declaran.
- **Iconos extendidos — CORREGIDO en v3.** Folder, GridView, School y Speed no están en material-icons-core sino en material-icons-extended (añadido al catálogo y a app; versión gestionada por el BOM). Además, `IosSwitchRow` tiene `modifier` como último parámetro, así que sus llamadas deben pasar `onCheckedChange` nombrado, no como lambda final.

## Checklist de Fase 0

- [x] Los dos workflows en verde.
- [x] El APK debug se descarga del artefacto.
- [x] La app abre en el teléfono y se ve la pantalla de demostración (barra flotante, tarjetas, switches verdes).
- [x] Inventario de funciones revisado (nada del proyecto viejo perdido de vista).

## Checklist de Fase 1

- [ ] Los dos workflows en verde (incluye los tests del codec CN1:).
- [ ] La app abre y "Mis Circuitos" trae los 3 ejemplos.
- [ ] Crear, duplicar, favoritar y borrar un circuito persiste al cerrar la app.
- [ ] La búsqueda encuentra circuitos por nombre.
- [ ] "Compartir código" copia un texto que empieza por `CN1:`.
- [ ] La galería de Circuitos copia un ejemplo a "Mis Circuitos".
- [ ] Los 3 interruptores de Ajustes se quedan como los dejaste al volver a abrir.
- [ ] El logo nuevo se ve nítido en el launcher.
- [ ] Las 5 pestañas cambian de pantalla; el detalle vuelve atrás.
- [ ] En Ajustes, la fila "Idioma" muestra "Español" y al tocarla avisa que vendrán más idiomas.
