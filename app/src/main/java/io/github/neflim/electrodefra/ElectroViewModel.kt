package io.github.neflim.electrodefra

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.neflim.electrodefra.nucleo.Almacen
import io.github.neflim.electrodefra.nucleo.Aviso
import io.github.neflim.electrodefra.nucleo.CANTIDAD_COLORES
import io.github.neflim.electrodefra.nucleo.ColorCable
import io.github.neflim.electrodefra.nucleo.EstadoObra
import io.github.neflim.electrodefra.nucleo.FondoPlano
import io.github.neflim.electrodefra.nucleo.Historial
import io.github.neflim.electrodefra.nucleo.InfoActualizacion
import io.github.neflim.electrodefra.nucleo.Insumo
import io.github.neflim.electrodefra.nucleo.LIMITE_INICIAL
import io.github.neflim.electrodefra.nucleo.LadoPared
import io.github.neflim.electrodefra.nucleo.Libro
import io.github.neflim.electrodefra.nucleo.Obra
import io.github.neflim.electrodefra.nucleo.TipoCircuito
import io.github.neflim.electrodefra.nucleo.Vertice
import io.github.neflim.electrodefra.nucleo.agregarQuiebreEnMedio
import io.github.neflim.electrodefra.nucleo.debeOfrecerPdfPresupuesto
import io.github.neflim.electrodefra.nucleo.distanciaDeTramo
import io.github.neflim.electrodefra.nucleo.leerAjustePorcentaje
import io.github.neflim.electrodefra.nucleo.leerAlturaOpcional
import io.github.neflim.electrodefra.nucleo.leerAmperaje
import io.github.neflim.electrodefra.nucleo.leerDias
import io.github.neflim.electrodefra.nucleo.leerDistanciaTramoOpcional
import io.github.neflim.electrodefra.nucleo.leerFechaOpcional
import io.github.neflim.electrodefra.nucleo.leerLargoOpcional
import io.github.neflim.electrodefra.nucleo.leerLimite
import io.github.neflim.electrodefra.nucleo.leerMetros
import io.github.neflim.electrodefra.nucleo.leerPesos
import io.github.neflim.electrodefra.nucleo.metros
import io.github.neflim.electrodefra.nucleo.plural
import io.github.neflim.electrodefra.nucleo.quiebresEnL
import io.github.neflim.electrodefra.nucleo.tramoEntre
import io.github.neflim.electrodefra.ui.ModoTema
import io.github.neflim.electrodefra.ui.Vista
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import kotlin.math.max

enum class Pantalla { Obras, Obra, Ajustes }

enum class Pestana { Plano, Circuitos, Tablero, Resumen }

/** Qué hace un toque en el plano: elegir lo que hay, poner un punto o conectar cableado. */
sealed interface Modo {
    data object Elegir : Modo
    data class Poner(val tipo: Long) : Modo
    data class Cablear(val desdePuntoId: Long? = null) : Modo
}

/** Lo que está elegido en el plano. */
sealed interface Seleccion {
    data class DeAmbiente(val id: Long) : Seleccion
    data class DePunto(val id: Long) : Seleccion
    data class DeTramo(val id: Long) : Seleccion
}

/** Lo que se puede borrar. Borrar pide un segundo toque de confirmación. */
data class Borrable(val tipo: Tipo, val id: Long, val extra: String = "") {
    enum class Tipo { Obra, Ambiente, Punto, Circuito, Disyuntor, TipoPunto, Fondo, FotoPunto, Tramo, Puerta }
}

/** Foto de un punto abierta a pantalla completa en el visor con zoom. */
data class FotoAbierta(val puntoId: Long, val archivo: String)

/** Paso actual al calibrar la escala de la foto de fondo con dos puntos. */
sealed interface Calibracion {
    data object PuntoA : Calibracion
    data class PuntoB(val ax: Double, val ay: Double) : Calibracion
    data class Medida(val ax: Double, val ay: Double, val bx: Double, val by: Double) : Calibracion
}

/** Mensaje del último movimiento. `momento` distingue dos iguales seguidos. */
data class Mensaje(val texto: String, val error: Boolean, val momento: Long = System.nanoTime())

/** Estado del buscador/descargador de actualizaciones desde GitHub Releases. */
sealed interface EstadoActualizacion {
    data object Inactivo : EstadoActualizacion
    data object Buscando : EstadoActualizacion
    data object AlDia : EstadoActualizacion
    data class Disponible(val info: InfoActualizacion, val apkLocal: File? = null) : EstadoActualizacion
    data class Descargando(val info: InfoActualizacion, val progreso: Float) : EstadoActualizacion
    data class Error(val mensaje: String) : EstadoActualizacion
}

/** Nueva obra o cambiar una. */
class FormObra {
    var abierto by mutableStateOf(false)
    var editando by mutableStateOf<Long?>(null)
    var nombre by mutableStateOf("")
    var direccion by mutableStateOf("")
    var estado by mutableStateOf(EstadoObra.Relevada)
    var cliente by mutableStateOf("")
    var telefono by mutableStateOf("")

    fun cerrar() {
        abierto = false
        editando = null
        nombre = ""
        direccion = ""
        estado = EstadoObra.Relevada
        cliente = ""
        telefono = ""
    }
}

class FormDisyuntor {
    var abierto by mutableStateOf(false)
    var editando by mutableStateOf<Long?>(null)
    var nombre by mutableStateOf("")
    var amperaje by mutableStateOf("40")

    fun cerrar() {
        abierto = false
        editando = null
        nombre = ""
        amperaje = "40"
    }
}

class FormCircuito {
    var abierto by mutableStateOf(false)
    var editando by mutableStateOf<Long?>(null)
    var nombre by mutableStateOf("")
    var color by mutableStateOf(0)
    var limite by mutableStateOf(LIMITE_INICIAL.toString())
    var tipo by mutableStateOf<TipoCircuito?>(null)
    var amperaje by mutableStateOf("")
    var largo by mutableStateOf("")
    var disyuntor by mutableStateOf<Long?>(null)

    /** Al elegir un tipo en un circuito nuevo sugiere límite y térmica; si se edita, solo completa si estaba vacío. */
    fun elegirTipo(nuevo: TipoCircuito?) {
        tipo = nuevo
        if (nuevo == null) return
        if (editando == null) {
            limite = nuevo.limiteSugerido.toString()
            amperaje = nuevo.amperajeSugerido.toString()
        } else if (amperaje.isBlank()) {
            amperaje = nuevo.amperajeSugerido.toString()
        }
    }

    fun cerrar() {
        abierto = false
        editando = null
        nombre = ""
        limite = LIMITE_INICIAL.toString()
        tipo = null
        amperaje = ""
        largo = ""
        disyuntor = null
    }
}

class FormTipo {
    var abierto by mutableStateOf(false)
    var editando by mutableStateOf<Long?>(null)
    var nombre by mutableStateOf("")
    var letra by mutableStateOf("")
    var color by mutableStateOf(0)
    var cuenta by mutableStateOf(true)
    var materiales by mutableStateOf<List<Insumo>>(emptyList())
    var nuevoMaterialNombre by mutableStateOf("")
    var nuevoMaterialCantidad by mutableStateOf("1")

    fun agregarMaterial(): String? {
        val mat = nuevoMaterialNombre.trim()
        if (mat.isEmpty()) return "Escribí el nombre del material"
        val cant = nuevoMaterialCantidad.trim().toIntOrNull()
        if (cant == null || cant !in 1..999) return "La cantidad tiene que ser entre 1 y 999"
        val existente = materiales.indexOfFirst { it.material.equals(mat, ignoreCase = true) }
        materiales = if (existente >= 0) {
            materiales.mapIndexed { i, it -> if (i == existente) it.copy(cantidad = (it.cantidad + cant).coerceAtMost(999)) else it }
        } else {
            materiales + Insumo(mat, cant)
        }
        nuevoMaterialNombre = ""
        nuevoMaterialCantidad = "1"
        return null
    }

    fun quitarMaterial(indice: Int) {
        materiales = materiales.filterIndexed { i, _ -> i != indice }
    }

    fun cerrar() {
        abierto = false
        editando = null
        nombre = ""
        letra = ""
        cuenta = true
        materiales = emptyList()
        nuevoMaterialNombre = ""
        nuevoMaterialCantidad = "1"
    }
}

class ElectroViewModel(app: Application) : AndroidViewModel(app) {
    private val almacen = Almacen(app.filesDir)
    private val preferencias = app.getSharedPreferences("preferencias", Context.MODE_PRIVATE)

    var modoTema by mutableStateOf(ModoTema.desdeCodigo(preferencias.getString("tema", null)))
        private set

    fun cambiarTema(nuevo: ModoTema) {
        modoTema = nuevo
        preferencias.edit().putString("tema", nuevo.codigo).apply()
    }

    var libro by mutableStateOf(Libro())
        private set

    /** Si no se pudieron leer los datos no se escribe nada encima. */
    var errorDeCarga by mutableStateOf<String?>(null)
        private set

    var mensaje by mutableStateOf<Mensaje?>(null)
    var pantalla by mutableStateOf(Pantalla.Obras)
        private set
    var obraId by mutableStateOf<Long?>(null)
        private set
    var pestana by mutableStateOf(Pestana.Plano)
    var aConfirmar by mutableStateOf<Borrable?>(null)
    /** Filtro de la lista de obras (`null` = todas). */
    var filtroEstado by mutableStateOf<EstadoObra?>(null)
    /** Obra que acaba de pasar a «Presupuestada» para ofrecerle generar el PDF de presupuesto. */
    var ofrecerPdfPresupuestoId by mutableStateOf<Long?>(null)
        private set

    /** Qué parte del plano se ve. Se arma de nuevo al abrir otra obra. */
    var vista = Vista()
        private set

    var modo by mutableStateOf<Modo>(Modo.Elegir)
    var seleccion by mutableStateOf<Seleccion?>(null)
    /** Punto pendiente de centrar al saltar al plano desde Resumen. */
    var puntoACentrar by mutableStateOf<Long?>(null)
        private set
    /** Circuito resaltado en el plano al tocar una térmica del Tablero. */
    var circuitoResaltado by mutableStateOf<Long?>(null)
        private set
    var circuitoAEncuadrar by mutableStateOf<Long?>(null)
        private set

    /** Controles locales de la foto de fondo en el plano. */
    var panelFondoAbierto by mutableStateOf(false)
    var opacidadFondo by mutableFloatStateOf(0.55f)
    var fondoVisible by mutableStateOf(true)
    var moverFondoActivo by mutableStateOf(false)
    var calibracion by mutableStateOf<Calibracion?>(null)
    /** Atenúa/transparenta los ambientes del plano para ver el cableado con máxima claridad. */
    var fondoPlanoAtenuado by mutableStateOf(false)
    /** Muestra a la vez las distancias a paredes y altura desde el piso de todos los puntos del plano. */
    var mostrarCotasPlano by mutableStateOf(false)
    /** Si está activo, cada punto nuevo se numera solo («Luz 1», «Luz 2»…) al tocar el plano. */
    var autonumerarPuntos by mutableStateOf(false)
    /** Últimos colores de cable elegidos para agilizar tramos consecutivos. */
    var coloresCableActivos by mutableStateOf(ColorCable.POR_DEFECTO)
    /** Foto de punto abierta a pantalla completa, o `null`. */
    var fotoAbierta by mutableStateOf<FotoAbierta?>(null)
    /** Archivo temporal en `cacheDir/camara/` mientras está abierta la cámara (sobrevive a rotaciones). */
    var capturaCamaraPendiente: Triple<Long, File, Uri>? = null
    /** Id del punto que abrió la galería (sobrevive a recomposiciones o cierre del panel). */
    var puntoFotoPendienteId: Long? = null
    /** Estado del chequeo y descarga de actualizaciones desde GitHub Releases. */
    var estadoActualizacion by mutableStateOf<EstadoActualizacion>(EstadoActualizacion.Inactivo)
        private set
    var avisoActualizacionOculto by mutableStateOf(false)
        private set
    private var yaBuscoActualizacionAlInicio = false
    /** Sube al reemplazar o quitar una foto para recargar Bitmaps desde disco. */
    var versionFondo by mutableIntStateOf(0)
        private set

    /** Últimos libros anteriores de la obra abierta, solo en memoria. */
    private var historial by mutableStateOf(Historial())
    val puedeDeshacer: Boolean get() = historial.puedeDeshacer

    val formObra = FormObra()
    val formDisyuntor = FormDisyuntor()
    val formCircuito = FormCircuito()
    val formTipo = FormTipo()

    init {
        try {
            libro = almacen.cargar()
        } catch (e: Exception) {
            errorDeCarga = e.message ?: "No se pudieron leer los datos"
        }
    }

    /** La obra abierta. */
    val obra: Obra? get() = libro.obra(obraId)

    private fun error(texto: String) {
        mensaje = Mensaje(texto, true)
    }

    /**
     * Aplica un cambio y lo guarda. Si algo falla, no cambia nada.
     * Con [registrarHistorial] guarda el estado anterior para poder deshacer en la obra abierta;
     * los cambios globales (obras o tipos) vacían el historial para no pisarlos al deshacer.
     */
    private fun modificar(registrarHistorial: Boolean = false, cambio: (Libro) -> Pair<Libro, String?>): Boolean {
        aConfirmar = null
        if (errorDeCarga != null) return false
        return try {
            val anterior = libro
            val (nuevo, texto) = cambio(anterior)
            // Si no cambió ningún dato real, evitamos escribir y sincronizar disco al pedo.
            if (nuevo != anterior) {
                almacen.guardar(nuevo)
                libro = nuevo
                historial = if (registrarHistorial) historial.registrar(anterior, nuevo) else Historial()
            }
            if (texto != null) mensaje = Mensaje(texto, false)
            true
        } catch (e: Aviso) {
            error(e.message.orEmpty())
            false
        } catch (e: java.io.IOException) {
            error("No se pudo guardar: ${e.message}")
            false
        }
    }

    /** Vuelve atrás el último cambio de la obra abierta. */
    fun deshacer() {
        aConfirmar = null
        if (errorDeCarga != null) return
        val (anterior, resto) = historial.deshacer() ?: return
        try {
            almacen.guardar(anterior)
            libro = anterior
            historial = resto
            ajustarSeleccion()
            mensaje = Mensaje("Cambio deshecho", false)
        } catch (e: java.io.IOException) {
            error("No se pudo guardar: ${e.message}")
        }
    }

    /** Si lo elegido dejó de existir (por ejemplo al deshacer), cierra su panel. */
    private fun ajustarSeleccion() {
        val o = obra
        if (o == null) {
            seleccion = null
            return
        }
        val sigue = when (val s = seleccion) {
            is Seleccion.DeAmbiente -> o.ambiente(s.id) != null
            is Seleccion.DePunto -> o.punto(s.id) != null
            is Seleccion.DeTramo -> o.tramo(s.id) != null
            null -> true
        }
        if (!sigue) seleccion = null
        val m = modo
        if (m is Modo.Cablear && m.desdePuntoId != null && o.punto(m.desdePuntoId) == null) {
            modo = Modo.Cablear(null)
        }
    }

    // ---- Navegación ----

    fun ir(destino: Pantalla) {
        pantalla = destino
        mensaje = null
        aConfirmar = null
        formObra.cerrar()
        formDisyuntor.cerrar()
        formCircuito.cerrar()
        formTipo.cerrar()
    }

    fun abrirObra(id: Long) {
        if (obraId != id) {
            vista = Vista()
            historial = Historial()
            fondoVisible = true
            fondoPlanoAtenuado = false
        }
        obraId = id
        pestana = Pestana.Plano
        modo = Modo.Elegir
        seleccion = null
        panelFondoAbierto = false
        moverFondoActivo = false
        calibracion = null
        fotoAbierta = null
        puntoACentrar = null
        circuitoResaltado = null
        circuitoAEncuadrar = null
        ofrecerPdfPresupuestoId = null
        ir(Pantalla.Obra)
    }

    /** Abre la obra directamente en la pestaña Resumen (para revisar el presupuesto antes de exportar). */
    fun abrirResumenDeObra(id: Long) {
        abrirObra(id)
        pestana = Pestana.Resumen
    }

    fun descartarOfrecimientoPdf() {
        ofrecerPdfPresupuestoId = null
    }

    /** Salta al plano dejando [puntoId] elegido y centrado en pantalla. */
    fun irAlPunto(puntoId: Long) {
        if (obra?.punto(puntoId) == null) return
        pestana = Pestana.Plano
        modo = Modo.Elegir
        seleccion = Seleccion.DePunto(puntoId)
        puntoACentrar = puntoId
        circuitoResaltado = null
        circuitoAEncuadrar = null
        panelFondoAbierto = false
        moverFondoActivo = false
        calibracion = null
        fotoAbierta = null
        aConfirmar = null
    }

    fun puntoCentrado() {
        puntoACentrar = null
    }

    /** Salta al plano resaltando los ambientes y puntos de [circuitoId]. */
    fun verCircuitoEnPlano(circuitoId: Long) {
        val o = obra ?: return
        val c = o.circuito(circuitoId) ?: return
        val hayEnPlano = o.ambientes.any { o.circuitoDeAmbiente(it) == circuitoId } ||
            o.puntos.any { o.circuitoDe(it) == circuitoId }
        pestana = Pestana.Plano
        modo = Modo.Elegir
        seleccion = null
        puntoACentrar = null
        panelFondoAbierto = false
        moverFondoActivo = false
        calibracion = null
        fotoAbierta = null
        formDisyuntor.cerrar()
        formCircuito.cerrar()
        aConfirmar = null
        circuitoResaltado = circuitoId
        circuitoAEncuadrar = if (hayEnPlano) circuitoId else null
        if (!hayEnPlano) {
            mensaje = Mensaje("${c.nombre} todavía no tiene ambientes ni puntos en el plano", false)
        }
    }

    fun quitarResaltado() {
        circuitoResaltado = null
        circuitoAEncuadrar = null
    }

    fun circuitoEncuadrado() {
        circuitoAEncuadrar = null
    }

    fun irA(p: Pestana) {
        pestana = p
        aConfirmar = null
        panelFondoAbierto = false
        moverFondoActivo = false
        calibracion = null
        fotoAbierta = null
        formDisyuntor.cerrar()
        formCircuito.cerrar()
        if (p != Pestana.Plano) quitarResaltado()
    }

    /** El botón «atrás» del teléfono. Devuelve `false` si no hay adónde volver. */
    fun volver(): Boolean {
        when {
            fotoAbierta != null -> {
                fotoAbierta = null
                aConfirmar = null
            }
            pantalla == Pantalla.Obra && calibracion != null -> cancelarCalibracion()
            pantalla == Pantalla.Obra && panelFondoAbierto -> cerrarPanelFondo()
            pantalla == Pantalla.Obra && circuitoResaltado != null -> quitarResaltado()
            pantalla == Pantalla.Obra && seleccion != null -> seleccion = null
            pantalla == Pantalla.Obra && modo != Modo.Elegir -> modo = Modo.Elegir
            pantalla == Pantalla.Obra && pestana != Pestana.Plano -> irA(Pestana.Plano)
            pantalla != Pantalla.Obras -> ir(Pantalla.Obras)
            formObra.abierto -> formObra.cerrar()
            else -> return false
        }
        return true
    }

    // ---- Obras ----

    fun nuevaObra() {
        formObra.cerrar()
        formObra.abierto = true
        ofrecerPdfPresupuestoId = null
    }

    fun editarObra(id: Long) {
        val o = libro.obra(id) ?: return
        formObra.abierto = true
        formObra.editando = id
        formObra.nombre = o.nombre
        formObra.direccion = o.direccion
        formObra.estado = o.estado
        formObra.cliente = o.cliente
        formObra.telefono = o.telefono
        aConfirmar = null
        ofrecerPdfPresupuestoId = null
    }

    fun guardarObra() {
        val f = formObra
        val id = f.editando
        val estadoAnterior = id?.let { libro.obra(it)?.estado }
        val estadoNuevo = f.estado
        var nueva: Long? = null
        val listo = modificar { l ->
            if (id == null) {
                val n = l.agregarObra(f.nombre, f.direccion, LocalDate.now(), f.estado, f.cliente, f.telefono)
                nueva = n.obras.first().id
                n to null
            } else {
                l.cambiarObra(id, f.nombre, f.direccion, f.estado, f.cliente, f.telefono) to "Obra guardada"
            }
        }
        if (!listo) return
        f.cerrar()
        if (id != null && debeOfrecerPdfPresupuesto(estadoAnterior, estadoNuevo)) {
            ofrecerPdfPresupuestoId = id
        }
        // Una obra nueva se abre derecho en el plano, que es lo primero que se hace.
        nueva?.let { abrirObra(it) }
    }

    // ---- Plano ----

    fun elegirModo(m: Modo) {
        val mismo = (modo == m) || (modo is Modo.Cablear && m is Modo.Cablear && m.desdePuntoId == null)
        modo = if (mismo) Modo.Elegir else m
        seleccion = null
        quitarResaltado()
        cerrarPanelFondo()
        calibracion = null
        aConfirmar = null
    }

    fun alternarFondoAtenuado() {
        fondoPlanoAtenuado = !fondoPlanoAtenuado
        mensaje = Mensaje(
            if (fondoPlanoAtenuado) "Fondo transparente: resalta el cableado" else "Fondo normal del plano",
            false,
        )
    }

    fun alternarCotasPlano() {
        mostrarCotasPlano = !mostrarCotasPlano
        mensaje = Mensaje(
            if (mostrarCotasPlano) "Mostrando distancias a paredes y piso en todo el plano" else "Distancias globales ocultas",
            false,
        )
    }

    fun alternarAutonumerar() {
        autonumerarPuntos = !autonumerarPuntos
        mensaje = Mensaje(
            if (autonumerarPuntos) "Autonumerar activado: los puntos nuevos se numeran solos (ej. Luz 1)" else "Autonumeración desactivada",
            false,
        )
    }

    /** Inicia un tramo de cable saliendo directamente desde [puntoId]. */
    fun iniciarCableDesde(puntoId: Long) {
        seleccion = null
        quitarResaltado()
        cerrarPanelFondo()
        calibracion = null
        aConfirmar = null
        modo = Modo.Cablear(puntoId)
        mensaje = Mensaje("Tocá el segundo punto para conectar el cable", false)
    }

    /** Procesa el toque de una caja mientras el modo [Modo.Cablear] está activo. */
    fun tocarPuntoParaCablear(puntoId: Long) {
        val id = obraId ?: return
        val o = obra ?: return
        val desde = (modo as? Modo.Cablear)?.desdePuntoId
        if (desde == null) {
            modo = Modo.Cablear(puntoId)
            val nombre = o.punto(puntoId)?.let { libro.tipo(it.tipo)?.nombre } ?: "Punto"
            mensaje = Mensaje("Desde $nombre: tocá el segundo punto para conectar", false)
            return
        }
        if (desde == puntoId) {
            modo = Modo.Cablear(null)
            return
        }
        val existente = o.tramoEntre(desde, puntoId)
        if (existente != null) {
            modo = Modo.Elegir
            seleccion = Seleccion.DeTramo(existente.id)
            mensaje = Mensaje("Esos puntos ya estaban conectados: podés editar sus colores acá", false)
            return
        }
        var nuevoTramoId: Long? = null
        val listo = modificar(registrarHistorial = true) { l ->
            val nuevo = l.agregarTramo(id, desde, puntoId, coloresCableActivos)
            val tramo = nuevo.obra(id)?.tramo(nuevo.ultimoId)
            nuevoTramoId = tramo?.id
            val distTexto = tramo?.let { nuevo.obra(id)?.distanciaDeTramo(it) }?.let { " (${metros(it)})" }.orEmpty()
            nuevo to "Cable conectado$distTexto"
        }
        if (listo && nuevoTramoId != null) {
            modo = Modo.Elegir
            seleccion = Seleccion.DeTramo(nuevoTramoId!!)
        }
    }

    fun cambiarColoresTramo(tramoId: Long, nuevosColores: List<ColorCable>) {
        val id = obraId ?: return
        val t = obra?.tramo(tramoId) ?: return
        if (modificar(registrarHistorial = true) { l -> l.cambiarTramo(id, tramoId, nuevosColores, t.distanciaManual, t.nota) to null }) {
            coloresCableActivos = nuevosColores.distinct()
        }
    }

    fun guardarTramo(tramoId: Long, distanciaTexto: String, nota: String): Boolean {
        val id = obraId ?: return false
        val t = obra?.tramo(tramoId) ?: return false
        return modificar(registrarHistorial = true) { l ->
            val dist = leerDistanciaTramoOpcional(distanciaTexto)
            l.cambiarTramo(id, tramoId, t.colores, dist, nota) to "Cable guardado"
        }
    }

    fun actualizarQuiebresTramo(tramoId: Long, quiebres: List<Vertice>, mensajeExito: String? = null) {
        val id = obraId ?: return
        modificar(registrarHistorial = true) { l -> l.cambiarQuiebresTramo(id, tramoId, quiebres) to mensajeExito }
    }

    fun tramoRecto(tramoId: Long) {
        actualizarQuiebresTramo(tramoId, emptyList(), "Cable recto")
    }

    fun tramoEnL(tramoId: Long, horizontalPrimero: Boolean) {
        val o = obra ?: return
        val t = o.tramo(tramoId) ?: return
        val quiebres = o.quiebresEnL(t, horizontalPrimero)
        val texto = if (quiebres.isEmpty()) "Los dos puntos ya están alineados" else "Cable acomodado en L"
        actualizarQuiebresTramo(tramoId, quiebres, texto)
    }

    fun agregarQuiebreTramo(tramoId: Long) {
        val id = obraId ?: return
        modificar(registrarHistorial = true) { l ->
            val o = l.obra(id) ?: throw Aviso("Esa obra ya no existe")
            val t = o.tramo(tramoId) ?: throw Aviso("Ese cable ya no existe")
            l.cambiarQuiebresTramo(id, tramoId, o.agregarQuiebreEnMedio(t)) to "Quiebre agregado: arrastralo a la pared"
        }
    }

    fun quitarUltimoQuiebreTramo(tramoId: Long) {
        val t = obra?.tramo(tramoId) ?: return
        if (t.quiebres.isEmpty()) return
        actualizarQuiebresTramo(tramoId, t.quiebres.dropLast(1), "Quiebre quitado")
    }

    fun agregarPuerta(ambienteId: Long, lado: LadoPared, posicionTexto: String, anchoTexto: String): Boolean {
        val id = obraId ?: return false
        return modificar(registrarHistorial = true) { l ->
            val pos = leerMetros(posicionTexto, "distancia desde la esquina")
            val ancho = leerMetros(anchoTexto, "ancho de la puerta")
            l.agregarPuerta(id, ambienteId, lado, pos, ancho) to "Puerta agregada"
        }
    }

    fun elegir(s: Seleccion?) {
        seleccion = s
        if (s != null) {
            quitarResaltado()
            cerrarPanelFondo()
        }
        aConfirmar = null
    }

    // ---- Foto de fondo ----

    fun abrirPanelFondo() {
        seleccion = null
        modo = Modo.Elegir
        calibracion = null
        aConfirmar = null
        panelFondoAbierto = !panelFondoAbierto
        if (!panelFondoAbierto) moverFondoActivo = false
    }

    fun cerrarPanelFondo() {
        panelFondoAbierto = false
        moverFondoActivo = false
        aConfirmar = null
    }

    /** Importa la foto de fondo en `viewModelScope` para que nunca se cancele al volver de la galería. */
    fun importarFotoDeFondo(uri: Uri, cx: Double, cy: Double) {
        val id = obraId ?: return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            try {
                val importado = withContext(Dispatchers.IO) { importarFondo(ctx, id, uri) }
                aplicarFondoImportado(importado, cx, cy, id)
            } catch (e: Aviso) {
                error(e.message.orEmpty())
            } catch (e: Exception) {
                error("No se pudo cargar la foto: ${e.message ?: "error inesperado"}")
            }
        }
    }

    /** Registra la foto recién importada en la obra, centrada en (cx, cy) con ~10 m en su lado mayor. */
    fun aplicarFondoImportado(importado: FondoImportado, cx: Double, cy: Double, destinoObraId: Long? = obraId) {
        val id = destinoObraId ?: return
        val metrosPorPixel = 10.0 / max(importado.anchoPx, importado.altoPx).coerceAtLeast(1)
        val anchoM = importado.anchoPx * metrosPorPixel
        val altoM = importado.altoPx * metrosPorPixel
        val fondo = FondoPlano(
            archivo = importado.archivo,
            x = cx - anchoM / 2.0,
            y = cy - altoM / 2.0,
            metrosPorPixel = metrosPorPixel,
        )
        if (modificar(registrarHistorial = true) { l -> l.ponerFondo(id, fondo) to "Foto cargada: usá «Calibrar escala» para darle la medida real" }) {
            versionFondo++
            fondoVisible = true
            seleccion = null
            modo = Modo.Elegir
            calibracion = null
            moverFondoActivo = false
            panelFondoAbierto = true
        }
    }

    fun moverFondo(x: Double, y: Double) {
        val id = obraId ?: return
        modificar(registrarHistorial = true) { l -> l.moverFondo(id, x, y) to null }
    }

    fun iniciarCalibracion() {
        if (obra?.fondo == null) return
        fondoVisible = true
        panelFondoAbierto = false
        moverFondoActivo = false
        seleccion = null
        modo = Modo.Elegir
        aConfirmar = null
        calibracion = Calibracion.PuntoA
    }

    fun tocarCalibracion(mx: Double, my: Double) {
        calibracion = when (val c = calibracion) {
            Calibracion.PuntoA -> Calibracion.PuntoB(mx, my)
            is Calibracion.PuntoB -> Calibracion.Medida(c.ax, c.ay, mx, my)
            is Calibracion.Medida, null -> c
        }
    }

    fun aplicarCalibracion(medidaTexto: String): Boolean {
        val id = obraId ?: return false
        val c = calibracion as? Calibracion.Medida ?: return false
        val listo = modificar(registrarHistorial = true) { l ->
            val metros = leerMetros(medidaTexto, "distancia")
            l.calibrarFondo(id, c.ax, c.ay, c.bx, c.by, metros) to "Escala de la foto ajustada"
        }
        if (listo) calibracion = null
        return listo
    }

    fun cancelarCalibracion() {
        calibracion = null
    }

    fun avisar(texto: String) {
        mensaje = Mensaje(texto, false)
    }

    fun avisarError(texto: String) {
        error(texto)
    }

    /** Un ambiente nuevo en el centro de lo que se está viendo, ya elegido para acomodarlo. */
    fun agregarAmbiente(cx: Double, cy: Double) {
        val id = obraId ?: return
        if (modificar(registrarHistorial = true) { l -> l.agregarAmbiente(id, cx, cy) to "Arrastralo para moverlo, y cualquiera de las esquinas para cambiar el tamaño" }) {
            modo = Modo.Elegir
            seleccion = Seleccion.DeAmbiente(libro.ultimoId)
        }
    }

    fun moverAmbiente(ambiente: Long, x: Double, y: Double, ancho: Double, alto: Double, redondearMedidas: Boolean = true) {
        val id = obraId ?: return
        modificar(registrarHistorial = true) { l -> l.moverAmbiente(id, ambiente, x, y, ancho, alto, redondearMedidas) to null }
    }

    /** Lo que se escribe en el panel del ambiente. */
    fun guardarAmbiente(ambiente: Long, nombre: String, ancho: String, alto: String, alturaTecho: String = ""): Boolean {
        val id = obraId ?: return false
        return modificar(registrarHistorial = true) { l ->
            val a = l.obra(id)?.ambiente(ambiente) ?: throw Aviso("Ese ambiente ya no existe")
            val techo = leerAlturaOpcional(alturaTecho, "altura del techo", 1.5, 15.0)
            l.cambiarAmbiente(
                id,
                ambiente,
                nombre,
                leerMetros(ancho, "ancho"),
                leerMetros(alto, "largo"),
                a.circuito,
                alturaTecho = techo,
                conservarAlturaTecho = false,
            ) to "Ambiente guardado"
        }
    }

    fun circuitoDeAmbiente(ambiente: Long, circuito: Long?) {
        val id = obraId ?: return
        modificar(registrarHistorial = true) { l ->
            val a = l.obra(id)?.ambiente(ambiente) ?: throw Aviso("Ese ambiente ya no existe")
            l.cambiarAmbiente(id, ambiente, a.nombre, a.ancho, a.alto, circuito) to null
        }
    }

    /** Copia el ambiente con sus puntos a la derecha y deja elegida la copia para acomodarla. */
    fun duplicarAmbiente(ambiente: Long) {
        val id = obraId ?: return
        var copiaId: Long? = null
        val listo = modificar(registrarHistorial = true) { l ->
            val nuevo = l.duplicarAmbiente(id, ambiente)
            val copia = nuevo.obra(id)?.ambientes?.lastOrNull()
            copiaId = copia?.id
            nuevo to (copia?.let { "Ambiente duplicado: ${it.nombre}" } ?: "Ambiente duplicado")
        }
        if (listo && copiaId != null) {
            modo = Modo.Elegir
            seleccion = Seleccion.DeAmbiente(copiaId!!)
        }
    }

    fun ponerPunto(x: Double, y: Double) {
        val id = obraId ?: return
        val tipoId = (modo as? Modo.Poner)?.tipo ?: return
        modificar(registrarHistorial = true) { l ->
            val o = l.obra(id) ?: throw Aviso("Esa obra ya no existe")
            val t = l.tipo(tipoId) ?: throw Aviso("Ese tipo de punto ya no existe")
            val notaAuto = if (autonumerarPuntos) o.siguienteNombrePunto(t) else ""
            val nuevo = l.agregarPunto(id, tipoId, x, y, notaAuto)
            nuevo to avisoDeConteo(nuevo, nuevo.ultimoId)
        }
    }

    /** «Toma en Circuito 1: 11 de 15». Así se ve el conteo sin salir del plano. */
    private fun avisoDeConteo(l: Libro, punto: Long): String {
        val o = l.obra(obraId) ?: return ""
        val p = o.punto(punto) ?: return ""
        val t = l.tipo(p.tipo) ?: return ""
        val etiqueta = p.nota.ifBlank { t.nombre }
        val c = o.circuitoDe(p) ?: return if (t.cuenta) "$etiqueta sin circuito: elegí uno para el ambiente" else etiqueta
        val e = o.estados(l.tipos).first { it.circuito.id == c }
        val conteo = "${e.circuito.nombre}: ${e.bocas} de ${e.circuito.limite}"
        return when {
            e.pasado -> {
                val de = -e.libres
                "$etiqueta en $conteo. ¡Te pasaste por $de ${plural("boca", de)}!"
            }
            else -> "$etiqueta en $conteo"
        }
    }

    fun moverPunto(punto: Long, x: Double, y: Double) {
        val id = obraId ?: return
        modificar(registrarHistorial = true) { l -> l.moverPunto(id, punto, x, y) to null }
    }

    fun cambiarPunto(punto: Long, tipo: Long? = null, circuito: Long? = -1, nota: String? = null) {
        val id = obraId ?: return
        modificar(registrarHistorial = true) { l ->
            val p = l.obra(id)?.punto(punto) ?: throw Aviso("Ese punto ya no existe")
            val nuevo = l.cambiarPunto(
                id, punto,
                tipo ?: p.tipo,
                if (circuito == -1L) p.circuito else circuito,
                nota ?: p.nota,
            )
            val aviso = if (nota != null) {
                if (nota.isBlank()) "Nombre quitado" else "Nombre guardado: ${nota.trim()}"
            } else {
                avisoDeConteo(nuevo, punto)
            }
            nuevo to aviso
        }
    }

    fun guardarAlturaPunto(punto: Long, alturaTexto: String): Boolean {
        val id = obraId ?: return false
        return modificar(registrarHistorial = true) { l ->
            val p = l.obra(id)?.punto(punto) ?: throw Aviso("Ese punto ya no existe")
            val altura = leerAlturaOpcional(alturaTexto, "altura desde el piso", 0.0, 15.0)
            l.cambiarPunto(id, punto, p.tipo, p.circuito, p.nota, alturaPiso = altura, conservarAltura = false) to
                if (altura != null) "Altura guardada (${metros(altura)} del piso)" else "Altura quitada"
        }
    }

    // ---- Fotos de punto ----

    /** Importa una foto de galería para [puntoId] en `viewModelScope` (no se cancela si se cierra el panel). */
    fun importarFotoDePuntoDesdeUri(puntoId: Long, uri: Uri) {
        val id = obraId ?: return
        val nombre = try {
            libro.siguienteNombreFotoPunto(id, puntoId)
        } catch (e: Aviso) {
            error(e.message.orEmpty())
            return
        }
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { importarFotoPunto(ctx, uri, nombre) }
                agregarFotoPunto(puntoId, nombre, id)
            } catch (e: Aviso) {
                error(e.message.orEmpty())
            } catch (e: Exception) {
                error("No se pudo guardar la foto: ${e.message ?: "error inesperado"}")
            }
        }
    }

    /** Importa la captura temporal de la cámara para [puntoId] y borra el temporal al terminar. */
    fun importarFotoDePuntoDesdeCamara(puntoId: Long, archivoTemp: File) {
        val id = obraId ?: run {
            archivoTemp.delete()
            return
        }
        val nombre = try {
            libro.siguienteNombreFotoPunto(id, puntoId)
        } catch (e: Aviso) {
            archivoTemp.delete()
            error(e.message.orEmpty())
            return
        }
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    try {
                        importarFotoPuntoDesdeArchivo(ctx, archivoTemp, nombre)
                    } finally {
                        archivoTemp.delete()
                    }
                }
                agregarFotoPunto(puntoId, nombre, id)
            } catch (e: Aviso) {
                error(e.message.orEmpty())
            } catch (e: Exception) {
                error("No se pudo guardar la foto: ${e.message ?: "error inesperado"}")
            }
        }
    }

    fun agregarFotoPunto(puntoId: Long, archivo: String, destinoObraId: Long? = obraId) {
        val id = destinoObraId ?: return
        if (modificar(registrarHistorial = true) { l -> l.agregarFotoPunto(id, puntoId, archivo) to "Foto guardada" }) {
            versionFondo++
        }
    }

    // ---- Actualizaciones ----

    /** Busca el último release en GitHub; en modo silencioso (al abrir) ignora fallos sin molestar offline. */
    fun buscarActualizacion(silenciosa: Boolean = false) {
        if (silenciosa && yaBuscoActualizacionAlInicio) return
        if (estadoActualizacion is EstadoActualizacion.Buscando || estadoActualizacion is EstadoActualizacion.Descargando) return
        if (silenciosa) yaBuscoActualizacionAlInicio = true
        val previo = estadoActualizacion as? EstadoActualizacion.Disponible
        if (!silenciosa) estadoActualizacion = EstadoActualizacion.Buscando
        viewModelScope.launch {
            try {
                val info = withContext(Dispatchers.IO) { consultarActualizacionDisponible() }
                if (info != null) {
                    val apkPrevio = previo?.takeIf { it.info.tag == info.tag }?.apkLocal?.takeIf { it.exists() }
                    estadoActualizacion = EstadoActualizacion.Disponible(info, apkPrevio)
                    avisoActualizacionOculto = false
                } else if (!silenciosa) {
                    estadoActualizacion = EstadoActualizacion.AlDia
                    mensaje = Mensaje("Tenés la última versión instalada (${BuildConfig.VERSION_NAME})", false)
                }
            } catch (e: Exception) {
                if (!silenciosa) {
                    val texto = if (e is Aviso) {
                        e.message.orEmpty()
                    } else {
                        "No se pudo buscar actualizaciones (revisá tu conexión)"
                    }
                    estadoActualizacion = EstadoActualizacion.Error(texto)
                    error(texto)
                }
            }
        }
    }

    /** Descarga el APK de la actualización disponible (o reutiliza el ya descargado) y abre el instalador. */
    fun descargarEInstalarActualizacion(contexto: Context) {
        val actual = estadoActualizacion as? EstadoActualizacion.Disponible ?: return
        val apkExistente = actual.apkLocal?.takeIf { it.exists() }
        if (apkExistente != null) {
            lanzarInstalador(contexto, apkExistente)
            return
        }
        val info = actual.info
        val appCtx = getApplication<Application>()
        estadoActualizacion = EstadoActualizacion.Descargando(info, 0f)
        viewModelScope.launch {
            try {
                var ultimoPorcentaje = -1
                val apk = withContext(Dispatchers.IO) {
                    descargarApkActualizacion(appCtx, info) { leidos, total ->
                        if (total > 0L) {
                            val pct = ((leidos * 100L) / total).toInt().coerceIn(0, 100)
                            if (pct != ultimoPorcentaje && (pct - ultimoPorcentaje >= 2 || pct == 100)) {
                                ultimoPorcentaje = pct
                                val frac = pct / 100f
                                viewModelScope.launch(Dispatchers.Main) {
                                    if (estadoActualizacion is EstadoActualizacion.Descargando) {
                                        estadoActualizacion = EstadoActualizacion.Descargando(info, frac)
                                    }
                                }
                            }
                        }
                    }
                }
                estadoActualizacion = EstadoActualizacion.Disponible(info, apk)
                lanzarInstalador(contexto, apk)
            } catch (e: Exception) {
                estadoActualizacion = EstadoActualizacion.Disponible(info, null)
                val texto = if (e is Aviso) e.message.orEmpty() else "No se pudo descargar la actualización: ${e.message}"
                error(texto)
            }
        }
    }

    private fun lanzarInstalador(contexto: Context, apk: File) {
        try {
            val abrio = abrirInstaladorApk(contexto, apk)
            if (!abrio) {
                mensaje = Mensaje("Habilitá «Permitir desde esta fuente» para Electro Defra y volvé a tocar Instalar", false)
            }
        } catch (e: Exception) {
            error("No se pudo abrir el instalador: ${e.message}")
        }
    }

    fun ocultarBannerActualizacion() {
        avisoActualizacionOculto = true
    }

    fun abrirFoto(puntoId: Long, archivo: String) {
        aConfirmar = null
        fotoAbierta = FotoAbierta(puntoId, archivo)
    }

    fun cerrarFoto() {
        aConfirmar = null
        fotoAbierta = null
    }

    // ---- Disyuntores y tablero ----

    fun nuevoDisyuntor() {
        val o = obra ?: return
        formCircuito.cerrar()
        formDisyuntor.cerrar()
        formDisyuntor.abierto = true
        formDisyuntor.nombre = "Disyuntor ${o.disyuntores.size + 1}"
        aConfirmar = null
    }

    fun editarDisyuntor(id: Long) {
        val d = obra?.disyuntor(id) ?: return
        formCircuito.cerrar()
        formDisyuntor.abierto = true
        formDisyuntor.editando = id
        formDisyuntor.nombre = d.nombre
        formDisyuntor.amperaje = d.amperaje?.toString().orEmpty()
        aConfirmar = null
    }

    fun guardarDisyuntor() {
        val id = obraId ?: return
        val f = formDisyuntor
        val editando = f.editando
        val listo = modificar(registrarHistorial = true) { l ->
            val amperaje = leerAmperaje(f.amperaje, "disyuntor")
            if (editando == null) {
                l.agregarDisyuntor(id, f.nombre, amperaje) to "Disyuntor agregado: ${f.nombre.trim()}"
            } else {
                l.cambiarDisyuntor(id, editando, f.nombre, amperaje) to "Disyuntor guardado"
            }
        }
        if (listo) f.cerrar()
    }

    fun reordenarCircuitos(idsEnOrden: List<Long>) {
        val id = obraId ?: return
        modificar(registrarHistorial = true) { l -> l.reordenarCircuitos(id, idsEnOrden) to null }
    }

    fun ignorarAviso(clave: String) {
        val id = obraId ?: return
        modificar(registrarHistorial = true) { l -> l.ignorarAviso(id, clave) to "Aviso ignorado para esta obra" }
    }

    fun reactivarAviso(clave: String) {
        val id = obraId ?: return
        modificar(registrarHistorial = true) { l -> l.reactivarAviso(id, clave) to "Aviso vuelto a mostrar" }
    }

    // ---- Precios y presupuesto ----

    fun guardarPrecioDia(texto: String): Boolean =
        modificar { l ->
            val valor = leerPesos(texto, "valor por día")
            l.cambiarPrecioDia(valor) to "Valor por día guardado"
        }

    fun guardarPrecioMaterial(material: String, texto: String): Boolean =
        modificar { l ->
            val valor = leerPesos(texto, "precio de $material")
            l.cambiarPrecioMaterial(material, valor) to "Precio guardado"
        }

    fun guardarPresupuesto(diasTexto: String, ajusteTexto: String, validoHastaTexto: String): Boolean {
        val id = obraId ?: return false
        return modificar(registrarHistorial = true) { l ->
            val dias = leerDias(diasTexto)
            val ajuste = leerAjustePorcentaje(ajusteTexto)
            val validoHasta = leerFechaOpcional(validoHastaTexto)
            l.cambiarPresupuesto(id, dias, ajuste, validoHasta) to "Presupuesto actualizado"
        }
    }

    // ---- Circuitos ----

    fun nuevoCircuito() {
        val o = obra ?: return
        formDisyuntor.cerrar()
        formCircuito.cerrar()
        formCircuito.abierto = true
        formCircuito.nombre = "Circuito ${o.circuitos.size + 1}"
        formCircuito.color = o.circuitos.size % CANTIDAD_COLORES
        aConfirmar = null
    }

    fun editarCircuito(id: Long) {
        val c = obra?.circuito(id) ?: return
        formDisyuntor.cerrar()
        formCircuito.abierto = true
        formCircuito.editando = id
        formCircuito.nombre = c.nombre
        formCircuito.color = c.color
        formCircuito.limite = c.limite.toString()
        formCircuito.tipo = c.tipo
        formCircuito.amperaje = c.amperaje?.toString().orEmpty()
        formCircuito.largo = c.largoMetros?.let { metros(it).removeSuffix(" m") }.orEmpty()
        formCircuito.disyuntor = c.disyuntor
        aConfirmar = null
    }

    fun guardarCircuito() {
        val id = obraId ?: return
        val f = formCircuito
        val editando = f.editando
        val listo = modificar(registrarHistorial = true) { l ->
            val limite = leerLimite(f.limite)
            val amperaje = leerAmperaje(f.amperaje, "térmica")
            val largo = leerLargoOpcional(f.largo)
            if (editando == null) {
                l.agregarCircuito(id, f.nombre, f.color, limite, f.tipo, amperaje, f.disyuntor, largo) to "Circuito agregado: ${f.nombre.trim()}"
            } else {
                l.cambiarCircuito(id, editando, f.nombre, f.color, limite, f.tipo, amperaje, f.disyuntor, largo) to "Circuito guardado"
            }
        }
        if (listo) f.cerrar()
    }

    // ---- Tipos de punto ----

    fun nuevoTipo() {
        formTipo.cerrar()
        formTipo.abierto = true
        formTipo.color = libro.tipos.size % CANTIDAD_COLORES
        aConfirmar = null
    }

    fun editarTipo(id: Long) {
        val t = libro.tipo(id) ?: return
        formTipo.abierto = true
        formTipo.editando = id
        formTipo.nombre = t.nombre
        formTipo.letra = t.letra
        formTipo.color = t.color
        formTipo.cuenta = t.cuenta
        formTipo.materiales = t.materiales
        formTipo.nuevoMaterialNombre = ""
        formTipo.nuevoMaterialCantidad = "1"
        aConfirmar = null
    }

    fun agregarMaterialAlFormTipo() {
        formTipo.agregarMaterial()?.let { error(it) }
    }

    fun guardarTipo() {
        val f = formTipo
        // Si dejó escrito un material sin tocar el botón «+», lo sumamos antes de guardar.
        if (f.nuevoMaterialNombre.isNotBlank()) {
            f.agregarMaterial()?.let { return error(it) }
        }
        val editando = f.editando
        val listo = modificar { l ->
            if (editando == null) {
                l.agregarTipo(f.nombre, f.letra, f.color, f.cuenta, f.materiales) to "Tipo agregado: ${f.nombre.trim()}"
            } else {
                l.cambiarTipo(editando, f.nombre, f.letra, f.color, f.cuenta, f.materiales) to "Tipo guardado"
            }
        }
        if (listo) f.cerrar()
    }

    // ---- Borrar ----

    fun borrar(que: Borrable) {
        val id = obraId
        val archivoFondoABorrar = when (que.tipo) {
            Borrable.Tipo.Obra -> libro.obra(que.id)?.fondo?.archivo
            Borrable.Tipo.Fondo -> obra?.fondo?.archivo
            else -> null
        }
        val fotosABorrar = when (que.tipo) {
            Borrable.Tipo.Obra -> libro.obra(que.id)?.puntos?.flatMap { it.fotos }.orEmpty()
            Borrable.Tipo.Punto -> obra?.punto(que.id)?.fotos.orEmpty()
            Borrable.Tipo.FotoPunto -> listOfNotNull(que.extra.takeIf { it.isNotBlank() })
            else -> emptyList()
        }
        // Si el borrado elimina archivos físicos del disco no se apila en el historial para evitar referencias rotas.
        val borraArchivos = archivoFondoABorrar != null || fotosABorrar.isNotEmpty()
        val enObra = !borraArchivos && (
            que.tipo == Borrable.Tipo.Ambiente ||
                que.tipo == Borrable.Tipo.Punto ||
                que.tipo == Borrable.Tipo.Circuito ||
                que.tipo == Borrable.Tipo.Disyuntor ||
                que.tipo == Borrable.Tipo.Tramo ||
                que.tipo == Borrable.Tipo.Puerta
            )
        val listo = modificar(registrarHistorial = enObra) { l ->
            when (que.tipo) {
                Borrable.Tipo.Obra -> l.borrarObra(que.id)
                Borrable.Tipo.Ambiente -> l.borrarAmbiente(id ?: return@modificar l to null, que.id)
                Borrable.Tipo.Punto -> l.borrarPunto(id ?: return@modificar l to null, que.id)
                Borrable.Tipo.Circuito -> l.borrarCircuito(id ?: return@modificar l to null, que.id)
                Borrable.Tipo.Disyuntor -> l.borrarDisyuntor(id ?: return@modificar l to null, que.id)
                Borrable.Tipo.TipoPunto -> l.borrarTipo(que.id)
                Borrable.Tipo.Fondo -> l.quitarFondo(id ?: return@modificar l to null)
                Borrable.Tipo.FotoPunto -> l.borrarFotoPunto(id ?: return@modificar l to null, que.id, que.extra)
                Borrable.Tipo.Tramo -> l.borrarTramo(id ?: return@modificar l to null, que.id)
                Borrable.Tipo.Puerta -> l.borrarPuerta(id ?: return@modificar l to null, que.id)
            } to when (que.tipo) {
                Borrable.Tipo.Fondo -> "Foto quitada"
                Borrable.Tipo.FotoPunto -> "Foto borrada"
                Borrable.Tipo.Tramo -> "Cable borrado"
                Borrable.Tipo.Puerta -> "Puerta borrada"
                else -> "Borrado"
            }
        }
        if (!listo) return
        if (archivoFondoABorrar != null) borrarArchivoFondo(getApplication(), archivoFondoABorrar)
        for (f in fotosABorrar) borrarArchivoFotoPunto(getApplication(), f)
        if (borraArchivos) versionFondo++
        when (que.tipo) {
            Borrable.Tipo.Obra -> {
                formObra.cerrar()
                if (ofrecerPdfPresupuestoId == que.id) ofrecerPdfPresupuestoId = null
            }
            Borrable.Tipo.Ambiente, Borrable.Tipo.Punto, Borrable.Tipo.Tramo -> {
                seleccion = null
                if (fotoAbierta?.puntoId == que.id) fotoAbierta = null
            }
            Borrable.Tipo.Puerta -> Unit
            Borrable.Tipo.Circuito -> {
                formCircuito.cerrar()
                if (circuitoResaltado == que.id) quitarResaltado()
            }
            Borrable.Tipo.Disyuntor -> formDisyuntor.cerrar()
            Borrable.Tipo.TipoPunto -> {
                formTipo.cerrar()
                if ((modo as? Modo.Poner)?.tipo == que.id) modo = Modo.Elegir
            }
            Borrable.Tipo.Fondo -> {
                cerrarPanelFondo()
                calibracion = null
            }
            Borrable.Tipo.FotoPunto -> {
                if (fotoAbierta?.puntoId == que.id && fotoAbierta?.archivo == que.extra) {
                    val restantes = obra?.punto(que.id)?.fotos.orEmpty()
                    fotoAbierta = restantes.firstOrNull()?.let { FotoAbierta(que.id, it) }
                }
            }
        }
    }

    // ---- Archivos ----

    suspend fun guardarCopia(uri: Uri) {
        val copiaLibro = libro
        try {
            withContext(Dispatchers.IO) {
                val salida = getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
                    ?: throw Aviso("No se pudo abrir el archivo")
                salida.use { almacen.exportarZip(copiaLibro, it) }
            }
            mensaje = Mensaje("Copia completa guardada (.zip)", false)
        } catch (e: Aviso) {
            error(e.message.orEmpty())
        } catch (e: Exception) {
            error("No se pudo guardar el archivo: ${e.message}")
        }
    }

    suspend fun restaurarCopia(uri: Uri) {
        try {
            val restaurado = withContext(Dispatchers.IO) {
                val entrada = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?: throw Aviso("No se pudo abrir el archivo")
                entrada.use { almacen.restaurar(it) }
            }
            libro = restaurado
            errorDeCarga = null
            obraId = null
            seleccion = null
            modo = Modo.Elegir
            filtroEstado = null
            ofrecerPdfPresupuestoId = null
            panelFondoAbierto = false
            moverFondoActivo = false
            calibracion = null
            fotoAbierta = null
            puntoACentrar = null
            circuitoResaltado = null
            circuitoAEncuadrar = null
            versionFondo++
            historial = Historial()
            mensaje = Mensaje("Copia restaurada", false)
        } catch (e: Aviso) {
            error(e.message.orEmpty())
        } catch (e: Exception) {
            error("No se pudo restaurar: ${e.message}")
        }
    }
}
