package io.github.neflim.electrodefra.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.Paint
import android.graphics.RectF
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

private const val LIMITE_INFERIOR = PDF_PAGINA_ALTO - PDF_MARGEN - 18f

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
    val archivo = prepararArchivoExportado(contexto, nombreArchivoPresupuestoPdf(obra))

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
    private var y = PDF_MARGEN

    private val pEtiquetaAcento = paintTextoPdf(9.5f, COLOR_ACENTO, negrita = true)
    private val pTitulo = paintTextoPdf(18f, COLOR_TEXTO, negrita = true)
    private val pSubtitulo = paintTextoPdf(9.5f, COLOR_GRIS)
    private val pDerechaGris = paintTextoPdf(9f, COLOR_GRIS).apply { textAlign = Paint.Align.RIGHT }
    private val pMarcaApp = paintTextoPdf(9.5f, COLOR_TEXTO, negrita = true).apply { textAlign = Paint.Align.RIGHT }
    private val pSeccion = paintTextoPdf(10.5f, COLOR_TEXTO, negrita = true)
    private val pTablaCab = paintTextoPdf(8.5f, COLOR_GRIS, negrita = true)
    private val pTablaCabDer = paintTextoPdf(8.5f, COLOR_GRIS, negrita = true).apply { textAlign = Paint.Align.RIGHT }
    private val pCuerpo = paintTextoPdf(9.5f, COLOR_TEXTO)
    private val pCuerpoDer = paintTextoPdf(9.5f, COLOR_TEXTO).apply { textAlign = Paint.Align.RIGHT }
    private val pCuerpoNegrita = paintTextoPdf(9.5f, COLOR_TEXTO, negrita = true)
    private val pCuerpoNegritaDer = paintTextoPdf(9.5f, COLOR_TEXTO, negrita = true).apply { textAlign = Paint.Align.RIGHT }
    private val pChico = paintTextoPdf(8.5f, COLOR_GRIS)
    private val pNotaAmbar = paintTextoPdf(8.5f, COLOR_AMBAR)
    private val pPie = paintTextoPdf(8f, COLOR_GRIS)
    private val pPieDer = paintTextoPdf(8f, COLOR_GRIS).apply { textAlign = Paint.Align.RIGHT }
    private val pTotalEtiqueta = paintTextoPdf(12f, COLOR_TEXTO, negrita = true)
    private val pTotalMonto = paintTextoPdf(16f, COLOR_ACENTO, negrita = true).apply { textAlign = Paint.Align.RIGHT }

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

    // Columnas de la tabla de materiales (suman PDF_ANCHO_UTIL = 523 pt).
    private val xMatIzq = PDF_MARGEN + 8f
    private val anchoMat = 250f
    private val xCantDer = PDF_MARGEN + 332f
    private val xUnitDer = PDF_MARGEN + 422f
    private val xSubDer = PDF_MARGEN + PDF_ANCHO_UTIL - 8f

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
        val info = PdfDocument.PageInfo.Builder(PDF_PAGINA_ANCHO, PDF_PAGINA_ALTO, numeroPagina).create()
        val p = doc.startPage(info)
        pagina = p
        val c = p.canvas
        canvas = c
        c.drawColor(AColor.WHITE)
        y = PDF_MARGEN

        if (completa) {
            c.drawText("PRESUPUESTO", PDF_MARGEN, y + 10f, pEtiquetaAcento)
            c.drawText("Electro Defra", PDF_PAGINA_ANCHO - PDF_MARGEN, y + 10f, pMarcaApp)
            y += 18f
            c.drawText(truncarTextoPdf(obra.nombre, pTitulo, PDF_ANCHO_UTIL - 150f), PDF_MARGEN, y + 14f, pTitulo)
            c.drawText("Fecha: ${formatearFecha(hoy)}", PDF_PAGINA_ANCHO - PDF_MARGEN, y + 8f, pDerechaGris)
            if (calc.validoHasta != null) {
                c.drawText("Válido hasta: ${formatearFecha(calc.validoHasta)}", PDF_PAGINA_ANCHO - PDF_MARGEN, y + 21f, pDerechaGris)
            }
            y += 28f
            c.drawLine(PDF_MARGEN, y, PDF_PAGINA_ANCHO - PDF_MARGEN, y, pLineaAcento)
            y += 14f
        } else {
            c.drawText(truncarTextoPdf("Presupuesto — ${obra.nombre} (cont.)", pSubtitulo, PDF_ANCHO_UTIL - 60f), PDF_MARGEN, y + 8f, pSubtitulo)
            c.drawText("Pág. $numeroPagina", PDF_PAGINA_ANCHO - PDF_MARGEN, y + 8f, pDerechaGris)
            y += 14f
            c.drawLine(PDF_MARGEN, y, PDF_PAGINA_ANCHO - PDF_MARGEN, y, pLinea)
            y += 12f
        }
    }

    private fun cerrarPagina() {
        val p = pagina ?: return
        val c = canvas!!
        val yPie = PDF_PAGINA_ALTO - PDF_MARGEN + 4f
        c.drawLine(PDF_MARGEN, yPie - 11f, PDF_PAGINA_ANCHO - PDF_MARGEN, yPie - 11f, pLinea)
        c.drawText("Electro Defra · Valores expresados en pesos ($)", PDF_MARGEN, yPie, pPie)
        c.drawText("Pág. $numeroPagina", PDF_PAGINA_ANCHO - PDF_MARGEN, yPie, pPieDer)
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
        val rect = RectF(PDF_MARGEN, y, PDF_MARGEN + PDF_ANCHO_UTIL, y + altoCaja)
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
            c.drawText(truncarTextoPdf(textoCliente, pCuerpoNegrita, 320f), rect.left + 12f, ly, pCuerpoNegrita)
            if (obra.cliente.isNotBlank() && obra.telefono.isNotBlank()) {
                c.drawText(truncarTextoPdf("Tel.: ${obra.telefono}", pCuerpoDer, 175f), rect.right - 12f, ly, pCuerpoDer)
            }
            ly += 15f
        }
        if (tieneDireccion) {
            c.drawText(truncarTextoPdf("Dirección: ${obra.direccion}", pCuerpo, PDF_ANCHO_UTIL - 24f), rect.left + 12f, ly, pCuerpo)
        }
        y += altoCaja + 14f
    }

    private fun dibujarTablaMateriales() {
        asegurarEspacio(56f)
        canvas!!.drawText("LISTA DE MATERIALES", PDF_MARGEN, y + 9f, pSeccion)
        y += 16f

        if (calc.materiales.isEmpty()) {
            canvas!!.drawText("Sin materiales cargados en esta obra.", PDF_MARGEN, y + 10f, pChico)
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
        val rectSub = RectF(PDF_MARGEN, y, PDF_MARGEN + PDF_ANCHO_UTIL, y + 24f)
        pRelleno.color = COLOR_CABECERA_TABLA
        c.drawRect(rectSub, pRelleno)
        c.drawLine(PDF_MARGEN, y, PDF_MARGEN + PDF_ANCHO_UTIL, y, pLinea)
        c.drawLine(PDF_MARGEN, y + 24f, PDF_MARGEN + PDF_ANCHO_UTIL, y + 24f, pLinea)
        c.drawText("Subtotal materiales", xMatIzq, y + 15.5f, pCuerpoNegrita)
        c.drawText(pesos(calc.totalMateriales), xSubDer, y + 15.5f, pCuerpoNegritaDer)
        y += 36f
    }

    private fun dibujarCabeceraTablaMateriales() {
        val c = canvas!!
        val rect = RectF(PDF_MARGEN, y, PDF_MARGEN + PDF_ANCHO_UTIL, y + 20f)
        pRelleno.color = COLOR_CABECERA_TABLA
        c.drawRect(rect, pRelleno)
        c.drawLine(PDF_MARGEN, y, PDF_MARGEN + PDF_ANCHO_UTIL, y, pLinea)
        c.drawLine(PDF_MARGEN, y + 20f, PDF_MARGEN + PDF_ANCHO_UTIL, y + 20f, pLinea)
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
            c.drawRect(PDF_MARGEN, y, PDF_MARGEN + PDF_ANCHO_UTIL, y + alto, pRelleno)
        }
        val baseY = y + 13f
        c.drawText(truncarTextoPdf(r.material, pCuerpo, anchoMat), xMatIzq, baseY, pCuerpo)
        c.drawText("${r.cantidad} ${r.unidad}", xCantDer, baseY, pCuerpoDer)
        if (r.precioUnitario > 0L) {
            c.drawText(pesos(r.precioUnitario), xUnitDer, baseY, pCuerpoDer)
            c.drawText(pesos(r.subtotal), xSubDer, baseY, pCuerpoDer)
        } else {
            c.drawText("—", xUnitDer, baseY, pDerechaGris)
            c.drawText("—", xSubDer, baseY, pDerechaGris)
        }
        c.drawLine(PDF_MARGEN, y + alto, PDF_MARGEN + PDF_ANCHO_UTIL, y + alto, pLinea)
        y += alto
    }

    private fun dibujarManoDeObra() {
        val altoBloque = 42f
        asegurarEspacio(altoBloque + 26f)
        val c = canvas!!
        c.drawText("MANO DE OBRA", PDF_MARGEN, y + 9f, pSeccion)
        y += 16f

        val rect = RectF(PDF_MARGEN, y, PDF_MARGEN + PDF_ANCHO_UTIL, y + altoBloque)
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
        val xIzq = PDF_MARGEN + 180f
        val xDer = PDF_MARGEN + PDF_ANCHO_UTIL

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
                add("Presupuesto válido hasta el ${formatearFecha(calc.validoHasta)}." to pChico)
            }
            if (calc.sinPrecio > 0) {
                val palabra = if (calc.sinPrecio == 1) "material" else "materiales"
                add("Nota: hay ${calc.sinPrecio} $palabra sin precio unitario cargado (marcados con —)." to pNotaAmbar)
            }
            if (calc.precioDia == 0L && calc.diasTrabajo > 0.0) {
                add("Nota: el valor diario de mano de obra está en $ 0." to pNotaAmbar)
            }
        }
        if (notas.isEmpty()) return
        asegurarEspacio(notas.size * 15f + 6f)
        val c = canvas!!
        for ((texto, paintNota) in notas) {
            c.drawText(truncarTextoPdf(texto, paintNota, PDF_ANCHO_UTIL), PDF_MARGEN, y + 9f, paintNota)
            y += 14f
        }
    }
}
