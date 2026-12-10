# Circuit Nexus — Fase 3: Simulación

**Estado:** Fase 3 (plan maestro: `plan-circuit-nexus-desde-cero.md`, 9 dic 2026).
**Entrega:** el circuito simula en tiempo real y el LED se enciende de verdad. Tocar un circuito en "Mis Circuitos" lo abre en la mesa; la simulación va en marcha por defecto (botón de pausa arriba, junto a deshacer/rehacer); los 3 ejemplos prenden sus LED y el Semáforo reparte la corriente en tres ramas.

## Qué hay en esta fase

- **Logo nuevo:** los íconos launcher se regeneraron desde el logo CN nuevo (`1000120829_108_jxyf.png`: monograma crema sobre fondo oscuro), en las 5 densidades, cuadrado y redondo.
- **Capa de datos (`core/data`):** Room 3.0.3 (`androidx.room3`, KSP) con `CircuitEntity` (id, nombre, creadoEn, modificadoEn, favorito, datosJson), `CircuitDao` (insertar, actualizar, borrar, todos, favoritos, buscar), `CircuitDatabase` y `CircuitRepository`. DataStore Preferences para los ajustes (sonidos, vibración, cuadrícula). Codec CN1: (`"CN1:"` + base64 del JSON del modelo) con modelos `@Serializable` y tests unitarios.
- **Home real (`feature/home`):** "Mis Circuitos" con búsqueda, estrella de favorito, menú por circuito (duplicar, compartir código, borrar), botón esmeralda "+ Empezar Nuevo Circuito", y detalle de cada circuito con su información y acciones. Los 3 ejemplos (LED que parpadea, Alarma con 555, Semáforo) se siembran la primera vez que se abre la app.
- **Pestañas:** Mesa = Mis Circuitos. Circuitos = galería de ejemplos (tocar uno lo copia a Mis Circuitos). Instrumentos y Aprender = tarjetas de demostración de Fase 0 (contenido real en Fase 4/5). Ajustes = los 3 interruptores, ahora guardados de verdad.
- **Navegación + DI (`app`):** NavHost con rutas con tipos (Navigation Compose 2.10.2); la GlassBar cambia de pestaña. Koin con módulos por capa (`dataModule`, `homeModule`, `settingsModule`, `workbenchModule`). La pantalla de demostración de Fase 0 (DemoScreen) está borrada. Tocar un circuito en "Mis Circuitos" abre la mesa de trabajo (`RutaMesaTrabajo`); el botón verde crea uno vacío y lo abre; "Usar este ejemplo" lo copia y lo abre con su plantilla. La mesa es a pantalla completa (sin barra de pestañas ni botón de chispa) y su menú ⋮ trae compartir código, duplicar, favorito, información y borrar. El detalle del circuito se abre desde ese menú y su botón "Abrir en la mesa" vuelve a ella; sus conteos de piezas y cables ya son reales.

## Fase 2 (10 dic 2026): Mesa de trabajo

- **Canvas 2D OLED (`feature/workbench`):** cuadrícula con snap (1 celda = 80 unidades de mundo), pan con un dedo en vacío, zoom con pellizco y botones +/−/Centrar (escala 0.4–2.5), imán a los pines al soltar una pieza cerca de uno. La cámara se centra sola en el contenido al abrir.
- **Paleta inferior (al alcance del pulgar):** Batería, Resistencia, LED, Interruptor y Cerebro de Pulsos (555). Tocar una la pone en el centro de lo que se ve. Cada pieza se dibuja con Canvas (símbolo, nombre y valor debajo).
- **Conexión tocando dos pines:** tocar un pin lo deja esperando (ámbar) y tocar otro crea un cable ortogonal esmeralda entre ellos (ver "Fase 2 v4" abajo); tocar el mismo pin cancela; una pieza no se conecta consigo misma; no se duplica un cable que ya existe. Pulsación larga en un cable lo borra (avisa "Cable borrado").
- **Piezas colocadas:** tocar selecciona (borde esmeralda), arrastrar mueve (con snap al soltar), girar de 90° en 90° desde el panel, borrar desde el panel (borra también sus cables).
- **Ajustes rápidos en línea:** el panel de la pieza elegida muestra su ajuste principal sin jerga: deslizador de resistencia (10–10 000 Ω), voltaje (1.5–12 V) o velocidad de parpadeo (1–10 Hz); 4 colores para el LED; interruptor iOS para el Interruptor. El deslizador genera una sola acción de deshacer por arrastre.
- **Deshacer/rehacer:** 50 acciones (fotos del modelo entero).
- **Autoguardado:** cada cambio se guarda en Room a los 500 ms (mismo `datosJson`); al salir de la mesa se guarda ya mismo. Cerrar y reabrir mantiene el circuito.
- **Plantillas (`core/data`, `PlantillasCircuito`):** los 3 ejemplos traen piezas y cables. Se siembran con plantilla al instalar, y "Usar este ejemplo" también. Las filas sembradas en la Fase 1 (sin plantilla) se reconocen por el nombre al abrirlas en la mesa. Son plantillas para empezar, no circuitos simulados: el LED prende de verdad en la Fase 3.
- **Modelo (`core/data`):** `ComponenteData` ganó `rotacion` (0/90/180/270), `valor` (Ω/V/Hz/0-1) y `color` (LED 0-3); `CircuitModel` ganó `ejemploId`. Todo con valor por defecto: un JSON de Fase 1 se lee igual (test nuevo). El `tipo` ahora es un id estable (`TiposPieza`: "bateria", "resistencia", "led", "interruptor", "555"); el nombre bonito vive en `core:strings`. Tests nuevos de plantillas (cables a piezas que existen, vuelta por el codec CN1:).
- **Textos:** 35 claves nuevas en `core:strings` (127 en total; 128 con la v4); cero literales de usuario en el código. El arreglo `statusBarsPadding()` del NavHost sigue intacto: la mesa hereda ese inset, sin otro inset superior.

## Fase 2 v4 (10 dic 2026): pulido de la mesa — cables por la cuadrícula + piezas que se mueven

- **Cables ortogonales estilo Proteus (`MesaGeometria.puntosCable`):** adiós a la curva de Bézier libre que se enredaba. El cable sale de cada pin por su eje dominante (stub de media celda) y entre los dos stubs une con una L (una esquina) o, si la L cruzaría una pieza, con una Z por un carril libre a 1-2 celdas; el trazado prueba cada candidato contra los rectángulos de las piezas (`rutaLimpia`) y se queda con el primero limpio. Solo tramos horizontales y verticales, por la cuadrícula. La pulsación larga para borrar recorre los mismos tramos rectos, sin cambios. El router se simuló en Python contra las 3 plantillas + casos adversos: 0 cruces.
- **Arrastrar piezas, arreglado (un solo detector `gestosMesa` en `WorkbenchScreen`):** la causa era que el modo se decidía en el primer movimiento, cuando el dedo ya se había salido del borde de la pieza y la mesa lo tomaba como mover la cámara (por eso las piezas se sentían fijas). Ahora un solo `pointerInput` decide el modo al apoyar el dedo (pieza → arrastrar, resto → cámara) y reparte los deltas; el pellizco es cámara, el toque es un gesto que se suelta sin moverse, y la pulsación larga se dispara por tiempo aunque el dedo esté quieto. La pieza se mueve en vivo pegada al dedo; al soltar, snap a celdas + imán a pines como antes. `WorkbenchViewModel` ganó `iniciarArrastrePieza` / `moverPiezaDelta` / `moverCamara`; se borró `gestoTransformar` y la guardia de 150 ms de `tocar()`.
- **Plantillas re-acomodadas (`PlantillasCircuito`):** las 3 en cuadrícula limpia, con filas separadas y el cable de vuelta por abajo de todo (carril de retorno): LED con batería/resistencia/LED arriba y 555 abajo; Alarma igual con interruptor; Semáforo con batería y 555 a la izquierda y tres filas (roja, ámbar, verde) a la derecha. El modelo no cambia de forma: los JSON viejos de Fase 1 se leen igual.
- **Pista nueva:** con una pieza elegida, arriba se lee "Arrastra la pieza con el dedo para moverla" (`wb_hint_drag`, 128 claves en total).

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
3. El workflow `Build` deja el APK debug como artefacto (`CircuitNexus-fase2-debug`).
4. Si algo sale en rojo, copia el log y pásamelo: no se toca nada a ciegas.

Para probar la Fase 1 en el teléfono (con el APK del artefacto):
- Al abrir, "Mis Circuitos" trae los 3 ejemplos.
- Crear un circuito con el botón verde, duplicarlo, marcarlo favorito y borrarlo: todo persiste al cerrar y abrir la app.
- Cambiar los 3 interruptores de Ajustes y volver a abrir: siguen como los dejaste.
- Compartir código copia un texto que empieza por `CN1:`.

Para probar la Fase 2 en el teléfono (la prueba del plan):
- Tocar "LED que parpadea" en "Mis Circuitos": la mesa abre con batería, Cerebro de Pulsos, resistencia y LED ya puestos y conectados.
- Armar solo con el dedo un circuito nuevo: botón verde → tocar Batería, Resistencia y LED en la paleta → tocar el pin de la batería y luego el de la resistencia, y así hasta cerrar el círculo → todo queda conectado.
- Arrastrar una pieza: se mueve y cae en la cuadrícula; soltarla con un pin cerca del pin de otra pieza los deja unidos.
- Girar una pieza, cambiar su resistencia con el deslizador y el color del LED: se ve en la mesa.
- Deshacer y rehacer: vuelven los cambios.
- Pulsación larga en un cable: lo borra.
- Salir de la mesa y volver a entrar (o cerrar la app): el circuito sigue como lo dejaste.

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
- **Serialización: cada módulo que la usa declara plugin Y dependencia.** `kotlinx-serialization-json` en `core:data` es `implementation` (NO transitiva): en la Fase 1 v2 `feature:home` usaba `Json` directo sin declararla y el build falló (`Unresolved reference 'json'`); `app` tenía el mismo hueco. Regla: si un módulo usa `kotlinx.serialization` en su código, su `build.gradle.kts` lleva `alias(libs.plugins.kotlin.serialization)` + `implementation(libs.kotlinx.serialization.json)`.
- **Koin con parámetros:** un ViewModel que necesita un id se declara `viewModel { (id: Long) -> MiViewModel(id, get(), ...) }` y la pantalla lo pide con `koinViewModel { parametersOf(id) }` (`org.koin.core.parameter.parametersOf`).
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

## Checklist de Fase 2

- [ ] Los dos workflows en verde (incluye los tests del codec CN1: y de las plantillas).
- [ ] Tocar un circuito en "Mis Circuitos" abre la mesa; el botón verde crea uno vacío y lo abre.
- [ ] Los 3 ejemplos abren con piezas y cables ya puestos.
- [ ] Armar LED + resistencia + batería solo con el dedo (paleta, tocar dos pines para conectar).
- [ ] Arrastrar piezas con snap e imán a los pines; girar y borrar funcionan.
- [ ] El panel rápido cambia resistencia, voltaje, velocidad y color del LED.
- [ ] Deshacer/rehacer, zoom (pellizco y botones), pulsación larga borra el cable.
- [ ] Salir y volver (o cerrar la app): el circuito persiste.
- [ ] El menú ⋮ de la mesa (compartir, duplicar, favorito, información, borrar) funciona; el detalle vuelve a la mesa.
- [ ] Los títulos ya no quedan tapados por la barra del sistema (arreglo `statusBarsPadding`).

## Pulido v6 (10 dic 2026, después de la v5 en verde de Build)

Tres arreglos, nada de Fase 3:

1. **Pines desalineados al rotar** (`MesaGeometria.kt`, `rotarPunto`): al
   girar 90°/270° el rectángulo es alto×ancho, así que el centro nuevo
   es (alto/2, ancho/2), no el viejo (ancho/2, alto/2). Con el centro
   viejo una resistencia 2×1 con el pin derecho en (2, 0.5) caía en
   (1, 1.5) en vez de (0.5, 2), abajo-centro. El 555 se salvaba porque
   es cuadrado (ancho == alto, el centro no cambia). Como
   `posicionPinCeldas` es la única fuente de posiciones, el arreglo
   alinea a la vez el dibujo, los extremos de los cables y el toque.
   Verificado en simulación: 5 piezas × 4 rotaciones, todos los pines
   en el borde del cuerpo.
2. **Colores por polaridad, estilo PROTO** (`MesaGeometria.kt`,
   `DibujoMesa.kt`, `PartesCatalogo.kt`, `Color.kt`): el positivo es
   rojo como en PROTO y como las bananas del multímetro; el negativo /
   retorno es azul. Pin + de la batería rojo, pin − azul; cable rojo
   si su extremo más cercano está más cerca del + que del − (BFS sobre
   pines: cables + interior de piezas de 2 pines), azul si al revés,
   verde esmeralda si empatan o no hay camino. La batería NO se
   atraviesa (+ y − no están conectadas por dentro) y el 555 tampoco.
   Solo es color por lado, NO voltaje real: eso llega en Fase 3 con el
   simulador.
3. **Lint en rojo** (`SettingsScreen.kt`): el Toast de "Más idiomas
   próximamente" leía el texto con `context.getString()` dentro del
   Composable (error `LocalContextGetResourceValueCall`). Ahora el
   texto se lee arriba con `stringResource(...)` y el onClick solo usa
   el String ya resuelto. Los demás `context.getString` del árbol
   están en ViewModels o en manejadores de evento / `LaunchedEffect`,
   que lint no marca (la v5 solo reportó este error).

## Parte A — v7 (10 dic 2026): el lint de la v6, corregido de verdad

Dos fallos distintos en la v6, sin mezclarlos:

1. **El fallo del BUILD era transitorio, no era código.** El `build.gradle.kts` raíz, el `settings.gradle.kts` y el `gradle/libs.versions.toml` son IDÉNTICOS entre la v5 y la v6 (diff vacío, comprobado en los dos zips: solo cambian 5 archivos Kotlin), y el workflow de Lint de las 14:03 resolvió los plugins y compiló bien. El run de Build de las 14:02 falló resolviendo `org.jetbrains.kotlin.plugin.compose:2.5.0` por un momento de red/repositorio en ese run. NO se tocó ningún archivo de build, catálogo ni settings por esto: un commit nuevo vuelve a correr ambos workflows y listo.
2. **El fallo de LINT era real: 15 sitios, no 8.** El log decía 8 errores pero el grep real muestra 15 `context.getString(...)` dentro de Composables. Los 15 se corrigieron igual: el texto se lee arriba en composición con `stringResource(...)` y el onClick/Toast solo usa el String ya resuelto. El aviso dinámico de la mesa (`wb_wire_deleted`) cambió de bando: el `WorkbenchViewModel` emite ahora el String YA RESUELTO (ahí lint no marca) y la pantalla solo lo muestra. `LocalContext.current` queda solo para `Toast.makeText` y el portapapeles, nunca para leer recursos. Después del arreglo, `context.getString` en `src/main` solo queda en ViewModels (11 sitios: 5 en `WorkbenchViewModel`, 6 en `HomeViewModel`), donde está bien.
   - `WorkbenchScreen.kt`: 91 (aviso dinámico, ahora String del ViewModel), 192 (código copiado), 206 (copia creada), 359 (circuito borrado), 569 (etiqueta del portapapeles).
   - `HomeScreen.kt`: 124 (circuito creado), 177 (copia creada), 185 (código copiado), 193 (circuito borrado), 320 (etiqueta del portapapeles).
   - `ExamplesScreen.kt`: 83 (ejemplo guardado).
   - `CircuitDetailScreen.kt`: 146 (código copiado), 169 (copia creada), 219 (circuito borrado), 257 (etiqueta del portapapeles).
   - En ViewModels, SIN TOCAR: `WorkbenchViewModel.kt` (nombres de ejemplo, nombre de la copia, aviso resuelto) y `HomeViewModel.kt` (nombres, descripciones, nombre nuevo, prefijo de copia).

## Fase 3 (10 dic 2026): Simulación

- **Motor MNA en Kotlin puro (`core:simulation`, sin dependencias Android):** punto de operación DC + transitorio por pasos de 50 ms. Nodos por union-find sobre pines unidos SOLO por cables (el interior de una pieza NO une sus pines: si lo hiciera, la resistencia quedaría cortocircuitada; la lógica de "unir por dentro" de la v6 era solo para pintar los cables). Resolución por eliminación de Gauss con pivoteo parcial. Modelos: batería (fuente de voltaje 1,5–12 V), resistencia (conductancia), interruptor (cerrado ≈ 0,01 Ω, abierto = circuito abierto), LED (dos tramos: apagado bajo Vf = 2 V, encendido con Vf + 2 Ω; da 9 V + 330 Ω + LED ≈ 21 mA y 2,0 V, como la ley de Ohm). Capacitor/inductor/op-amp NO están en la paleta: el motor queda listo con el modelo acompañante del trapecio (`ModeloAcompanante`), sin inventar piezas nuevas.
- **555, modelo de comportamiento (no el chip por dentro):** su salida (pin 3) es una fuente de voltaje entre su pin 8 y su pin 3, como la etapa de salida real: arriba el pin 3 queda unido al pin 8 (sale Vcc), abajo queda a 0 V. Así la corriente del LED sale de la batería, pasa por el pin 8 y el pin 3, y la batería mide su corriente real (unos 63 mA en el Semáforo). Alterna a la frecuencia puesta (1–10 Hz, mitad del tiempo arriba). Vcc es la batería que alimenta su pin 8 (también a través de un interruptor cerrado, como en la Alarma); si el pin 8 no está alimentado, la salida no se mueve. Los pines 2, 4, 5, 6 y 7 no se modelan. El consumo propio del 555 no se cuenta.
- **Play/pausa en la mesa (arriba, junto a deshacer/rehacer):** en marcha por defecto al entrar; el motor avanza de 50 ms en 50 ms y el 555 alterna; en pausa todo se congela (tiempo, parpadeo y partículas).
- **Partículas de energía (`DibujoMesa.dibujarParticulas`):** puntitos blancos con halo cian que viajan por la polilínea del cable, en el sentido convencional (+ a −, el signo lo da la corriente de cada cable) y a velocidad proporcional a la corriente real (unos 21 mA dan unos 250 px/s). Solo en marcha y con corriente.
- **LED encendido/apagado:** el LED brilla con un halo de su color cuando pasa corriente suficiente (más de 1 mA); apagado cuando no. El 555 con la salida arriba también cuenta como encendido en su panel.
- **Valores en vivo:** en el panel de la pieza elegida se lee su voltaje y su corriente reales, sin jerga ("Voltaje: 2,0 V · Corriente: 21 mA", con coma decimal).
- **Aviso de peligro:** LED directo a la batería sin resistencia (corriente por encima de ~30 mA) → texto visible en rojo ("¡Cuidado! El LED puede quemarse sin resistencia") + Toast, y el LED se marca con el borde en rojo. No bloquea nada.
- **Tests unitarios (`core:simulation`, 10 tests):** serie con ley de Ohm (9 V, 330 Ω, LED → ≈ 21 mA, mismo valor en los 3 cables y en el sentido +→−), LED con 1k (≈ 7 mA, sin peligro), LED directo (peligro), interruptor abierto (0 mA) y cerrado (21 mA), 555 que alterna a 1 Hz (prende/apaga/prende) y sin alimentación (no prende), Semáforo (3 ramas de 21 mA, batería ≈ 63 mA), circuito vacío/sin batería (no se rompe) y modelo acompañante del capacitor (G = 2·C/dt). Además, `verify_fase3.py` transcribe el motor a Python y corre los 6 casos con los mismos números.
- **Textos:** 4 claves nuevas en `core:strings` (132 en total), todas en español y sin jerga. Sin dependencias nuevas: solo JUnit para los tests del motor (ya estaba en el catálogo) y `feature:workbench` depende ahora de `core:simulation`.

## Fase 3 v8 (10 dic 2026): el motor, arreglado de verdad + perillas estilo PROTO

La v7 salió verde de Build a la primera, pero Lint & Test falló con 6 de 10 tests del motor en rojo, y en el teléfono todos los síntomas apuntaban a lo mismo: "Voltaje: 12,0 V · Corriente: 0 mA", LEDs estáticos aunque el voltaje cambiaba 9↔0 V, sin aviso de peligro al quitar la resistencia y sin partículas. El reloj sí funcionaba (el número cambiaba), así que el problema era el motor, no el tick.

1. **Causa raíz (una línea, `MotorSimulacion.kt`, `voltajePieza`):** devolvía V(b) − V(a), pero la rama del LED define su corriente de "a" a "b" (I = G·(Va − Vb − Vf)), así que el voltaje que enciende el LED es Va − Vb. En serie el LED veía −9 V y nunca llegaba a Vf = 2 V: ninguna rama tenía corriente. Ahora `voltajePieza` devuelve V(a) − V(b). La batería y el 555 se miden aparte y no se tocaron; el panel muestra |V|, así que el número no cambia de magnitud. Lección: la transcripción en Python de la v7 usaba Va − Vb (lo correcto) mientras el Kotlin tenía Vb − Va, y nadie comparó ambas: esta vez `verify_fase3_v8.py` verifica explícitamente que el Kotlin y la transcripción coinciden en ese signo, y la transcripción corre los 10 tests número por número.
2. **Partículas más densas, estilo PROTO (`DibujoMesa.kt`):** una cada 90 px (antes 220), halo cian más grande y visible. Con corriente real (más de 0,5 mA) aparecen; en pausa se congelan porque el tiempo se congela.
3. **Perillas estilo PROTO (`Perilla.kt`, reutilizable):** el Slider deprecado se fue (eso quita su warning). Perilla circular de 270° que se gira con el dedo; el valor grande va en el centro. Voltaje 1,5–12 V en pasos de 0,1 V (5,0 V sí se alcanza), frecuencia del 555 1–10 Hz en pasos de 0,1 Hz, resistencia 10–10.000 Ω en escala logarítmica (precisa abajo, llega a 10 kΩ; se muestra como 330 Ω, 1 kΩ, 10 kΩ) y se redondea a 3 cifras significativas al soltar. Al soltar, el valor queda guardado (mismo autosave) y el motor recalcula en vivo.
4. **Potencia en el panel:** como PROTO, el panel muestra I, V y P ("Voltaje: 2,0 V · Corriente: 21 mA · Potencia: 42 mW"). Las unidades nuevas (mW, W, kΩ) viven en `core:strings` (135 claves en total).

## Fase 4 (10 dic 2026): instrumentos (multímetro + osciloscopio) + rangos amplios

Un solo zip: la Fase 4 con la mejora de rangos dentro (Urieel: no entregar la v9 por separado). Verificación en `hidden_files/fase1/verify_fase4.py` (en verde, secciones 1–14).

1. **Rangos amplios (petición de Urieel):** batería 0,1–120 V, por tramos: la mitad de la perilla es 0,1–12 V en pasos de 0,1 V y la otra mitad 12–120 V en pasos de 1 V (5,0 V en ~0,206 del recorrido, 12 V en la mitad, 120 V al final). Resistencia 10 Ω–1 GΩ en escala logarítmica de 8 décadas (1 kΩ en 1/4, 1 MΩ en 5/8, 1 GΩ al final). Formatos adaptativos: corriente nA/µA/mA/A, potencia nW/µW/mW/W, resistencia Ω/kΩ/MΩ/GΩ. El motor aguanta los extremos: 1 GΩ → ~5 nA (no 7 nA: la conductancia mínima a tierra del motor, 1e-9 S, se lleva ~2 nA cuando la resistencia es de 1 GΩ), LED apagado y sin peligro; 120 V con 330 Ω → ~0,355 A y peligro; 0,1 V → LED apagado con 0 mA. Todo con tests nuevos.
2. **Texto de valores en vivo, robusto:** el panel pasa de una línea de 3 valores a dos líneas (V · I, y P debajo), cada una con `maxLines = 1`, para que nunca se solape aunque los números cambien de longitud (21,1 mA ↔ 0,0 mA, 120 V).
3. **Aviso de peligro, verificado (sin cambio):** la lógica estaba bien. El aviso salta por la corriente de CADA LED > 30 mA (no por el total de la batería) y se recalcula en cada tick, así que desaparece al bajar la corriente (no es pegajoso). El Toast de la captura (batería 8,0 V y 0,0 mA) era un resto de un momento a 12 V: a 12 V cada LED del Semáforo lleva (12−2)/332 ≈ 30,1 mA, justo por encima del umbral, así que el aviso era legítimo ahí. Ojo: a 12 V el aviso parpadea con el 555 y el Toast puede volver a salir en cada ciclo.
4. **Multímetro (dos modos, dos sondas, como el de verdad):** botón Speed en la barra de la mesa; tocar pone bananas que se enganchan a los pines con el mismo imán que los cables. Modo Voltaje: las dos sondas en dos pines cualesquiera (en paralelo) y lee la diferencia, con signo; si son los dos pines de una pieza, también su corriente y su resistencia; continuidad = están conectados; RMS alterno cuando la señal alterna. Modo Corriente: se mide EN SERIE — el usuario quita el cable con la pulsación larga y pone la banana roja en el pin de donde salía y la negra en el pin a donde llegaba; el multímetro puentea el hueco con un cable virtual (conductor ideal) en la simulación y lee la corriente de esa rama (21 mA en serie con 330 Ω + LED). Si las dos sondas caen en dos pines ya conectados por el circuito (los dos lados de la batería, los dos lados de una pieza), es un cortocircuito: la tarjeta muestra el aviso grande en rojo (\"¡Cortocircuito! La corriente se mide en serie, abriendo el circuito, no en paralelo\"), sin romper la simulación. HOLD congela la lectura; MÍN/MÁX sigue el valor principal (voltaje o corriente según el modo). Las sondas se dibujan en el lienzo (banana roja, banana negra, cable del aparato entre ellas con el cuerpo en el medio; en serie, partículas por el cable del multímetro).
5. **Osciloscopio:** pantalla completa encima de la mesa, con el mismo ViewModel (mismo reloj, mismo búfer: 400 muestras a 10 ms = 4 s). Hasta 4 canales a elegir (por defecto la salida del 555 y el + de la batería; los pines se llaman igual que en el multímetro, con `NombresPin.kt` compartido). Base de tiempo 20/50/100/200 ms por cuadro; disparo por subida en el nivel medio del canal 1, colocado a 2 cuadros de la izquierda; dos cursores que se arrastran con el dedo, con Δt y ΔV; medidas automáticas Vpp, frecuencia y periodo calculadas sobre todo el búfer de 4 s (en una ventana de 1 s una onda de 1 Hz solo tiene una subida y la frecuencia saldría 0). Verificación del plan: el osciloscopio muestra la onda cuadrada del 555 al parpadear.
6. **Pestaña Instrumentos, ya no demo:** dos tarjetas que abren el último circuito con el multímetro o el osciloscopio puestos, más la lista de circuitos (tocar uno abre la mesa normal). `InstrumentsViewModel` + `InstrumentsModule` (Koin), ruta `RutaMesaTrabajo` con `sonda` y `osciloscopio`.
7. **Tests:** 15 nuevos (motor 13 en total: 3 extremos; `MultimetroTest` 8: puente 21 mA, sin puente no hay lectura, batería y resistencia en paralelo = corto, hueco = serie válida, voltaje 9 V en paralelo, resistencia por sus pines, RMS 4,5 V; `AnalisisOndaTest` 4: cuadrada a 1 Hz y a 10 Hz con Vpp 9 V y frecuencia exacta, disparo en el índice 300, señal fija sin frecuencia ni disparo). 199 claves en `core:strings`. La transcripción en Python del `verify_fase4.py` comprueba el puente (21 mA), la regla del cortocircuito y los extremos con los mismos números que el Kotlin.

## Checklist de la Fase 4

- [ ] Los dos workflows en verde (Build + Lint & Test, con los 25 tests de `core:simulation`).
- [ ] Perilla de la batería llega a 0,1 V y a 120 V; perilla de resistencia llega a 1 GΩ.
- [ ] Multímetro en modo Corriente: quitar un cable del serie, poner la roja donde salía y la negra donde llegaba → lee 21 mA; poner las dos sondas en la batería → aviso de cortocircuito en rojo, sin romper nada.
- [ ] Multímetro en modo Voltaje: dos sondas en la batería → 9 V, sin error.
- [ ] Osciloscopio con el 555 a 1 Hz y a 10 Hz: se ve la onda cuadrada, Vpp 9,0 V, frecuencia 1,0 Hz / 10,0 Hz.
- [ ] Pestaña Instrumentos: las tarjetas abren el último circuito con cada instrumento; la lista abre la mesa normal.
- [ ] LED directo a 120 V → aviso de peligro; resistencia a 1 GΩ → el panel lee nA, no \"0,0 mA\".

## Checklist del pulido v6

- [ ] Los dos workflows en verde (Build + Lint & Test).
- [ ] Girar cada pieza a vertical (resistencia, LED, batería,
      interruptor, 555): los pines quedan pegados al cuerpo y los
      cables salen de ellos.
- [ ] El pin + de la batería se ve rojo y el − azul.
- [ ] Cables: rojo del lado positivo, azul de retorno, verde el resto.
- [ ] En Ajustes, tocar la fila "Idioma" muestra el aviso de siempre.

## Checklist de la Fase 3

- [ ] Los dos workflows en verde (Build + Lint & Test, con los 10 tests del motor).
- [ ] Abrir "LED que parpadea": el LED parpadea a 1 Hz (prende y apaga solo).
- [ ] Armar batería + resistencia 330 Ω + LED: el LED prende y el panel dice "Voltaje: 2,0 V · Corriente: 21 mA".
- [ ] Quitar la resistencia (LED directo a la batería): sale el aviso "¡Cuidado! El LED puede quemarse sin resistencia" y el LED se marca en rojo.
- [ ] Abrir la Alarma con el interruptor abierto: el LED no prende; cerrarlo lo pone a parpadear.
- [ ] Semáforo: las tres luces prenden y la batería lleva unos 63 mA en total.
- [ ] Pausa: las partículas y el parpadeo se congelan; play: vuelven a moverse.
- [ ] Las partículas van del + al − y más rápido cuanta más corriente pasa.

## Checklist de la v8

- [ ] Los dos workflows en verde (Build + Lint & Test, con los 10 tests del motor).
- [ ] El LED parpadea a 1 Hz y más rápido a 10 Hz (la perilla de velocidad llega a 10,0 Hz).
- [ ] La perilla de voltaje llega a 5,0 V exactos y la de resistencia a 1 kΩ y a 10 kΩ.
- [ ] El panel muestra la potencia ("Potencia: 42 mW" con 9 V, 330 Ω y LED).
- [ ] Las partículas se ven densas por los cables y se congelan en pausa.
