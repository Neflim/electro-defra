package io.github.neflim.electrodefra.nucleo

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

// Cableado con colores reales de obra, quiebres por pared, puertas y cálculo de cotas/distancias por punto.

/** Máximo de quiebres/codos intermedios admitidos en un mismo tramo de cable. */
const val MAX_QUIEBRES_TRAMO = 12

/** Coordenada 2D en metros para vértices intermedios de un recorrido de cable. */
data class Vertice(val x: Double, val y: Double)

/** Colores estándar de cables eléctricos en obra (incluye verde/amarillo rayado para tierra). */
enum class ColorCable(
    val etiqueta: String,
    val codigo: String,
    val argb: Long,
    /** Segundo color para cables rayados (tierra verde/amarillo), o `null` si es liso. */
    val argbSecundario: Long? = null,
) {
    Negro("Negro", "negro", 0xFF1F2937),
    Tierra("Verde/Amarillo", "tierra", 0xFF16A34A, 0xFFFACC15),
    Azul("Azul", "azul", 0xFF2563EB),
    Rojo("Rojo", "rojo", 0xFFDC2626),
    Blanco("Blanco", "blanco", 0xFFF8FAFC),
    Violeta("Violeta", "violeta", 0xFF9333EA),
    Amarillo("Amarillo", "amarillo", 0xFFEAB308),
    Marron("Marrón", "marron", 0xFF92400E);

    companion object {
        val POR_DEFECTO = listOf(Azul, Marron, Tierra)

        fun desdeCodigo(codigo: String?): ColorCable? =
            entries.firstOrNull { it.codigo == codigo }
    }
}

/** Un tramo de cableado conectado entre dos puntos/cajas del plano. */
data class TramoCable(
    val id: Long,
    val desdePuntoId: Long,
    val hastaPuntoId: Long,
    /** Colores de conductores que pasan por este tramo (al menos 1). */
    val colores: List<ColorCable> = ColorCable.POR_DEFECTO,
    /** Distancia real escrita a mano en metros (ej. si sube por techo); `null` usa la distancia del recorrido en planta. */
    val distanciaManual: Double? = null,
    val nota: String = "",
    /** Quiebres/codos intermedios en metros para seguir paredes y esquinas; vacío = tramo recto. */
    val quiebres: List<Vertice> = emptyList(),
)

/** En cuál de las 4 paredes de un ambiente está ubicada una puerta. */
enum class LadoPared(val etiqueta: String, val etiquetaCorta: String, val codigo: String) {
    Arriba("Pared superior", "Arriba", "arriba"),
    Abajo("Pared inferior", "Abajo", "abajo"),
    Izquierda("Pared izquierda", "Izquierda", "izquierda"),
    Derecha("Pared derecha", "Derecha", "derecha");

    companion object {
        fun desdeCodigo(codigo: String?): LadoPared? =
            entries.firstOrNull { it.codigo == codigo }
    }
}

/** Una puerta sobre una pared de un ambiente, para ubicarla en el plano y medir distancias a cajas. */
data class Puerta(
    val id: Long,
    val ambienteId: Long,
    val lado: LadoPared,
    /** Distancia en metros desde el inicio de esa pared (izq. en arriba/abajo; arriba en izq./der.) hasta el inicio de la puerta. */
    val posicion: Double,
    /** Ancho de la hoja en metros (por defecto 0,80 m). */
    val ancho: Double = 0.8,
)

/** Segmento geométrico en metros `(x1, y1) -> (x2, y2)` que ocupa una puerta sobre la pared de su ambiente. */
data class SegmentoPuerta(
    val puerta: Puerta,
    val x1: Double,
    val y1: Double,
    val x2: Double,
    val y2: Double,
)

/** Conexión de un punto hacia otro punto mediante un [TramoCable], con su distancia resuelta. */
data class ConexionPunto(
    val tramo: TramoCable,
    val otroPunto: Punto,
    val distanciaMetros: Double,
    val esManual: Boolean,
)

/** Distancias y alturas calculadas de un punto respecto a su ambiente, puerta, piso, techo y cajas conectadas. */
data class CotasPunto(
    val ambiente: Ambiente?,
    /** Distancia en metros a la pared vertical más cercana (`Izquierda` o `Derecha`). */
    val paredHorizontal: LadoPared?,
    val distParedHorizontal: Double?,
    /** Distancia en metros a la pared horizontal más cercana (`Arriba` o `Abajo`). */
    val paredVertical: LadoPared?,
    val distParedVertical: Double?,
    /** Distancia en línea recta hasta la esquina más cercana del ambiente. */
    val distEsquina: Double?,
    val etiquetaEsquina: String?,
    /** Distancia hasta la puerta más cercana del ambiente, si tiene puertas cargadas. */
    val distPuerta: Double?,
    /** Altura del punto desde el piso (si se cargó). */
    val alturaPiso: Double?,
    /** Altura del techo del ambiente (si se cargó). */
    val alturaTecho: Double?,
    /** Distancia al techo (`alturaTecho - alturaPiso`), cuando ambas están cargadas y `alturaPiso <= alturaTecho`. */
    val distTecho: Double?,
    /** Tramos de cableado conectados a este punto. */
    val conexiones: List<ConexionPunto>,
)

/** Polilínea completa en metros `[desde, ...quiebres, hasta]`, o `null` si falta algún extremo. */
fun Obra.recorridoDeTramo(tramo: TramoCable): List<Vertice>? {
    val a = punto(tramo.desdePuntoId) ?: return null
    val b = punto(tramo.hastaPuntoId) ?: return null
    return recorridoEntre(a, b, tramo.quiebres)
}

internal fun recorridoEntre(a: Punto, b: Punto, quiebres: List<Vertice>): List<Vertice> {
    val lista = ArrayList<Vertice>(quiebres.size + 2)
    lista.add(Vertice(a.x, a.y))
    lista.addAll(quiebres)
    lista.add(Vertice(b.x, b.y))
    return lista
}

/** Largo total en metros de una polilínea de vértices. */
fun longitudPolilinea(vertices: List<Vertice>): Double {
    var total = 0.0
    for (i in 0 until vertices.size - 1) {
        val u = vertices[i]
        val v = vertices[i + 1]
        total += hypot(v.x - u.x, v.y - u.y)
    }
    return total
}

/** Punto situado exactamente a la mitad del recorrido de una polilínea (para ubicar la etiqueta de distancia). */
fun puntoMedioPolilinea(vertices: List<Vertice>): Vertice {
    if (vertices.isEmpty()) return Vertice(0.0, 0.0)
    if (vertices.size == 1) return vertices[0]
    val mitad = longitudPolilinea(vertices) / 2.0
    if (mitad <= 1e-9) return vertices[0]
    var acumulado = 0.0
    for (i in 0 until vertices.size - 1) {
        val u = vertices[i]
        val v = vertices[i + 1]
        val seg = hypot(v.x - u.x, v.y - u.y)
        if (acumulado + seg >= mitad && seg > 1e-9) {
            val f = ((mitad - acumulado) / seg).coerceIn(0.0, 1.0)
            return Vertice(u.x + (v.x - u.x) * f, u.y + (v.y - u.y) * f)
        }
        acumulado += seg
    }
    return vertices.last()
}

/**
 * Calcula un único quiebre en L a 90° entre los extremos de [tramo].
 * Si ya están alineados horizontal o verticalmente, devuelve lista vacía (tramo recto).
 */
fun Obra.quiebresEnL(tramo: TramoCable, horizontalPrimero: Boolean): List<Vertice> {
    val a = punto(tramo.desdePuntoId) ?: return emptyList()
    val b = punto(tramo.hastaPuntoId) ?: return emptyList()
    if (abs(a.x - b.x) < 0.05 || abs(a.y - b.y) < 0.05) return emptyList()
    return if (horizontalPrimero) {
        listOf(Vertice(b.x, a.y))
    } else {
        listOf(Vertice(a.x, b.y))
    }
}

/** Agrega un nuevo quiebre en el punto medio del segmento más largo del tramo. */
fun Obra.agregarQuiebreEnMedio(tramo: TramoCable): List<Vertice> {
    val recorrido = recorridoDeTramo(tramo) ?: return tramo.quiebres
    if (tramo.quiebres.size >= MAX_QUIEBRES_TRAMO) {
        throw Aviso("Un tramo admite hasta $MAX_QUIEBRES_TRAMO quiebres")
    }
    var mejorIdx = 0
    var mejorLargo = -1.0
    for (i in 0 until recorrido.size - 1) {
        val u = recorrido[i]
        val v = recorrido[i + 1]
        val d = hypot(v.x - u.x, v.y - u.y)
        if (d > mejorLargo) {
            mejorLargo = d
            mejorIdx = i
        }
    }
    val u = recorrido[mejorIdx]
    val v = recorrido[mejorIdx + 1]
    val medio = Vertice((u.x + v.x) / 2.0, (u.y + v.y) / 2.0)
    val resultado = tramo.quiebres.toMutableList()
    resultado.add(mejorIdx, medio)
    return resultado
}

/** Distancia en planta siguiendo todo el recorrido del tramo (incluyendo quiebres), o `null` si falta algún extremo. */
fun Obra.distanciaPlantaDeTramo(tramo: TramoCable): Double? =
    recorridoDeTramo(tramo)?.let(::longitudPolilinea)

/** Distancia vigente de un tramo (manual si está cargada; si no, la del recorrido en planta). */
fun Obra.distanciaDeTramo(tramo: TramoCable): Double? =
    tramo.distanciaManual ?: distanciaPlantaDeTramo(tramo)

/** Busca si ya existe un tramo conectando [puntoA] y [puntoB] en cualquiera de los dos sentidos. */
fun Obra.tramoEntre(puntoA: Long, puntoB: Long): TramoCable? =
    tramos.firstOrNull {
        (it.desdePuntoId == puntoA && it.hastaPuntoId == puntoB) ||
            (it.desdePuntoId == puntoB && it.hastaPuntoId == puntoA)
    }

/** Largo de la pared donde se apoya una puerta. */
fun Ambiente.largoPared(lado: LadoPared): Double = when (lado) {
    LadoPared.Arriba, LadoPared.Abajo -> ancho
    LadoPared.Izquierda, LadoPared.Derecha -> alto
}

/** Coordenadas en metros del vano de una puerta ajustado a los límites del ambiente. */
fun Puerta.segmentoEn(a: Ambiente): SegmentoPuerta {
    val largo = a.largoPared(lado).coerceAtLeast(0.0)
    val minimo = min(0.3, largo)
    val anchoReal = ancho.coerceIn(minimo, largo)
    val pos = posicion.coerceIn(0.0, (largo - anchoReal).coerceAtLeast(0.0))
    return when (lado) {
        LadoPared.Arriba -> SegmentoPuerta(this, a.x + pos, a.y, a.x + pos + anchoReal, a.y)
        LadoPared.Abajo -> SegmentoPuerta(this, a.x + pos, a.y + a.alto, a.x + pos + anchoReal, a.y + a.alto)
        LadoPared.Izquierda -> SegmentoPuerta(this, a.x, a.y + pos, a.x, a.y + pos + anchoReal)
        LadoPared.Derecha -> SegmentoPuerta(this, a.x + a.ancho, a.y + pos, a.x + a.ancho, a.y + pos + anchoReal)
    }
}

/** Calcula todas las cotas de ubicación de un punto dentro de la obra. */
fun Obra.cotasDePunto(p: Punto): CotasPunto {
    val a = ambienteEn(p.x, p.y)
    val puertasAmb = if (a == null) emptyList() else puertas.filter { it.ambienteId == a.id }
    val puntosPorId = puntos.associateBy { it.id }
    val tramosDelPunto = tramos.filter { it.desdePuntoId == p.id || it.hastaPuntoId == p.id }
    return calcularCotasDePunto(p, a, puertasAmb, puntosPorId, tramosDelPunto)
}

/** Calcula las cotas de todos los puntos de la obra en una pasada (`O(P + T)`), ideal para el PDF. */
fun Obra.cotasDeTodosLosPuntos(): List<Pair<Punto, CotasPunto>> {
    if (puntos.isEmpty()) return emptyList()
    val puntosPorId = puntos.associateBy { it.id }
    val puertasPorAmb = puertas.groupBy { it.ambienteId }
    val tramosPorPunto = HashMap<Long, MutableList<TramoCable>>(tramos.size * 2)
    for (t in tramos) {
        tramosPorPunto.getOrPut(t.desdePuntoId) { mutableListOf() }.add(t)
        tramosPorPunto.getOrPut(t.hastaPuntoId) { mutableListOf() }.add(t)
    }
    return puntos.map { p ->
        val a = ambienteEn(p.x, p.y)
        val puertasAmb = if (a == null) emptyList() else puertasPorAmb[a.id].orEmpty()
        p to calcularCotasDePunto(p, a, puertasAmb, puntosPorId, tramosPorPunto[p.id].orEmpty())
    }
}

private fun calcularCotasDePunto(
    p: Punto,
    a: Ambiente?,
    puertasAmb: List<Puerta>,
    puntosPorId: Map<Long, Punto>,
    tramosDelPunto: List<TramoCable>,
): CotasPunto {
    var paredH: LadoPared? = null
    var distH: Double? = null
    var paredV: LadoPared? = null
    var distV: Double? = null
    var distEsquina: Double? = null
    var etiquetaEsquina: String? = null
    var distPuerta: Double? = null
    var alturaTecho: Double? = null
    var distTecho: Double? = null

    if (a != null) {
        val dIzq = (p.x - a.x).coerceAtLeast(0.0)
        val dDer = (a.x + a.ancho - p.x).coerceAtLeast(0.0)
        if (dIzq <= dDer) {
            paredH = LadoPared.Izquierda
            distH = dIzq
        } else {
            paredH = LadoPared.Derecha
            distH = dDer
        }

        val dArr = (p.y - a.y).coerceAtLeast(0.0)
        val dAba = (a.y + a.alto - p.y).coerceAtLeast(0.0)
        if (dArr <= dAba) {
            paredV = LadoPared.Arriba
            distV = dArr
        } else {
            paredV = LadoPared.Abajo
            distV = dAba
        }

        distEsquina = hypot(distH, distV)
        val vNombre = if (paredV == LadoPared.Arriba) "sup." else "inf."
        val hNombre = if (paredH == LadoPared.Izquierda) "izq." else "der."
        etiquetaEsquina = "esquina $vNombre $hNombre"

        if (puertasAmb.isNotEmpty()) {
            distPuerta = puertasAmb.minOf { puerta ->
                val s = puerta.segmentoEn(a)
                distanciaPuntoASegmento(p.x, p.y, s.x1, s.y1, s.x2, s.y2)
            }
        }

        alturaTecho = a.alturaTecho
        if (p.alturaPiso != null && alturaTecho != null && p.alturaPiso <= alturaTecho) {
            distTecho = alturaTecho - p.alturaPiso
        }
    }

    val conexiones = tramosDelPunto.mapNotNull { t ->
        val otroId = when (p.id) {
            t.desdePuntoId -> t.hastaPuntoId
            t.hastaPuntoId -> t.desdePuntoId
            else -> return@mapNotNull null
        }
        val otro = puntosPorId[otroId] ?: return@mapNotNull null
        val desdeP = puntosPorId[t.desdePuntoId] ?: p
        val hastaP = puntosPorId[t.hastaPuntoId] ?: otro
        val dist = t.distanciaManual ?: longitudPolilinea(recorridoEntre(desdeP, hastaP, t.quiebres))
        ConexionPunto(t, otro, dist, esManual = t.distanciaManual != null)
    }

    return CotasPunto(
        ambiente = a,
        paredHorizontal = paredH,
        distParedHorizontal = distH,
        paredVertical = paredV,
        distParedVertical = distV,
        distEsquina = distEsquina,
        etiquetaEsquina = etiquetaEsquina,
        distPuerta = distPuerta,
        alturaPiso = p.alturaPiso,
        alturaTecho = alturaTecho,
        distTecho = distTecho,
        conexiones = conexiones,
    )
}

/** Distancia mínima entre un punto `(px, py)` y el segmento `(x1, y1)-(x2, y2)`. */
fun distanciaPuntoASegmento(
    px: Double,
    py: Double,
    x1: Double,
    y1: Double,
    x2: Double,
    y2: Double,
): Double {
    val dx = x2 - x1
    val dy = y2 - y1
    val largoCuad = dx * dx + dy * dy
    if (largoCuad < 1e-12) return hypot(px - x1, py - y1)
    val t = (((px - x1) * dx + (py - y1) * dy) / largoCuad).coerceIn(0.0, 1.0)
    val projX = x1 + t * dx
    val projY = y1 + t * dy
    return hypot(px - projX, py - projY)
}

/** Lee una altura opcional en metros (`""` → `null`; `"0,3"` → `0.3`). */
fun leerAlturaOpcional(texto: String, cual: String, minimo: Double, maximo: Double): Double? {
    if (texto.isBlank()) return null
    val valor = leerMetros(texto, cual)
    if (valor.isNaN() || valor < minimo || valor > maximo) {
        throw Aviso("La $cual tiene que estar entre ${metros(minimo)} y ${metros(maximo)}")
    }
    return valor
}

/** Lee una distancia opcional de tramo (`""` → `null`; `"4,5"` → `4.5`). */
fun leerDistanciaTramoOpcional(texto: String): Double? {
    if (texto.isBlank()) return null
    val valor = leerMetros(texto, "distancia")
    if (valor.isNaN() || valor < 0.05 || valor > 500.0) {
        throw Aviso("La distancia tiene que estar entre 0,05 m y 500 m")
    }
    return valor
}

/** Valida los parámetros de una puerta respecto a su ambiente. */
internal fun validarPuertaEnAmbiente(a: Ambiente, lado: LadoPared, posicion: Double, ancho: Double): Pair<Double, Double> {
    val largo = a.largoPared(lado)
    if (ancho.isNaN() || ancho < 0.4 || ancho > min(5.0, largo)) {
        throw Aviso("El ancho de la puerta tiene que ser entre 0,4 m y ${metros(min(5.0, largo))}")
    }
    val maxPos = max(0.0, largo - ancho)
    if (posicion.isNaN() || posicion < 0.0 || posicion > maxPos + 0.001) {
        throw Aviso("La distancia desde la esquina tiene que estar entre 0 m y ${metros(maxPos)}")
    }
    return posicion.coerceIn(0.0, maxPos) to ancho
}

/** Indica si la obra tiene algún elemento de cableado, puerta o cota de altura cargado. */
fun Obra.tieneCableadoOCotas(): Boolean =
    tramos.isNotEmpty() ||
        puertas.isNotEmpty() ||
        puntos.any { it.alturaPiso != null } ||
        ambientes.any { it.alturaTecho != null }
