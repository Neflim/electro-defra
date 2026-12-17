package io.github.neflim.electrodefra.nucleo

import kotlin.math.abs

// Enganche magnético de paredes: acerca los bordes al de otros ambientes al arrastrar.

/** Posición y tamaño resultantes tras acomodar un ambiente, más las líneas guía donde se enganchó. */
data class ResultadoEnganche(
    val x: Double,
    val y: Double,
    val ancho: Double,
    val alto: Double,
    /** Coordenada X donde se enganchó un borde vertical, o `null` si no enganchó en X. */
    val guiaX: Double? = null,
    /** Coordenada Y donde se enganchó un borde horizontal, o `null` si no enganchó en Y. */
    val guiaY: Double? = null,
)

/**
 * Acomoda un ambiente al moverlo: si alguno de sus bordes queda a menos de [tolerancia] metros
 * de un borde de otro ambiente, se pega a ese borde; si no, redondea de a 25 cm.
 * [ignorar] excluye los subambientes que se arrastran junto con este.
 */
fun Obra.engancharAlMover(
    id: Long,
    x: Double,
    y: Double,
    ancho: Double,
    alto: Double,
    tolerancia: Double,
    ignorar: Set<Long> = emptySet(),
): ResultadoEnganche {
    val otros = ambientes.filter { it.id != id && it.id !in ignorar }
    val bordesX = otros.flatMap { listOf(it.x, it.x + it.ancho) }
    val bordesY = otros.flatMap { listOf(it.y, it.y + it.alto) }

    val (nx, guiaX) = engancharEjeMover(x, ancho, bordesX, tolerancia)
    val (ny, guiaY) = engancharEjeMover(y, alto, bordesY, tolerancia)
    return ResultadoEnganche(nx, ny, ancho, alto, guiaX, guiaY)
}

/**
 * Acomoda un ambiente al cambiarle el tamaño desde una esquina.
 * [mueveIzq] indica si se mueve el borde izquierdo (si es `false`, se mueve el derecho).
 * [mueveArr] indica si se mueve el borde superior (si es `false`, se mueve el inferior).
 */
fun Obra.engancharAlRedimensionar(
    id: Long,
    izq: Double,
    arr: Double,
    der: Double,
    aba: Double,
    mueveIzq: Boolean,
    mueveArr: Boolean,
    tolerancia: Double,
): ResultadoEnganche {
    val otros = ambientes.filter { it.id != id }
    val bordesX = otros.flatMap { listOf(it.x, it.x + it.ancho) }
    val bordesY = otros.flatMap { listOf(it.y, it.y + it.alto) }

    val (nIzq, nDer, guiaX) = engancharEjeRedimensionar(izq, der, mueveIzq, bordesX, tolerancia)
    val (nArr, nAba, guiaY) = engancharEjeRedimensionar(arr, aba, mueveArr, bordesY, tolerancia)
    return ResultadoEnganche(nIzq, nArr, nDer - nIzq, nAba - nArr, guiaX, guiaY)
}

private fun engancharEjeMover(
    inicio: Double,
    tamano: Double,
    candidatos: List<Double>,
    tolerancia: Double,
): Pair<Double, Double?> {
    if (tolerancia <= 0.0 || candidatos.isEmpty()) return redondear(inicio) to null
    var mejorDist = Double.MAX_VALUE
    var mejorInicio = inicio
    var mejorGuia: Double? = null
    val fin = inicio + tamano
    for (b in candidatos) {
        val dInicio = abs(inicio - b)
        if (dInicio <= tolerancia && dInicio < mejorDist) {
            mejorDist = dInicio
            mejorInicio = b
            mejorGuia = b
        }
        val dFin = abs(fin - b)
        if (dFin <= tolerancia && dFin < mejorDist) {
            mejorDist = dFin
            mejorInicio = b - tamano
            mejorGuia = b
        }
    }
    return if (mejorGuia != null) mejorInicio to mejorGuia else redondear(inicio) to null
}

/** Posición resultante al enganchar un quiebre de cable a paredes o alineación a 90° con sus vecinos. */
data class ResultadoEnganchePunto(
    val x: Double,
    val y: Double,
    val guiaX: Double? = null,
    val guiaY: Double? = null,
)

/**
 * Engancha un vértice/quiebre de cable a las paredes de cualquier ambiente o a las coordenadas
 * X/Y de sus vértices [vecinos] (para mantener tramos rectos a 90°). Si no engancha, redondea a 5 cm.
 */
fun Obra.engancharQuiebre(
    x: Double,
    y: Double,
    vecinos: List<Vertice>,
    tolerancia: Double,
): ResultadoEnganchePunto {
    val candidatosX = ArrayList<Double>(ambientes.size * 2 + vecinos.size)
    val candidatosY = ArrayList<Double>(ambientes.size * 2 + vecinos.size)
    for (a in ambientes) {
        candidatosX.add(a.x)
        candidatosX.add(a.x + a.ancho)
        candidatosY.add(a.y)
        candidatosY.add(a.y + a.alto)
    }
    for (v in vecinos) {
        candidatosX.add(v.x)
        candidatosY.add(v.y)
    }
    val (nx, guiaX) = engancharCoordenada(x, candidatosX, tolerancia)
    val (ny, guiaY) = engancharCoordenada(y, candidatosY, tolerancia)
    return ResultadoEnganchePunto(nx, ny, guiaX, guiaY)
}

private fun engancharCoordenada(valor: Double, candidatos: List<Double>, tolerancia: Double): Pair<Double, Double?> {
    if (tolerancia > 0.0) {
        var mejorDist = Double.MAX_VALUE
        var mejor: Double? = null
        for (c in candidatos) {
            val d = abs(valor - c)
            if (d <= tolerancia && d < mejorDist) {
                mejorDist = d
                mejor = c
            }
        }
        if (mejor != null) return mejor to mejor
    }
    return redondear(valor, 0.05) to null
}

private fun engancharEjeRedimensionar(
    inicio: Double,
    fin: Double,
    mueveInicio: Boolean,
    candidatos: List<Double>,
    tolerancia: Double,
): Triple<Double, Double, Double?> {
    val fijo = if (mueveInicio) fin else inicio
    val movil = if (mueveInicio) inicio else fin

    if (tolerancia > 0.0 && candidatos.isNotEmpty()) {
        var mejorDist = Double.MAX_VALUE
        var mejorGuia: Double? = null
        for (b in candidatos) {
            val tamano = if (mueveInicio) fijo - b else b - fijo
            if (tamano < LADO_MINIMO || tamano > LADO_MAXIMO) continue
            val d = abs(movil - b)
            if (d <= tolerancia && d < mejorDist) {
                mejorDist = d
                mejorGuia = b
            }
        }
        if (mejorGuia != null) {
            return if (mueveInicio) Triple(mejorGuia, fijo, mejorGuia) else Triple(fijo, mejorGuia, mejorGuia)
        }
    }

    val tamano = redondear(fin - inicio).coerceIn(LADO_MINIMO, LADO_MAXIMO)
    return if (mueveInicio) Triple(fijo - tamano, fijo, null) else Triple(fijo, fijo + tamano, null)
}
