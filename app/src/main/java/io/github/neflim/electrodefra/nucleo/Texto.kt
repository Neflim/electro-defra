package io.github.neflim.electrodefra.nucleo

import java.text.Normalizer
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.math.min

// El resumen en texto, para mandarlo por WhatsApp o guardarlo, y utilidades para exportar el plano.

private val FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/**
 * Cómo encuadrar una obra (en metros) dentro de un rectángulo en pantalla o PDF (en puntos),
 * manteniendo proporciones 1:1 y dejando un margen interior para no cortar los puntos del borde.
 */
data class EncuadrePlano(
    val escala: Float,
    val origenX: Float,
    val origenY: Float,
) {
    fun x(metros: Double): Float = origenX + (metros * escala).toFloat()
    fun y(metros: Double): Float = origenY + (metros * escala).toFloat()
}

/** Calcula el encuadre del plano dentro del recuadro dado, o `null` si no hay nada dibujado. */
fun encuadrarPlano(
    obra: Obra,
    izquierda: Float,
    arriba: Float,
    ancho: Float,
    alto: Float,
    margen: Float = 18f,
): EncuadrePlano? {
    val xs = obra.ambientes.flatMap { listOf(it.x, it.x + it.ancho) } + obra.puntos.map { it.x }
    val ys = obra.ambientes.flatMap { listOf(it.y, it.y + it.alto) } + obra.puntos.map { it.y }
    val utilAncho = ancho - 2 * margen
    val utilAlto = alto - 2 * margen
    if (xs.isEmpty() || utilAncho <= 0f || utilAlto <= 0f) return null
    val minX = xs.min()
    val maxX = xs.max()
    val minY = ys.min()
    val maxY = ys.max()
    val bw = max(maxX - minX, 1.0)
    val bh = max(maxY - minY, 1.0)
    val escala = min(utilAncho / bw, utilAlto / bh).toFloat()
    val sobraX = utilAncho - (bw * escala).toFloat()
    val sobraY = utilAlto - (bh * escala).toFloat()
    return EncuadrePlano(
        escala = escala,
        origenX = izquierda + margen + sobraX / 2f - (minX * escala).toFloat(),
        origenY = arriba + margen + sobraY / 2f - (minY * escala).toFloat(),
    )
}

/** Una foto de un punto preparada para incluirse al final del PDF, ordenada por ambiente. */
data class FotoParaPdf(
    val punto: Punto,
    val ambiente: String,
    val archivo: String,
    val numero: Int,
    val totalDelPunto: Int,
)

/**
 * Lista todas las fotos de los puntos de la obra agrupadas en el orden de los ambientes
 * (y al final las de puntos fuera de todos los ambientes).
 */
fun Obra.fotosParaPdf(): List<FotoParaPdf> {
    val ordenAmbiente = ambientes.mapIndexed { idx, a -> a.id to idx }.toMap()
    val ordenados = puntos
        .filter { it.fotos.isNotEmpty() }
        .sortedBy { p -> ambienteEn(p.x, p.y)?.let { ordenAmbiente[it.id] } ?: Int.MAX_VALUE }
    return ordenados.flatMap { p ->
        val nombreAmbiente = ambienteEn(p.x, p.y)?.nombre ?: "Fuera de los ambientes"
        p.fotos.mapIndexed { i, archivo ->
            FotoParaPdf(p, nombreAmbiente, archivo, i + 1, p.fotos.size)
        }
    }
}

private fun slugNombreObra(obra: Obra): String {
    val sinAcentos = Normalizer.normalize(obra.nombre.trim(), Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    return sinAcentos.lowercase()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .take(50)
}

/** Nombre de archivo seguro para compartir el PDF del plano: «Casa de Pérez» → «plano-casa-de-perez.pdf». */
fun nombreArchivoPdf(obra: Obra): String {
    val limpio = slugNombreObra(obra)
    return if (limpio.isEmpty()) "plano-obra.pdf" else "plano-$limpio.pdf"
}

/** Nombre de archivo seguro para el PDF de presupuesto: «Casa de Pérez» → «presupuesto-casa-de-perez.pdf». */
fun nombreArchivoPresupuestoPdf(obra: Obra): String {
    val limpio = slugNombreObra(obra)
    return if (limpio.isEmpty()) "presupuesto-obra.pdf" else "presupuesto-$limpio.pdf"
}

/** `3 Tomas · 2 Luces`, en el orden de los tipos. */
fun detalle(porTipo: Map<Long, Int>, tipos: List<TipoPunto>): String =
    tipos.mapNotNull { t ->
        val n = porTipo[t.id] ?: 0
        if (n == 0) null else "$n ${plural(t.nombre, n)}"
    }.joinToString(" · ").ifEmpty { "Sin puntos" }

/** Plural sencillo en castellano: Toma → Tomas, Luz → Luces, Térmica → Térmicas. */
fun plural(nombre: String, cantidad: Int): String {
    if (cantidad == 1) return nombre
    val palabras = nombre.split(' ')
    val primera = palabras.first()
    val enPlural = when {
        primera.endsWith("z") -> primera.dropLast(1) + "ces"
        primera.last().lowercaseChar() in "aeiouáéó" -> primera + "s"
        else -> primera + "es"
    }
    // «Toma especial» → «Tomas especiales».
    val resto = palabras.drop(1).map { p ->
        when {
            p.isEmpty() -> p
            p.last().lowercaseChar() in "aeiou" -> p + "s"
            p.endsWith("z") -> p.dropLast(1) + "ces"
            else -> p + "es"
        }
    }
    return (listOf(enPlural) + resto).joinToString(" ")
}

fun Obra.textoResumen(tipos: List<TipoPunto>): String = buildString {
    appendLine("⚡ $nombre")
    if (direccion.isNotBlank()) appendLine(direccion)
    val datosCliente = listOf(cliente, telefono).filter { it.isNotBlank() }.joinToString(" · ")
    if (datosCliente.isNotEmpty()) appendLine("Cliente: $datosCliente")
    appendLine("Estado: ${estado.etiqueta} · Relevado el ${creada.format(FECHA)}")
    appendLine()
    appendLine("CIRCUITOS")
    val estados = estados(tipos)
    if (estados.isEmpty()) appendLine("Sin circuitos cargados")
    for (e in estados) {
        val marca = when {
            e.pasado -> "❌"
            e.lleno -> "⚠️"
            else -> "✅"
        }
        val ficha = buildList {
            e.circuito.tipo?.let { add(it.etiqueta) }
            e.circuito.amperaje?.let { add("${it} A") }
        }.joinToString(" · ")
        val sufijo = if (ficha.isEmpty()) "" else " ($ficha)"
        appendLine("$marca ${e.circuito.nombre}$sufijo: ${e.bocas} de ${e.circuito.limite} bocas")
        if (e.ambientes.isNotEmpty()) appendLine("   ${e.ambientes.joinToString(", ")}")
        appendLine("   ${detalle(e.porTipo, tipos)}")
    }
    val sueltos = sinCircuito(tipos)
    if (sueltos.isNotEmpty()) {
        appendLine("⚠️ ${sueltos.size} ${if (sueltos.size == 1) "boca" else "bocas"} sin circuito")
    }
    val avisos = avisosActivos(tipos)
    if (avisos.isNotEmpty()) {
        appendLine()
        appendLine("AVISOS")
        for (a in avisos) {
            appendLine("⚠️ ${a.titulo}")
        }
    }
    appendLine()
    appendLine("AMBIENTES")
    for (r in resumenPorAmbiente()) {
        val a = r.ambiente
        val titulo = if (a == null) "Fuera de los ambientes" else "${a.nombre} (${metros(a.ancho)} × ${metros(a.alto)})"
        appendLine("• $titulo: ${detalle(r.porTipo, tipos)}")
    }
    appendLine()
    append("TOTAL: ${detalle(totales(), tipos)}")
}
