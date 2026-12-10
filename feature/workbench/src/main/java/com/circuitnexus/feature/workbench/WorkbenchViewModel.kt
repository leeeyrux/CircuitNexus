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
import com.circuitnexus.core.data.settings.SettingsRepository
import com.circuitnexus.core.simulation.CableSim
import com.circuitnexus.core.simulation.CircuitoSim
import com.circuitnexus.core.simulation.MotorSimulacion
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
    val simulacion: ResultadoSim? = null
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
        }
    }

    // --- Simulación (Fase 3) ---

    // El motor corre con el modelo actual y el tiempo actual; el
    // resultado (voltajes, corrientes, LED encendidos, peligro) va al
    // estado para que la pantalla lo dibuje.
    fun recalcularSimulacion() {
        val modelo = _estado.value.modelo ?: return
        val entrada = CircuitoSim(
            piezas = modelo.componentes.map {
                PiezaSim(id = it.id, tipo = it.tipo, valor = it.valor.toDouble(), color = it.color)
            },
            cables = modelo.cables.map { CableSim(id = it.id, desde = it.desde, hasta = it.hasta) }
        )
        val resultado = MotorSimulacion.simular(entrada, tiempoSimulacionSeg)
        _estado.update {
            it.copy(simulacion = resultado, tiempoSimulacionSeg = tiempoSimulacionSeg)
        }
    }

    // Play/pausa: en marcha el reloj avanza y el 555 alterna; en
    // pausa todo se congela (partículas y parpadeo incluidos).
    fun cambiarSimulacion(enMarcha: Boolean) {
        _estado.update { it.copy(enMarcha = enMarcha) }
        if (enMarcha) iniciarRelojSimulacion() else trabajoSimulacion?.cancel()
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
    // Logarítmica (Ω): se redondea a 3 cifras significativas
    // (330, 1 kΩ, 2,2 kΩ, 10 kΩ) para que el valor quede limpio.
    fun ajustarValor(valor: Float) {
        val estado = _estado.value
        val modelo = estado.modelo ?: return
        val id = estado.seleccionId ?: return
        val pieza = modelo.componentes.firstOrNull { it.id == id } ?: return
        val def = PartesCatalogo.porTipo(pieza.tipo) ?: return
        if (ajustePendiente == null) ajustePendiente = modelo
        val redondeado = if (def.escalaLog) {
            redondearCifras(valor, 3)
        } else {
            val pasos = ((valor - def.valorMin) / def.valorPaso).roundToInt()
            (def.valorMin + pasos * def.valorPaso)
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
