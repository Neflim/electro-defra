package io.github.neflim.electrodefra.nucleo

import java.text.Normalizer
import kotlin.math.ceil

// Materiales asociados a cada tipo de punto y cálculo total de materiales de la obra.

/** Un material y su cantidad por cada punto de ese tipo (ej. `1 Caja rectangular`). */
data class Insumo(val material: String, val cantidad: Int = 1)

/** Un renglón en la lista total de materiales de una obra (unidades o metros). */
data class RenglonMaterial(
    val material: String,
    val cantidad: Int,
    val unidad: String = "u.",
)

/**
 * Ejemplos de materiales típicos en electricidad domiciliaria (Argentina) para arrancar.
 * Se pueden editar, agregar o quitar desde Ajustes → Tipos de punto.
 */
val MATERIALES_INICIALES: Map<Long, List<Insumo>> = mapOf(
    1L to listOf(
        Insumo("Caja para tablero", 1),
    ),
    2L to listOf(
        Insumo("Caja octogonal", 1),
        Insumo("Portalámpara", 1),
    ),
    3L to listOf(
        Insumo("Caja rectangular", 1),
        Insumo("Bastidor", 1),
        Insumo("Módulo toma 10A", 1),
        Insumo("Tapa", 1),
    ),
    4L to listOf(
        Insumo("Caja rectangular", 1),
        Insumo("Bastidor", 1),
        Insumo("Módulo punto", 1),
        Insumo("Tapa", 1),
    ),
    5L to listOf(
        Insumo("Caja rectangular", 1),
        Insumo("Bastidor", 1),
        Insumo("Módulo toma 20A", 1),
        Insumo("Tapa", 1),
    ),
)

fun materialesInicialesDe(tipoId: Long): List<Insumo> = MATERIALES_INICIALES[tipoId].orEmpty()

fun validarInsumos(lista: List<Insumo>): List<Insumo> = lista.map { insumo ->
    val nombre = insumo.material.trim()
    if (nombre.isEmpty()) throw Aviso("Escribí el nombre del material")
    if (insumo.cantidad !in 1..999) throw Aviso("La cantidad de «$nombre» tiene que ser entre 1 y 999")
    Insumo(nombre, insumo.cantidad)
}

/** Clave normalizada para unificar nombres iguales aunque difieran en mayúsculas o espacios. */
fun claveMaterial(nombre: String): String =
    Normalizer.normalize(nombre.trim(), Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .lowercase()
        .replace(Regex("\\s+"), " ")

/** Nombre del material de térmica según amperaje. */
fun nombreMaterialTermica(amperaje: Int?): String =
    if (amperaje != null) "Térmica bipolar ${amperaje}A" else "Térmica bipolar"

/** Nombre del material de disyuntor según amperaje. */
fun nombreMaterialDisyuntor(amperaje: Int?): String =
    if (amperaje != null) "Disyuntor diferencial ${amperaje}A" else "Disyuntor diferencial"

/** Nombre del cable unipolar según tipo de circuito. */
fun nombreMaterialCable(tipo: TipoCircuito?): String = when (tipo) {
    TipoCircuito.Luces -> "Cable unipolar 1,5 mm²"
    TipoCircuito.Especial -> "Cable unipolar 4 mm²"
    TipoCircuito.Tomas, null -> "Cable unipolar 2,5 mm²"
}

/**
 * Lista total de materiales de la obra:
 * 1) insumos de todos los puntos según su tipo,
 * 2) una térmica por cada circuito y cada disyuntor del tablero,
 * 3) caño corrugado y cable unipolar (3 conductores por metro) para los circuitos con largo cargado.
 */
fun Obra.materialesDeObra(tipos: List<TipoPunto>): List<RenglonMaterial> {
    val tiposPorId = tipos.associateBy { it.id }
    val acumulado = LinkedHashMap<Pair<String, String>, RenglonMaterial>()

    fun sumar(nombre: String, cantidad: Int, unidad: String = "u.") {
        if (cantidad <= 0) return
        val clave = claveMaterial(nombre) to unidad
        val previo = acumulado[clave]
        acumulado[clave] = if (previo == null) {
            RenglonMaterial(nombre.trim(), cantidad, unidad)
        } else {
            previo.copy(cantidad = previo.cantidad + cantidad)
        }
    }

    // 1. Materiales de todos los puntos dibujados.
    for (p in puntos) {
        val tipo = tiposPorId[p.tipo] ?: continue
        for (insumo in tipo.materiales) {
            sumar(insumo.material, insumo.cantidad, "u.")
        }
    }

    // 2. Térmicas (una por circuito) y disyuntores del tablero.
    for (c in circuitos) {
        sumar(nombreMaterialTermica(c.amperaje), 1, "u.")
    }
    for (d in disyuntores) {
        sumar(nombreMaterialDisyuntor(d.amperaje), 1, "u.")
    }

    // 3. Caño corrugado y cable (fase + neutro + tierra = 3 conductores por metro) si hay largo cargado.
    for (c in circuitos) {
        val largo = c.largoMetros ?: continue
        if (largo <= 0.0) continue
        sumar("Caño corrugado", ceil(largo).toInt(), "m")
        sumar(nombreMaterialCable(c.tipo), ceil(largo * 3.0).toInt(), "m")
    }

    return acumulado.values.toList()
}

/** Lista de materiales en texto plano para compartir por WhatsApp a la casa de electricidad. */
fun Obra.textoMateriales(tipos: List<TipoPunto>): String = buildString {
    appendLine("⚡ Lista de materiales — $nombre")
    if (direccion.isNotBlank()) appendLine(direccion)
    appendLine()
    val lista = materialesDeObra(tipos)
    if (lista.isEmpty()) {
        append("Sin materiales calculados.")
    } else {
        for (r in lista) {
            appendLine("• ${r.material}: ${r.cantidad} ${r.unidad}")
        }
        if (circuitos.any { (it.largoMetros ?: 0.0) > 0.0 }) {
            appendLine()
            append("Cable estimado en 3 conductores por metro (fase, neutro y tierra).")
        }
    }
}
