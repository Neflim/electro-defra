package io.github.neflim.electrodefra.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.neflim.electrodefra.Borrable
import io.github.neflim.electrodefra.Calibracion
import io.github.neflim.electrodefra.ElectroViewModel
import io.github.neflim.electrodefra.FotoAbierta
import io.github.neflim.electrodefra.Modo
import io.github.neflim.electrodefra.Seleccion
import io.github.neflim.electrodefra.cargarBitmapFondo
import io.github.neflim.electrodefra.cargarBitmapFotoPunto
import io.github.neflim.electrodefra.crearDestinoCamara
import io.github.neflim.electrodefra.nucleo.Ambiente
import io.github.neflim.electrodefra.nucleo.Circuito
import io.github.neflim.electrodefra.nucleo.ColorCable
import io.github.neflim.electrodefra.nucleo.FondoPlano
import io.github.neflim.electrodefra.nucleo.LadoPared
import io.github.neflim.electrodefra.nucleo.MAX_QUIEBRES_TRAMO
import io.github.neflim.electrodefra.nucleo.Obra
import io.github.neflim.electrodefra.nucleo.Puerta
import io.github.neflim.electrodefra.nucleo.Punto
import io.github.neflim.electrodefra.nucleo.TipoPunto
import io.github.neflim.electrodefra.nucleo.TramoCable
import io.github.neflim.electrodefra.nucleo.Vertice
import io.github.neflim.electrodefra.nucleo.cotasDePunto
import io.github.neflim.electrodefra.nucleo.detalle
import io.github.neflim.electrodefra.nucleo.distanciaDeTramo
import io.github.neflim.electrodefra.nucleo.distanciaPlantaDeTramo
import io.github.neflim.electrodefra.nucleo.distanciaPuntoASegmento
import io.github.neflim.electrodefra.nucleo.engancharAlMover
import io.github.neflim.electrodefra.nucleo.engancharAlRedimensionar
import io.github.neflim.electrodefra.nucleo.engancharQuiebre
import io.github.neflim.electrodefra.nucleo.largoPared
import io.github.neflim.electrodefra.nucleo.longitudPolilinea
import io.github.neflim.electrodefra.nucleo.metros
import io.github.neflim.electrodefra.nucleo.puntoMedioPolilinea
import io.github.neflim.electrodefra.nucleo.quiebresEnL
import io.github.neflim.electrodefra.nucleo.recorridoDeTramo
import io.github.neflim.electrodefra.nucleo.redondear
import io.github.neflim.electrodefra.nucleo.segmentoEn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Qué parte del plano se ve. Un punto en metros (x, y) cae en la pantalla en
 * `x * escala + desplazamiento.x`. Vive en el ViewModel para que no se pierda al
 * cambiar de pestaña.
 */
class Vista {
    /** Píxeles por metro. 0: todavía no se encuadró. */
    var escala by mutableFloatStateOf(0f)
    var desplazamiento by mutableStateOf(Offset.Zero)

    fun aPantalla(x: Double, y: Double): Offset =
        Offset((x * escala).toFloat() + desplazamiento.x, (y * escala).toFloat() + desplazamiento.y)

    fun aMetrosX(px: Float): Double = ((px - desplazamiento.x) / escala).toDouble()
    fun aMetrosY(py: Float): Double = ((py - desplazamiento.y) / escala).toDouble()

    /** Acerca o aleja dejando quieto el lugar que está bajo los dedos. */
    fun zoom(factor: Float, centro: Offset, minimo: Float, maximo: Float) {
        if (escala <= 0f) return
        val nueva = (escala * factor).coerceIn(minimo, maximo)
        val real = nueva / escala
        desplazamiento = centro - (centro - desplazamiento) * real
        escala = nueva
    }

    /** Que entre todo lo dibujado (o la foto de fondo si aún no hay dibujo), dejando lugar abajo. */
    fun encuadrar(obra: Obra, tamano: IntSize, densidad: Float, fondoPx: IntSize? = null) {
        val margen = 28f * densidad
        val abajo = 150f * densidad
        val ancho = tamano.width - 2 * margen
        val alto = tamano.height - margen - abajo
        var xs = obra.ambientes.flatMap { listOf(it.x, it.x + it.ancho) } +
            obra.puntos.map { it.x } +
            obra.tramos.flatMap { it.quiebres }.map { it.x }
        var ys = obra.ambientes.flatMap { listOf(it.y, it.y + it.alto) } +
            obra.puntos.map { it.y } +
            obra.tramos.flatMap { it.quiebres }.map { it.y }
        val f = obra.fondo
        if (xs.isEmpty() && f != null && fondoPx != null) {
            xs = listOf(f.x, f.x + fondoPx.width * f.metrosPorPixel)
            ys = listOf(f.y, f.y + fondoPx.height * f.metrosPorPixel)
        }
        if (xs.isEmpty() || ancho <= 0 || alto <= 0) {
            escala = 40f * densidad
            desplazamiento = Offset(tamano.width / 2f - 1.5f * escala, max(margen, (tamano.height - abajo) / 2f - 1.5f * escala))
            return
        }
        val minX = xs.min()
        val maxX = xs.max()
        val minY = ys.min()
        val maxY = ys.max()
        val bw = max(maxX - minX, 1.0)
        val bh = max(maxY - minY, 1.0)
        escala = min(ancho / bw, alto / bh).toFloat().coerceIn(ESCALA_MIN * densidad, ESCALA_MAX * densidad)
        val sobraX = ancho - (bw * escala).toFloat()
        val sobraY = alto - (bh * escala).toFloat()
        desplazamiento = Offset(
            margen + sobraX / 2 - (minX * escala).toFloat(),
            margen + max(0f, sobraY / 2) - (minY * escala).toFloat(),
        )
    }

    /** Centra la vista en `(x, y)` arriba del panel inferior, acercando si estaba muy lejos. */
    fun centrarEn(x: Double, y: Double, tamano: IntSize, densidad: Float) {
        if (tamano.width <= 0 || tamano.height <= 0) return
        val escalaMinima = 55f * densidad
        if (escala < escalaMinima) escala = escalaMinima.coerceAtMost(ESCALA_MAX * densidad)
        val centroY = ((tamano.height - 280f * densidad).coerceAtLeast(tamano.height * 0.35f)) / 2f
        desplazamiento = Offset(
            tamano.width / 2f - (x * escala).toFloat(),
            centroY - (y * escala).toFloat(),
        )
    }

    /** Encuadra los ambientes y puntos pertenecientes a [circuitoId]. */
    fun encuadrarCircuito(obra: Obra, circuitoId: Long, tamano: IntSize, densidad: Float) {
        val margen = 36f * densidad
        val abajo = 160f * densidad
        val ancho = tamano.width - 2 * margen
        val alto = tamano.height - margen - abajo
        val ambs = obra.ambientes.filter { obra.circuitoDeAmbiente(it) == circuitoId }
        val pts = obra.puntos.filter { obra.circuitoDe(it) == circuitoId }
        val xs = ambs.flatMap { listOf(it.x, it.x + it.ancho) } + pts.map { it.x }
        val ys = ambs.flatMap { listOf(it.y, it.y + it.alto) } + pts.map { it.y }
        if (xs.isEmpty() || ancho <= 0 || alto <= 0) return
        val minX = xs.min()
        val maxX = xs.max()
        val minY = ys.min()
        val maxY = ys.max()
        val bw = max(maxX - minX, 1.5)
        val bh = max(maxY - minY, 1.5)
        escala = min(ancho / bw, alto / bh).toFloat().coerceIn(ESCALA_MIN * densidad, ESCALA_MAX * densidad)
        val sobraX = ancho - (bw * escala).toFloat()
        val sobraY = alto - (bh * escala).toFloat()
        desplazamiento = Offset(
            margen + sobraX / 2 - (minX * escala).toFloat(),
            margen + max(0f, sobraY / 2) - (minY * escala).toFloat(),
        )
    }

    companion object {
        /** En dp por metro. */
        const val ESCALA_MIN = 6f
        const val ESCALA_MAX = 400f
    }
}

/** Lo que se está arrastrando, ya con el lugar nuevo, hasta que se suelta. */
private sealed interface Arrastre {
    data class DeAmbiente(
        val id: Long,
        val x: Double,
        val y: Double,
        val ancho: Double,
        val alto: Double,
        /** Cuánto se movió (no cuando se cambia el tamaño), para llevar lo de adentro. */
        val dx: Double,
        val dy: Double,
        val puntos: Set<Long>,
        val ambientes: Set<Long>,
        val guiaX: Double? = null,
        val guiaY: Double? = null,
    ) : Arrastre

    data class DePunto(val id: Long, val x: Double, val y: Double) : Arrastre

    data class DeFondo(val x: Double, val y: Double) : Arrastre

    data class DeQuiebre(
        val tramoId: Long,
        val quiebres: List<Vertice>,
        val indiceActivo: Int,
        val guiaX: Double? = null,
        val guiaY: Double? = null,
    ) : Arrastre
}

/** Cuál de las 4 esquinas de un ambiente se está arrastrando para cambiar su tamaño. */
private enum class Esquina { ArribaIzquierda, ArribaDerecha, AbajoIzquierda, AbajoDerecha }

/** Qué se agarró al apoyar el dedo. */
private sealed interface Agarre {
    data object Fondo : Agarre
    data class Tirador(val a: Ambiente, val esquina: Esquina) : Agarre
    data class MoverAmbiente(val a: Ambiente, val puntos: Set<Long>, val ambientes: Set<Long>) : Agarre
    data class MoverPunto(val p: Punto) : Agarre
    data class MoverFondo(val fondo: FondoPlano) : Agarre
    data class MoverQuiebre(
        val tramo: TramoCable,
        val indice: Int,
        val esNuevo: Boolean,
        val inicioX: Double,
        val inicioY: Double,
    ) : Agarre
}

/** Datos derivados de la obra precalculados fuera del Canvas para no ordenar ni buscar en cada frame. */
private class DatosDibujoPlano(
    val ambientesOrdenados: List<Ambiente>,
    val circuitosPorId: Map<Long, Circuito>,
    val circuitoPorAmbiente: Map<Long, Long?>,
    val puertasPorAmbiente: Map<Long, List<Puerta>>,
    val tiposPorId: Map<Long, TipoPunto>,
    val puntosPorId: Map<Long, Punto>,
    val circuitoPorPunto: Map<Long, Long?>,
    val heredaPorPunto: Map<Long, Boolean>,
)

@Composable
fun PantallaPlano(vm: ElectroViewModel, obra: Obra) {
    val vista = vm.vista
    val c = colores
    val contexto = LocalContext.current
    val densidad = LocalDensity.current.density
    var tamano by remember { mutableStateOf(IntSize.Zero) }
    var arrastre by remember(obra.id) { mutableStateOf<Arrastre?>(null) }
    var bitmapFondo by remember(obra.fondo?.archivo, vm.versionFondo) { mutableStateOf<ImageBitmap?>(null) }
    var fondoCargado by remember(obra.fondo?.archivo, vm.versionFondo) { mutableStateOf(obra.fondo == null) }
    // Caché amplio para no re-maquetar nombres, letras ni cotas vivas en cada frame de zoom/arrastre.
    val medidor = rememberTextMeasurer(cacheSize = 128)
    val guiaTrazo = remember(densidad) { PathEffect.dashPathEffect(floatArrayOf(6 * densidad, 4 * densidad)) }
    val tierraTrazo = remember(densidad) { PathEffect.dashPathEffect(floatArrayOf(6 * densidad, 6 * densidad)) }

    fun procesarFondo(uri: android.net.Uri?) {
        if (uri == null) return
        val cx = if (tamano != IntSize.Zero && vista.escala > 0f) vista.aMetrosX(tamano.width / 2f) else 0.0
        val cy = if (tamano != IntSize.Zero && vista.escala > 0f) vista.aMetrosY((tamano.height - 220 * densidad) / 2f) else 0.0
        vm.importarFotoDeFondo(uri, cx, cy)
    }

    val elegirFotoFondoVisual = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), ::procesarFondo)
    val elegirFotoFondoContenido = rememberLauncherForActivityResult(ActivityResultContracts.GetContent(), ::procesarFondo)
    val abrirSelectorFoto = {
        try {
            if (ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(contexto)) {
                elegirFotoFondoVisual.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            } else {
                elegirFotoFondoContenido.launch("image/*")
            }
        } catch (_: Exception) {
            try {
                elegirFotoFondoContenido.launch("image/*")
            } catch (e: Exception) {
                vm.avisarError("No se pudo abrir la galería: ${e.message ?: "sin selector disponible"}")
            }
        }
    }

    // Launchers de fotos de puntos a nivel de PantallaPlano para no perder resultados si el panel se cierra o rota.
    fun procesarFotoPunto(uri: android.net.Uri?) {
        val puntoId = vm.puntoFotoPendienteId
        vm.puntoFotoPendienteId = null
        if (uri == null || puntoId == null) return
        vm.importarFotoDePuntoDesdeUri(puntoId, uri)
    }

    val elegirFotoPuntoVisual = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), ::procesarFotoPunto)
    val elegirFotoPuntoContenido = rememberLauncherForActivityResult(ActivityResultContracts.GetContent(), ::procesarFotoPunto)
    val sacarFotoPunto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { exito ->
        val pendiente = vm.capturaCamaraPendiente
        vm.capturaCamaraPendiente = null
        if (pendiente == null) return@rememberLauncherForActivityResult
        val (puntoId, archivoTemp, _) = pendiente
        if (!exito) {
            archivoTemp.delete()
            return@rememberLauncherForActivityResult
        }
        vm.importarFotoDePuntoDesdeCamara(puntoId, archivoTemp)
    }

    val abrirCamaraPunto: (Long) -> Unit = { puntoId ->
        try {
            val (archivoTemp, uriTemp) = crearDestinoCamara(contexto)
            vm.capturaCamaraPendiente = Triple(puntoId, archivoTemp, uriTemp)
            sacarFotoPunto.launch(uriTemp)
        } catch (e: Exception) {
            vm.capturaCamaraPendiente = null
            vm.avisarError("No se pudo abrir la cámara: ${e.message ?: "sin app de cámara"}")
        }
    }

    val abrirGaleriaPunto: (Long) -> Unit = { puntoId ->
        vm.puntoFotoPendienteId = puntoId
        try {
            if (ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(contexto)) {
                elegirFotoPuntoVisual.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            } else {
                elegirFotoPuntoContenido.launch("image/*")
            }
        } catch (_: Exception) {
            try {
                elegirFotoPuntoContenido.launch("image/*")
            } catch (e: Exception) {
                vm.puntoFotoPendienteId = null
                vm.avisarError("No se pudo abrir la galería: ${e.message ?: "sin selector disponible"}")
            }
        }
    }

    LaunchedEffect(obra.fondo?.archivo, vm.versionFondo) {
        val archivo = obra.fondo?.archivo
        if (archivo == null) {
            bitmapFondo = null
            fondoCargado = true
        } else {
            fondoCargado = false
            bitmapFondo = withContext(Dispatchers.IO) { cargarBitmapFondo(contexto, archivo) }
            fondoCargado = true
        }
    }

    // Lo que leen los gestos: siempre lo último, sin reiniciar el detector.
    val obraActual by rememberUpdatedState(obra)
    val seleccionActual by rememberUpdatedState(vm.seleccion)
    val modoActual by rememberUpdatedState(vm.modo)
    val calibracionActual by rememberUpdatedState(vm.calibracion)
    val moverFondoActual by rememberUpdatedState(vm.panelFondoAbierto && vm.moverFondoActivo)

    LaunchedEffect(tamano, obra.id, fondoCargado) {
        if (tamano == IntSize.Zero || vista.escala != 0f || vm.puntoACentrar != null || vm.circuitoAEncuadrar != null) return@LaunchedEffect
        if (obra.ambientes.isEmpty() && obra.puntos.isEmpty() && obra.fondo != null && !fondoCargado) return@LaunchedEffect
        val px = bitmapFondo?.let { IntSize(it.width, it.height) }
        vista.encuadrar(obra, tamano, densidad, px)
    }

    LaunchedEffect(tamano, vm.puntoACentrar, obra.id) {
        val id = vm.puntoACentrar ?: return@LaunchedEffect
        if (tamano == IntSize.Zero) return@LaunchedEffect
        obra.punto(id)?.let { vista.centrarEn(it.x, it.y, tamano, densidad) }
        vm.puntoCentrado()
    }

    LaunchedEffect(tamano, vm.circuitoAEncuadrar, obra.id) {
        val id = vm.circuitoAEncuadrar ?: return@LaunchedEffect
        if (tamano == IntSize.Zero) return@LaunchedEffect
        vista.encuadrarCircuito(obra, id, tamano, densidad)
        vm.circuitoEncuadrado()
    }

    val tipos = vm.libro.tipos
    val estados = remember(obra, tipos) { obra.estados(tipos) }
    val pasados = remember(estados) { estados.filter { it.pasado }.map { it.circuito.id }.toSet() }
    val datosDibujo = remember(obra, tipos) {
        val circuitosPorId = obra.circuitos.associateBy { it.id }
        val circPorAmb = obra.circuitosDeAmbientes()
        val tiposPorId = tipos.associateBy { it.id }
        val circPorPunto = HashMap<Long, Long?>(obra.puntos.size)
        val heredaPorPunto = HashMap<Long, Boolean>(obra.puntos.size)
        for (p in obra.puntos) {
            val manual = p.circuito?.takeIf { it in circuitosPorId }
            heredaPorPunto[p.id] = manual == null
            circPorPunto[p.id] = manual ?: obra.ambienteEn(p.x, p.y)?.let { circPorAmb[it.id] }
        }
        DatosDibujoPlano(
            ambientesOrdenados = obra.ambientes.sortedByDescending { it.superficie },
            circuitosPorId = circuitosPorId,
            circuitoPorAmbiente = circPorAmb,
            puertasPorAmbiente = obra.puertas.groupBy { it.ambienteId },
            tiposPorId = tiposPorId,
            puntosPorId = obra.puntos.associateBy { it.id },
            circuitoPorPunto = circPorPunto,
            heredaPorPunto = heredaPorPunto,
        )
    }

    fun agarrar(pos: Offset): Agarre {
        val o = obraActual
        // Durante la calibración se puede mover/hacer zoom al plano libremente antes de tocar los puntos.
        if (calibracionActual != null) return Agarre.Fondo
        if (moverFondoActual) {
            val f = o.fondo
            if (f != null) return Agarre.MoverFondo(f)
        }
        when (val s = seleccionActual) {
            is Seleccion.DeAmbiente -> {
                val a = o.ambiente(s.id) ?: return Agarre.Fondo
                val arribaIzq = vista.aPantalla(a.x, a.y)
                val abajoDer = vista.aPantalla(a.x + a.ancho, a.y + a.alto)
                val radioEsquina = min(26 * densidad, min(abajoDer.x - arribaIzq.x, abajoDer.y - arribaIzq.y) * 0.38f)
                    .coerceAtLeast(14 * densidad)
                val esquinas = listOf(
                    Esquina.ArribaIzquierda to arribaIzq,
                    Esquina.ArribaDerecha to Offset(abajoDer.x, arribaIzq.y),
                    Esquina.AbajoIzquierda to Offset(arribaIzq.x, abajoDer.y),
                    Esquina.AbajoDerecha to abajoDer,
                )
                val tocada = esquinas
                    .map { it.first to (it.second - pos).getDistance() }
                    .filter { it.second < radioEsquina }
                    .minByOrNull { it.second }?.first
                if (tocada != null) return Agarre.Tirador(a, tocada)
                if (a.contiene(vista.aMetrosX(pos.x), vista.aMetrosY(pos.y))) {
                    val (puntos, ambientes) = o.contenidoDe(a)
                    return Agarre.MoverAmbiente(a, puntos, ambientes)
                }
            }
            is Seleccion.DePunto -> {
                val p = o.punto(s.id) ?: return Agarre.Fondo
                if ((vista.aPantalla(p.x, p.y) - pos).getDistance() < 28 * densidad) return Agarre.MoverPunto(p)
            }
            is Seleccion.DeTramo -> {
                val t = o.tramo(s.id) ?: return Agarre.Fondo
                val recorrido = o.recorridoDeTramo(t) ?: return Agarre.Fondo
                // Primero detecta quiebres existentes (tiradores azules).
                var mejorIdx = -1
                var mejorDist = 26 * densidad
                t.quiebres.forEachIndexed { idx, v ->
                    val d = (vista.aPantalla(v.x, v.y) - pos).getDistance()
                    if (d < mejorDist) {
                        mejorDist = d
                        mejorIdx = idx
                    }
                }
                if (mejorIdx >= 0) {
                    val v = t.quiebres[mejorIdx]
                    return Agarre.MoverQuiebre(t, mejorIdx, esNuevo = false, v.x, v.y)
                }
                // Si se agarra el punto medio `+` de un segmento, crea un quiebre nuevo al vuelo.
                if (t.quiebres.size < MAX_QUIEBRES_TRAMO) {
                    var segIdx = -1
                    var segDist = 24 * densidad
                    var midX = 0.0
                    var midY = 0.0
                    for (i in 0 until recorrido.size - 1) {
                        val u = recorrido[i]
                        val v = recorrido[i + 1]
                        val su = vista.aPantalla(u.x, u.y)
                        val sv = vista.aPantalla(v.x, v.y)
                        if ((sv - su).getDistance() < 44 * densidad) continue
                        val centro = Offset((su.x + sv.x) / 2f, (su.y + sv.y) / 2f)
                        val d = (centro - pos).getDistance()
                        if (d < segDist) {
                            segDist = d
                            segIdx = i
                            midX = (u.x + v.x) / 2.0
                            midY = (u.y + v.y) / 2.0
                        }
                    }
                    if (segIdx >= 0) {
                        return Agarre.MoverQuiebre(t, segIdx, esNuevo = true, midX, midY)
                    }
                }
            }
            null -> Unit
        }
        return Agarre.Fondo
    }

    fun mover(agarre: Agarre, total: Offset): Arrastre? {
        if (vista.escala <= 0f) return null
        val dx = (total.x / vista.escala).toDouble()
        val dy = (total.y / vista.escala).toDouble()
        val tolerancia = (12 * densidad / vista.escala).toDouble()
        return when (agarre) {
            Agarre.Fondo -> null
            is Agarre.Tirador -> {
                val a = agarre.a
                val mueveIzq = agarre.esquina == Esquina.ArribaIzquierda || agarre.esquina == Esquina.AbajoIzquierda
                val mueveArr = agarre.esquina == Esquina.ArribaIzquierda || agarre.esquina == Esquina.ArribaDerecha
                val izq = if (mueveIzq) a.x + dx else a.x
                val arr = if (mueveArr) a.y + dy else a.y
                val der = if (mueveIzq) a.x + a.ancho else a.x + a.ancho + dx
                val aba = if (mueveArr) a.y + a.alto else a.y + a.alto + dy
                val res = obraActual.engancharAlRedimensionar(
                    a.id, izq, arr, der, aba, mueveIzq, mueveArr, tolerancia,
                )
                Arrastre.DeAmbiente(
                    a.id, res.x, res.y, res.ancho, res.alto,
                    0.0, 0.0, emptySet(), emptySet(),
                    res.guiaX, res.guiaY,
                )
            }
            is Agarre.MoverAmbiente -> {
                val a = agarre.a
                val res = obraActual.engancharAlMover(
                    a.id,
                    a.x + dx,
                    a.y + dy,
                    a.ancho,
                    a.alto,
                    tolerancia = tolerancia,
                    ignorar = agarre.ambientes,
                )
                Arrastre.DeAmbiente(
                    a.id, res.x, res.y, res.ancho, res.alto,
                    res.x - a.x, res.y - a.y, agarre.puntos, agarre.ambientes,
                    res.guiaX, res.guiaY,
                )
            }
            is Agarre.MoverPunto -> Arrastre.DePunto(agarre.p.id, agarre.p.x + dx, agarre.p.y + dy)
            is Agarre.MoverFondo -> Arrastre.DeFondo(agarre.fondo.x + dx, agarre.fondo.y + dy)
            is Agarre.MoverQuiebre -> {
                val t = agarre.tramo
                val recorrido = obraActual.recorridoDeTramo(t) ?: return null
                val vecinos = buildList {
                    recorrido.getOrNull(agarre.indice)?.let { add(it) }
                    val idxSig = if (agarre.esNuevo) agarre.indice + 1 else agarre.indice + 2
                    recorrido.getOrNull(idxSig)?.let { add(it) }
                }
                val res = obraActual.engancharQuiebre(agarre.inicioX + dx, agarre.inicioY + dy, vecinos, tolerancia)
                val nuevoV = Vertice(res.x, res.y)
                val lista = t.quiebres.toMutableList()
                if (agarre.esNuevo) {
                    lista.add(agarre.indice.coerceIn(0, lista.size), nuevoV)
                } else if (agarre.indice in lista.indices) {
                    lista[agarre.indice] = nuevoV
                }
                Arrastre.DeQuiebre(t.id, lista, agarre.indice, res.guiaX, res.guiaY)
            }
        }
    }

    fun puntoEn(pos: Offset): Punto? = obraActual.puntos
        .map { it to (vista.aPantalla(it.x, it.y) - pos).getDistance() }
        .filter { it.second < 22 * densidad }
        .minByOrNull { it.second }?.first

    fun tramoEn(pos: Offset): TramoCable? {
        val o = obraActual
        if (o.tramos.isEmpty()) return null
        val porId = o.puntos.associateBy { it.id }
        val tolerancia = 18 * densidad
        var mejor: TramoCable? = null
        var mejorDist = tolerancia.toDouble()
        for (t in o.tramos) {
            val a = porId[t.desdePuntoId] ?: continue
            val b = porId[t.hastaPuntoId] ?: continue
            var prev = vista.aPantalla(a.x, a.y)
            for (q in t.quiebres) {
                val cur = vista.aPantalla(q.x, q.y)
                val d = distanciaPuntoASegmento(pos.x.toDouble(), pos.y.toDouble(), prev.x.toDouble(), prev.y.toDouble(), cur.x.toDouble(), cur.y.toDouble())
                if (d < mejorDist) {
                    mejorDist = d
                    mejor = t
                }
                prev = cur
            }
            val fin = vista.aPantalla(b.x, b.y)
            val dFin = distanciaPuntoASegmento(pos.x.toDouble(), pos.y.toDouble(), prev.x.toDouble(), prev.y.toDouble(), fin.x.toDouble(), fin.y.toDouble())
            if (dFin < mejorDist) {
                mejorDist = dFin
                mejor = t
            }
        }
        return mejor
    }

    fun alTocar(pos: Offset) {
        val mx = vista.aMetrosX(pos.x)
        val my = vista.aMetrosY(pos.y)
        if (calibracionActual != null) {
            vm.tocarCalibracion(mx, my)
            return
        }
        if (moverFondoActual) return
        if (vm.circuitoResaltado != null) vm.quitarResaltado()
        val p = puntoEn(pos)
        if (modoActual is Modo.Cablear) {
            if (p != null) {
                vm.tocarPuntoParaCablear(p.id)
            } else {
                vm.avisar("Tocá un punto/caja para conectar el cable")
            }
            return
        }
        val t = if (p == null) tramoEn(pos) else null
        when {
            p != null -> vm.elegir(Seleccion.DePunto(p.id))
            t != null -> vm.elegir(Seleccion.DeTramo(t.id))
            modoActual is Modo.Poner -> vm.ponerPunto(mx, my)
            else -> vm.elegir(obraActual.ambienteEn(mx, my)?.let { Seleccion.DeAmbiente(it.id) })
        }
    }

    Box(Modifier.fillMaxSize()) {
        Canvas(
            Modifier
                .fillMaxSize()
                .testTag("plano")
                .onSizeChanged { tamano = it }
                .pointerInput(obra.id) {
                    awaitEachGesture {
                        val inicio = awaitFirstDown(requireUnconsumed = false).position
                        val agarre = agarrar(inicio)
                        var movio = false
                        var dosDedos = false
                        var total = Offset.Zero
                        while (true) {
                            val evento = awaitPointerEvent()
                            val apretados = evento.changes.count { it.pressed }
                            if (apretados == 0) break
                            if (apretados >= 2) {
                                if (!dosDedos) {
                                    dosDedos = true
                                    arrastre = null
                                }
                                val centro = evento.calculateCentroid(useCurrent = true)
                                vista.zoom(evento.calculateZoom(), centro, Vista.ESCALA_MIN * density, Vista.ESCALA_MAX * density)
                                vista.desplazamiento += evento.calculatePan()
                                evento.changes.forEach { it.consume() }
                            } else if (!dosDedos) {
                                val cambio = evento.changes.first { it.pressed }
                                val delta = cambio.positionChange()
                                total += delta
                                if (!movio && total.getDistance() > viewConfiguration.touchSlop) movio = true
                                if (movio) {
                                    if (agarre == Agarre.Fondo) vista.desplazamiento += delta else arrastre = mover(agarre, total)
                                    cambio.consume()
                                }
                            }
                        }
                        when {
                            dosDedos -> Unit
                            !movio -> alTocar(inicio)
                            else -> {
                                when (val a = arrastre) {
                                    is Arrastre.DeAmbiente -> vm.moverAmbiente(a.id, a.x, a.y, a.ancho, a.alto, redondearMedidas = false)
                                    is Arrastre.DePunto -> vm.moverPunto(a.id, a.x, a.y)
                                    is Arrastre.DeFondo -> vm.moverFondo(a.x, a.y)
                                    is Arrastre.DeQuiebre -> vm.actualizarQuiebresTramo(a.tramoId, a.quiebres)
                                    null -> Unit
                                }
                                arrastre = null
                            }
                        }
                    }
                },
        ) {
            if (vista.escala == 0f) return@Canvas
            val atenuarFondo = vm.fondoPlanoAtenuado || vm.modo is Modo.Cablear
            drawRect(c.planoFondo)
            dibujarFondoPlano(vista, obra.fondo, bitmapFondo, vm.fondoVisible, if (atenuarFondo) vm.opacidadFondo * 0.45f else vm.opacidadFondo, arrastre)
            dibujarGrilla(vista, c, atenuarFondo)
            dibujarPlano(
                vista = vista,
                obra = obra,
                datos = datosDibujo,
                seleccion = vm.seleccion,
                modo = vm.modo,
                arrastre = arrastre,
                pasados = pasados,
                circuitoResaltado = vm.circuitoResaltado,
                fondoAtenuado = atenuarFondo,
                mostrarCotas = vm.mostrarCotasPlano,
                guiaTrazo = guiaTrazo,
                tierraTrazo = tierraTrazo,
                medidor = medidor,
                c = c,
            )
            dibujarCalibracion(vista, vm.calibracion, medidor, c)
        }

        val formaFlotante = RoundedCornerShape(12.dp)
        Column(
            Modifier.fillMaxWidth().align(Alignment.TopStart).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (e in estados) {
                        Chip(
                            color(e.circuito.color),
                            "${e.circuito.nombre}  ${e.bocas}/${e.circuito.limite}",
                            colorDeConteo(e.bocas, e.circuito.limite),
                            fondo = c.flotante,
                        )
                    }
                }
                Row(
                    Modifier.padding(start = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.clip(formaFlotante).background(c.flotante).border(1.dp, c.borde, formaFlotante)) {
                        BotonIcono(Iconos.Deshacer, "Deshacer", vm::deshacer, habilitado = vm.puedeDeshacer)
                    }
                    Box(Modifier.clip(formaFlotante).background(c.flotante).border(1.dp, c.borde, formaFlotante)) {
                        BotonIcono(Iconos.Encuadrar, "Encuadrar", {
                            if (tamano != IntSize.Zero) {
                                val px = bitmapFondo?.let { IntSize(it.width, it.height) }
                                vista.encuadrar(obra, tamano, densidad, px)
                            }
                        })
                    }
                }
            }
            // Botones de visualización (distancias, transparencia y foto de fondo) en columna lateral derecha.
            Column(
                Modifier.align(Alignment.End),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val tieneFoto = obra.fondo != null
                val colorFoto = when {
                    vm.panelFondoAbierto || vm.calibracion != null -> c.acento
                    tieneFoto && vm.fondoVisible -> c.aviso
                    else -> c.textoSuave
                }
                Box(Modifier.clip(formaFlotante).background(c.flotante).border(1.dp, c.borde, formaFlotante)) {
                    BotonIcono(
                        Iconos.Regla,
                        "Ver distancias",
                        vm::alternarCotasPlano,
                        color = if (vm.mostrarCotasPlano) c.acento else c.textoSuave,
                    )
                }
                Box(Modifier.clip(formaFlotante).background(c.flotante).border(1.dp, c.borde, formaFlotante)) {
                    BotonIcono(
                        Iconos.Capas,
                        "Fondo transparente",
                        vm::alternarFondoAtenuado,
                        color = if (vm.fondoPlanoAtenuado) c.acento else c.textoSuave,
                    )
                }
                Box(Modifier.clip(formaFlotante).background(c.flotante).border(1.dp, c.borde, formaFlotante)) {
                    BotonIcono(
                        Iconos.Imagen,
                        "Foto de fondo",
                        { if (tieneFoto) vm.abrirPanelFondo() else abrirSelectorFoto() },
                        color = colorFoto,
                    )
                }
            }
        }

        Column(
            Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val cal = vm.calibracion
            val resaltado = vm.circuitoResaltado?.let { obra.circuito(it) }
            when {
                cal != null -> PanelCalibracion(vm, cal)
                vm.panelFondoAbierto && obra.fondo != null -> PanelFondo(vm, obra, bitmapFondo != null, abrirSelectorFoto)
                resaltado != null -> Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.flotante)
                        .border(1.dp, color(resaltado.color), RoundedCornerShape(12.dp))
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Punto(color(resaltado.color), 10)
                    Text(
                        "Resaltando: ${resaltado.nombre}",
                        Modifier.weight(1f),
                        color = c.texto,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    BotonIcono(Iconos.Cerrar, "Quitar resaltado", vm::quitarResaltado)
                }
                else -> when (val s = vm.seleccion) {
                    is Seleccion.DeAmbiente -> obra.ambiente(s.id)?.let { PanelAmbiente(vm, obra, it) }
                    is Seleccion.DePunto -> obra.punto(s.id)?.let {
                        PanelPunto(vm, obra, it, abrirCamaraPunto, abrirGaleriaPunto)
                    }
                    is Seleccion.DeTramo -> obra.tramo(s.id)?.let { PanelTramo(vm, obra, it) }
                    null -> Ayuda(vm, obra)
                }
            }
            Herramientas(vm, alAgregarAmbiente = {
                if (tamano != IntSize.Zero) {
                    // En el centro de lo que queda visible arriba de las herramientas.
                    val cx = vista.aMetrosX(tamano.width / 2f)
                    // Arriba del panel que se abre al elegirlo.
                    val cy = vista.aMetrosY((tamano.height - 280 * densidad) / 2f)
                    vm.agregarAmbiente(redondear(cx, 0.5), redondear(cy, 0.5))
                }
            })
        }
    }
}

// ---- Dibujo ----

private fun DrawScope.dibujarFondoPlano(
    vista: Vista,
    fondo: FondoPlano?,
    imagen: ImageBitmap?,
    visible: Boolean,
    opacidad: Float,
    arrastre: Arrastre?,
) {
    if (fondo == null || !visible || imagen == null) return
    val ar = arrastre as? Arrastre.DeFondo
    val fx = ar?.x ?: fondo.x
    val fy = ar?.y ?: fondo.y
    val topLeft = vista.aPantalla(fx, fy)
    val anchoPx = (imagen.width * fondo.metrosPorPixel * vista.escala).roundToInt()
    val altoPx = (imagen.height * fondo.metrosPorPixel * vista.escala).roundToInt()
    if (anchoPx <= 0 || altoPx <= 0) return
    drawImage(
        image = imagen,
        dstOffset = IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt()),
        dstSize = IntSize(anchoPx, altoPx),
        alpha = opacidad.coerceIn(0.1f, 1f),
    )
}

private fun DrawScope.dibujarCalibracion(
    vista: Vista,
    calibracion: Calibracion?,
    medidor: TextMeasurer,
    c: Colores,
) {
    val puntoA = when (calibracion) {
        is Calibracion.PuntoB -> vista.aPantalla(calibracion.ax, calibracion.ay)
        is Calibracion.Medida -> vista.aPantalla(calibracion.ax, calibracion.ay)
        else -> null
    } ?: return
    val puntoB = (calibracion as? Calibracion.Medida)?.let { vista.aPantalla(it.bx, it.by) }
    if (puntoB != null) {
        drawLine(c.aviso, puntoA, puntoB, 2.5f * density)
    }
    fun marcaCal(pos: Offset, letra: String) {
        val radio = 11 * density
        drawCircle(c.planoFondo, radio + 2 * density, pos)
        drawCircle(c.aviso, radio, pos)
        val t = medidor.measure(letra, TextStyle(color = Negro, fontSize = 11.sp, fontWeight = FontWeight.Bold))
        drawText(t, topLeft = pos - Offset(t.size.width / 2f, t.size.height / 2f))
    }
    marcaCal(puntoA, "A")
    if (puntoB != null) marcaCal(puntoB, "B")
}

private fun DrawScope.dibujarGrilla(vista: Vista, c: Colores, atenuada: Boolean = false) {
    val escala = vista.escala
    // Con mucho zoom afuera, de a 5 metros para que no sea una mancha.
    val paso = if (escala < 14 * density) 5.0 else 1.0
    val desdeX = floor(vista.aMetrosX(0f) / paso) * paso
    val hastaX = vista.aMetrosX(size.width)
    val desdeY = floor(vista.aMetrosY(0f) / paso) * paso
    val hastaY = vista.aMetrosY(size.height)
    val alfa = if (atenuada) 0.4f else 1f
    val colorFina = c.grillaFina.copy(alpha = c.grillaFina.alpha * alfa)
    val colorFuerte = c.grillaFuerte.copy(alpha = c.grillaFuerte.alpha * alfa)
    var x = desdeX
    while (x <= hastaX) {
        val px = vista.aPantalla(x, 0.0).x
        val fuerte = Math.floorMod(Math.round(x), 5) == 0
        drawLine(if (fuerte) colorFuerte else colorFina, Offset(px, 0f), Offset(px, size.height), 1f)
        x += paso
    }
    var y = desdeY
    while (y <= hastaY) {
        val py = vista.aPantalla(0.0, y).y
        val fuerte = Math.floorMod(Math.round(y), 5) == 0
        drawLine(if (fuerte) colorFuerte else colorFina, Offset(0f, py), Offset(size.width, py), 1f)
        y += paso
    }
}

private fun DrawScope.dibujarPlano(
    vista: Vista,
    obra: Obra,
    datos: DatosDibujoPlano,
    seleccion: Seleccion?,
    modo: Modo,
    arrastre: Arrastre?,
    pasados: Set<Long>,
    circuitoResaltado: Long?,
    fondoAtenuado: Boolean,
    mostrarCotas: Boolean,
    guiaTrazo: PathEffect,
    tierraTrazo: PathEffect,
    medidor: TextMeasurer,
    c: Colores,
) {
    val arrastreAmbiente = arrastre as? Arrastre.DeAmbiente
    val arrastrePunto = arrastre as? Arrastre.DePunto
    val arrastreQuiebre = arrastre as? Arrastre.DeQuiebre

    // Los grandes primero, así los de adentro (la cocina en el sector) quedan arriba.
    for (original in datos.ambientesOrdenados) {
        val ax: Double
        val ay: Double
        val aancho: Double
        val aalto: Double
        when {
            arrastreAmbiente != null && original.id == arrastreAmbiente.id -> {
                ax = arrastreAmbiente.x
                ay = arrastreAmbiente.y
                aancho = arrastreAmbiente.ancho
                aalto = arrastreAmbiente.alto
            }
            arrastreAmbiente != null && original.id in arrastreAmbiente.ambientes -> {
                ax = original.x + arrastreAmbiente.dx
                ay = original.y + arrastreAmbiente.dy
                aancho = original.ancho
                aalto = original.alto
            }
            else -> {
                ax = original.x
                ay = original.y
                aancho = original.ancho
                aalto = original.alto
            }
        }
        val elegido = seleccion == Seleccion.DeAmbiente(original.id)
        val idCircuitoAmb = datos.circuitoPorAmbiente[original.id]
        val circuito = datos.circuitosPorId[idCircuitoAmb]
        val tinte = circuito?.let { colorDeTrazo(it.color, c.esOscuro) }
        val resaltado = circuitoResaltado != null && idCircuitoAmb == circuitoResaltado
        val atenuado = (circuitoResaltado != null && !resaltado) || (fondoAtenuado && !elegido)
        val arriba = vista.aPantalla(ax, ay)
        val abajo = vista.aPantalla(ax + aancho, ay + aalto)
        val tam = Size(abajo.x - arriba.x, abajo.y - arriba.y)
        val relleno = when {
            fondoAtenuado && !elegido -> (tinte?.copy(alpha = 0.03f) ?: c.ambienteVacio.copy(alpha = 0.25f))
            resaltado && tinte != null -> tinte.copy(alpha = if (c.esOscuro) 0.30f else 0.25f)
            atenuado -> (tinte?.copy(alpha = 0.04f) ?: c.ambienteVacio.copy(alpha = 0.5f))
            tinte != null -> tinte.copy(alpha = if (c.esOscuro) 0.14f else 0.11f)
            else -> c.ambienteVacio
        }
        drawRect(relleno, arriba, tam)
        drawRect(
            when {
                elegido -> c.acento
                fondoAtenuado -> (tinte ?: c.ambienteBorde).copy(alpha = 0.35f)
                resaltado && tinte != null -> tinte
                atenuado -> (tinte ?: c.ambienteBorde).copy(alpha = 0.25f)
                tinte != null -> tinte.copy(alpha = 0.88f)
                else -> c.ambienteBorde
            },
            arriba,
            tam,
            style = Stroke(
                when {
                    resaltado -> 3.2f * density
                    elegido -> 2.5f * density
                    else -> 1.7f * density
                },
            ),
        )
        // Puertas dibujadas sobre las paredes de este ambiente (vano + hoja abierta + arco de barrido).
        val puertasAmb = datos.puertasPorAmbiente[original.id].orEmpty()
        if (puertasAmb.isNotEmpty()) {
            val ambActual = if (ax == original.x && ay == original.y && aancho == original.ancho && aalto == original.alto) {
                original
            } else {
                original.copy(x = ax, y = ay, ancho = aancho, alto = aalto)
            }
            val colorPuerta = c.aviso.copy(alpha = if (atenuado) 0.45f else 0.95f)
            for (pt in puertasAmb) {
                val seg = pt.segmentoEn(ambActual)
                val p1 = vista.aPantalla(seg.x1, seg.y1)
                val p2 = vista.aPantalla(seg.x2, seg.y2)
                val wPx = hypot(p2.x - p1.x, p2.y - p1.y)
                if (wPx < 4f) continue
                // Abre el vano sobre la pared.
                drawLine(c.planoFondo, p1, p2, 3.6f * density, cap = StrokeCap.Butt)
                val puntaHoja: Offset
                val angInicio: Float
                when (pt.lado) {
                    LadoPared.Arriba -> {
                        puntaHoja = Offset(p1.x, p1.y + wPx)
                        angInicio = 0f
                    }
                    LadoPared.Abajo -> {
                        puntaHoja = Offset(p1.x, p1.y - wPx)
                        angInicio = 270f
                    }
                    LadoPared.Izquierda -> {
                        puntaHoja = Offset(p1.x + wPx, p1.y)
                        angInicio = 0f
                    }
                    LadoPared.Derecha -> {
                        puntaHoja = Offset(p1.x - wPx, p1.y)
                        angInicio = 90f
                    }
                }
                drawLine(colorPuerta, p1, puntaHoja, 2f * density, cap = StrokeCap.Round)
                drawArc(
                    color = colorPuerta.copy(alpha = colorPuerta.alpha * 0.65f),
                    startAngle = angInicio,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(p1.x - wPx, p1.y - wPx),
                    size = Size(wPx * 2f, wPx * 2f),
                    style = Stroke(1.2f * density, pathEffect = guiaTrazo),
                )
            }
        }

        // Nombre y medidas en la esquina de arriba.
        val anchoTexto = (tam.width - 10 * density).toInt()
        if (anchoTexto > 16 * density && tam.height > 18 * density) {
            val nombre = medidor.measure(
                original.nombre,
                TextStyle(
                    color = if (atenuado) c.texto.copy(alpha = 0.35f) else c.texto,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                constraints = Constraints(maxWidth = anchoTexto),
            )
            drawText(nombre, topLeft = arriba + Offset(5 * density, 4 * density))
            if (tam.height > 36 * density) {
                val medidas = medidor.measure(
                    "${metros(aancho).removeSuffix(" m")} × ${metros(aalto)}",
                    TextStyle(color = if (atenuado) c.gris.copy(alpha = 0.35f) else c.gris, fontSize = 10.sp),
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = anchoTexto),
                )
                drawText(medidas, topLeft = arriba + Offset(5 * density, 4 * density + nombre.size.height))
            }
        }
        if (elegido) {
            // Las medidas sobre los lados, y las 4 esquinas para cambiar el tamaño.
            etiqueta(medidor, metros(aancho), Offset((arriba.x + abajo.x) / 2, arriba.y - 14 * density), c)
            etiqueta(medidor, metros(aalto), Offset(abajo.x + 12 * density, (arriba.y + abajo.y) / 2), c, alinearIzquierda = true)
            val esquinas = listOf(
                arriba,
                Offset(abajo.x, arriba.y),
                Offset(arriba.x, abajo.y),
                abajo,
            )
            for (esquina in esquinas) {
                drawCircle(c.planoFondo, 10.5f * density, esquina)
                drawCircle(c.acento, 8f * density, esquina)
                drawCircle(c.sobreAcento, 2.5f * density, esquina)
            }
        }
    }

    // Guías de enganche magnético mientras se arrastra un ambiente o un quiebre de cable.
    val guiaX = arrastreAmbiente?.guiaX ?: arrastreQuiebre?.guiaX
    val guiaY = arrastreAmbiente?.guiaY ?: arrastreQuiebre?.guiaY
    if (guiaX != null) {
        val px = vista.aPantalla(guiaX, 0.0).x
        drawLine(c.aviso, Offset(px, 0f), Offset(px, size.height), 1.5f * density, pathEffect = guiaTrazo)
    }
    if (guiaY != null) {
        val py = vista.aPantalla(0.0, guiaY).y
        drawLine(c.aviso, Offset(0f, py), Offset(size.width, py), 1.5f * density, pathEffect = guiaTrazo)
    }

    // Tramos de cableado entre cajas (polilíneas con conductores paralelos siguiendo arrastres en vivo).
    fun puntoX(p: Punto): Double = when {
        arrastrePunto?.id == p.id -> arrastrePunto.x
        arrastreAmbiente != null && p.id in arrastreAmbiente.puntos -> p.x + arrastreAmbiente.dx
        else -> p.x
    }

    fun puntoY(p: Punto): Double = when {
        arrastrePunto?.id == p.id -> arrastrePunto.y
        arrastreAmbiente != null && p.id in arrastreAmbiente.puntos -> p.y + arrastreAmbiente.dy
        else -> p.y
    }

    for (tramo in obra.tramos) {
        val p1 = datos.puntosPorId[tramo.desdePuntoId] ?: continue
        val p2 = datos.puntosPorId[tramo.hastaPuntoId] ?: continue
        val x1 = puntoX(p1)
        val y1 = puntoY(p1)
        val x2 = puntoX(p2)
        val y2 = puntoY(p2)

        val quiebresActuales = when {
            arrastreQuiebre?.tramoId == tramo.id -> arrastreQuiebre.quiebres
            arrastreAmbiente != null && tramo.quiebres.isNotEmpty() &&
                tramo.desdePuntoId in arrastreAmbiente.puntos && tramo.hastaPuntoId in arrastreAmbiente.puntos ->
                tramo.quiebres.map { v -> Vertice(v.x + arrastreAmbiente.dx, v.y + arrastreAmbiente.dy) }
            else -> tramo.quiebres
        }

        val verticesMetros = ArrayList<Vertice>(quiebresActuales.size + 2).apply {
            add(Vertice(x1, y1))
            addAll(quiebresActuales)
            add(Vertice(x2, y2))
        }
        val nVert = verticesMetros.size
        val sx = FloatArray(nVert)
        val sy = FloatArray(nVert)
        var largoPx = 0f
        for (i in 0 until nVert) {
            val s = vista.aPantalla(verticesMetros[i].x, verticesMetros[i].y)
            sx[i] = s.x
            sy[i] = s.y
            if (i > 0) largoPx += hypot(sx[i] - sx[i - 1], sy[i] - sy[i - 1])
        }
        if (largoPx < 1f) continue

        val k = tramo.colores.size
        val sep = if (k > 5) 2.5f * density else 3.2f * density
        val grosor = if (k > 5) 2.2f * density else 2.6f * density
        val tramoElegido = seleccion == Seleccion.DeTramo(tramo.id)
        val conectadoAPuntoElegido = seleccion is Seleccion.DePunto &&
            (seleccion.id == tramo.desdePuntoId || seleccion.id == tramo.hastaPuntoId)
        val cableAtenuado = circuitoResaltado != null && !tramoElegido
        val alfaCable = if (cableAtenuado) 0.25f else 1f

        if (tramoElegido || conectadoAPuntoElegido) {
            val anchoResaltado = (k - 1).coerceAtLeast(0) * sep + grosor + 8f * density
            val rutaBase = pathDesdePolilinea(sx, sy)
            drawPath(
                rutaBase,
                c.acento.copy(alpha = if (tramoElegido) 0.30f else 0.16f),
                style = Stroke(anchoResaltado, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        tramo.colores.forEachIndexed { idx, colorCable ->
            val desp = (idx - (k - 1) / 2f) * sep
            val (ox, oy) = desplazarPolilineaPantalla(sx, sy, desp)
            val ruta = pathDesdePolilinea(ox, oy)
            // Contorno de contraste para que el negro se vea en modo oscuro y el blanco en modo claro.
            val contorno = when {
                colorCable == ColorCable.Negro && c.esOscuro -> Color(0xFFD0DCEB).copy(alpha = 0.65f * alfaCable)
                colorCable == ColorCable.Blanco && !c.esOscuro -> Color(0xFF334155).copy(alpha = 0.80f * alfaCable)
                k > 1 -> c.planoFondo.copy(alpha = 0.70f * alfaCable)
                else -> null
            }
            if (contorno != null) {
                drawPath(ruta, contorno, style = Stroke(grosor + 1.4f * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            drawPath(
                ruta,
                Color(colorCable.argb).copy(alpha = alfaCable),
                style = Stroke(grosor, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            val sec = colorCable.argbSecundario
            if (sec != null) {
                drawPath(
                    ruta,
                    Color(sec).copy(alpha = alfaCable),
                    style = Stroke(grosor, cap = StrokeCap.Butt, join = StrokeJoin.Round, pathEffect = tierraTrazo),
                )
            }
        }

        if (largoPx >= 34 * density || tramoElegido) {
            val dist = tramo.distanciaManual ?: longitudPolilinea(verticesMetros)
            val etiquetaDist = if (tramo.distanciaManual != null) "${metros(dist)}*" else metros(dist)
            val medioM = puntoMedioPolilinea(verticesMetros)
            val medio = vista.aPantalla(medioM.x, medioM.y)
            // Si el tramo está elegido, desplazamos apenas la etiqueta para no tapar los tiradores de quiebre.
            val offsetEtiqueta = if (tramoElegido) Offset(medio.x, medio.y - 16 * density) else medio
            etiqueta(medidor, etiquetaDist, offsetEtiqueta, c, destacada = tramoElegido)
        }

        // Tiradores de quiebre arrastrables cuando el cable está elegido.
        if (tramoElegido) {
            if (quiebresActuales.size < MAX_QUIEBRES_TRAMO && arrastreQuiebre == null) {
                // Puntito `+` sutil en la mitad de cada segmento largo para crear un quiebre arrastrando.
                for (i in 0 until nVert - 1) {
                    val segLen = hypot(sx[i + 1] - sx[i], sy[i + 1] - sy[i])
                    if (segLen < 44 * density) continue
                    val mx = (sx[i] + sx[i + 1]) / 2f
                    val my = (sy[i] + sy[i + 1]) / 2f
                    val posMas = Offset(mx, my)
                    val rMas = 7.5f * density
                    drawCircle(c.etiquetaFondo, rMas, posMas)
                    drawCircle(c.acento, rMas, posMas, style = Stroke(1.3f * density))
                    val cruz = 3.2f * density
                    drawLine(c.acento, Offset(mx - cruz, my), Offset(mx + cruz, my), 1.4f * density, cap = StrokeCap.Round)
                    drawLine(c.acento, Offset(mx, my - cruz), Offset(mx, my + cruz), 1.4f * density, cap = StrokeCap.Round)
                }
            }
            quiebresActuales.forEachIndexed { idx, v ->
                val posQ = vista.aPantalla(v.x, v.y)
                val activo = arrastreQuiebre?.tramoId == tramo.id && arrastreQuiebre.indiceActivo == idx
                drawCircle(c.planoFondo, (if (activo) 11.5f else 9.5f) * density, posQ)
                drawCircle(if (activo) c.aviso else c.acento, (if (activo) 8.5f else 7f) * density, posQ)
                drawCircle(c.sobreAcento, 2.4f * density, posQ)
            }
        }
    }

    // Cotas en vivo a las paredes más cercanas (para todos los puntos si «Ver distancias» está activo, o solo el elegido).
    val puntoSeleccionadoId = (seleccion as? Seleccion.DePunto)?.id
    fun dibujarCotasParedPunto(p: Punto, esSeleccionado: Boolean) {
        val px = puntoX(p)
        val py = puntoY(p)
        val amb = obra.ambienteEn(px, py) ?: return
        val pCentro = vista.aPantalla(px, py)
        val alfaLinea = if (esSeleccionado) 0.78f else 0.45f
        val grosorLinea = (if (esSeleccionado) 1.3f else 1.0f) * density
        val minPx = (if (esSeleccionado) 14f else 22f) * density

        val dIzq = (px - amb.x).coerceAtLeast(0.0)
        val dDer = (amb.x + amb.ancho - px).coerceAtLeast(0.0)
        val xPared = if (dIzq <= dDer) amb.x else amb.x + amb.ancho
        val dH = min(dIzq, dDer)
        val pParedH = vista.aPantalla(xPared, py)
        if (hypot(pCentro.x - pParedH.x, pCentro.y - pParedH.y) >= minPx) {
            drawLine(c.acento.copy(alpha = alfaLinea), pCentro, pParedH, grosorLinea, pathEffect = guiaTrazo)
            etiqueta(
                medidor,
                metros(dH),
                Offset((pCentro.x + pParedH.x) / 2f, pCentro.y - 10 * density),
                c,
                destacada = esSeleccionado,
                compacta = !esSeleccionado,
            )
        }

        val dArr = (py - amb.y).coerceAtLeast(0.0)
        val dAba = (amb.y + amb.alto - py).coerceAtLeast(0.0)
        val yPared = if (dArr <= dAba) amb.y else amb.y + amb.alto
        val dV = min(dArr, dAba)
        val pParedV = vista.aPantalla(px, yPared)
        if (hypot(pCentro.x - pParedV.x, pCentro.y - pParedV.y) >= minPx) {
            drawLine(c.acento.copy(alpha = alfaLinea), pCentro, pParedV, grosorLinea, pathEffect = guiaTrazo)
            etiqueta(
                medidor,
                metros(dV),
                Offset(pCentro.x + 10 * density, (pCentro.y + pParedV.y) / 2f),
                c,
                alinearIzquierda = true,
                destacada = esSeleccionado,
                compacta = !esSeleccionado,
            )
        }
    }
    if (mostrarCotas) {
        for (p in obra.puntos) {
            if (p.id != puntoSeleccionadoId) dibujarCotasParedPunto(p, esSeleccionado = false)
        }
    }
    if (puntoSeleccionadoId != null) {
        datos.puntosPorId[puntoSeleccionadoId]?.let { dibujarCotasParedPunto(it, esSeleccionado = true) }
    }

    val origenCableId = (modo as? Modo.Cablear)?.desdePuntoId
    val radio = 11 * density
    for (original in obra.puntos) {
        val px = puntoX(original)
        val py = puntoY(original)
        val tipo = datos.tiposPorId[original.tipo] ?: continue
        val centro = vista.aPantalla(px, py)
        val elegido = seleccion == Seleccion.DePunto(original.id) || origenCableId == original.id
        val circuito = datos.circuitoPorPunto[original.id]
        val puntoAtenuado = circuitoResaltado != null && circuito != circuitoResaltado
        val alfa = if (puntoAtenuado) 0.28f else 1f
        if (elegido) drawCircle(c.acento, radio + 4 * density, centro)
        if (circuitoResaltado != null && circuito == circuitoResaltado) {
            drawCircle(c.acento, radio + 3 * density, centro, style = Stroke(2 * density))
        }
        if (circuito != null && circuito in pasados && tipo.cuenta) {
            drawCircle(c.error.copy(alpha = alfa), radio + 3 * density, centro, style = Stroke(2 * density))
        }
        drawCircle(c.marcaBorde.copy(alpha = alfa), radio + 1.2f * density, centro)
        drawCircle(color(tipo.color).copy(alpha = alfa), radio, centro)
        val letra = medidor.measure(
            tipo.letra,
            TextStyle(color = Negro.copy(alpha = alfa), fontSize = if (tipo.letra.length > 1) 9.sp else 11.sp, fontWeight = FontWeight.Bold),
        )
        drawText(letra, topLeft = centro - Offset(letra.size.width / 2f, letra.size.height / 2f))
        // Puntito si se le eligió el circuito a mano (no el del ambiente).
        if (datos.heredaPorPunto[original.id] == false) {
            val posMarca = centro + Offset(radio * 0.75f, -radio * 0.75f)
            drawCircle(c.planoFondo.copy(alpha = alfa), 3.6f * density, posMarca)
            drawCircle(c.marcaManual.copy(alpha = alfa), 2.3f * density, posMarca)
        }
        // Nombre del punto (ej. «Luz 1») y altura desde el piso (si las cotas globales están activas o el punto está elegido).
        val nombreLimpio = original.nota.trim().let { if (it.length > 16) it.take(15).trimEnd() + "…" else it }
        val alturaTexto = original.alturaPiso?.takeIf { mostrarCotas || elegido }?.let { "h ${metros(it).removeSuffix(" m")}m" }
        val pie = when {
            nombreLimpio.isNotEmpty() && alturaTexto != null -> "$nombreLimpio · $alturaTexto"
            nombreLimpio.isNotEmpty() -> nombreLimpio
            alturaTexto != null -> alturaTexto
            else -> ""
        }
        if (pie.isNotEmpty() && (elegido || mostrarCotas || vista.escala >= 18 * density) && !puntoAtenuado) {
            etiqueta(
                medidor,
                pie,
                Offset(centro.x, centro.y + radio + 11 * density),
                c,
                destacada = elegido,
                compacta = !elegido,
            )
        }
    }
}

/** Un cartelito con una medida o etiqueta sobre el plano. */
private fun DrawScope.etiqueta(
    medidor: TextMeasurer,
    texto: String,
    en: Offset,
    c: Colores,
    alinearIzquierda: Boolean = false,
    destacada: Boolean = false,
    compacta: Boolean = false,
) {
    val t = medidor.measure(
        texto,
        TextStyle(
            color = if (destacada) c.acento else c.texto,
            fontSize = if (compacta) 9.5.sp else 11.sp,
            fontWeight = if (compacta) FontWeight.Medium else FontWeight.SemiBold,
        ),
    )
    val pad = (if (compacta) 3f else 4f) * density
    val ancho = t.size.width + 2 * pad
    val alto = t.size.height.toFloat()
    val izquierda = if (alinearIzquierda) en.x else en.x - ancho / 2
    val esquina = CornerRadius((if (compacta) 4.5f else 6f) * density)
    drawRoundRect(c.etiquetaFondo.copy(alpha = if (compacta) 0.90f else 1f), Offset(izquierda, en.y - alto / 2), Size(ancho, alto), esquina)
    drawRoundRect(
        if (destacada) c.acento else c.borde,
        Offset(izquierda, en.y - alto / 2),
        Size(ancho, alto),
        esquina,
        style = Stroke((if (destacada) 1.4f else 0.9f) * density),
    )
    drawText(t, topLeft = Offset(izquierda + pad, en.y - alto / 2))
}

// ---- Herramientas y paneles ----

@Composable
private fun Herramientas(vm: ElectroViewModel, alAgregarAmbiente: () -> Unit) {
    val c = colores
    val forma = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(c.flotante)
            .border(1.dp, c.borde, forma)
            .horizontalScroll(rememberScrollState())
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Herramienta("Elegir", vm.modo == Modo.Elegir, { vm.elegirModo(Modo.Elegir) }) {
            Icon(Iconos.Puntero, null, Modifier.size(20.dp), tint = if (vm.modo == Modo.Elegir) c.sobreAcento else c.texto)
        }
        Herramienta("Ambiente", false, alAgregarAmbiente) {
            Icon(Iconos.Cuadrado, null, Modifier.size(20.dp), tint = c.texto)
        }
        val cableando = vm.modo is Modo.Cablear
        Herramienta("Cable", cableando, { vm.elegirModo(Modo.Cablear()) }) {
            Icon(Iconos.Cable, null, Modifier.size(20.dp), tint = if (cableando) c.sobreAcento else c.texto)
        }
        Box(Modifier.size(1.dp, 34.dp).background(c.borde))
        for (t in vm.libro.tipos) {
            val activo = vm.modo == Modo.Poner(t.id)
            Herramienta(t.nombre, activo, { vm.elegirModo(Modo.Poner(t.id)) }) {
                Marca(t.letra, color(t.color), 22)
            }
        }
    }
}

@Composable
private fun Herramienta(nombre: String, activa: Boolean, alTocar: () -> Unit, icono: @Composable () -> Unit) {
    val c = colores
    Column(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (activa) c.acento else Color.Transparent)
            .clickable(onClick = alTocar)
            .semantics { contentDescription = nombre }
            .testTag("herramienta-$nombre")
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .widthIn(min = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        icono()
        Text(
            nombre,
            color = if (activa) c.sobreAcento else c.gris,
            fontSize = 10.sp,
            fontWeight = if (activa) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

/** Debajo del plano cuando no hay nada elegido: qué hacer ahora. */
@Composable
private fun Ayuda(vm: ElectroViewModel, obra: Obra) {
    val c = colores
    val modo = vm.modo
    val tipoPoner = (modo as? Modo.Poner)?.let { vm.libro.tipo(it.tipo) }
    val proximoAuto = remember(obra, tipoPoner) { tipoPoner?.let { obra.siguienteNombrePunto(it) } }
    val texto = when {
        modo is Modo.Cablear -> {
            val desdeId = modo.desdePuntoId
            if (desdeId == null) {
                "Tocá el primer punto (caja) donde empieza el cableado."
            } else {
                val origen = obra.punto(desdeId)?.let { p -> p.nota.ifBlank { vm.libro.tipo(p.tipo)?.nombre } } ?: "punto"
                "Desde $origen: tocá el segundo punto para conectar el cable y ver la distancia."
            }
        }
        tipoPoner != null -> {
            if (vm.autonumerarPuntos && proximoAuto != null) {
                "Tocá el plano para poner «$proximoAuto». Tocá «Elegir» al terminar."
            } else {
                "Tocá el plano para poner: ${tipoPoner.nombre}. Tocá «Elegir» cuando termines."
            }
        }
        obra.ambientes.isEmpty() -> "Tocá «Ambiente» para dibujar el primer rectángulo. Con dos dedos acercás y alejás."
        else -> "Tocá un ambiente, punto o cable para cambiarlo. Usá «Cable» para unir cajas con colores."
    }
    val forma = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(c.flotante)
            .border(1.dp, c.borde, forma)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            texto,
            Modifier.weight(1f),
            color = c.gris,
            fontSize = 12.sp,
            lineHeight = 16.sp,
        )
        if (tipoPoner != null) {
            val activa = vm.autonumerarPuntos
            Text(
                if (activa) "Numerar: Sí" else "Numerar: No",
                Modifier
                    .clip(CircleShape)
                    .background(if (activa) c.acento else c.superficie)
                    .border(1.dp, if (activa) c.acento else c.bordeFuerte, CircleShape)
                    .clickable(onClick = vm::alternarAutonumerar)
                    .testTag("toggle-autonumerar")
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                color = if (activa) c.sobreAcento else c.textoSuave,
                fontSize = 11.sp,
                fontWeight = if (activa) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
            )
        }
    }
}

/** Un panel de abajo que no tapa todo el plano. */
@Composable
private fun Panel(contenido: @Composable () -> Unit) {
    val c = colores
    val forma = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 300.dp)
            .clip(forma)
            .background(c.flotante)
            .border(1.dp, c.bordeFuerte, forma)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { contenido() }
}

/** `3.5` → `3,5` para escribir en un campo. */
private fun numero(v: Double): String = metros(v).removeSuffix(" m")

@Composable
private fun PanelAmbiente(vm: ElectroViewModel, obra: Obra, a: Ambiente) {
    val c = colores
    var editando by remember(a.id) { mutableStateOf(false) }
    var nombre by remember(a.id, a.nombre) { mutableStateOf(a.nombre) }
    var ancho by remember(a.id, a.ancho) { mutableStateOf(numero(a.ancho)) }
    var alto by remember(a.id, a.alto) { mutableStateOf(numero(a.alto)) }
    var techo by remember(a.id, a.alturaTecho) { mutableStateOf(a.alturaTecho?.let(::numero).orEmpty()) }
    var agregandoPuerta by remember(a.id) { mutableStateOf(false) }
    var ladoPuerta by remember(a.id) { mutableStateOf(LadoPared.Abajo) }
    val largoParedPuerta = a.largoPared(ladoPuerta)
    val anchoPuertaSugerido = min(0.8, largoParedPuerta)
    var anchoPuerta by remember(a.id, ladoPuerta, largoParedPuerta) { mutableStateOf(numero(anchoPuertaSugerido)) }
    var posPuerta by remember(a.id, ladoPuerta, largoParedPuerta) {
        val defecto = ((largoParedPuerta - anchoPuertaSugerido) / 2.0).coerceAtLeast(0.0)
        mutableStateOf(numero(redondear(defecto, 0.1)))
    }
    val puertasAmb = remember(obra.puertas, a.id) { obra.puertas.filter { it.ambienteId == a.id } }
    val guardar = { if (vm.guardarAmbiente(a.id, nombre, ancho, alto, techo)) editando = false }
    val b = Borrable(Borrable.Tipo.Ambiente, a.id)
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Titulo(a.nombre)
                val medBase = "${metros(a.ancho).removeSuffix(" m")} × ${metros(a.alto)}"
                val medTecho = a.alturaTecho?.let { " · Techo ${metros(it)}" }.orEmpty()
                Nota("$medBase$medTecho")
            }
            BotonIcono(Iconos.Copiar, "Duplicar", { vm.duplicarAmbiente(a.id) })
            BotonIcono(Iconos.Lapiz, "Nombre y medidas", { editando = !editando }, if (editando) c.acento else c.gris)
            BotonIcono(Iconos.Cerrar, "Cerrar", { vm.elegir(null) })
        }
        if (editando) {
            ConEtiqueta("Nombre") {
                Campo(nombre, { nombre = it }, "Cocina", "ambiente-nombre", Modifier.fillMaxWidth())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ConEtiqueta("Ancho (m)", Modifier.weight(1f)) {
                    Campo(ancho, { ancho = it }, "3", "ambiente-ancho", Modifier.fillMaxWidth(), numerico = true)
                }
                ConEtiqueta("Largo (m)", Modifier.weight(1f)) {
                    Campo(alto, { alto = it }, "3", "ambiente-largo", Modifier.fillMaxWidth(), numerico = true)
                }
                ConEtiqueta("Techo (m)", Modifier.weight(1f)) {
                    Campo(techo, { techo = it }, "2,6", "ambiente-techo", Modifier.fillMaxWidth(), numerico = true, alTerminar = { guardar() })
                }
            }
            BotonPrincipal("Guardar", { guardar() })
        }

        val propio = a.circuito?.takeIf { obra.circuito(it) != null }
        val heredado = if (propio == null) obra.circuito(obra.circuitoDeAmbiente(a)) else null
        if (obra.circuitos.isEmpty()) {
            Nota("Agregá circuitos en la pestaña «Circuitos».", color = c.aviso)
        } else {
            Opciones(
                listOf(Opcion<Long?>(null, if (heredado != null) "El de afuera (${heredado.nombre})" else "Sin circuito")) +
                    obra.circuitos.map { Opcion<Long?>(it.id, it.nombre, color(it.color)) },
                propio,
                "ambiente-circuito",
                enUnaLinea = true,
            ) { vm.circuitoDeAmbiente(a.id, it) }
        }

        // Puertas sobre las paredes del ambiente (para calcular distancia desde cada caja).
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Nota("Puertas (${puertasAmb.size})", Modifier.weight(1f), color = c.textoSuave)
                Boton(if (agregandoPuerta) "Cancelar" else "+ Puerta", { agregandoPuerta = !agregandoPuerta })
            }
            if (agregandoPuerta) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.superficie)
                        .border(1.dp, c.borde, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Opciones(
                        LadoPared.entries.map { Opcion(it, it.etiquetaCorta) },
                        ladoPuerta,
                        "puerta-lado",
                        enUnaLinea = true,
                    ) { ladoPuerta = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ConEtiqueta("Desde esquina (m)", Modifier.weight(1f)) {
                            Campo(posPuerta, { posPuerta = it }, "0,5", "puerta-posicion", Modifier.fillMaxWidth(), numerico = true)
                        }
                        ConEtiqueta("Ancho (m)", Modifier.weight(1f)) {
                            Campo(
                                anchoPuerta,
                                { anchoPuerta = it },
                                "0,8",
                                "puerta-ancho",
                                Modifier.fillMaxWidth(),
                                numerico = true,
                                alTerminar = {
                                    if (vm.agregarPuerta(a.id, ladoPuerta, posPuerta, anchoPuerta)) agregandoPuerta = false
                                },
                            )
                        }
                    }
                    BotonPrincipal("Agregar puerta", {
                        if (vm.agregarPuerta(a.id, ladoPuerta, posPuerta, anchoPuerta)) agregandoPuerta = false
                    })
                }
            }
            for (pt in puertasAmb) {
                val bp = Borrable(Borrable.Tipo.Puerta, pt.id)
                val confirmandoPt = vm.aConfirmar == bp
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.superficie)
                        .border(1.dp, c.borde, RoundedCornerShape(10.dp))
                        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Nota(
                        "${pt.lado.etiqueta} · a ${metros(pt.posicion)} · ancho ${metros(pt.ancho)}",
                        Modifier.weight(1f),
                        color = if (confirmandoPt) c.error else c.texto,
                    )
                    if (confirmandoPt) {
                        Boton("Confirmar", { vm.borrar(bp) }, color = c.error)
                    } else {
                        BotonIcono(Iconos.Tacho, "Borrar puerta", { vm.aConfirmar = bp }, c.error)
                    }
                }
            }
        }

        val porTipo = remember(obra, a.id) { obra.porTipoEnAmbiente(a.id) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Nota(
                if (vm.aConfirmar == b) "Se borra el rectángulo; los puntos quedan." else detalle(porTipo, vm.libro.tipos),
                Modifier.weight(1f),
                color = if (vm.aConfirmar == b) c.error else c.texto,
            )
            BotonBorrar(vm.aConfirmar == b, { vm.aConfirmar = b }, { vm.borrar(b) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PanelPunto(
    vm: ElectroViewModel,
    obra: Obra,
    p: Punto,
    alSacarFoto: (Long) -> Unit,
    alElegirGaleria: (Long) -> Unit,
) {
    val c = colores
    val tipo = vm.libro.tipo(p.tipo)
    var nota by remember(p.id, p.nota) { mutableStateOf(p.nota) }
    val alturaInicial = remember(p.id, p.alturaPiso) { p.alturaPiso?.let(::numero).orEmpty() }
    var alturaTexto by remember(p.id, p.alturaPiso) { mutableStateOf(alturaInicial) }
    val cotas = remember(obra, p) { obra.cotasDePunto(p) }
    val sugerido = remember(obra, tipo) { tipo?.let { obra.siguienteNombrePunto(it) } }
    val ambiente = cotas.ambiente
    val b = Borrable(Borrable.Tipo.Punto, p.id)

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tipo != null) Marca(tipo.letra, color(tipo.color), 26)
            Column(Modifier.weight(1f)) {
                Titulo(p.nota.ifBlank { tipo?.nombre ?: "Punto" })
                Nota((ambiente?.nombre ?: "Fuera de los ambientes") + " · arrastralo para moverlo")
            }
            BotonIcono(Iconos.Cerrar, "Cerrar", { vm.elegir(null) })
        }

        // Nombre visible en el plano (ej. «Luz 1», «Heladera») con atajo de numeración en un toque.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Campo(
                nota,
                { nota = it },
                "Nombre en plano (ej: ${sugerido ?: "Luz 1"}, Heladera…)",
                "punto-nota",
                Modifier.weight(1f),
                alTerminar = { vm.cambiarPunto(p.id, nota = nota) },
            )
            when {
                nota != p.nota -> BotonPrincipal("Guardar", { vm.cambiarPunto(p.id, nota = nota) })
                p.nota.isBlank() && sugerido != null -> Boton(
                    "+ $sugerido",
                    {
                        nota = sugerido
                        vm.cambiarPunto(p.id, nota = sugerido)
                    },
                    color = c.acento,
                )
            }
        }

        Opciones(vm.libro.tipos.map { Opcion(it.id, it.nombre, color(it.color)) }, p.tipo, "punto-tipo", enUnaLinea = true) {
            vm.cambiarPunto(p.id, tipo = it)
        }
        val delAmbiente = ambiente?.let { obra.circuito(obra.circuitoDeAmbiente(it)) }
        val elegido = if (obra.heredaCircuito(p)) null else p.circuito
        Opciones(
            listOf(Opcion<Long?>(null, "El del ambiente" + (delAmbiente?.let { " (${it.nombre})" } ?: " (ninguno)"))) +
                obra.circuitos.map { Opcion<Long?>(it.id, it.nombre, color(it.color)) },
            elegido,
            "punto-circuito",
            enUnaLinea = true,
        ) { vm.cambiarPunto(p.id, circuito = it) }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Boton("Cable", { vm.iniciarCableDesde(p.id) }, icono = Iconos.Cable)
            Boton("Sacar foto", { alSacarFoto(p.id) }, icono = Iconos.Camara)
            Boton("Galería", { alElegirGaleria(p.id) }, icono = Iconos.Imagen)
        }

        // Cotas automáticas a paredes/esquina/puerta, altura desde el piso/techo y cajas conectadas.
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(c.superficie)
                .border(1.dp, c.borde, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Ubicación y medidas", color = c.texto, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            if (cotas.paredHorizontal != null && cotas.distParedHorizontal != null && cotas.paredVertical != null && cotas.distParedVertical != null) {
                val hEt = if (cotas.paredHorizontal == LadoPared.Izquierda) "pared izq." else "pared der."
                val vEt = if (cotas.paredVertical == LadoPared.Arriba) "pared sup." else "pared inf."
                val lineaParedes = buildString {
                    append("${metros(cotas.distParedHorizontal)} $hEt · ${metros(cotas.distParedVertical)} $vEt")
                    if (cotas.distEsquina != null && cotas.etiquetaEsquina != null) {
                        append(" · ${metros(cotas.distEsquina)} de ${cotas.etiquetaEsquina}")
                    }
                }
                Nota(lineaParedes, color = c.texto)
            }
            if (cotas.distPuerta != null) {
                Nota("A ${metros(cotas.distPuerta)} de la puerta más cercana", color = c.aviso)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Campo(
                    alturaTexto,
                    { alturaTexto = it },
                    "Altura piso (m)",
                    "punto-altura",
                    Modifier.weight(1f),
                    numerico = true,
                    alTerminar = { vm.guardarAlturaPunto(p.id, alturaTexto) },
                )
                if (alturaTexto != alturaInicial) {
                    BotonPrincipal("OK", { vm.guardarAlturaPunto(p.id, alturaTexto) })
                }
                for (atajo in listOf("0,3", "1,1", "2,1")) {
                    val activa = alturaInicial == atajo
                    Text(
                        "${atajo}m",
                        Modifier
                            .clip(CircleShape)
                            .background(if (activa) c.acento else c.panel)
                            .border(1.dp, if (activa) c.acento else c.bordeFuerte, CircleShape)
                            .clickable {
                                alturaTexto = atajo
                                vm.guardarAlturaPunto(p.id, atajo)
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        color = if (activa) c.sobreAcento else c.textoSuave,
                        fontSize = 11.sp,
                        fontWeight = if (activa) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
            if (cotas.alturaPiso != null) {
                val techoAmb = cotas.alturaTecho
                val textoAltura = when {
                    cotas.distTecho != null && techoAmb != null ->
                        "Del piso: ${metros(cotas.alturaPiso)} · Al techo: ${metros(cotas.distTecho)} (techo ${metros(techoAmb)})"
                    techoAmb != null ->
                        "Del piso: ${metros(cotas.alturaPiso)} (supera techo de ${metros(techoAmb)})"
                    else ->
                        "Del piso: ${metros(cotas.alturaPiso)} · Cargá la altura de techo del ambiente para ver distancia al techo"
                }
                Nota(textoAltura, color = if (cotas.distTecho != null) c.texto else c.gris)
            }
            if (cotas.conexiones.isNotEmpty()) {
                for (con in cotas.conexiones) {
                    val otroTipo = vm.libro.tipo(con.otroPunto.tipo)?.nombre ?: "Punto"
                    val otroNombre = if (con.otroPunto.nota.isNotBlank()) "$otroTipo (${con.otroPunto.nota})" else otroTipo
                    val colsTexto = con.tramo.colores.joinToString(", ") { it.etiqueta }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(c.panel)
                            .border(1.dp, c.borde, RoundedCornerShape(8.dp))
                            .clickable { vm.elegir(Seleccion.DeTramo(con.tramo.id)) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Iconos.Cable, null, Modifier.size(14.dp), tint = c.acento)
                        Column(Modifier.weight(1f)) {
                            Text(
                                "↔ $otroNombre · ${metros(con.distanciaMetros)}",
                                color = c.texto,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Nota(colsTexto)
                        }
                    }
                }
            }
        }

        if (p.fotos.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (archivo in p.fotos) {
                    MiniaturaFotoPunto(archivo, vm.versionFondo) { vm.abrirFoto(p.id, archivo) }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Nota(
                when {
                    vm.aConfirmar == b && p.fotos.isNotEmpty() ->
                        "Se borra el punto con sus ${p.fotos.size} ${if (p.fotos.size == 1) "foto" else "fotos"}. No se puede deshacer."
                    vm.aConfirmar == b -> "Tocá de nuevo para borrar este punto."
                    else -> tipo?.nombre ?: "Punto"
                },
                Modifier.weight(1f),
                color = if (vm.aConfirmar == b) c.error else c.gris,
            )
            BotonBorrar(vm.aConfirmar == b, { vm.aConfirmar = b }, { vm.borrar(b) })
        }
    }
}

@Composable
private fun MiniaturaFotoPunto(archivo: String, version: Int, alTocar: () -> Unit) {
    val contexto = LocalContext.current
    val c = colores
    var img by remember(archivo, version) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(archivo, version) {
        img = withContext(Dispatchers.IO) { cargarBitmapFotoPunto(contexto, archivo, maxLado = 256) }
    }
    val forma = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .size(68.dp)
            .clip(forma)
            .background(c.superficie)
            .border(1.dp, c.bordeFuerte, forma)
            .clickable(onClick = alTocar)
            .testTag("miniatura-$archivo"),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = img
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "Ver foto",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(Iconos.Imagen, null, Modifier.size(22.dp), tint = c.gris)
        }
    }
}

/** Visor a pantalla completa con zoom (dos dedos) y borrado con doble toque de confirmación. */
@Composable
fun VisorFoto(vm: ElectroViewModel, obra: Obra, foto: FotoAbierta) {
    val contexto = LocalContext.current
    val punto = obra.punto(foto.puntoId)
    val tipo = punto?.let { vm.libro.tipo(it.tipo) }
    val ambiente = punto?.let { obra.ambienteEn(it.x, it.y) }
    val fotos = punto?.fotos.orEmpty()
    val indiceActual = fotos.indexOf(foto.archivo).coerceAtLeast(0)

    var img by remember(foto.archivo, vm.versionFondo) { mutableStateOf<ImageBitmap?>(null) }
    var cargando by remember(foto.archivo, vm.versionFondo) { mutableStateOf(true) }
    LaunchedEffect(foto.archivo, vm.versionFondo) {
        cargando = true
        img = withContext(Dispatchers.IO) { cargarBitmapFotoPunto(contexto, foto.archivo) }
        cargando = false
    }

    var escala by remember(foto.archivo) { mutableFloatStateOf(1f) }
    var desplazamiento by remember(foto.archivo) { mutableStateOf(Offset.Zero) }
    var tamano by remember { mutableStateOf(IntSize.Zero) }
    val b = Borrable(Borrable.Tipo.FotoPunto, foto.puntoId, foto.archivo)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF05080D))
            .safeDrawingPadding()
            .onSizeChanged { tamano = it }
            .pointerInput(foto.archivo) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    while (true) {
                        val evento = awaitPointerEvent()
                        val apretados = evento.changes.count { it.pressed }
                        if (apretados == 0) break
                        if (apretados >= 2) {
                            val zoom = evento.calculateZoom()
                            val pan = evento.calculatePan()
                            val nueva = (escala * zoom).coerceIn(1f, 5f)
                            escala = nueva
                            desplazamiento = if (nueva <= 1.01f) {
                                Offset.Zero
                            } else {
                                limitarPan(desplazamiento + pan, tamano, nueva)
                            }
                            evento.changes.forEach { it.consume() }
                        } else if (escala > 1.01f) {
                            val cambio = evento.changes.first { it.pressed }
                            desplazamiento = limitarPan(desplazamiento + cambio.positionChange(), tamano, escala)
                            cambio.consume()
                        }
                    }
                }
            },
    ) {
        val bitmap = img
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "Foto del punto",
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = escala,
                        scaleY = escala,
                        translationX = desplazamiento.x,
                        translationY = desplazamiento.y,
                    ),
                contentScale = ContentScale.Fit,
            )
        } else if (!cargando) {
            Nota(
                "Esta foto no está en este celular.",
                Modifier.align(Alignment.Center).padding(24.dp),
                color = Color(0xFFB0BEC5),
                centrada = true,
            )
        }

        // Encabezado del visor.
        Row(
            Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Color(0xB305080D))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (tipo != null) Marca(tipo.letra, color(tipo.color), 26)
            Column(Modifier.weight(1f)) {
                val titulo = buildString {
                    append(tipo?.nombre ?: "Punto")
                    if (ambiente != null) append(" · ${ambiente.nombre}")
                }
                Text(titulo, color = Color(0xFFF0F6FC), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = buildList {
                    if (fotos.size > 1) add("Foto ${indiceActual + 1} de ${fotos.size}")
                    val notaPunto = punto?.nota.orEmpty()
                    if (notaPunto.isNotBlank()) add(notaPunto)
                }.joinToString(" · ")
                if (sub.isNotEmpty()) {
                    Text(sub, color = Color(0xFF94A3B8), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (escala > 1.05f) {
                BotonIcono(Iconos.Encuadrar, "Restablecer zoom", {
                    escala = 1f
                    desplazamiento = Offset.Zero
                }, color = Color(0xFFF0F6FC))
            }
            BotonIcono(Iconos.Cerrar, "Cerrar foto", vm::cerrarFoto, color = Color(0xFFF0F6FC))
        }

        // Barra inferior: miniaturas (si hay varias) y botón Borrar con confirmación.
        Column(
            Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Color(0xB305080D))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (fotos.size > 1) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (archivo in fotos) {
                        val activa = archivo == foto.archivo
                        Box(
                            Modifier
                                .border(
                                    if (activa) 2.dp else 0.dp,
                                    if (activa) colores.acento else Color.Transparent,
                                    RoundedCornerShape(10.dp),
                                ),
                        ) {
                            MiniaturaFotoPunto(archivo, vm.versionFondo) { vm.abrirFoto(foto.puntoId, archivo) }
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (vm.aConfirmar == b) "Tocá de nuevo para borrarla." else "Con dos dedos hacés zoom.",
                    color = if (vm.aConfirmar == b) colores.error else Color(0xFF94A3B8),
                    fontSize = 12.sp,
                )
                BotonBorrar(vm.aConfirmar == b, { vm.aConfirmar = b }, { vm.borrar(b) })
            }
        }
    }
}

private fun limitarPan(actual: Offset, tamano: IntSize, escala: Float): Offset {
    val maxX = (tamano.width * (escala - 1f)) / 2f
    val maxY = (tamano.height * (escala - 1f)) / 2f
    return Offset(actual.x.coerceIn(-maxX, maxX), actual.y.coerceIn(-maxY, maxY))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PanelFondo(
    vm: ElectroViewModel,
    obra: Obra,
    imagenDisponible: Boolean,
    alCambiarFoto: () -> Unit,
) {
    val c = colores
    val b = Borrable(Borrable.Tipo.Fondo, obra.id)
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Titulo("Foto de fondo")
                Nota(
                    when {
                        !imagenDisponible -> "El archivo de foto no está en este celular."
                        vm.moverFondoActivo -> "Arrastrá sobre el plano para acomodar la foto."
                        else -> "Usala debajo de la grilla para calcar el plano."
                    },
                    color = if (!imagenDisponible) c.aviso else c.gris,
                )
            }
            BotonIcono(Iconos.Cerrar, "Cerrar", vm::cerrarPanelFondo)
        }
        if (imagenDisponible) {
            Interruptor("Mostrar foto", "Ocultala para ver solo los ambientes", vm.fondoVisible) { vm.fondoVisible = it }
            val estadoOpacidad = remember { SliderState(vm.opacidadFondo, 0, 0.15f..1f) }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Nota("Opacidad: ${(vm.opacidadFondo * 100).roundToInt()}%")
                Slider(
                    state = estadoOpacidad,
                    onValueChange = {
                        estadoOpacidad.value = it
                        vm.opacidadFondo = it
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = c.acento,
                        activeTrackColor = c.acento,
                        inactiveTrackColor = c.rielBarra,
                    ),
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (imagenDisponible) {
                BotonPrincipal("Calibrar escala", vm::iniciarCalibracion)
                Boton(
                    if (vm.moverFondoActivo) "Dejar de mover" else "Mover foto",
                    { vm.moverFondoActivo = !vm.moverFondoActivo },
                    color = if (vm.moverFondoActivo) c.acento else c.texto,
                )
            }
            Boton("Cambiar foto", alCambiarFoto)
            BotonBorrar(vm.aConfirmar == b, { vm.aConfirmar = b }, { vm.borrar(b) })
        }
        if (vm.aConfirmar == b) {
            Nota("Se quita la foto de esta obra. No se puede deshacer.", color = c.error)
        }
    }
}

@Composable
private fun PanelCalibracion(vm: ElectroViewModel, cal: Calibracion) {
    var distancia by remember(cal) { mutableStateOf("") }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Titulo("Calibrar escala de la foto")
                Nota(
                    when (cal) {
                        Calibracion.PuntoA -> "1. Tocá el primer punto (A) de una medida conocida en la foto. Podés hacer zoom."
                        is Calibracion.PuntoB -> "2. Ahora tocá el segundo punto (B) de esa misma medida."
                        is Calibracion.Medida -> "3. Escribí cuántos metros reales hay entre A y B."
                    },
                )
            }
            BotonIcono(Iconos.Cerrar, "Cancelar calibración", vm::cancelarCalibracion)
        }
        if (cal is Calibracion.Medida) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Campo(
                    distancia,
                    { distancia = it },
                    "Ej: 3,5",
                    "fondo-medida",
                    Modifier.weight(1f),
                    numerico = true,
                    alTerminar = { vm.aplicarCalibracion(distancia) },
                )
                BotonPrincipal("Aplicar", { vm.aplicarCalibracion(distancia) })
            }
        } else {
            Boton("Cancelar", vm::cancelarCalibracion)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PanelTramo(vm: ElectroViewModel, obra: Obra, t: TramoCable) {
    val c = colores
    val pDesde = obra.punto(t.desdePuntoId)
    val pHasta = obra.punto(t.hastaPuntoId)
    val nombreDesde = pDesde?.let { p ->
        val tipo = vm.libro.tipo(p.tipo)?.nombre ?: "Punto"
        if (p.nota.isNotBlank()) "$tipo (${p.nota})" else tipo
    } ?: "Punto"
    val nombreHasta = pHasta?.let { p ->
        val tipo = vm.libro.tipo(p.tipo)?.nombre ?: "Punto"
        if (p.nota.isNotBlank()) "$tipo (${p.nota})" else tipo
    } ?: "Punto"
    val distPlanta = obra.distanciaPlantaDeTramo(t)
    val distVigente = obra.distanciaDeTramo(t)
    val distInicial = remember(t.id, t.distanciaManual) { t.distanciaManual?.let(::numero).orEmpty() }
    var distancia by remember(t.id, t.distanciaManual) { mutableStateOf(distInicial) }
    var nota by remember(t.id, t.nota) { mutableStateOf(t.nota) }
    val cambioPendiente = distancia != distInicial || nota != t.nota
    val b = Borrable(Borrable.Tipo.Tramo, t.id)

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Titulo("$nombreDesde ↔ $nombreHasta")
                val sub = buildList {
                    distVigente?.let { add("Distancia: ${metros(it)}") }
                    if (t.distanciaManual != null && distPlanta != null) add("en planta: ${metros(distPlanta)}")
                }.joinToString(" · ")
                if (sub.isNotEmpty()) Nota(sub)
            }
            BotonIcono(Iconos.Cerrar, "Cerrar", { vm.elegir(null) })
        }

        val esEnL1 = remember(obra, t) { t.quiebres.size == 1 && obra.quiebresEnL(t, horizontalPrimero = true) == t.quiebres }
        val esEnL2 = remember(obra, t) { t.quiebres.size == 1 && obra.quiebresEnL(t, horizontalPrimero = false) == t.quiebres }
        ConEtiqueta("Recorrido (seguí paredes con los puntos del cable)") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Boton(
                    "Recto",
                    { vm.tramoRecto(t.id) },
                    color = if (t.quiebres.isEmpty()) c.acento else c.texto,
                )
                Boton(
                    "En L 1",
                    { vm.tramoEnL(t.id, horizontalPrimero = true) },
                    color = if (esEnL1) c.acento else c.texto,
                )
                Boton(
                    "En L 2",
                    { vm.tramoEnL(t.id, horizontalPrimero = false) },
                    color = if (esEnL2) c.acento else c.texto,
                )
                if (t.quiebres.size < MAX_QUIEBRES_TRAMO) {
                    Boton("+ Quiebre", { vm.agregarQuiebreTramo(t.id) })
                }
                if (t.quiebres.isNotEmpty()) {
                    Boton("Quitar quiebre", { vm.quitarUltimoQuiebreTramo(t.id) }, color = c.gris)
                }
            }
            Nota("Arrastrá los puntos azules (o el «+» del cable) para pegarlo a paredes o esquinas.")
        }

        ConEtiqueta("Colores de cable en este tramo (tocá para sumar o quitar)") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (colCable in ColorCable.entries) {
                    val activo = colCable in t.colores
                    Row(
                        Modifier
                            .clip(CircleShape)
                            .background(if (activo) c.acento else c.superficie)
                            .border(1.dp, if (activo) c.acento else c.borde, CircleShape)
                            .clickable {
                                val lista = if (activo) t.colores - colCable else t.colores + colCable
                                vm.cambiarColoresTramo(t.id, lista)
                            }
                            .testTag("color-cable-${colCable.codigo}")
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MuestraCable(colCable)
                        Text(
                            colCable.etiqueta,
                            color = if (activo) c.sobreAcento else c.textoSuave,
                            fontSize = 12.sp,
                            fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ConEtiqueta("Distancia real (m)", Modifier.width(126.dp)) {
                Campo(
                    distancia,
                    { distancia = it },
                    distPlanta?.let { "Auto (${metros(it)})" } ?: "Auto",
                    "tramo-distancia",
                    Modifier.fillMaxWidth(),
                    numerico = true,
                )
            }
            ConEtiqueta("Nota", Modifier.weight(1f)) {
                Campo(
                    nota,
                    { nota = it },
                    "Por techo, caño 3/4…",
                    "tramo-nota",
                    Modifier.fillMaxWidth(),
                    alTerminar = { vm.guardarTramo(t.id, distancia, nota) },
                )
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (cambioPendiente) {
                BotonPrincipal("Guardar", { vm.guardarTramo(t.id, distancia, nota) })
            }
            Boton("Conectar otro", { vm.elegirModo(Modo.Cablear()) }, icono = Iconos.Cable)
            BotonBorrar(vm.aConfirmar == b, { vm.aConfirmar = b }, { vm.borrar(b) })
        }
    }
}

/** Circulito de muestra de un cable (liso con borde o partido verde/amarillo para tierra). */
@Composable
private fun MuestraCable(colCable: ColorCable) {
    val c = colores
    Canvas(Modifier.size(12.dp)) {
        val radio = size.minDimension / 2f
        val centro = Offset(size.width / 2f, size.height / 2f)
        drawCircle(Color(colCable.argb), radio, centro)
        val sec = colCable.argbSecundario
        if (sec != null) {
            drawArc(
                color = Color(sec),
                startAngle = -45f,
                sweepAngle = 180f,
                useCenter = true,
            )
        }
        drawCircle(
            if (c.esOscuro) Color(0x80FFFFFF) else Color(0x660F172A),
            radio,
            centro,
            style = Stroke(1f * density),
        )
    }
}

private fun pathDesdePolilinea(xs: FloatArray, ys: FloatArray): Path = Path().apply {
    if (xs.isEmpty()) return@apply
    moveTo(xs[0], ys[0])
    for (i in 1 until xs.size) {
        lineTo(xs[i], ys[i])
    }
}

/**
 * Desplaza una polilínea en pantalla una distancia perpendicular [desp] manteniendo paralelos
 * los conductores en las esquinas (con tope de inglete para evitar picos en ángulos muy cerrados).
 */
internal fun desplazarPolilineaPantalla(xs: FloatArray, ys: FloatArray, desp: Float): Pair<FloatArray, FloatArray> {
    // Filtra vértices repetidos muy pegados para evitar normales degeneradas.
    val cx = FloatArray(xs.size)
    val cy = FloatArray(ys.size)
    var m = 0
    for (i in xs.indices) {
        if (m == 0 || hypot(xs[i] - cx[m - 1], ys[i] - cy[m - 1]) >= 0.5f) {
            cx[m] = xs[i]
            cy[m] = ys[i]
            m++
        }
    }
    if (m < 2) return xs to ys
    val limpioX = if (m == xs.size) cx else cx.copyOf(m)
    val limpioY = if (m == ys.size) cy else cy.copyOf(m)
    if (desp == 0f) return limpioX to limpioY

    val nx = FloatArray(m - 1)
    val ny = FloatArray(m - 1)
    for (i in 0 until m - 1) {
        val dx = limpioX[i + 1] - limpioX[i]
        val dy = limpioY[i + 1] - limpioY[i]
        val len = hypot(dx, dy)
        nx[i] = -dy / len
        ny[i] = dx / len
    }

    val ox = FloatArray(m)
    val oy = FloatArray(m)
    ox[0] = limpioX[0] + nx[0] * desp
    oy[0] = limpioY[0] + ny[0] * desp
    ox[m - 1] = limpioX[m - 1] + nx[m - 2] * desp
    oy[m - 1] = limpioY[m - 1] + ny[m - 2] * desp

    for (j in 1 until m - 1) {
        val nAx = nx[j - 1]
        val nAy = ny[j - 1]
        val nBx = nx[j]
        val nBy = ny[j]
        val bx = nAx + nBx
        val by = nAy + nBy
        val bLen = hypot(bx, by)
        if (bLen < 0.05f) {
            ox[j] = limpioX[j] + nAx * desp
            oy[j] = limpioY[j] + nAy * desp
        } else {
            val ux = bx / bLen
            val uy = by / bLen
            val proj = (nAx * ux + nAy * uy).coerceAtLeast(0.05f)
            val escala = (1f / proj).coerceAtMost(2.2f)
            ox[j] = limpioX[j] + ux * desp * escala
            oy[j] = limpioY[j] + uy * desp * escala
        }
    }
    return ox to oy
}
