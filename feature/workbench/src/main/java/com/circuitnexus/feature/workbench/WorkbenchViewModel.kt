package com.circuitnexus.feature.workbench

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.circuitnexus.core.data.codec.PlantillasCircuito
import com.circuitnexus.core.data.db.CircuitEntity
import com.circuitnexus.core.data.db.CircuitRepository
import com.circuitnexus.core.data.model.CircuitModel
import com.circuitnexus.core.data.model.ComponenteData
import com.circuitnexus.core.data.model.TiposPieza
import com.circuitnexus.core.data.settings.SettingsRepository
import com.circuitnexus.core.simulation.CableSim
import com.circuitnexus.core.simulation.CircuitoSim
import com.circuitnexus.core.simulation.ID_CABLE_MULTIMETRO
import com.circuitnexus.core.simulation.Medicion
import com.circuitnexus.core.simulation.MotorSimulacion
import com.circuitnexus.core.simulation.Multimetro
import com.circuitnexus.core.simulation.PiezaSim
import com.circuitnexus.core.simulation.ResultadoSim
import com.circuitnexus.core.strings.R as StringsR
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.roundToInt

// Los dos modos del multímetro (Fase 4).
enum class ModoSonda { VOLTAJE, CORRIENTE }

// Lo que la mesa muestra: el circuito, la cámara, la selección y el
// pin que espera su pareja. La mesa NUNCA dibuja: solo decide.
data class WorkbenchUiState(
    val cargando: Boolean = true,
    val nombre: String = "",
    val favorito: Boolean = false,
    val modelo: CircuitModel? = null,
    val escala: Float = 1f,
    val desplazamiento: Offset = Offset.Zero,
    val seleccionId: String? = null,
    val pinPendienteId: String? = null,
    val puedeDeshacer: Boolean = false,
    val puedeRehacer: Boolean = false,
    val mostrarCuadricula: Boolean = true,
    val tamanoCanvas: IntSize = IntSize.Zero,
    // Simulación (Fase 3): en marcha por defecto al entrar a la mesa.
    val enMarcha: Boolean = true,
    val tiempoSimulacionSeg: Double = 0.0,
    val simulacion: ResultadoSim? = null,
    // Multímetro (Fase 4): dos sondas (roja y negra) que se enganchan
    // a pines, y dos modos. Voltaje se mide en paralelo (dos pines
    // cualesquiera); Corriente se mide en serie (las sondas en los
    // dos pines del hueco de un cable quitado). Si en modo Corriente
    // las sondas caen en dos pines ya conectados por el circuito,
    // es un cortocircuito (errorCortocircuito) y el puente no se mete
    // en la simulación. El mínimo y el máximo son del valor
    // principal: voltaje en modo Voltaje, corriente en Corriente.
    val sondaActiva: Boolean = false,
    val sondaModo: ModoSonda = ModoSonda.VOLTAJE,
    val sondaRoja: String? = null,
    val sondaNegra: String? = null,
    val turnoRoja: Boolean = true,
    val errorCortocircuito: Boolean = false,
    val medicion: Medicion? = null,
    val sondaNombre: String? = null,
    val medicionHold: Boolean = false,
    val medicionMin: Double? = null,
    val medicionMax: Double? = null
)

// Una muestra del osciloscopio (Fase 4): el instante y el voltaje
// de cada pin contra tierra en ese instante.
data class MuestraOnda(
    val tiempoSeg: Double,
    val voltajesPin: Map<String, Double>
)

private enum class ModoGesto { NINGUNO, CAMARA, MOVER }

// La mesa de trabajo: piezas, cables, deshacer/rehacer y autoguardado.
// Cada cambio se guarda solo en Room (debounce de medio segundo);
// cerrar y reabrir deja el circuito como estaba.
class WorkbenchViewModel(
    private val circuitoId: Long,
    private val repository: CircuitRepository,
    private val ajustes: SettingsRepository,
    private val context: Context
) : ViewModel() {

    private val _estado = MutableStateFlow(WorkbenchUiState())
    val estado: StateFlow<WorkbenchUiState> = _estado.asStateFlow()

    // Avisos de una sola vez (la pantalla los muestra con Toast):
    // llevan el texto YA RESUELTO, no la clave: el ViewModel tiene
    // contexto de aplicación y ahí lint no marca getString, pero la
    // pantalla (un Composable) no puede resolver recursos en un
    // LaunchedEffect. La pantalla solo muestra el String que recibe.
    private val _aviso = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val aviso: SharedFlow<String> = _aviso.asSharedFlow()

    private var entidad: CircuitEntity? = null
    private val pilaDeshacer = ArrayDeque<CircuitModel>()
    private val pilaRehacer = ArrayDeque<CircuitModel>()
    private var trabajoGuardado: Job? = null
    private var camaraLista = false
    private var gestoEnCurso = false
    private var modoGesto = ModoGesto.NINGUNO
    private var parteArrastradaId: String? = null
    // Foto del modelo antes de un arrastre de perilla (para que
    // deshacer quite el cambio entero, no cada milímetro).
    private var ajustePendiente: CircuitModel? = null
    // Reloj de la simulación: avanza de 50 ms en 50 ms mientras está
    // en marcha; en pausa se cancela y el tiempo se congela.
    private var trabajoSimulacion: Job? = null
    private var tiempoSimulacionSeg = 0.0
    // Muestreo del osciloscopio (Fase 4): cada 10 ms guarda el
    // voltaje de cada pin (400 muestras = 4 s de historia). Con
    // pasos de 10 ms la onda cuadrada del 555 se ve bien hasta 10 Hz
    // (10 muestras por periodo); con 50 ms solo habría 2.
    private var trabajoMuestreo: Job? = null
    private var tiempoMuestreoSeg = 0.0
    private val _muestras = MutableStateFlow<List<MuestraOnda>>(emptyList())
    val muestrasOnda: StateFlow<List<MuestraOnda>> = _muestras.asStateFlow()

    init {
        viewModelScope.launch {
            ajustes.cuadricula.collect { mostrar ->
                _estado.update { it.copy(mostrarCuadricula = mostrar) }
            }
        }
        viewModelScope.launch {
            val cargada = repository.observar(circuitoId)
                .filterNotNull().first()
            entidad = cargada
            // Si el JSON no se lee (fila vieja o corrupta), la mesa
            // abre vacía en vez de quedarse cargando para siempre.
            var modelo = try {
                repository.leerModelo(cargada)
            } catch (e: Exception) {
                CircuitModel(nombre = cargada.nombre, descripcion = "")
            }
            var materializado = false
            if (modelo.componentes.isEmpty()) {
                plantillaPara(modelo)?.let {
                    modelo = it
                    materializado = true
                }
            }
            _estado.update {
                it.copy(
                    cargando = false,
                    nombre = modelo.nombre,
                    favorito = cargada.favorito,
                    modelo = modelo
                )
            }
            if (materializado) programarGuardado()
            recalcularSimulacion()
            iniciarRelojSimulacion()
            iniciarMuestreo()
        }
    }

    // --- Simulación (Fase 3) ---

    // El motor corre con el modelo actual y el tiempo actual; el
    // resultado (voltajes, corrientes, LED encendidos, peligro) va al
    // estado para que la pantalla lo dibuje.
    fun recalcularSimulacion() {
        val modelo = _estado.value.modelo ?: return
        val base = entradaBase(modelo)
        val entrada = entradaSim(base)
        val resultado = MotorSimulacion.simular(entrada, tiempoSimulacionSeg)
        _estado.update {
            it.copy(simulacion = resultado, tiempoSimulacionSeg = tiempoSimulacionSeg)
        }
        // Si la sonda está puesta y no está congelada, la lectura se
        // actualiza con cada recálculo (también el mínimo y el máximo).
        actualizarMedicion(resultado, base)
    }

    // Play/pausa: en marcha el reloj avanza y el 555 alterna; en
    // pausa todo se congela (partículas y parpadeo incluidos, y el
    // muestreo del osciloscopio también se para).
    fun cambiarSimulacion(enMarcha: Boolean) {
        _estado.update { it.copy(enMarcha = enMarcha) }
        if (enMarcha) {
            iniciarRelojSimulacion()
            iniciarMuestreo()
        } else {
            trabajoSimulacion?.cancel()
            trabajoMuestreo?.cancel()
        }
    }

    private fun iniciarRelojSimulacion() {
        trabajoSimulacion?.cancel()
        trabajoSimulacion = viewModelScope.launch {
            while (true) {
                delay(50)
                tiempoSimulacionSeg += 0.05
                recalcularSimulacion()
            }
        }
    }

    // Muestreo del osciloscopio: cada 10 ms resuelve el circuito en
    // el instante actual y guarda los voltajes de los pines. El
    // búfer es circular (400 muestras); al pausar se congela con el
    // resto de la simulación.
    private fun iniciarMuestreo() {
        trabajoMuestreo?.cancel()
        trabajoMuestreo = viewModelScope.launch {
            while (true) {
                delay(10)
                val modelo = _estado.value.modelo ?: continue
                tiempoMuestreoSeg += 0.01
                // El muestreo ve el mismo circuito que la mesa: con
                // el puente del multímetro si está puesto, para que
                // el osciloscopio no muestre la rama abierta mientras
                // el multímetro mide corriente por ella.
                val entrada = entradaSim(entradaBase(modelo))
                val resultado = MotorSimulacion.simular(entrada, tiempoMuestreoSeg)
                val muestra = MuestraOnda(tiempoMuestreoSeg, resultado.voltajesPin)
                _muestras.update { (it + muestra).takeLast(400) }
            }
        }
    }

    // --- Multímetro (Fase 4) ---

    // Prende o apaga el modo sonda: con la sonda puesta, tocar pone
    // bananas en los pines en vez de seleccionar o conectar. Al
    // apagarla se borran las sondas y la lectura, y se quita el
    // puente de la simulación.
    fun cambiarSonda(activa: Boolean) {
        _estado.update {
            it.copy(
                sondaActiva = activa,
                sondaRoja = null,
                sondaNegra = null,
                turnoRoja = true,
                errorCortocircuito = false,
                medicion = null,
                sondaNombre = null,
                medicionHold = false,
                medicionMin = null,
                medicionMax = null,
                pinPendienteId = null
            )
        }
        recalcularSimulacion()
    }

    // Cambia el modo del multímetro (Voltaje o Corriente): las
    // sondas se quitan, porque en cada modo se ponen en sitios
    // distintos (en paralelo para voltaje, en el hueco para
    // corriente).
    fun cambiarModoSonda(modo: ModoSonda) {
        if (_estado.value.sondaModo == modo) return
        _estado.update {
            it.copy(
                sondaModo = modo,
                sondaRoja = null,
                sondaNegra = null,
                turnoRoja = true,
                errorCortocircuito = false,
                medicion = null,
                sondaNombre = null,
                medicionHold = false,
                medicionMin = null,
                medicionMax = null
            )
        }
        recalcularSimulacion()
    }

    // Quita las sondas (y con ellas el puente y el aviso de
    // cortocircuito, si lo había).
    fun limpiarSondas() {
        _estado.update {
            it.copy(
                sondaRoja = null,
                sondaNegra = null,
                turnoRoja = true,
                errorCortocircuito = false,
                medicion = null,
                sondaNombre = null,
                medicionMin = null,
                medicionMax = null
            )
        }
        recalcularSimulacion()
    }

    // Un toque en modo sonda pone una banana en un pin. Las sondas
    // se enganchan a los pines con el mismo imán que usan los cables
    // al conectar: primero el pin más cercano al dedo; si no hay
    // ninguno cerca, el extremo más cercano del cable bajo el dedo;
    // y si tampoco, el pin más cercano de la pieza bajo el dedo. Un
    // toque en vacío no mueve las sondas.
    fun medirEnPunto(puntoPantalla: Offset) {
        val estado = _estado.value
        val modelo = estado.modelo ?: return
        val mundo = pantallaAMundo(puntoPantalla, estado.escala, estado.desplazamiento)
        val radioPin = 40f / estado.escala
        val pin = pinEnPunto(mundo, modelo, radioPin)
            ?: cableEnPunto(mundo, modelo, 16f / estado.escala)?.let { cable ->
                pinMasCercano(cable.desde, cable.hasta, mundo, modelo)
            }
            ?: piezaEnPunto(mundo, modelo)?.let { pieza ->
                pinMasCercanoDePieza(pieza, mundo, modelo)
            }
        if (pin == null) return
        colocarSonda(pin)
    }

    // Pone una sonda en un pin: primero la roja, luego la negra, y
    // después se alterna (cada toque mueve la sonda que toca). Tocar
    // el pin que ya tiene una sonda no la mueve. Al colocar una sonda
    // la lectura se recalcula (y el puente entra o sale de la
    // simulación según el modo y los pines).
    private fun colocarSonda(pin: String) {
        val estado = _estado.value
        if (pin == estado.sondaRoja || pin == estado.sondaNegra) return
        var roja = estado.sondaRoja
        var negra = estado.sondaNegra
        var turnoRoja = estado.turnoRoja
        when {
            roja == null -> {
                roja = pin
                turnoRoja = false
            }
            negra == null -> {
                negra = pin
                turnoRoja = true
            }
            turnoRoja -> {
                roja = pin
                turnoRoja = false
            }
            else -> {
                negra = pin
                turnoRoja = true
            }
        }
        val nombre = if (roja != null && negra != null) {
            context.getString(
                StringsR.string.mm_probes_between,
                nombrePin(roja),
                nombrePin(negra)
            )
        } else {
            null
        }
        _estado.update {
            it.copy(
                sondaRoja = roja,
                sondaNegra = negra,
                turnoRoja = turnoRoja,
                sondaNombre = nombre,
                medicionMin = null,
                medicionMax = null
            )
        }
        recalcularSimulacion()
    }

    // El pin más cercano al dedo de entre dos, o null si no hay
    // posiciones para ninguno.
    private fun pinMasCercano(
        pinA: String,
        pinB: String,
        mundo: Offset,
        modelo: CircuitModel
    ): String? {
        val posiciones = posicionesPines(modelo)
        val posA = posiciones[pinA]
        val posB = posiciones[pinB]
        if (posA == null) return if (posB == null) null else pinB
        if (posB == null) return pinA
        val dA = (posA - mundo).getDistance()
        val dB = (posB - mundo).getDistance()
        return if (dA <= dB) pinA else pinB
    }

    // El pin más cercano al dedo de una pieza.
    private fun pinMasCercanoDePieza(
        pieza: ComponenteData,
        mundo: Offset,
        modelo: CircuitModel
    ): String? {
        val posiciones = posicionesPines(modelo)
        val def = PartesCatalogo.porTipo(pieza.tipo) ?: return null
        var mejor: String? = null
        var mejorDistancia = Float.MAX_VALUE
        for (pin in def.pines) {
            val id = idPin(pieza.id, pin.clave)
            val pos = posiciones[id] ?: continue
            val d = (pos - mundo).getDistance()
            if (d < mejorDistancia) {
                mejorDistancia = d
                mejor = id
            }
        }
        return mejor
    }

    // Nombre bonito de una pieza (su nombre en core:strings).
    private fun nombrePieza(pieza: ComponenteData): String {
        val def = PartesCatalogo.porTipo(pieza.tipo) ?: return pieza.tipo
        return context.getString(def.nombreRes)
    }

    // Nombre bonito de un pin ("Batería · +", "Resistencia ·
    // Entrada"): la pieza por su nombre y el pin por su etiqueta.
    private fun nombrePin(pin: String): String {
        val modelo = _estado.value.modelo ?: return pin
        val pieza = modelo.componentes.firstOrNull { it.id == parteDePin(pin) }
            ?: return pin
        return nombrePin(
            pieza.tipo,
            claveDePin(pin),
            nombrePieza(pieza),
            etiquetasPin()
        )
    }

    // Las etiquetas de los pines, resueltas de core:strings con el
    // contexto de aplicación (el ViewModel puede resolver recursos;
    // la pantalla usa stringResource con las mismas claves).
    private fun etiquetasPin(): EtiquetasPin = EtiquetasPin(
        formatoNombre = context.getString(StringsR.string.mm_pin_name),
        positivo = context.getString(StringsR.string.osc_pin_plus),
        negativo = context.getString(StringsR.string.osc_pin_minus),
        entrada = context.getString(StringsR.string.osc_pin_in),
        salida = context.getString(StringsR.string.osc_pin_out),
        alimentacion = context.getString(StringsR.string.osc_pin_power),
        tierra = context.getString(StringsR.string.osc_pin_ground),
        formatoPin = context.getString(StringsR.string.osc_pin_number)
    )

    // La entrada del motor para un modelo (solo lo que está en la
    // mesa: piezas + cables), sin el puente del multímetro.
    private fun entradaBase(modelo: CircuitModel): CircuitoSim = CircuitoSim(
        piezas = modelo.componentes.map {
            PiezaSim(id = it.id, tipo = it.tipo, valor = it.valor.toDouble(), color = it.color)
        },
        cables = modelo.cables.map { CableSim(id = it.id, desde = it.desde, hasta = it.hasta) }
    )

    // El puente del multímetro en modo Corriente: un cable virtual
    // que une los dos pines de las sondas, para que el motor cierre
    // el hueco y la corriente de esa rama pase por el multímetro.
    // Null si no hay dos sondas, si no es modo Corriente o si los
    // dos pines ya están conectados por el circuito (en paralelo:
    // cortocircuito, no se puentea).
    private fun puenteMultimetro(base: CircuitoSim): CableSim? {
        val estado = _estado.value
        if (!estado.sondaActiva || estado.sondaModo != ModoSonda.CORRIENTE) return null
        val roja = estado.sondaRoja ?: return null
        val negra = estado.sondaNegra ?: return null
        if (roja == negra) return null
        if (Multimetro.conectados(base, roja, negra)) return null
        return CableSim(id = ID_CABLE_MULTIMETRO, desde = roja, hasta = negra)
    }

    // La entrada del motor para un modelo: lo de la mesa más el
    // puente del multímetro si está puesto (la misma que usa
    // recalcularSimulacion y el muestreo del osciloscopio).
    private fun entradaSim(base: CircuitoSim): CircuitoSim {
        val puente = puenteMultimetro(base) ?: return base
        return base.copy(cables = base.cables + puente)
    }

    // Relee la sonda con el resultado actual (y el mínimo/máximo del
    // valor principal). No hace nada si la sonda está apagada o la
    // lectura está congelada (HOLD). En modo Corriente con las dos
    // sondas en paralelo marca el error de cortocircuito y no mide.
    private fun actualizarMedicion(resultado: ResultadoSim, base: CircuitoSim) {
        val estado = _estado.value
        if (!estado.sondaActiva || estado.medicionHold) return
        val roja = estado.sondaRoja
        val negra = estado.sondaNegra
        val error = estado.sondaModo == ModoSonda.CORRIENTE &&
            roja != null && negra != null &&
            Multimetro.conectados(base, roja, negra)
        val medicion: Medicion? = if (error) {
            null
        } else when (estado.sondaModo) {
            ModoSonda.VOLTAJE -> if (roja != null && negra != null) {
                Multimetro.medirVoltaje(resultado, roja, negra, base)
            } else {
                null
            }
            ModoSonda.CORRIENTE -> if (puenteMultimetro(base) != null) {
                Multimetro.medirCorrientePuente(resultado)
            } else {
                null
            }
        }
        // Mínimo y máximo del valor principal: voltaje en modo
        // Voltaje, corriente en modo Corriente.
        val principal = medicion?.let { valorPrincipal(it, estado.sondaModo) }
        val minimo = principal?.let { estado.medicionMin?.coerceAtMost(it) ?: it }
        val maximo = principal?.let { estado.medicionMax?.coerceAtLeast(it) ?: it }
        _estado.update {
            it.copy(
                errorCortocircuito = error,
                medicion = medicion,
                medicionMin = minimo,
                medicionMax = maximo
            )
        }
    }

    // El valor que siguen el mínimo y el máximo: el voltaje en modo
    // Voltaje y la corriente en modo Corriente.
    private fun valorPrincipal(medicion: Medicion, modo: ModoSonda): Double =
        if (modo == ModoSonda.CORRIENTE) medicion.corrienteAmperios ?: 0.0
        else medicion.voltajeVoltios

    // HOLD: congela la lectura (y el mínimo/máximo) hasta apagarlo.
    fun cambiarHold(hold: Boolean) {
        _estado.update { it.copy(medicionHold = hold) }
    }

    // El mínimo y el máximo vuelven a empezar desde la lectura actual.
    fun reiniciarMinMax() {
        val medicion = _estado.value.medicion ?: return
        val actual = valorPrincipal(medicion, _estado.value.sondaModo)
        _estado.update { it.copy(medicionMin = actual, medicionMax = actual) }
    }

    // Voltaje alterno (RMS) entre las dos sondas, calculado con las
    // muestras del osciloscopio (solo en modo Voltaje: en modo
    // Corriente la corriente ya alterna a la vista y el mínimo y el
    // máximo guardan su rango). Null si aún no hay muestras, falta
    // una sonda o la señal no alterna (menos de 0,1 V de RMS).
    fun rmsSonda(): Double? {
        val estado = _estado.value
        if (estado.sondaModo != ModoSonda.VOLTAJE) return null
        val roja = estado.sondaRoja ?: return null
        val negra = estado.sondaNegra ?: return null
        val muestras = _muestras.value
        if (muestras.size < 10) return null
        val serie = muestras.mapNotNull {
            val va = it.voltajesPin[roja]
            val vb = it.voltajesPin[negra]
            if (va != null && vb != null) va - vb else null
        }
        if (serie.size < 10) return null
        val rms = Multimetro.rmsAlterna(serie)
        return if (rms > 0.1) rms else null
    }

    // --- Plantillas ---

    // Si el circuito está vacío y es un ejemplo, sus piezas de plantilla.
    // Primero por ejemploId (filas nuevas); si no lo trae (filas
    // sembradas en la Fase 1), por el nombre del ejemplo.
    private fun plantillaPara(modelo: CircuitModel): CircuitModel? {
        modelo.ejemploId?.let { id ->
            PlantillasCircuito.modeloPara(id, modelo.nombre, modelo.descripcion)
                ?.let { return it }
        }
        val porNombre = when (modelo.nombre) {
            context.getString(StringsR.string.example_led_name) ->
                PlantillasCircuito.LED_PARPADEA
            context.getString(StringsR.string.example_alarm_name) ->
                PlantillasCircuito.ALARMA_555
            context.getString(StringsR.string.example_traffic_name) ->
                PlantillasCircuito.SEMAFORO
            else -> null
        }
        return porNombre?.let {
            PlantillasCircuito.modeloPara(it, modelo.nombre, modelo.descripcion)
        }
    }

    // --- Cámara ---

    fun onTamanoCanvas(tamano: IntSize) {
        val antes = _estado.value.tamanoCanvas
        if (antes == tamano) return
        _estado.update { it.copy(tamanoCanvas = tamano) }
        if (!camaraLista && _estado.value.modelo != null && tamano != IntSize.Zero) {
            camaraLista = true
            centrarContenido()
        }
    }

    // Centra lo que hay en la mesa (o el origen, si está vacía).
    fun centrarContenido() {
        val estado = _estado.value
        val modelo = estado.modelo ?: return
        val tamano = estado.tamanoCanvas
        if (tamano == IntSize.Zero) return
        val limites = limitesContenido(modelo)
        if (limites == null) {
            _estado.update {
                it.copy(
                    escala = 1f,
                    desplazamiento = Offset(tamano.width / 2f, tamano.height / 2f)
                )
            }
            return
        }
        val (min, max) = limites
        val anchoContenido = (max.x - min.x) + CELDA_MUNDO * 3f
        val altoContenido = (max.y - min.y) + CELDA_MUNDO * 3f
        val escala = minOf(
            tamano.width / anchoContenido,
            tamano.height / altoContenido,
            1.25f
        ).coerceIn(0.4f, 2.5f)
        val centroContenido = Offset(
            (min.x + max.x) / 2f,
            (min.y + max.y) / 2f
        )
        val centroPantalla = Offset(tamano.width / 2f, tamano.height / 2f)
        _estado.update {
            it.copy(
                escala = escala,
                desplazamiento = centroPantalla - centroContenido * escala
            )
        }
    }

    fun acercar() = zoomAlrededor(1.25f)

    fun alejar() = zoomAlrededor(0.8f)

    private fun zoomAlrededor(factor: Float) {
        val estado = _estado.value
        val centro = Offset(
            estado.tamanoCanvas.width / 2f,
            estado.tamanoCanvas.height / 2f
        )
        val nuevaEscala = (estado.escala * factor).coerceIn(0.4f, 2.5f)
        val factorReal = nuevaEscala / estado.escala
        _estado.update {
            it.copy(
                escala = nuevaEscala,
                desplazamiento = centro - (centro - estado.desplazamiento) * factorReal
            )
        }
    }

    // --- Toques ---

    // Un toque en el canvas: primero un pin (conectar), luego una
    // pieza (seleccionar), si no, vacío (quitar la selección).
    fun tocar(puntoPantalla: Offset) {
        val estado = _estado.value
        val modelo = estado.modelo ?: return
        // En modo sonda el toque mide: no selecciona ni conecta.
        if (estado.sondaActiva) {
            medirEnPunto(puntoPantalla)
            return
        }
        val mundo = pantallaAMundo(puntoPantalla, estado.escala, estado.desplazamiento)
        val radioPin = 28f / estado.escala
        val pin = pinEnPunto(mundo, modelo, radioPin)
        if (pin != null) {
            tocarPin(pin)
            return
        }
        val pieza = piezaEnPunto(mundo, modelo)
        _estado.update {
            it.copy(
                seleccionId = pieza?.id,
                pinPendienteId = null
            )
        }
    }

    private fun tocarPin(pin: String) {
        val pendiente = _estado.value.pinPendienteId
        when {
            pendiente == null -> {
                _estado.update { it.copy(pinPendienteId = pin) }
            }
            pendiente == pin -> {
                _estado.update { it.copy(pinPendienteId = null) }
            }
            parteDePin(pendiente) == parteDePin(pin) -> {
                // Una pieza no se conecta consigo misma.
                _estado.update { it.copy(pinPendienteId = null) }
            }
            else -> {
                val modelo = _estado.value.modelo ?: return
                val yaExiste = modelo.cables.any {
                    (it.desde == pendiente && it.hasta == pin) ||
                        (it.desde == pin && it.hasta == pendiente)
                }
                if (!yaExiste) {
                    empujarDeshacer()
                    val cable = com.circuitnexus.core.data.model.CableData(
                        id = UUID.randomUUID().toString(),
                        desde = pendiente,
                        hasta = pin
                    )
                    actualizarModelo(modelo.copy(cables = modelo.cables + cable))
                    programarGuardado()
                }
                _estado.update { it.copy(pinPendienteId = null) }
            }
        }
    }

    // Pulsación larga: borra el cable que esté debajo del dedo.
    fun pulsacionLarga(puntoPantalla: Offset) {
        val estado = _estado.value
        val modelo = estado.modelo ?: return
        val mundo = pantallaAMundo(puntoPantalla, estado.escala, estado.desplazamiento)
        val cable = cableEnPunto(mundo, modelo, 16f / estado.escala) ?: return
        empujarDeshacer()
        actualizarModelo(modelo.copy(cables = modelo.cables.filter { it.id != cable.id }))
        _estado.update { it.copy(seleccionId = null) }
        programarGuardado()
        _aviso.tryEmit(context.getString(StringsR.string.wb_wire_deleted))
    }

    // --- Gestos (un solo detector en la pantalla decide el modo en el DOWN) ---
    //
    // La pantalla decide el modo al apoyar el dedo (pin → tocar,
    // pieza → arrastrar, vacío → cámara) y luego reparte los deltas.
    // Antes el modo se decidía en el primer movimiento, cuando el
    // dedo ya se había salido del borde de la pieza y la mesa lo
    // tomaba como mover la cámara: por eso las piezas se sentían
    // fijas y solo se movía el fondo.

    // Empieza a arrastrar una pieza (el modo se decidió en el DOWN,
    // con la pieza bajo el dedo): foto para deshacer + selección.
    fun iniciarArrastrePieza(piezaId: String) {
        val modelo = _estado.value.modelo ?: return
        if (modelo.componentes.none { it.id == piezaId }) return
        gestoEnCurso = true
        modoGesto = ModoGesto.MOVER
        parteArrastradaId = piezaId
        empujarDeshacer()
        _estado.update { it.copy(seleccionId = piezaId) }
    }

    // Mueve la pieza arrastrada con el dedo, en vivo (sin snap: el
    // snap a celdas y el imán a pines son al soltar, en gestoTerminado).
    fun moverPiezaDelta(panPantalla: Offset) {
        if (modoGesto != ModoGesto.MOVER) return
        val id = parteArrastradaId ?: return
        val estado = _estado.value
        val actual = estado.modelo ?: return
        val dxCeldas = panPantalla.x / estado.escala / CELDA_MUNDO
        val dyCeldas = panPantalla.y / estado.escala / CELDA_MUNDO
        val piezas = actual.componentes.map {
            if (it.id == id) it.copy(x = it.x + dxCeldas, y = it.y + dyCeldas) else it
        }
        _estado.update {
            it.copy(
                modelo = actual.copy(componentes = piezas),
                puedeDeshacer = pilaDeshacer.isNotEmpty()
            )
        }
    }

    // Mueve la cámara: pan con el dedo o pellizco (zoom alrededor
    // del centroide). También marca el gesto en curso.
    fun moverCamara(centroide: Offset, pan: Offset, zoom: Float) {
        val estado = _estado.value
        gestoEnCurso = true
        modoGesto = ModoGesto.CAMARA
        val nuevaEscala = (estado.escala * zoom).coerceIn(0.4f, 2.5f)
        val factor = nuevaEscala / estado.escala
        val nuevoDesplazamiento =
            centroide - (centroide - estado.desplazamiento) * factor + pan
        _estado.update {
            it.copy(escala = nuevaEscala, desplazamiento = nuevoDesplazamiento)
        }
    }

    fun gestoTerminado() {
        if (!gestoEnCurso) return
        gestoEnCurso = false
        if (modoGesto == ModoGesto.MOVER) {
            val id = parteArrastradaId
            val modelo = _estado.value.modelo
            if (id != null && modelo != null) {
                val pieza = modelo.componentes.firstOrNull { it.id == id }
                if (pieza != null) {
                    var x = snapCeldas(pieza.x)
                    var y = snapCeldas(pieza.y)
                    val iman = imanPin(pieza.copy(x = x, y = y), modelo)
                    x += iman.x
                    y += iman.y
                    val piezas = modelo.componentes.map {
                        if (it.id == id) it.copy(x = x, y = y) else it
                    }
                    actualizarModelo(modelo.copy(componentes = piezas))
                    programarGuardado()
                }
            }
        }
        modoGesto = ModoGesto.NINGUNO
        parteArrastradaId = null
    }

    // --- Piezas ---

    // Pone una pieza de la paleta en el centro de lo que se ve.
    fun agregarPieza(tipo: String) {
        val def = PartesCatalogo.porTipo(tipo) ?: return
        val estado = _estado.value
        val modelo = estado.modelo ?: return
        val centroPantalla = Offset(
            estado.tamanoCanvas.width / 2f,
            estado.tamanoCanvas.height / 2f
        )
        val mundo = pantallaAMundo(centroPantalla, estado.escala, estado.desplazamiento)
        val centroCeldas = Offset(mundoACeldas(mundo.x), mundoACeldas(mundo.y))
        val nueva = ComponenteData(
            id = UUID.randomUUID().toString(),
            tipo = tipo,
            x = snapCeldas(centroCeldas.x - def.anchoCeldas / 2f),
            y = snapCeldas(centroCeldas.y - def.altoCeldas / 2f),
            valor = def.valorDefecto
        )
        empujarDeshacer()
        actualizarModelo(modelo.copy(componentes = modelo.componentes + nueva))
        _estado.update { it.copy(seleccionId = nueva.id, pinPendienteId = null) }
        programarGuardado()
    }

    fun rotarSeleccionada() {
        val estado = _estado.value
        val modelo = estado.modelo ?: return
        val id = estado.seleccionId ?: return
        empujarDeshacer()
        val piezas = modelo.componentes.map {
            if (it.id == id) it.copy(rotacion = (it.rotacion + 90) % 360) else it
        }
        actualizarModelo(modelo.copy(componentes = piezas))
        programarGuardado()
    }

    fun borrarSeleccionada() {
        val estado = _estado.value
        val modelo = estado.modelo ?: return
        val id = estado.seleccionId ?: return
        empujarDeshacer()
        val piezas = modelo.componentes.filter { it.id != id }
        val cables = modelo.cables.filter {
            parteDePin(it.desde) != id && parteDePin(it.hasta) != id
        }
        actualizarModelo(modelo.copy(componentes = piezas, cables = cables))
        _estado.update { it.copy(seleccionId = null) }
        programarGuardado()
    }

    // --- Ajustes rápidos de la pieza seleccionada ---

    // La perilla llama muchas veces: la foto de antes se guarda en
    // el primer cambio y se empuja al deshacer solo al soltar.
    // Lineal (V, Hz): se redondea al paso de la definición (0,1).
    // Con dos tramos (batería: 0,1 V hasta 12 V y 1 V desde 12 V),
    // cada tramo redondea con su propio paso.
    // Logarítmica (Ω): se redondea a 3 cifras significativas
    // (330, 1 kΩ, 2,2 kΩ, 1 GΩ) para que el valor quede limpio.
    fun ajustarValor(valor: Float) {
        val estado = _estado.value
        val modelo = estado.modelo ?: return
        val id = estado.seleccionId ?: return
        val pieza = modelo.componentes.firstOrNull { it.id == id } ?: return
        val def = PartesCatalogo.porTipo(pieza.tipo) ?: return
        if (ajustePendiente == null) ajustePendiente = modelo
        val redondeado = if (def.escalaLog) {
            redondearCifras(valor, 3)
        } else if (def.tieneDosTramos() && valor >= def.umbralPaso2) {
            val pasos = ((valor - def.umbralPaso2) / def.valorPaso2).roundToInt()
            def.umbralPaso2 + pasos * def.valorPaso2
        } else {
            val pasos = ((valor - def.valorMin) / def.valorPaso).roundToInt()
            (def.valorMin + pasos * def.valorPaso).coerceAtMost(def.umbralPaso2)
        }.coerceIn(def.valorMin, def.valorMax)
        val piezas = modelo.componentes.map {
            if (it.id == id) it.copy(valor = redondeado) else it
        }
        _estado.update { it.copy(modelo = modelo.copy(componentes = piezas)) }
        recalcularSimulacion()
    }

    // Redondea a `cifras` significativas (1234 → 1230; 9999 → 10000).
    private fun redondearCifras(valor: Float, cifras: Int): Float {
        if (valor <= 0f) return valor
        val magnitud = 10.0.pow(cifras - 1 - floor(log10(valor.toDouble())))
        return (round(valor * magnitud) / magnitud).toFloat()
    }

    fun terminarAjuste() {
        val antes = ajustePendiente ?: return
        ajustePendiente = null
        if (antes != _estado.value.modelo) {
            pilaDeshacer.addLast(antes)
            if (pilaDeshacer.size > 50) pilaDeshacer.removeFirst()
            pilaRehacer.clear()
            _estado.update {
                it.copy(
                    puedeDeshacer = pilaDeshacer.isNotEmpty(),
                    puedeRehacer = false
                )
            }
            programarGuardado()
        }
    }

    fun ajustarColor(color: Int) {
        val estado = _estado.value
        val modelo = estado.modelo ?: return
        val id = estado.seleccionId ?: return
        empujarDeshacer()
        val piezas = modelo.componentes.map {
            if (it.id == id) it.copy(color = color) else it
        }
        actualizarModelo(modelo.copy(componentes = piezas))
        programarGuardado()
    }

    fun cambiarInterruptor(encendido: Boolean) {
        val estado = _estado.value
        val modelo = estado.modelo ?: return
        val id = estado.seleccionId ?: return
        empujarDeshacer()
        val piezas = modelo.componentes.map {
            if (it.id == id) it.copy(valor = if (encendido) 1f else 0f) else it
        }
        actualizarModelo(modelo.copy(componentes = piezas))
        programarGuardado()
    }

    // --- Deshacer / rehacer (50 acciones) ---

    fun deshacer() {
        val actual = _estado.value.modelo ?: return
        val anterior = pilaDeshacer.removeLastOrNull() ?: return
        pilaRehacer.addLast(actual)
        actualizarModelo(anterior)
        _estado.update { it.copy(seleccionId = null, pinPendienteId = null) }
        programarGuardado()
    }

    fun rehacer() {
        val actual = _estado.value.modelo ?: return
        val siguiente = pilaRehacer.removeLastOrNull() ?: return
        pilaDeshacer.addLast(actual)
        actualizarModelo(siguiente)
        _estado.update { it.copy(seleccionId = null, pinPendienteId = null) }
        programarGuardado()
    }

    // --- Acciones del circuito (menú ⋮) ---

    // La entidad que se cargó al entrar se queda vieja cuando la mesa
    // autoguardó cambios: antes de favorito/duplicar/compartir se
    // guarda el modelo actual y se vuelve a leer la entidad.
    fun cambiarFavorito() {
        viewModelScope.launch {
            val modelo = _estado.value.modelo
            if (modelo != null) repository.guardarModelo(circuitoId, modelo)
            val actual = repository.obtener(circuitoId) ?: return@launch
            repository.cambiarFavorito(actual)
            val nueva = repository.obtener(circuitoId)
            if (nueva != null) {
                entidad = nueva
                _estado.update { it.copy(favorito = nueva.favorito) }
            }
        }
    }

    fun codigoParaCompartir(onCodigo: (String) -> Unit) {
        viewModelScope.launch {
            val modelo = _estado.value.modelo
            if (modelo != null) repository.guardarModelo(circuitoId, modelo)
            val actual = repository.obtener(circuitoId) ?: return@launch
            entidad = actual
            val codigo = try {
                repository.codigoParaCompartir(actual)
            } catch (e: Exception) {
                ""
            }
            onCodigo(codigo)
        }
    }

    fun duplicar(onCreado: (Long) -> Unit) {
        viewModelScope.launch {
            val modelo = _estado.value.modelo
            if (modelo != null) repository.guardarModelo(circuitoId, modelo)
            val actual = repository.obtener(circuitoId) ?: return@launch
            entidad = actual
            val nombreCopia = context.getString(
                StringsR.string.home_copy_name_prefix,
                actual.nombre
            )
            val id = repository.duplicar(actual, nombreCopia)
            onCreado(id)
        }
    }

    fun borrarCircuito(onBorrado: () -> Unit) {
        val actual = entidad ?: return
        viewModelScope.launch {
            repository.borrar(actual)
            onBorrado()
        }
    }

    // Guarda ya mismo (al salir de la mesa) y luego avisa.
    fun guardarAlSalir(onListo: () -> Unit) {
        trabajoGuardado?.cancel()
        viewModelScope.launch {
            val modelo = _estado.value.modelo
            if (modelo != null) repository.guardarModelo(circuitoId, modelo)
            onListo()
        }
    }

    // --- Internos ---

    private fun empujarDeshacer() {
        val actual = _estado.value.modelo ?: return
        pilaDeshacer.addLast(actual)
        if (pilaDeshacer.size > 50) pilaDeshacer.removeFirst()
        pilaRehacer.clear()
    }

    private fun actualizarModelo(modelo: CircuitModel) {
        _estado.update {
            it.copy(
                modelo = modelo,
                puedeDeshacer = pilaDeshacer.isNotEmpty(),
                puedeRehacer = pilaRehacer.isNotEmpty()
            )
        }
        recalcularSimulacion()
    }

    private fun programarGuardado() {
        trabajoGuardado?.cancel()
        trabajoGuardado = viewModelScope.launch {
            delay(500)
            val modelo = _estado.value.modelo ?: return@launch
            repository.guardarModelo(circuitoId, modelo)
        }
    }
}
