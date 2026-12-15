package io.github.neflim.electrodefra.nucleo

// Materiales asociados a cada tipo de punto (ejemplos editables en Ajustes).

/** Un material y su cantidad por cada punto de ese tipo (ej. `1 Caja rectangular`). */
data class Insumo(val material: String, val cantidad: Int = 1)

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
