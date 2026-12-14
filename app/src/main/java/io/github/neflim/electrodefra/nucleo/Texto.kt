package io.github.neflim.electrodefra.nucleo

import java.time.format.DateTimeFormatter

// El resumen en texto, para mandarlo por WhatsApp o guardarlo.

private val FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy")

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
    appendLine("Relevado el ${creada.format(FECHA)}")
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
        appendLine("$marca ${e.circuito.nombre}: ${e.bocas} de ${e.circuito.limite} bocas")
        if (e.ambientes.isNotEmpty()) appendLine("   ${e.ambientes.joinToString(", ")}")
        appendLine("   ${detalle(e.porTipo, tipos)}")
    }
    val sueltos = sinCircuito(tipos)
    if (sueltos.isNotEmpty()) {
        appendLine("⚠️ ${sueltos.size} ${if (sueltos.size == 1) "boca" else "bocas"} sin circuito")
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
