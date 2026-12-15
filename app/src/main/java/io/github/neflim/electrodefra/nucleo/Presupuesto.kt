package io.github.neflim.electrodefra.nucleo

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import kotlin.math.abs
import kotlin.math.roundToLong

// Precios editables en Ajustes y cálculo de presupuesto de una obra, siempre en pesos enteros (sin centavos).

private val FECHA_PRESUPUESTO = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** Precios de referencia en pesos enteros, editables en Ajustes. */
data class Precios(
    /** Valor de un día de mano de obra, en pesos. */
    val diaTrabajo: Long = 0L,
    /** Precio unitario por material (clave normalizada → pesos por unidad o por metro). */
    val materiales: Map<String, Long> = emptyMap(),
) {
    fun precioDe(nombreMaterial: String): Long = materiales[claveMaterial(nombreMaterial)] ?: 0L
}

/** Parámetros de presupuesto propios de cada obra. */
data class DatosPresupuesto(
    /** Cantidad estimada de días de trabajo (admite medios días, ej. `2.5`). */
    val diasTrabajo: Double = 1.0,
    /** Porcentaje de ajuste sobre el subtotal (positivo suma, negativo descuenta). */
    val ajustePorcentaje: Int = 0,
    /** Fecha hasta la que es válido el presupuesto, o `null` si no se definió. */
    val validoHasta: LocalDate? = null,
)

/** Un renglón valorizado de material dentro del presupuesto. */
data class RenglonPresupuesto(
    val material: String,
    val cantidad: Int,
    val unidad: String,
    val precioUnitario: Long,
    val subtotal: Long,
)

/** Resultado del cálculo de presupuesto de una obra, todo redondeado a pesos enteros. */
data class CalculoPresupuesto(
    val materiales: List<RenglonPresupuesto>,
    val totalMateriales: Long,
    val diasTrabajo: Double,
    val precioDia: Long,
    val totalManoDeObra: Long,
    val subtotal: Long,
    val ajustePorcentaje: Int,
    val montoAjuste: Long,
    val totalGeneral: Long,
    val validoHasta: LocalDate?,
    /** Cuántos renglones de materiales todavía tienen precio en $ 0. */
    val sinPrecio: Int,
)

/** Calcula el presupuesto completo de la obra en pesos enteros sin centavos. */
fun Obra.calcularPresupuesto(
    tipos: List<TipoPunto>,
    precios: Precios,
    materialesCalculados: List<RenglonMaterial> = materialesDeObra(tipos),
): CalculoPresupuesto {
    val renglones = materialesCalculados.map { r ->
        val unitario = precios.precioDe(r.material)
        RenglonPresupuesto(
            material = r.material,
            cantidad = r.cantidad,
            unidad = r.unidad,
            precioUnitario = unitario,
            subtotal = r.cantidad.toLong() * unitario,
        )
    }
    val totalMateriales = renglones.sumOf { it.subtotal }
    val totalMano = (presupuesto.diasTrabajo * precios.diaTrabajo).roundToLong()
    val subtotal = totalMateriales + totalMano
    val montoAjuste = (subtotal * presupuesto.ajustePorcentaje / 100.0).roundToLong()
    val totalGeneral = (subtotal + montoAjuste).coerceAtLeast(0L)
    return CalculoPresupuesto(
        materiales = renglones,
        totalMateriales = totalMateriales,
        diasTrabajo = presupuesto.diasTrabajo,
        precioDia = precios.diaTrabajo,
        totalManoDeObra = totalMano,
        subtotal = subtotal,
        ajustePorcentaje = presupuesto.ajustePorcentaje,
        montoAjuste = montoAjuste,
        totalGeneral = totalGeneral,
        validoHasta = presupuesto.validoHasta,
        sinPrecio = renglones.count { it.precioUnitario == 0L },
    )
}

/**
 * Catálogo unificado de materiales conocidos (insumos de todos los tipos, materiales usados en obras,
 * protecciones y cables base) para que en Ajustes se puedan cargar sus precios con facilidad.
 * Devuelve pares `(nombreVisible, unidad)`.
 */
fun Libro.catalogoMateriales(): List<Pair<String, String>> {
    val vistos = LinkedHashMap<String, Pair<String, String>>()
    fun agregar(nombre: String, unidad: String) {
        val clave = claveMaterial(nombre)
        if (clave.isNotEmpty() && clave !in vistos) {
            vistos[clave] = nombre.trim() to unidad
        }
    }
    for (t in tipos) {
        for (m in t.materiales) agregar(m.material, "u.")
    }
    for (o in obras) {
        for (r in o.materialesDeObra(tipos)) agregar(r.material, r.unidad)
    }
    // Referencias base de tablero y tendido para poder ponerles precio antes de cargar una obra.
    listOf(
        "Térmica bipolar 10A" to "u.",
        "Térmica bipolar 16A" to "u.",
        "Térmica bipolar 20A" to "u.",
        "Térmica bipolar 25A" to "u.",
        "Disyuntor diferencial 40A" to "u.",
        "Caño corrugado" to "m",
        "Cable unipolar 1,5 mm²" to "m",
        "Cable unipolar 2,5 mm²" to "m",
        "Cable unipolar 4 mm²" to "m",
    ).forEach { (nombre, unidad) -> agregar(nombre, unidad) }
    for (clave in precios.materiales.keys) {
        if (clave !in vistos) {
            vistos[clave] = clave.replaceFirstChar { it.uppercase() } to "u."
        }
    }
    return vistos.values.toList()
}

/** Formatea un monto en pesos argentinos sin centavos: `125000` → `$ 125.000`, `-5000` → `- $ 5.000`. */
fun pesos(monto: Long): String {
    val negativo = monto < 0
    val digitos = abs(monto).toString()
    val conPuntos = buildString {
        for (i in digitos.indices) {
            if (i > 0 && (digitos.length - i) % 3 == 0) append('.')
            append(digitos[i])
        }
    }
    return if (negativo) "- $ $conPuntos" else "$ $conPuntos"
}

/** `2.0` → `2 días`; `1.0` → `1 día`; `2.5` → `2,5 días`. */
fun formatoDias(dias: Double): String {
    val decimas = (dias * 10).roundToLong()
    val enteros = decimas / 10
    val resto = abs(decimas % 10)
    val num = if (resto == 0L) enteros.toString() else "$enteros,$resto"
    val palabra = if (decimas == 10L) "día" else "días"
    return "$num $palabra"
}

/** Lee un precio escrito a mano en pesos enteros (`45000`, `45.000`, `$ 45.000`). Vacío → `0`. */
fun leerPesos(texto: String, cual: String = "precio"): Long {
    val limpio = texto.trim().removePrefix("$").trim().replace(".", "").replace(" ", "")
    if (limpio.isEmpty()) return 0L
    val valor = limpio.toLongOrNull() ?: throw Aviso("Escribí el $cual en pesos enteros (por ejemplo 45000)")
    if (valor < 0L || valor > 100_000_000L) throw Aviso("El $cual tiene que ser un valor entre $ 0 y $ 100.000.000")
    return valor
}

/** Lee días de trabajo (`1`, `2,5`, `0`). */
fun leerDias(texto: String): Double {
    val limpio = texto.trim().replace(',', '.')
    if (limpio.isEmpty()) return 0.0
    val valor = limpio.toDoubleOrNull() ?: throw Aviso("Escribí los días de trabajo en números (por ejemplo 2 o 2,5)")
    if (valor.isNaN() || valor < 0.0 || valor > 365.0) throw Aviso("Los días de trabajo tienen que estar entre 0 y 365")
    return (valor * 10).roundToLong() / 10.0
}

/** Lee un porcentaje de ajuste entero (`""` → `0`, `10`, `-5`). */
fun leerAjustePorcentaje(texto: String): Int {
    val limpio = texto.trim().removeSuffix("%").trim().removePrefix("+")
    if (limpio.isEmpty()) return 0
    val valor = limpio.toIntOrNull() ?: throw Aviso("Escribí el ajuste como un porcentaje entero (por ejemplo 10 o -5)")
    if (valor !in -90..300) throw Aviso("El ajuste tiene que estar entre -90% y 300%")
    return valor
}

/** Lee una fecha `dd/MM/yyyy`, o `null` si está vacía. */
fun leerFechaOpcional(texto: String): LocalDate? {
    val limpio = texto.trim()
    if (limpio.isEmpty()) return null
    return try {
        LocalDate.parse(limpio, FECHA_PRESUPUESTO)
    } catch (_: DateTimeParseException) {
        throw Aviso("Escribí la fecha como dd/mm/aaaa (por ejemplo 31/12/2026)")
    }
}

fun formatearFecha(fecha: LocalDate?): String = fecha?.format(FECHA_PRESUPUESTO).orEmpty()

/** Indica si al cambiar el estado de una obra existente corresponde ofrecer generar el PDF de presupuesto. */
fun debeOfrecerPdfPresupuesto(estadoAnterior: EstadoObra?, estadoNuevo: EstadoObra): Boolean =
    estadoAnterior != null && estadoAnterior != EstadoObra.Presupuestada && estadoNuevo == EstadoObra.Presupuestada

/** Presupuesto en texto plano listo para mandar por WhatsApp. */
fun Obra.textoPresupuesto(tipos: List<TipoPunto>, precios: Precios, hoy: LocalDate = LocalDate.now()): String {
    val calc = calcularPresupuesto(tipos, precios)
    return buildString {
        appendLine("⚡ PRESUPUESTO — $nombre")
        val datosCliente = listOf(cliente, telefono).filter { it.isNotBlank() }.joinToString(" · ")
        if (datosCliente.isNotEmpty()) appendLine("Cliente: $datosCliente")
        if (direccion.isNotBlank()) appendLine(direccion)
        val fechas = buildList {
            add("Fecha: ${hoy.format(FECHA_PRESUPUESTO)}")
            calc.validoHasta?.let { add("Válido hasta: ${it.format(FECHA_PRESUPUESTO)}") }
        }.joinToString(" · ")
        appendLine(fechas)
        appendLine()
        appendLine("MATERIALES")
        if (calc.materiales.isEmpty()) {
            appendLine("Sin materiales cargados")
        } else {
            for (r in calc.materiales) {
                val precioParte = if (r.precioUnitario > 0L) " (${pesos(r.precioUnitario)} c/u) = ${pesos(r.subtotal)}" else ""
                appendLine("• ${r.material}: ${r.cantidad} ${r.unidad}$precioParte")
            }
            appendLine("Subtotal materiales: ${pesos(calc.totalMateriales)}")
        }
        appendLine()
        appendLine("MANO DE OBRA")
        appendLine("${formatoDias(calc.diasTrabajo)} × ${pesos(calc.precioDia)}/día = ${pesos(calc.totalManoDeObra)}")
        if (calc.ajustePorcentaje != 0) {
            val signo = if (calc.ajustePorcentaje > 0) "+" else ""
            appendLine("Ajuste ($signo${calc.ajustePorcentaje}%): ${pesos(calc.montoAjuste)}")
        }
        appendLine()
        append("TOTAL: ${pesos(calc.totalGeneral)}")
        if (calc.sinPrecio > 0) {
            appendLine()
            append("(Nota: hay ${calc.sinPrecio} ${if (calc.sinPrecio == 1) "material" else "materiales"} sin precio cargado)")
        }
    }
}
