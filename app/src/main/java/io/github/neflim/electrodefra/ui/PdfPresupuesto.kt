package io.github.neflim.electrodefra.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import io.github.neflim.electrodefra.nucleo.CalculoPresupuesto
import io.github.neflim.electrodefra.nucleo.Obra
import io.github.neflim.electrodefra.nucleo.Precios
import io.github.neflim.electrodefra.nucleo.RenglonPresupuesto
import io.github.neflim.electrodefra.nucleo.TipoPunto
import io.github.neflim.electrodefra.nucleo.calcularPresupuesto
import io.github.neflim.electrodefra.nucleo.formatearFecha
import io.github.neflim.electrodefra.nucleo.formatoDias
import io.github.neflim.electrodefra.nucleo.nombreArchivoPresupuestoPdf
import io.github.neflim.electrodefra.nucleo.pesos
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

// Genera el PDF A4 de presupuesto (aparte del plano) con datos del cliente, materiales, mano de obra y total.

private const val PAGINA_ANCHO = 595
private const val PAGINA_ALTO = 842
private const val MARGEN = 36f
private const val ANCHO_UTIL = PAGINA_ANCHO - 2 * MARGEN
private const val LIMITE_INFERIOR = PAGINA_ALTO - MARGEN - 18f

private const val COLOR_TEXTO = 0xFF141414.toInt()
private const val COLOR_GRIS = 0xFF555555.toInt()
private const val COLOR_BORDE = 0xFFD0D7DE.toInt()
private const val COLOR_ACENTO = 0xFF0284C7.toInt()
private const val COLOR_ACENTO_SUAVE = 0xFFEFF6FF.toInt()
private const val COLOR_SUPERFICIE = 0xFFF8FAFC.toInt()
private const val COLOR_CABECERA_TABLA = 0xFFF1F5F9.toInt()
private const val COLOR_AMBAR = 0xFFB45309.toInt()

/** Crea el PDF de presupuesto en caché y devuelve el archivo listo para compartir por WhatsApp u otra app. */
fun exportarPresupuestoPdf(
    contexto: Context,
    obra: Obra,
    tipos: List<TipoPunto>,
    precios: Precios,
    hoy: LocalDate = LocalDate.now(),
): File {
    val carpeta = File(contexto.cacheDir, "exportados").apply { mkdirs() }
    carpeta.listFiles()?.forEach { it.delete() }
    val archivo = File(carpeta, nombreArchivoPresupuestoPdf(obra))

    val calculo = obra.calcularPresupuesto(tipos, precios)
    val doc = PdfDocument()
    try {
        EscritorPdfPresupuesto(doc, obra, calculo, hoy).generar()
        FileOutputStream(archivo).use { doc.writeTo(it) }
    } finally {
        doc.close()
    }
    return archivo
}

private class EscritorPdfPresupuesto(
    private val doc: PdfDocument,
    private val obra: Obra,
    private val calc: CalculoPresupuesto,
    private val hoy: LocalDate,
) {
    private var numeroPagina = 0
    private var pagina: PdfDocument.Page? = null
    private var canvas: Canvas? = null
    private var y = MARGEN

    private val pEtiquetaAcento = paintTexto(9.5f, COLOR_ACENTO, negrita = true)
    private val pTitulo = paintTexto(18f, COLOR_TEXTO, negrita = true)
    private val pSubtitulo = paintTexto(9.5f, COLOR_GRIS)
    private val pDerechaGris = paintTexto(9f, COLOR_GRIS).apply { textAlign = Paint.Align.RIGHT }
    private val pMarcaApp = paintTexto(9.5f, COLOR_TEXTO, negrita = true).apply { textAlign = Paint.Align.RIGHT }
    private val pSeccion = paintTexto(10.5f, COLOR_TEXTO, negrita = true)
    private val pTablaCab = paintTexto(8.5f, COLOR_GRIS, negrita = true)
    private val pTablaCabDer = paintTexto(8.5f, COLOR_GRIS, negrita = true).apply { textAlign = Paint.Align.RIGHT }
    private val pCuerpo = paintTexto(9.5f, COLOR_TEXTO)
    private val pCuerpoDer = paintTexto(9.5f, COLOR_TEXTO).apply { textAlign = Paint.Align.RIGHT }
    private val pCuerpoNegrita = paintTexto(9.5f, COLOR_TEXTO, negrita = true)
    private val pCuerpoNegritaDer = paintTexto(9.5f, COLOR_TEXTO, negrita = true).apply { textAlign = Paint.Align.RIGHT }
    private val pChico = paintTexto(8.5f, COLOR_GRIS)
    private val pPie = paintTexto(8f, COLOR_GRIS)
    private val pPieDer = paintTexto(8f, COLOR_GRIS).apply { textAlign = Paint.Align.RIGHT }
    private val pTotalEtiqueta = paintTexto(12f, COLOR_TEXTO, negrita = true)
    private val pTotalMonto = paintTexto(16f, COLOR_ACENTO, negrita = true).apply { textAlign = Paint.Align.RIGHT }

    private val pLinea = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_BORDE
        strokeWidth = 0.7f
        style = Paint.Style.STROKE
    }
    private val pLineaAcento = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_ACENTO
        strokeWidth = 1.8f
        style = Paint.Style.STROKE
    }
    private val pRelleno = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pTrazo = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    // Columnas de la tabla de materiales (suman ANCHO_UTIL = 523 pt).
    private val xMatIzq = MARGEN + 8f
    private val anchoMat = 250f
    private val xCantDer = MARGEN + 332f
    private val xUnitDer = MARGEN + 422f
    private val xSubDer = MARGEN + ANCHO_UTIL - 8f

    fun generar() {
        nuevaPagina(completa = true)
        dibujarDatosCliente()
        dibujarTablaMateriales()
        dibujarManoDeObra()
        dibujarResumenTotal()
        dibujarNotas()
        cerrarPagina()
    }

    private fun nuevaPagina(completa: Boolean) {
        cerrarPagina()
        numeroPagina++
        val info = PdfDocument.PageInfo.Builder(PAGINA_ANCHO, PAGINA_ALTO, numeroPagina).create()
        val p = doc.startPage(info)
        pagina = p
        val c = p.canvas
        canvas = c
        c.drawColor(AColor.WHITE)
        y = MARGEN

        if (completa) {
            c.drawText("PRESUPUESTO", MARGEN, y + 10f, pEtiquetaAcento)
            c.drawText("Electro Defra", PAGINA_ANCHO - MARGEN, y + 10f, pMarcaApp)
            y += 18f
            c.drawText(truncar(obra.nombre, pTitulo, ANCHO_UTIL - 150f), MARGEN, y + 14f, pTitulo)
            c.drawText("Fecha: ${formatearFecha(hoy)}", PAGINA_ANCHO - MARGEN, y + 8f, pDerechaGris)
            if (calc.validoHasta != null) {
                c.drawText("Válido hasta: ${formatearFecha(calc.validoHasta)}", PAGINA_ANCHO - MARGEN, y + 21f, pDerechaGris)
            }
            y += 28f
            c.drawLine(MARGEN, y, PAGINA_ANCHO - MARGEN, y, pLineaAcento)
            y += 14f
        } else {
            c.drawText(truncar("Presupuesto — ${obra.nombre} (cont.)", pSubtitulo, ANCHO_UTIL - 60f), MARGEN, y + 8f, pSubtitulo)
            c.drawText("Pág. $numeroPagina", PAGINA_ANCHO - MARGEN, y + 8f, pDerechaGris)
            y += 14f
            c.drawLine(MARGEN, y, PAGINA_ANCHO - MARGEN, y, pLinea)
            y += 12f
        }
    }

    private fun cerrarPagina() {
        val p = pagina ?: return
        val c = canvas!!
        val yPie = PAGINA_ALTO - MARGEN + 4f
        c.drawLine(MARGEN, yPie - 11f, PAGINA_ANCHO - MARGEN, yPie - 11f, pLinea)
        c.drawText("Electro Defra · Valores expresados en pesos ($)", MARGEN, yPie, pPie)
        c.drawText("Pág. $numeroPagina", PAGINA_ANCHO - MARGEN, yPie, pPieDer)
        doc.finishPage(p)
        pagina = null
        canvas = null
    }

    private fun asegurarEspacio(alturaNecesaria: Float, alCambiarPagina: (() -> Unit)? = null) {
        if (y + alturaNecesaria > LIMITE_INFERIOR) {
            nuevaPagina(completa = false)
            alCambiarPagina?.invoke()
        }
    }

    private fun dibujarDatosCliente() {
        val tieneCliente = obra.cliente.isNotBlank() || obra.telefono.isNotBlank()
        val tieneDireccion = obra.direccion.isNotBlank()
        if (!tieneCliente && !tieneDireccion) return

        val lineas = (if (tieneCliente) 1 else 0) + (if (tieneDireccion) 1 else 0)
        val altoCaja = 26f + lineas * 15f + 6f
        asegurarEspacio(altoCaja + 10f)

        val c = canvas!!
        val rect = RectF(MARGEN, y, MARGEN + ANCHO_UTIL, y + altoCaja)
        pRelleno.color = COLOR_SUPERFICIE
        c.drawRoundRect(rect, 6f, 6f, pRelleno)
        pTrazo.color = COLOR_BORDE
        pTrazo.strokeWidth = 0.8f
        c.drawRoundRect(rect, 6f, 6f, pTrazo)

        var ly = rect.top + 16f
        c.drawText("DATOS DEL CLIENTE", rect.left + 12f, ly, pTablaCab)
        ly += 15f
        if (tieneCliente) {
            val textoCliente = if (obra.cliente.isNotBlank()) "Cliente: ${obra.cliente}" else "Teléfono: ${obra.telefono}"
            c.drawText(truncar(textoCliente, pCuerpoNegrita, 320f), rect.left + 12f, ly, pCuerpoNegrita)
            if (obra.cliente.isNotBlank() && obra.telefono.isNotBlank()) {
                c.drawText(truncar("Tel.: ${obra.telefono}", pCuerpoDer, 175f), rect.right - 12f, ly, pCuerpoDer)
            }
            ly += 15f
        }
        if (tieneDireccion) {
            c.drawText(truncar("Dirección: ${obra.direccion}", pCuerpo, ANCHO_UTIL - 24f), rect.left + 12f, ly, pCuerpo)
        }
        y += altoCaja + 14f
    }

    private fun dibujarTablaMateriales() {
        asegurarEspacio(56f)
        canvas!!.drawText("LISTA DE MATERIALES", MARGEN, y + 9f, pSeccion)
        y += 16f

        if (calc.materiales.isEmpty()) {
            canvas!!.drawText("Sin materiales cargados en esta obra.", MARGEN, y + 10f, pChico)
            y += 22f
            return
        }

        dibujarCabeceraTablaMateriales()
        calc.materiales.forEachIndexed { indice, r ->
            asegurarEspacio(20f) { dibujarCabeceraTablaMateriales() }
            dibujarFilaMaterial(r, sombreada = indice % 2 == 1)
        }

        // Fila de subtotal de materiales.
        asegurarEspacio(28f)
        val c = canvas!!
        val rectSub = RectF(MARGEN, y, MARGEN + ANCHO_UTIL, y + 24f)
        pRelleno.color = COLOR_CABECERA_TABLA
        c.drawRect(rectSub, pRelleno)
        c.drawLine(MARGEN, y, MARGEN + ANCHO_UTIL, y, pLinea)
        c.drawLine(MARGEN, y + 24f, MARGEN + ANCHO_UTIL, y + 24f, pLinea)
        c.drawText("Subtotal materiales", xMatIzq, y + 15.5f, pCuerpoNegrita)
        c.drawText(pesos(calc.totalMateriales), xSubDer, y + 15.5f, pCuerpoNegritaDer)
        y += 36f
    }

    private fun dibujarCabeceraTablaMateriales() {
        val c = canvas!!
        val rect = RectF(MARGEN, y, MARGEN + ANCHO_UTIL, y + 20f)
        pRelleno.color = COLOR_CABECERA_TABLA
        c.drawRect(rect, pRelleno)
        c.drawLine(MARGEN, y, MARGEN + ANCHO_UTIL, y, pLinea)
        c.drawLine(MARGEN, y + 20f, MARGEN + ANCHO_UTIL, y + 20f, pLinea)
        val baseY = y + 13.5f
        c.drawText("Material", xMatIzq, baseY, pTablaCab)
        c.drawText("Cant.", xCantDer, baseY, pTablaCabDer)
        c.drawText("Unitario", xUnitDer, baseY, pTablaCabDer)
        c.drawText("Subtotal", xSubDer, baseY, pTablaCabDer)
        y += 20f
    }

    private fun dibujarFilaMaterial(r: RenglonPresupuesto, sombreada: Boolean) {
        val c = canvas!!
        val alto = 19f
        if (sombreada) {
            pRelleno.color = COLOR_SUPERFICIE
            c.drawRect(MARGEN, y, MARGEN + ANCHO_UTIL, y + alto, pRelleno)
        }
        val baseY = y + 13f
        c.drawText(truncar(r.material, pCuerpo, anchoMat), xMatIzq, baseY, pCuerpo)
        c.drawText("${r.cantidad} ${r.unidad}", xCantDer, baseY, pCuerpoDer)
        if (r.precioUnitario > 0L) {
            c.drawText(pesos(r.precioUnitario), xUnitDer, baseY, pCuerpoDer)
            c.drawText(pesos(r.subtotal), xSubDer, baseY, pCuerpoDer)
        } else {
            c.drawText("—", xUnitDer, baseY, pDerechaGris)
            c.drawText("—", xSubDer, baseY, pDerechaGris)
        }
        c.drawLine(MARGEN, y + alto, MARGEN + ANCHO_UTIL, y + alto, pLinea)
        y += alto
    }

    private fun dibujarManoDeObra() {
        val altoBloque = 42f
        asegurarEspacio(altoBloque + 26f)
        val c = canvas!!
        c.drawText("MANO DE OBRA", MARGEN, y + 9f, pSeccion)
        y += 16f

        val rect = RectF(MARGEN, y, MARGEN + ANCHO_UTIL, y + altoBloque)
        pRelleno.color = COLOR_SUPERFICIE
        c.drawRoundRect(rect, 6f, 6f, pRelleno)
        pTrazo.color = COLOR_BORDE
        pTrazo.strokeWidth = 0.8f
        c.drawRoundRect(rect, 6f, 6f, pTrazo)

        val detalleMano = "${formatoDias(calc.diasTrabajo)} × ${pesos(calc.precioDia)} / día"
        c.drawText("Jornadas estimadas de trabajo", rect.left + 12f, rect.top + 17f, pCuerpoNegrita)
        c.drawText(detalleMano, rect.left + 12f, rect.top + 31f, pChico)
        c.drawText(pesos(calc.totalManoDeObra), rect.right - 12f, rect.top + 25f, pCuerpoNegritaDer)
        y += altoBloque + 16f
    }

    private fun dibujarResumenTotal() {
        val filasDetalle = if (calc.ajustePorcentaje != 0) 4 else 2
        val altoDetalle = filasDetalle * 17f + 16f
        val altoTotal = 40f
        asegurarEspacio(altoDetalle + altoTotal + 16f)

        val c = canvas!!
        val xIzq = MARGEN + 180f
        val xDer = MARGEN + ANCHO_UTIL

        // Desglose alineado a la derecha.
        val rectDet = RectF(xIzq, y, xDer, y + altoDetalle)
        pRelleno.color = COLOR_SUPERFICIE
        c.drawRoundRect(rectDet, 6f, 6f, pRelleno)
        pTrazo.color = COLOR_BORDE
        pTrazo.strokeWidth = 0.8f
        c.drawRoundRect(rectDet, 6f, 6f, pTrazo)

        var dy = rectDet.top + 18f
        c.drawText("Materiales", rectDet.left + 12f, dy, pCuerpo)
        c.drawText(pesos(calc.totalMateriales), rectDet.right - 12f, dy, pCuerpoDer)
        dy += 17f
        c.drawText("Mano de obra", rectDet.left + 12f, dy, pCuerpo)
        c.drawText(pesos(calc.totalManoDeObra), rectDet.right - 12f, dy, pCuerpoDer)
        if (calc.ajustePorcentaje != 0) {
            dy += 17f
            c.drawText("Subtotal", rectDet.left + 12f, dy, pChico)
            c.drawText(pesos(calc.subtotal), rectDet.right - 12f, dy, pDerechaGris)
            dy += 17f
            val signo = if (calc.ajustePorcentaje > 0) "+" else ""
            c.drawText("Ajuste ($signo${calc.ajustePorcentaje}%)", rectDet.left + 12f, dy, pCuerpo)
            c.drawText(pesos(calc.montoAjuste), rectDet.right - 12f, dy, pCuerpoDer)
        }
        y += altoDetalle + 8f

        // Recuadro destacado con el total general.
        val rectTotal = RectF(xIzq, y, xDer, y + altoTotal)
        pRelleno.color = COLOR_ACENTO_SUAVE
        c.drawRoundRect(rectTotal, 6f, 6f, pRelleno)
        pTrazo.color = COLOR_ACENTO
        pTrazo.strokeWidth = 1.4f
        c.drawRoundRect(rectTotal, 6f, 6f, pTrazo)

        c.drawText("TOTAL", rectTotal.left + 12f, rectTotal.top + 25f, pTotalEtiqueta)
        c.drawText(pesos(calc.totalGeneral), rectTotal.right - 12f, rectTotal.top + 26f, pTotalMonto)
        y += altoTotal + 16f
    }

    private fun dibujarNotas() {
        val notas = buildList {
            if (calc.validoHasta != null) {
                add("Presupuesto válido hasta el ${formatearFecha(calc.validoHasta)}." to COLOR_GRIS)
            }
            if (calc.sinPrecio > 0) {
                val palabra = if (calc.sinPrecio == 1) "material" else "materiales"
                add("Nota: hay ${calc.sinPrecio} $palabra sin precio unitario cargado (marcados con —)." to COLOR_AMBAR)
            }
            if (calc.precioDia == 0L && calc.diasTrabajo > 0.0) {
                add("Nota: el valor diario de mano de obra está en $ 0." to COLOR_AMBAR)
            }
        }
        if (notas.isEmpty()) return
        asegurarEspacio(notas.size * 15f + 6f)
        val c = canvas!!
        for ((texto, colorNota) in notas) {
            val pNota = paintTexto(8.5f, colorNota)
            c.drawText(truncar(texto, pNota, ANCHO_UTIL), MARGEN, y + 9f, pNota)
            y += 14f
        }
    }
}

private fun paintTexto(tamano: Float, color: Int, negrita: Boolean = false): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textSize = tamano
    this.color = color
    typeface = if (negrita) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else Typeface.SANS_SERIF
}

private fun truncar(texto: String, paint: Paint, anchoMaximo: Float): String {
    if (anchoMaximo <= 0f || paint.measureText(texto) <= anchoMaximo) return texto
    val sufijo = "…"
    val limite = anchoMaximo - paint.measureText(sufijo)
    if (limite <= 0f) return ""
    val cantidad = paint.breakText(texto, true, limite, null)
    return texto.take(cantidad).trimEnd() + sufijo
}
