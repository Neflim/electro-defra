package io.github.neflim.electrodefra.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path as APath
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import io.github.neflim.electrodefra.carpetaFotos
import io.github.neflim.electrodefra.nucleo.ColorCable
import io.github.neflim.electrodefra.nucleo.EstadoCircuito
import io.github.neflim.electrodefra.nucleo.FotoParaPdf
import io.github.neflim.electrodefra.nucleo.LadoPared
import io.github.neflim.electrodefra.nucleo.Obra
import io.github.neflim.electrodefra.nucleo.ResumenAmbiente
import io.github.neflim.electrodefra.nucleo.TipoPunto
import io.github.neflim.electrodefra.nucleo.Vertice
import io.github.neflim.electrodefra.nucleo.avisosActivos
import io.github.neflim.electrodefra.nucleo.cotasDeTodosLosPuntos
import io.github.neflim.electrodefra.nucleo.detalle
import io.github.neflim.electrodefra.nucleo.distanciaDeTramo
import io.github.neflim.electrodefra.nucleo.encuadrarPlano
import io.github.neflim.electrodefra.nucleo.fotosParaPdf
import io.github.neflim.electrodefra.nucleo.metros
import io.github.neflim.electrodefra.nucleo.nombreArchivoPdf
import io.github.neflim.electrodefra.nucleo.plural
import io.github.neflim.electrodefra.nucleo.puntoMedioPolilinea
import io.github.neflim.electrodefra.nucleo.segmentoEn
import java.io.File
import java.io.FileOutputStream
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Genera el PDF A4 del plano y resumen con PdfDocument (sin librerías externas) y lo comparte vía FileProvider.

internal const val PDF_PAGINA_ANCHO = 595
internal const val PDF_PAGINA_ALTO = 842
internal const val PDF_MARGEN = 36f
internal const val PDF_ANCHO_UTIL = PDF_PAGINA_ANCHO - 2 * PDF_MARGEN
private const val LIMITE_INFERIOR = PDF_PAGINA_ALTO - PDF_MARGEN

private const val COLOR_TEXTO = 0xFF141414.toInt()
private const val COLOR_GRIS = 0xFF555555.toInt()
private const val COLOR_BORDE = 0xFFD0D0D0.toInt()
private const val COLOR_VERDE = 0xFF15803D.toInt()
private const val COLOR_AMBAR = 0xFFB45309.toInt()
private const val COLOR_ROJO = 0xFFB91C1C.toInt()

private val FECHA_PDF = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** Prepara el archivo en `cacheDir/exportados/` limpiando solo temporales viejos (> 1 hora). */
internal fun prepararArchivoExportado(contexto: Context, nombreArchivo: String): File {
    val carpeta = File(contexto.cacheDir, "exportados").apply { mkdirs() }
    val corte = System.currentTimeMillis() - 60 * 60 * 1000L
    carpeta.listFiles()?.forEach { f ->
        if (f.isFile && f.name != nombreArchivo && f.lastModified() < corte) f.delete()
    }
    return File(carpeta, nombreArchivo)
}

/** Crea el PDF en caché y devuelve el archivo listo para compartir. */
fun exportarPlanoPdf(
    contexto: Context,
    obra: Obra,
    tipos: List<TipoPunto>,
    incluirFotos: Boolean = false,
    incluirCableadoYCotas: Boolean = true,
): File {
    val archivo = prepararArchivoExportado(contexto, nombreArchivoPdf(obra))

    val doc = PdfDocument()
    try {
        val escritor = EscritorPdf(doc, contexto, obra, tipos, incluirFotos, incluirCableadoYCotas)
        escritor.generar()
        FileOutputStream(archivo).use { doc.writeTo(it) }
    } finally {
        doc.close()
    }
    return archivo
}

/** Comparte el archivo PDF con el selector de Android usando FileProvider. */
fun compartirPdf(
    contexto: Context,
    archivo: File,
    asunto: String,
    tituloSelector: String = "Compartir plano en PDF",
) {
    val uri = FileProvider.getUriForFile(contexto, "${contexto.packageName}.archivos", archivo)
    val enviar = Intent(Intent.ACTION_SEND)
        .setType("application/pdf")
        .putExtra(Intent.EXTRA_SUBJECT, asunto)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    enviar.clipData = ClipData.newRawUri(archivo.name, uri)
    contexto.startActivity(Intent.createChooser(enviar, tituloSelector))
}

private class EscritorPdf(
    private val doc: PdfDocument,
    private val contexto: Context,
    private val obra: Obra,
    private val tipos: List<TipoPunto>,
    private val incluirFotos: Boolean,
    private val incluirCableadoYCotas: Boolean,
) {
    private var numeroPagina = 0
    private var pagina: PdfDocument.Page? = null
    private var canvas: Canvas? = null
    private var y = PDF_MARGEN
    private val estadosCircuitos = obra.estados(tipos)
    private val tiposPorId = tipos.associateBy { it.id }

    private val pTitulo = paintTextoPdf(17f, COLOR_TEXTO, negrita = true)
    private val pMarcaApp = paintTextoPdf(9f, COLOR_GRIS, negrita = true).apply { textAlign = Paint.Align.RIGHT }
    private val pSubtitulo = paintTextoPdf(10f, COLOR_GRIS)
    private val pSeccion = paintTextoPdf(11f, COLOR_TEXTO, negrita = true)
    private val pCuerpo = paintTextoPdf(9.5f, COLOR_TEXTO)
    private val pCuerpoNegrita = paintTextoPdf(9.5f, COLOR_TEXTO, negrita = true)
    private val pChico = paintTextoPdf(8.5f, COLOR_GRIS)
    private val pDerechaEstado = paintTextoPdf(9f, COLOR_VERDE, negrita = true).apply { textAlign = Paint.Align.RIGHT }
    private val pCabTablero = paintTextoPdf(9.5f, COLOR_TEXTO, negrita = true)
    private val pDerTablero = paintTextoPdf(8.5f, COLOR_VERDE, negrita = true).apply { textAlign = Paint.Align.RIGHT }
    private val pCircAmbiente = paintTextoPdf(8.5f, COLOR_GRIS).apply { textAlign = Paint.Align.RIGHT }
    private val pLinea = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_BORDE
        strokeWidth = 0.8f
        style = Paint.Style.STROKE
    }
    private val pRelleno = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pTrazo = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    fun generar() {
        nuevaPagina(completa = true)
        dibujarPlano()
        dibujarLeyenda()
        if (incluirCableadoYCotas) dibujarCableado()
        dibujarCircuitos()
        dibujarTablero()
        dibujarAvisos()
        dibujarResumenAmbientes()
        dibujarTotales()
        if (incluirCableadoYCotas) dibujarCotasPuntos()
        if (incluirFotos) dibujarFotosPuntos()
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
            c.drawText("Electro Defra", PDF_PAGINA_ANCHO - PDF_MARGEN, y + 12f, pMarcaApp)
            c.drawText(truncarTextoPdf(obra.nombre, pTitulo, PDF_ANCHO_UTIL - 90f), PDF_MARGEN, y + 14f, pTitulo)
            y += 22f
            val sub = buildList {
                add(obra.estado.etiqueta)
                if (obra.direccion.isNotBlank()) add(obra.direccion)
                add("Relevado el ${obra.creada.format(FECHA_PDF)}")
            }.joinToString(" · ")
            c.drawText(truncarTextoPdf(sub, pSubtitulo, PDF_ANCHO_UTIL), PDF_MARGEN, y + 8f, pSubtitulo)
            y += 14f
            val datosCliente = listOf(obra.cliente, obra.telefono).filter { it.isNotBlank() }.joinToString(" · ")
            if (datosCliente.isNotEmpty()) {
                c.drawText(truncarTextoPdf("Cliente: $datosCliente", pSubtitulo, PDF_ANCHO_UTIL), PDF_MARGEN, y + 8f, pSubtitulo)
                y += 14f
            }
            y += 2f
            c.drawLine(PDF_MARGEN, y, PDF_PAGINA_ANCHO - PDF_MARGEN, y, pLinea)
            y += 12f
        } else {
            c.drawText(truncarTextoPdf("${obra.nombre} (cont.)", pSubtitulo, PDF_ANCHO_UTIL - 60f), PDF_MARGEN, y + 8f, pSubtitulo)
            c.drawText("Pág. $numeroPagina", PDF_PAGINA_ANCHO - PDF_MARGEN, y + 8f, pMarcaApp)
            y += 14f
            c.drawLine(PDF_MARGEN, y, PDF_PAGINA_ANCHO - PDF_MARGEN, y, pLinea)
            y += 12f
        }
    }

    private fun cerrarPagina() {
        val p = pagina ?: return
        doc.finishPage(p)
        pagina = null
        canvas = null
    }

    /** Si no entra [alturaNecesaria] en la página actual, pasa a una página nueva. */
    private fun asegurarEspacio(alturaNecesaria: Float) {
        if (y + alturaNecesaria > LIMITE_INFERIOR) {
            nuevaPagina(completa = false)
        }
    }

    private fun dibujarPlano() {
        val c = canvas!!
        val altoCaja = 310f
        val rect = RectF(PDF_MARGEN, y, PDF_MARGEN + PDF_ANCHO_UTIL, y + altoCaja)

        pRelleno.color = 0xFFFAFAFA.toInt()
        c.drawRoundRect(rect, 6f, 6f, pRelleno)
        c.drawRoundRect(rect, 6f, 6f, pLinea)

        val encuadre = encuadrarPlano(obra, rect.left, rect.top, rect.width(), rect.height(), margen = 22f)
        if (encuadre == null) {
            val pVacio = paintTextoPdf(10.5f, COLOR_GRIS).apply { textAlign = Paint.Align.CENTER }
            c.drawText("Todavía no hay ambientes ni puntos dibujados en el plano.", rect.centerX(), rect.centerY(), pVacio)
            y += altoCaja + 12f
            return
        }

        c.save()
        c.clipRect(rect.left + 1f, rect.top + 1f, rect.right - 1f, rect.bottom - 1f)

        // Grilla suave de referencia cada 1 m (o 5 m si el plano es muy grande).
        val paso = if (encuadre.escala < 12f) 5.0 else 1.0
        val desdeX = floor(((rect.left - encuadre.origenX) / encuadre.escala) / paso) * paso
        val hastaX = ceil(((rect.right - encuadre.origenX) / encuadre.escala) / paso) * paso
        val desdeY = floor(((rect.top - encuadre.origenY) / encuadre.escala) / paso) * paso
        val hastaY = ceil(((rect.bottom - encuadre.origenY) / encuadre.escala) / paso) * paso
        pTrazo.color = 0xFFECECEC.toInt()
        pTrazo.strokeWidth = 0.5f
        var gx = desdeX
        while (gx <= hastaX) {
            val px = encuadre.x(gx)
            c.drawLine(px, rect.top, px, rect.bottom, pTrazo)
            gx += paso
        }
        var gy = desdeY
        while (gy <= hastaY) {
            val py = encuadre.y(gy)
            c.drawLine(rect.left, py, rect.right, py, pTrazo)
            gy += paso
        }

        val pAmbNombre = paintTextoPdf(8.5f, COLOR_TEXTO, negrita = true)
        val pAmbMedida = paintTextoPdf(7.5f, COLOR_GRIS)

        // Ambientes más grandes primero para que los contenidos queden encima.
        val circPorAmb = obra.circuitosDeAmbientes()
        val circuitosPorId = obra.circuitos.associateBy { it.id }
        val puertasPorAmb = obra.puertas.groupBy { it.ambienteId }
        val suavizarAmbientes = incluirCableadoYCotas && obra.tramos.isNotEmpty()
        val pPuertaArco = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_AMBAR
            strokeWidth = 0.9f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(2.5f, 2f), 0f)
        }
        val pPuertaHoja = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_AMBAR
            strokeWidth = 1.4f
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        for (a in obra.ambientes.sortedByDescending { it.superficie }) {
            val x1 = encuadre.x(a.x)
            val y1 = encuadre.y(a.y)
            val x2 = encuadre.x(a.x + a.ancho)
            val y2 = encuadre.y(a.y + a.alto)
            val circuito = circuitosPorId[circPorAmb[a.id]]
            val colorBase = circuito?.let { color(it.color) }

            pRelleno.color = colorBase?.let { conAlpha(it, if (suavizarAmbientes) 18 else 34) } ?: 0xFFF2F2F2.toInt()
            c.drawRect(x1, y1, x2, y2, pRelleno)

            pTrazo.color = colorBase?.let { oscurecer(it, 0.72f) } ?: 0xFF666666.toInt()
            pTrazo.strokeWidth = 1.3f
            c.drawRect(x1, y1, x2, y2, pTrazo)

            // Puertas sobre las paredes del ambiente (vano blanco + hoja abierta + arco de barrido).
            for (pt in puertasPorAmb[a.id].orEmpty()) {
                val seg = pt.segmentoEn(a)
                val sx1 = encuadre.x(seg.x1)
                val sy1 = encuadre.y(seg.y1)
                val sx2 = encuadre.x(seg.x2)
                val sy2 = encuadre.y(seg.y2)
                val w = hypot(sx2 - sx1, sy2 - sy1)
                if (w < 2.5f) continue
                pTrazo.color = AColor.WHITE
                pTrazo.strokeWidth = 2.6f
                c.drawLine(sx1, sy1, sx2, sy2, pTrazo)
                val hx: Float
                val hy: Float
                val angInicio: Float
                when (pt.lado) {
                    LadoPared.Arriba -> {
                        hx = sx1
                        hy = sy1 + w
                        angInicio = 0f
                    }
                    LadoPared.Abajo -> {
                        hx = sx1
                        hy = sy1 - w
                        angInicio = 270f
                    }
                    LadoPared.Izquierda -> {
                        hx = sx1 + w
                        hy = sy1
                        angInicio = 0f
                    }
                    LadoPared.Derecha -> {
                        hx = sx1 - w
                        hy = sy1
                        angInicio = 90f
                    }
                }
                c.drawLine(sx1, sy1, hx, hy, pPuertaHoja)
                c.drawArc(RectF(sx1 - w, sy1 - w, sx1 + w, sy1 + w), angInicio, 90f, false, pPuertaArco)
            }

            val anchoDisp = (x2 - x1) - 8f
            val altoDisp = y2 - y1
            if (anchoDisp > 16f && altoDisp > 13f) {
                c.drawText(truncarTextoPdf(a.nombre, pAmbNombre, anchoDisp), x1 + 4f, y1 + 10.5f, pAmbNombre)
                if (altoDisp > 24f) {
                    val med = buildString {
                        append("${metros(a.ancho).removeSuffix(" m")} × ${metros(a.alto)}")
                        a.alturaTecho?.let { append(" · h ${metros(it)}") }
                    }
                    c.drawText(truncarTextoPdf(med, pAmbMedida, anchoDisp), x1 + 4f, y1 + 19.5f, pAmbMedida)
                }
            }
        }

        // Cableado con colores reales, recorridos doblados y etiquetas de distancia entre cajas (debajo de los puntos).
        if (incluirCableadoYCotas && obra.tramos.isNotEmpty()) {
            val puntosPorId = obra.puntos.associateBy { it.id }
            val pCable = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val pTierraRayas = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.BUTT
                strokeJoin = Paint.Join.ROUND
                pathEffect = DashPathEffect(floatArrayOf(4.2f, 4.2f), 0f)
            }
            val pDistTexto = paintTextoPdf(6.6f, COLOR_TEXTO, negrita = true).apply { textAlign = Paint.Align.CENTER }
            val fmDist = pDistTexto.fontMetrics
            val rutaPdf = APath()
            for (tramo in obra.tramos) {
                val p1 = puntosPorId[tramo.desdePuntoId] ?: continue
                val p2 = puntosPorId[tramo.hastaPuntoId] ?: continue
                val verticesMetros = ArrayList<Vertice>(tramo.quiebres.size + 2).apply {
                    add(Vertice(p1.x, p1.y))
                    addAll(tramo.quiebres)
                    add(Vertice(p2.x, p2.y))
                }
                val nVert = verticesMetros.size
                val sx = FloatArray(nVert)
                val sy = FloatArray(nVert)
                var largo = 0f
                for (i in 0 until nVert) {
                    sx[i] = encuadre.x(verticesMetros[i].x)
                    sy[i] = encuadre.y(verticesMetros[i].y)
                    if (i > 0) largo += hypot(sx[i] - sx[i - 1], sy[i] - sy[i - 1])
                }
                if (largo < 1f) continue
                val k = tramo.colores.size
                val sep = if (k > 5) 1.7f else 2.2f
                val grosor = if (k > 5) 1.3f else 1.7f
                tramo.colores.forEachIndexed { idx, colCable ->
                    val desp = (idx - (k - 1) / 2f) * sep
                    val (ox, oy) = desplazarPolilineaPantalla(sx, sy, desp)
                    rutaPdf.reset()
                    if (ox.isNotEmpty()) {
                        rutaPdf.moveTo(ox[0], oy[0])
                        for (j in 1 until ox.size) rutaPdf.lineTo(ox[j], oy[j])
                    }
                    if (colCable == ColorCable.Blanco) {
                        pCable.color = 0xFF475569.toInt()
                        pCable.strokeWidth = grosor + 1.1f
                        c.drawPath(rutaPdf, pCable)
                    }
                    pCable.color = colCable.argb.toInt()
                    pCable.strokeWidth = grosor
                    c.drawPath(rutaPdf, pCable)
                    val sec = colCable.argbSecundario
                    if (sec != null) {
                        pTierraRayas.color = sec.toInt()
                        pTierraRayas.strokeWidth = grosor
                        c.drawPath(rutaPdf, pTierraRayas)
                    }
                }
                if (largo >= 22f) {
                    val dist = obra.distanciaDeTramo(tramo) ?: continue
                    val textoDist = if (tramo.distanciaManual != null) "${metros(dist)}*" else metros(dist)
                    val medioM = puntoMedioPolilinea(verticesMetros)
                    val mx = encuadre.x(medioM.x)
                    val my = encuadre.y(medioM.y)
                    val tw = pDistTexto.measureText(textoDist)
                    val padH = 3.2f
                    val padV = 2.2f
                    val pill = RectF(mx - tw / 2f - padH, my - 5f - padV, mx + tw / 2f + padH, my + 5f + padV)
                    pRelleno.color = AColor.WHITE
                    c.drawRoundRect(pill, 3f, 3f, pRelleno)
                    pTrazo.color = COLOR_BORDE
                    pTrazo.strokeWidth = 0.6f
                    c.drawRoundRect(pill, 3f, 3f, pTrazo)
                    c.drawText(textoDist, mx, my - (fmDist.ascent + fmDist.descent) / 2f, pDistTexto)
                }
            }
        }

        // Puntos con su color, letra y nombre visible (ej. «Luz 1»).
        val pasados = estadosCircuitos.filter { it.pasado }.map { it.circuito.id }.toSet()
        val radio = 8.2f
        val pLetraUna = paintTextoPdf(7.8f, 0xFF0A0A0A.toInt(), negrita = true).apply { textAlign = Paint.Align.CENTER }
        val pLetraDos = paintTextoPdf(6.6f, 0xFF0A0A0A.toInt(), negrita = true).apply { textAlign = Paint.Align.CENTER }
        val pEtiquetaPunto = paintTextoPdf(6.2f, COLOR_TEXTO, negrita = true).apply { textAlign = Paint.Align.CENTER }
        val fmEtPunto = pEtiquetaPunto.fontMetrics

        for (p in obra.puntos) {
            val tipo = tiposPorId[p.tipo] ?: continue
            val cx = encuadre.x(p.x)
            val cy = encuadre.y(p.y)
            val manual = p.circuito?.takeIf { it in circuitosPorId }
            val circ = manual ?: obra.ambienteEn(p.x, p.y)?.let { circPorAmb[it.id] }
            if (circ != null && circ in pasados && tipo.cuenta) {
                pTrazo.color = COLOR_ROJO
                pTrazo.strokeWidth = 1.6f
                c.drawCircle(cx, cy, radio + 2.2f, pTrazo)
            }
            pRelleno.color = color(tipo.color).toArgb()
            c.drawCircle(cx, cy, radio, pRelleno)
            pTrazo.color = 0xFF222222.toInt()
            pTrazo.strokeWidth = 0.8f
            c.drawCircle(cx, cy, radio, pTrazo)

            val pLetra = if (tipo.letra.length > 1) pLetraDos else pLetraUna
            val fm = pLetra.fontMetrics
            val baseline = cy - (fm.ascent + fm.descent) / 2f
            c.drawText(tipo.letra, cx, baseline, pLetra)

            // Marca cuando el circuito del punto se eligió a mano.
            if (manual != null) {
                val mx = cx + radio * 0.72f
                val my = cy - radio * 0.72f
                pRelleno.color = COLOR_TEXTO
                c.drawCircle(mx, my, 2.3f, pRelleno)
                pRelleno.color = AColor.WHITE
                c.drawCircle(mx, my, 1.2f, pRelleno)
            }

            // Nombre/etiqueta debajo del punto (ej. «Luz 1», «Heladera»).
            val nombreCorto = p.nota.trim().let { if (it.length > 14) it.take(13).trimEnd() + "…" else it }
            if (nombreCorto.isNotEmpty()) {
                val etY = cy + radio + 6.5f
                val tw = pEtiquetaPunto.measureText(nombreCorto)
                val pill = RectF(cx - tw / 2f - 2.4f, etY - 4.4f, cx + tw / 2f + 2.4f, etY + 4.4f)
                pRelleno.color = 0xEBFFFFFF.toInt()
                c.drawRoundRect(pill, 2.2f, 2.2f, pRelleno)
                pTrazo.color = COLOR_BORDE
                pTrazo.strokeWidth = 0.5f
                c.drawRoundRect(pill, 2.2f, 2.2f, pTrazo)
                c.drawText(nombreCorto, cx, etY - (fmEtPunto.ascent + fmEtPunto.descent) / 2f, pEtiquetaPunto)
            }
        }

        // Pequeña barra de escala exacta en la esquina inferior derecha.
        val metrosBarra = listOf(0.25, 0.5, 1.0, 2.0, 5.0, 10.0, 20.0)
            .firstOrNull { it * encuadre.escala >= 28f } ?: 20.0
        val largoBarra = (metrosBarra * encuadre.escala).toFloat()
        if (largoBarra in 18f..140f) {
            val bx2 = rect.right - 10f
            val bx1 = bx2 - largoBarra
            val by = rect.bottom - 10f
            pTrazo.color = COLOR_GRIS
            pTrazo.strokeWidth = 1.1f
            c.drawLine(bx1, by, bx2, by, pTrazo)
            c.drawLine(bx1, by - 3f, bx1, by + 3f, pTrazo)
            c.drawLine(bx2, by - 3f, bx2, by + 3f, pTrazo)
            val pEscala = paintTextoPdf(7.5f, COLOR_GRIS).apply { textAlign = Paint.Align.CENTER }
            c.drawText(metros(metrosBarra), (bx1 + bx2) / 2f, by - 4f, pEscala)
        }

        c.restore()
        y += altoCaja + 12f
    }

    private fun dibujarLeyenda() {
        val hayManuales = obra.puntos.any { !obra.heredaCircuito(it) }
        val columnas = 3
        val filas = ceil(tipos.size / columnas.toFloat()).toInt().coerceAtLeast(1)
        val altura = 16f + filas * 18f + (if (hayManuales) 14f else 0f) + 6f
        asegurarEspacio(altura)

        val c = canvas!!
        c.drawText("LEYENDA DE TIPOS", PDF_MARGEN, y + 9f, pSeccion)
        y += 16f

        val anchoCol = PDF_ANCHO_UTIL / columnas
        val pLetra = paintTextoPdf(6.2f, 0xFF0A0A0A.toInt(), negrita = true).apply { textAlign = Paint.Align.CENTER }
        val fm = pLetra.fontMetrics

        tipos.forEachIndexed { idx, t ->
            val col = idx % columnas
            val fila = idx / columnas
            val ix = PDF_MARGEN + col * anchoCol
            val iy = y + fila * 18f
            val cx = ix + 7f
            val cy = iy + 6f

            pRelleno.color = color(t.color).toArgb()
            c.drawCircle(cx, cy, 6.5f, pRelleno)
            pTrazo.color = 0xFF222222.toInt()
            pTrazo.strokeWidth = 0.7f
            c.drawCircle(cx, cy, 6.5f, pTrazo)
            c.drawText(t.letra, cx, cy - (fm.ascent + fm.descent) / 2f, pLetra)

            val etiqueta = if (t.cuenta) t.nombre else "${t.nombre} (no suma)"
            c.drawText(truncarTextoPdf(etiqueta, pCuerpo, anchoCol - 22f), ix + 18f, iy + 9.5f, pCuerpo)
        }
        y += filas * 18f

        if (hayManuales) {
            val cx = PDF_MARGEN + 6f
            val cy = y + 5f
            pRelleno.color = COLOR_TEXTO
            c.drawCircle(cx, cy, 2.5f, pRelleno)
            pRelleno.color = AColor.WHITE
            c.drawCircle(cx, cy, 1.3f, pRelleno)
            c.drawText("Punto con circuito elegido a mano (no el del ambiente)", PDF_MARGEN + 14f, y + 8.5f, pChico)
            y += 14f
        }
        y += 8f
    }

    private fun dibujarCircuitos() {
        val estados = estadosCircuitos
        val sueltos = obra.sinCircuito(tipos)
        asegurarEspacio(48f)

        canvas!!.drawText("CIRCUITOS", PDF_MARGEN, y + 9f, pSeccion)
        y += 16f

        if (estados.isEmpty()) {
            canvas!!.drawText("Sin circuitos cargados.", PDF_MARGEN, y + 9f, pChico)
            y += 18f
        } else {
            for (e in estados) {
                dibujarFilaCircuito(e)
            }
        }

        if (sueltos.isNotEmpty()) {
            asegurarEspacio(18f)
            val pAlerta = paintTextoPdf(9f, COLOR_AMBAR, negrita = true)
            canvas!!.drawText(
                "Atención: ${sueltos.size} ${plural("boca", sueltos.size)} sin circuito asignado.",
                PDF_MARGEN,
                y + 9f,
                pAlerta,
            )
            y += 16f
        }
        y += 6f
    }

    private fun dibujarFilaCircuito(e: EstadoCircuito) {
        val tieneAmbientes = e.ambientes.isNotEmpty()
        val altoCaja = if (tieneAmbientes) 44f else 33f
        asegurarEspacio(altoCaja + 6f)

        val c = canvas!!
        val rect = RectF(PDF_MARGEN, y, PDF_MARGEN + PDF_ANCHO_UTIL, y + altoCaja)
        pRelleno.color = 0xFFFAFAFA.toInt()
        c.drawRoundRect(rect, 5f, 5f, pRelleno)
        pTrazo.color = if (e.pasado) COLOR_ROJO else COLOR_BORDE
        pTrazo.strokeWidth = if (e.pasado) 1.1f else 0.7f
        c.drawRoundRect(rect, 5f, 5f, pTrazo)

        // Puntito del circuito, nombre y tipo/térmica.
        pRelleno.color = color(e.circuito.color).toArgb()
        c.drawCircle(rect.left + 12f, rect.top + 12f, 4.5f, pRelleno)
        val ficha = buildList {
            e.circuito.tipo?.let { add(it.etiqueta) }
            e.circuito.amperaje?.let { add("${it} A") }
        }.joinToString(" · ")
        val nombreCircuito = if (ficha.isEmpty()) e.circuito.nombre else "${e.circuito.nombre} ($ficha)"
        c.drawText(truncarTextoPdf(nombreCircuito, pCuerpoNegrita, 260f), rect.left + 22f, rect.top + 15f, pCuerpoNegrita)

        // Conteo y estado a la derecha.
        pDerechaEstado.color = when {
            e.pasado -> COLOR_ROJO
            e.lleno -> COLOR_AMBAR
            else -> COLOR_VERDE
        }
        val estadoTexto = when {
            e.pasado -> "Pasado por ${-e.libres}"
            e.lleno -> "Lleno"
            else -> "${e.libres} libres"
        }
        c.drawText("${e.bocas} / ${e.circuito.limite} bocas · $estadoTexto", rect.right - 10f, rect.top + 15f, pDerechaEstado)

        // Detalle por tipo y ambientes.
        c.drawText(truncarTextoPdf(detalle(e.porTipo, tipos), pChico, PDF_ANCHO_UTIL - 24f), rect.left + 22f, rect.top + 27f, pChico)
        if (tieneAmbientes) {
            c.drawText(
                truncarTextoPdf("En: ${e.ambientes.joinToString(", ")}", pChico, PDF_ANCHO_UTIL - 24f),
                rect.left + 22f,
                rect.top + 38f,
                pChico,
            )
        }
        y += altoCaja + 6f
    }

    private fun dibujarTablero() {
        val estados = estadosCircuitos
        if (obra.disyuntores.isEmpty() && estados.isEmpty()) return

        asegurarEspacio(48f)
        canvas!!.drawText("TABLERO", PDF_MARGEN, y + 9f, pSeccion)
        y += 16f

        val idsDisyuntores = obra.disyuntores.map { it.id }.toSet()
        for (d in obra.disyuntores) {
            val tituloDisy = if (d.amperaje != null) "${d.nombre} (${d.amperaje} A)" else d.nombre
            val termicas = estados.filter { it.circuito.disyuntor == d.id }
            dibujarBloqueTablero(tituloDisy, termicas, esAlerta = false)
        }
        val sinDisy = estados.filter { it.circuito.disyuntor == null || it.circuito.disyuntor !in idsDisyuntores }
        if (sinDisy.isNotEmpty()) {
            val titulo = if (obra.disyuntores.isEmpty()) "Orden de térmicas" else "Sin disyuntor asignado"
            dibujarBloqueTablero(titulo, sinDisy, esAlerta = obra.disyuntores.isNotEmpty())
        }
        y += 6f
    }

    private fun dibujarBloqueTablero(titulo: String, termicas: List<EstadoCircuito>, esAlerta: Boolean) {
        val filas = termicas.size.coerceAtLeast(1)
        val altoCabecera = 20f
        val altoFila = 17f
        val altoBloque = altoCabecera + filas * altoFila + 8f
        asegurarEspacio(altoBloque + 6f)

        val c = canvas!!
        val rect = RectF(PDF_MARGEN, y, PDF_MARGEN + PDF_ANCHO_UTIL, y + altoBloque)
        pRelleno.color = 0xFFFAFAFA.toInt()
        c.drawRoundRect(rect, 5f, 5f, pRelleno)
        pTrazo.color = if (esAlerta) COLOR_AMBAR else COLOR_BORDE
        pTrazo.strokeWidth = 0.8f
        c.drawRoundRect(rect, 5f, 5f, pTrazo)

        pCabTablero.color = if (esAlerta) COLOR_AMBAR else COLOR_TEXTO
        c.drawText(truncarTextoPdf(titulo, pCabTablero, PDF_ANCHO_UTIL - 20f), rect.left + 10f, rect.top + 14f, pCabTablero)

        var fy = rect.top + altoCabecera + 4f
        if (termicas.isEmpty()) {
            c.drawText("Sin térmicas asignadas", rect.left + 14f, fy + 10f, pChico)
        } else {
            termicas.forEachIndexed { idx, e ->
                val circ = e.circuito
                pRelleno.color = color(circ.color).toArgb()
                c.drawCircle(rect.left + 16f, fy + 7f, 3.5f, pRelleno)
                val amp = circ.amperaje?.let { "[${it} A] " } ?: ""
                val tipo = circ.tipo?.let { " · ${it.etiqueta}" } ?: ""
                val textoIzq = "${idx + 1}. $amp${circ.nombre}$tipo"
                c.drawText(truncarTextoPdf(textoIzq, pCuerpo, PDF_ANCHO_UTIL - 120f), rect.left + 25f, fy + 10f, pCuerpo)
                pDerTablero.color = when {
                    e.pasado -> COLOR_ROJO
                    e.lleno -> COLOR_AMBAR
                    else -> COLOR_VERDE
                }
                c.drawText("${e.bocas}/${circ.limite} bocas", rect.right - 10f, fy + 10f, pDerTablero)
                fy += altoFila
            }
        }
        y += altoBloque + 6f
    }

    private fun dibujarAvisos() {
        val avisos = obra.avisosActivos(tipos)
        if (avisos.isEmpty()) return
        asegurarEspacio(44f)
        canvas!!.drawText("AVISOS", PDF_MARGEN, y + 9f, pSeccion)
        y += 16f
        val pTitAviso = paintTextoPdf(9f, COLOR_AMBAR, negrita = true)
        for (a in avisos) {
            val alto = 28f
            asegurarEspacio(alto + 4f)
            val c = canvas!!
            val rect = RectF(PDF_MARGEN, y, PDF_MARGEN + PDF_ANCHO_UTIL, y + alto)
            pRelleno.color = 0xFFFFFBEB.toInt()
            c.drawRoundRect(rect, 4f, 4f, pRelleno)
            pTrazo.color = COLOR_AMBAR
            pTrazo.strokeWidth = 0.7f
            c.drawRoundRect(rect, 4f, 4f, pTrazo)
            c.drawText(truncarTextoPdf(a.titulo, pTitAviso, PDF_ANCHO_UTIL - 16f), rect.left + 8f, rect.top + 11f, pTitAviso)
            c.drawText(truncarTextoPdf(a.detalle, pChico, PDF_ANCHO_UTIL - 16f), rect.left + 8f, rect.top + 22f, pChico)
            y += alto + 5f
        }
        y += 6f
    }

    private fun dibujarResumenAmbientes() {
        val resumen = obra.resumenPorAmbiente()
        asegurarEspacio(44f)

        canvas!!.drawText("RESUMEN POR AMBIENTE", PDF_MARGEN, y + 9f, pSeccion)
        y += 16f

        if (resumen.isEmpty()) {
            canvas!!.drawText("Sin ambientes cargados.", PDF_MARGEN, y + 9f, pChico)
            y += 18f
            return
        }

        for (r in resumen) {
            dibujarFilaAmbiente(r)
        }
        y += 6f
    }

    private fun dibujarFilaAmbiente(r: ResumenAmbiente) {
        val altoFila = 28f
        asegurarEspacio(altoFila + 4f)

        val c = canvas!!
        val a = r.ambiente
        val titulo = if (a == null) "Fuera de los ambientes" else "${a.nombre} (${metros(a.ancho)} × ${metros(a.alto)})"
        val circuitoTexto = if (a != null) {
            val circ = obra.circuito(obra.circuitoDeAmbiente(a))
            if (circ != null) "Circuito: ${circ.nombre}" else "Sin circuito"
        } else {
            ""
        }

        c.drawText(truncarTextoPdf(titulo, pCuerpoNegrita, 330f), PDF_MARGEN, y + 10f, pCuerpoNegrita)
        if (circuitoTexto.isNotEmpty()) {
            pCircAmbiente.color = if (circuitoTexto == "Sin circuito") COLOR_AMBAR else COLOR_GRIS
            c.drawText(truncarTextoPdf(circuitoTexto, pCircAmbiente, 180f), PDF_PAGINA_ANCHO - PDF_MARGEN, y + 10f, pCircAmbiente)
        }
        c.drawText(truncarTextoPdf(detalle(r.porTipo, tipos), pChico, PDF_ANCHO_UTIL), PDF_MARGEN, y + 21f, pChico)
        c.drawLine(PDF_MARGEN, y + altoFila, PDF_PAGINA_ANCHO - PDF_MARGEN, y + altoFila, pLinea)
        y += altoFila + 4f
    }

    private fun dibujarTotales() {
        val totales = obra.totales()
        val superficie = obra.ambientes.sumOf { it.superficie }
        val altoCaja = if (superficie > 0) 42f else 30f
        asegurarEspacio(altoCaja + 4f)

        val c = canvas!!
        val rect = RectF(PDF_MARGEN, y, PDF_MARGEN + PDF_ANCHO_UTIL, y + altoCaja)
        pRelleno.color = 0xFFF3F4F6.toInt()
        c.drawRoundRect(rect, 5f, 5f, pRelleno)
        c.drawRoundRect(rect, 5f, 5f, pLinea)

        c.drawText(
            truncarTextoPdf("TOTAL: ${detalle(totales, tipos)}", pCuerpoNegrita, PDF_ANCHO_UTIL - 20f),
            rect.left + 10f,
            rect.top + 18f,
            pCuerpoNegrita,
        )
        if (superficie > 0) {
            val supTexto = "Superficie dibujada: ${"%.1f".format(superficie).replace('.', ',')} m²"
            c.drawText(supTexto, rect.left + 10f, rect.top + 32f, pChico)
        }
        y += altoCaja + 4f
    }

    private fun dibujarCableado() {
        if (obra.tramos.isEmpty()) return
        val coloresUsados = obra.tramos.flatMap { it.colores }.distinct()
        val puntosPorId = obra.puntos.associateBy { it.id }

        val columnas = 4
        val anchoCol = PDF_ANCHO_UTIL / columnas
        val filasLeyenda = ceil(coloresUsados.size / columnas.toFloat()).toInt().coerceAtLeast(1)
        // Garantiza espacio para el título, toda la leyenda y al menos el primer tramo sin dejar encabezados solos.
        asegurarEspacio(16f + filasLeyenda * 15f + 36f)
        canvas!!.drawText("CABLEADO", PDF_MARGEN, y + 9f, pSeccion)
        y += 16f

        // Leyenda de los colores de cable usados en esta obra.
        val pCableLey = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val pTierraLey = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.BUTT
            pathEffect = DashPathEffect(floatArrayOf(3.5f, 3.5f), 0f)
        }
        coloresUsados.forEachIndexed { idx, colCable ->
            val col = idx % columnas
            val fila = idx / columnas
            val ix = PDF_MARGEN + col * anchoCol
            val iy = y + fila * 15f + 5f
            if (colCable == ColorCable.Blanco) {
                pCableLey.color = 0xFF475569.toInt()
                pCableLey.strokeWidth = 3.6f
                canvas!!.drawLine(ix, iy, ix + 16f, iy, pCableLey)
            }
            pCableLey.color = colCable.argb.toInt()
            pCableLey.strokeWidth = 2.4f
            canvas!!.drawLine(ix, iy, ix + 16f, iy, pCableLey)
            val sec = colCable.argbSecundario
            if (sec != null) {
                pTierraLey.color = sec.toInt()
                pTierraLey.strokeWidth = 2.4f
                canvas!!.drawLine(ix, iy, ix + 16f, iy, pTierraLey)
            }
            canvas!!.drawText(truncarTextoPdf(colCable.etiqueta, pChico, anchoCol - 24f), ix + 22f, iy + 3f, pChico)
        }
        y += filasLeyenda * 15f + 6f

        // Listado de cada tramo conectado con sus colores y distancia.
        var totalMetros = 0.0
        val pDer = paintTextoPdf(9f, COLOR_TEXTO, negrita = true).apply { textAlign = Paint.Align.RIGHT }
        obra.tramos.forEachIndexed { idx, t ->
            val p1 = puntosPorId[t.desdePuntoId]
            val p2 = puntosPorId[t.hastaPuntoId]
            val dist = obra.distanciaDeTramo(t) ?: 0.0
            totalMetros += dist
            val etiquetaP = { p: io.github.neflim.electrodefra.nucleo.Punto? ->
                if (p == null) {
                    "Punto"
                } else {
                    val tn = tiposPorId[p.tipo]?.nombre ?: "Punto"
                    val amb = obra.ambienteEn(p.x, p.y)?.nombre
                    buildString {
                        append(tn)
                        if (p.nota.isNotBlank()) append(" (${p.nota})")
                        if (amb != null) append(" [$amb]")
                    }
                }
            }
            val altoFila = 25f
            asegurarEspacio(altoFila + 4f)
            val c = canvas!!
            val tituloTramo = "${idx + 1}. ${etiquetaP(p1)} ↔ ${etiquetaP(p2)}"
            val distStr = if (t.distanciaManual != null) "${metros(dist)} (manual)" else metros(dist)
            c.drawText(truncarTextoPdf(tituloTramo, pCuerpoNegrita, PDF_ANCHO_UTIL - 95f), PDF_MARGEN, y + 10f, pCuerpoNegrita)
            c.drawText(distStr, PDF_PAGINA_ANCHO - PDF_MARGEN, y + 10f, pDer)
            val det = buildList {
                add("Cables: ${t.colores.joinToString(", ") { it.etiqueta }}")
                if (t.nota.isNotBlank()) add(t.nota)
            }.joinToString(" · ")
            c.drawText(truncarTextoPdf(det, pChico, PDF_ANCHO_UTIL), PDF_MARGEN + 10f, y + 20.5f, pChico)
            c.drawLine(PDF_MARGEN, y + altoFila, PDF_PAGINA_ANCHO - PDF_MARGEN, y + altoFila, pLinea)
            y += altoFila + 3f
        }
        asegurarEspacio(16f)
        canvas!!.drawText(
            "Suma de tramos conectados: ${metros(totalMetros)}",
            PDF_MARGEN,
            y + 9f,
            pCuerpoNegrita,
        )
        y += 18f
    }

    private fun dibujarCotasPuntos() {
        if (obra.puntos.isEmpty()) return
        val ordenAmbiente = obra.ambientes.mapIndexed { idx, a -> a.id to idx }.toMap()
        val puertasPorAmb = obra.puertas.groupBy { it.ambienteId }
        val puntosConCotas = obra.cotasDeTodosLosPuntos()
            .filter { (_, c) ->
                c.ambiente != null || c.alturaPiso != null || c.conexiones.isNotEmpty()
            }
            .sortedBy { (_, c) -> c.ambiente?.let { ordenAmbiente[it.id] } ?: Int.MAX_VALUE }
        if (puntosConCotas.isEmpty()) return

        asegurarEspacio(68f)
        y += 8f
        canvas!!.drawText("UBICACIÓN Y MEDIDAS DE CAJAS", PDF_MARGEN, y + 9f, pSeccion)
        y += 16f

        val pDerAltura = paintTextoPdf(8.5f, COLOR_GRIS).apply { textAlign = Paint.Align.RIGHT }
        var ultimoAmbId: Long? = Long.MIN_VALUE
        for ((p, cotas) in puntosConCotas) {
            val lineaParedes = buildList {
                if (cotas.paredHorizontal != null && cotas.distParedHorizontal != null) {
                    val hEt = if (cotas.paredHorizontal == LadoPared.Izquierda) "pared izq." else "pared der."
                    add("${metros(cotas.distParedHorizontal)} $hEt")
                }
                if (cotas.paredVertical != null && cotas.distParedVertical != null) {
                    val vEt = if (cotas.paredVertical == LadoPared.Arriba) "pared sup." else "pared inf."
                    add("${metros(cotas.distParedVertical)} $vEt")
                }
                if (cotas.distEsquina != null && cotas.etiquetaEsquina != null) {
                    add("${metros(cotas.distEsquina)} de ${cotas.etiquetaEsquina}")
                }
                if (cotas.distPuerta != null) {
                    add("${metros(cotas.distPuerta)} de puerta")
                }
            }.joinToString(" · ")
            val tieneParedes = lineaParedes.isNotEmpty()
            val tieneConexiones = cotas.conexiones.isNotEmpty()
            val altoFila = 15f + (if (tieneParedes) 10.5f else 0f) + (if (tieneConexiones) 10.5f else 0f)

            val ambId = cotas.ambiente?.id
            if (ambId != ultimoAmbId) {
                ultimoAmbId = ambId
                // Evita dejar el encabezado del ambiente solo al final de la hoja sin su primer punto.
                asegurarEspacio(20f + altoFila + 3f)
                val cab = if (cotas.ambiente != null) {
                    val a = cotas.ambiente
                    val puertasCount = puertasPorAmb[a.id]?.size ?: 0
                    buildList {
                        add("${a.nombre} (${metros(a.ancho)} × ${metros(a.alto)})")
                        a.alturaTecho?.let { add("Techo ${metros(it)}") }
                        if (puertasCount > 0) add("$puertasCount ${plural("puerta", puertasCount)}")
                    }.joinToString(" · ")
                } else {
                    "Fuera de los ambientes"
                }
                val rectCab = RectF(PDF_MARGEN, y, PDF_MARGEN + PDF_ANCHO_UTIL, y + 16f)
                pRelleno.color = 0xFFF3F4F6.toInt()
                canvas!!.drawRect(rectCab, pRelleno)
                canvas!!.drawText(truncarTextoPdf(cab, pCuerpoNegrita, PDF_ANCHO_UTIL - 12f), PDF_MARGEN + 6f, y + 11.5f, pCuerpoNegrita)
                y += 20f
            } else {
                asegurarEspacio(altoFila + 3f)
            }

            val c = canvas!!
            val tipo = tiposPorId[p.tipo]
            val tituloPunto = buildString {
                append(tipo?.nombre ?: "Punto")
                if (p.nota.isNotBlank()) append(" · ${p.nota}")
            }
            val alturasTexto = buildList {
                cotas.alturaPiso?.let { add("Piso: ${metros(it)}") }
                cotas.distTecho?.let { add("Techo: ${metros(it)}") }
            }.joinToString(" · ")

            var fy = y + 10f
            c.drawText(truncarTextoPdf(tituloPunto, pCuerpoNegrita, PDF_ANCHO_UTIL - 155f), PDF_MARGEN + 4f, fy, pCuerpoNegrita)
            if (alturasTexto.isNotEmpty()) {
                c.drawText(truncarTextoPdf(alturasTexto, pDerAltura, 150f), PDF_PAGINA_ANCHO - PDF_MARGEN - 4f, fy, pDerAltura)
            }
            if (tieneParedes) {
                fy += 10.5f
                c.drawText(truncarTextoPdf(lineaParedes, pChico, PDF_ANCHO_UTIL - 8f), PDF_MARGEN + 4f, fy, pChico)
            }
            if (tieneConexiones) {
                fy += 10.5f
                val conTexto = "Conectada a: " + cotas.conexiones.joinToString("; ") { con ->
                    val ot = tiposPorId[con.otroPunto.tipo]?.nombre ?: "Punto"
                    val on = if (con.otroPunto.nota.isNotBlank()) "$ot (${con.otroPunto.nota})" else ot
                    "$on a ${metros(con.distanciaMetros)}"
                }
                c.drawText(truncarTextoPdf(conTexto, pChico, PDF_ANCHO_UTIL - 8f), PDF_MARGEN + 4f, fy, pChico)
            }
            c.drawLine(PDF_MARGEN, y + altoFila, PDF_PAGINA_ANCHO - PDF_MARGEN, y + altoFila, pLinea)
            y += altoFila + 3f
        }
        y += 6f
    }

    private fun dibujarFotosPuntos() {
        val fotos = obra.fotosParaPdf()
        if (fotos.isEmpty()) return
        val dirFotos = carpetaFotos(contexto)
        val pImagen = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val pLetra = paintTextoPdf(7f, 0xFF0A0A0A.toInt(), negrita = true).apply { textAlign = Paint.Align.CENTER }
        val fm = pLetra.fontMetrics

        nuevaPagina(completa = false)
        canvas!!.drawText("FOTOS DE LOS PUNTOS", PDF_MARGEN, y + 9f, pSeccion)
        y += 18f

        val altoTarjeta = 344f
        for (item in fotos) {
            asegurarEspacio(altoTarjeta + 8f)
            dibujarTarjetaFoto(item, dirFotos, altoTarjeta, pImagen, pLetra, fm)
        }
    }

    private fun dibujarTarjetaFoto(
        item: FotoParaPdf,
        dirFotos: File,
        altoTarjeta: Float,
        pImagen: Paint,
        pLetra: Paint,
        fm: Paint.FontMetrics,
    ) {
        val c = canvas!!
        val tipo = tipos.firstOrNull { it.id == item.punto.tipo }
        val rect = RectF(PDF_MARGEN, y, PDF_MARGEN + PDF_ANCHO_UTIL, y + altoTarjeta)
        pRelleno.color = 0xFFFAFAFA.toInt()
        c.drawRoundRect(rect, 6f, 6f, pRelleno)
        pTrazo.color = COLOR_BORDE
        pTrazo.strokeWidth = 0.8f
        c.drawRoundRect(rect, 6f, 6f, pTrazo)

        // Cabecera: marca del tipo, nombre, ambiente y nota.
        var cabeceraY = rect.top + 10f
        if (tipo != null) {
            val cx = rect.left + 18f
            val cy = cabeceraY + 7f
            pRelleno.color = color(tipo.color).toArgb()
            c.drawCircle(cx, cy, 7.5f, pRelleno)
            pTrazo.color = 0xFF222222.toInt()
            pTrazo.strokeWidth = 0.7f
            c.drawCircle(cx, cy, 7.5f, pTrazo)
            c.drawText(tipo.letra, cx, cy - (fm.ascent + fm.descent) / 2f, pLetra)
        }

        val titulo = "${tipo?.nombre ?: "Punto"} · ${item.ambiente}"
        val izqTexto = rect.left + 32f
        val anchoTitulo = PDF_ANCHO_UTIL - 100f
        c.drawText(truncarTextoPdf(titulo, pCuerpoNegrita, anchoTitulo), izqTexto, cabeceraY + 10.5f, pCuerpoNegrita)

        if (item.totalDelPunto > 1) {
            c.drawText("Foto ${item.numero}/${item.totalDelPunto}", rect.right - 10f, cabeceraY + 10.5f, pMarcaApp)
        }
        cabeceraY += 18f

        val circuitoNombre = obra.circuito(obra.circuitoDe(item.punto))?.nombre
        val lineaDetalle = buildList {
            if (item.punto.nota.isNotBlank()) add("Nota: ${item.punto.nota}")
            if (circuitoNombre != null) add("Circuito: $circuitoNombre")
        }.joinToString(" · ")
        if (lineaDetalle.isNotEmpty()) {
            c.drawText(truncarTextoPdf(lineaDetalle, pChico, PDF_ANCHO_UTIL - 42f), izqTexto, cabeceraY + 7f, pChico)
            cabeceraY += 13f
        }

        // Área de la imagen, manteniendo relación de aspecto sin recortar ni estirar.
        val marco = RectF(rect.left + 10f, cabeceraY + 4f, rect.right - 10f, rect.bottom - 10f)
        pRelleno.color = AColor.WHITE
        c.drawRect(marco, pRelleno)
        pTrazo.color = 0xFFE2E8F0.toInt()
        pTrazo.strokeWidth = 0.6f
        c.drawRect(marco, pTrazo)

        val archivo = File(dirFotos, item.archivo)
        val bitmap = if (archivo.isFile) decodificarParaPdf(archivo) else null
        if (bitmap != null) {
            try {
                val escala = min(marco.width() / bitmap.width, marco.height() / bitmap.height)
                val w = bitmap.width * escala
                val h = bitmap.height * escala
                val dst = RectF(
                    marco.centerX() - w / 2f,
                    marco.centerY() - h / 2f,
                    marco.centerX() + w / 2f,
                    marco.centerY() + h / 2f,
                )
                c.drawBitmap(bitmap, null, dst, pImagen)
            } finally {
                bitmap.recycle()
            }
        } else {
            val pFalta = paintTextoPdf(9f, COLOR_GRIS).apply { textAlign = Paint.Align.CENTER }
            c.drawText("Foto no disponible en este celular", marco.centerX(), marco.centerY(), pFalta)
        }
        y += altoTarjeta + 10f
    }
}

/** Decodifica la foto limitada a ~1200 px para mantener nitidez en A4 sin consumir demasiada RAM. */
private fun decodificarParaPdf(archivo: File): Bitmap? {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(archivo.absolutePath, opts)
    val lado = max(opts.outWidth, opts.outHeight)
    if (lado <= 0) return null
    var muestra = 1
    while (lado / (muestra * 2) >= 1200) muestra *= 2
    return BitmapFactory.decodeFile(
        archivo.absolutePath,
        BitmapFactory.Options().apply { inSampleSize = muestra },
    )
}

internal fun paintTextoPdf(tamano: Float, color: Int, negrita: Boolean = false): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textSize = tamano
    this.color = color
    typeface = if (negrita) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else Typeface.SANS_SERIF
}

internal fun truncarTextoPdf(texto: String, paint: Paint, anchoMaximo: Float): String {
    if (anchoMaximo <= 0f || paint.measureText(texto) <= anchoMaximo) return texto
    val sufijo = "…"
    val limite = anchoMaximo - paint.measureText(sufijo)
    if (limite <= 0f) return ""
    val cantidad = paint.breakText(texto, true, limite, null)
    return texto.take(cantidad).trimEnd() + sufijo
}

private fun conAlpha(color: Color, alpha: Int): Int {
    val argb = color.toArgb()
    return AColor.argb(alpha, AColor.red(argb), AColor.green(argb), AColor.blue(argb))
}

private fun oscurecer(color: Color, factor: Float): Int {
    val argb = color.toArgb()
    return AColor.rgb(
        (AColor.red(argb) * factor).roundToInt(),
        (AColor.green(argb) * factor).roundToInt(),
        (AColor.blue(argb) * factor).roundToInt(),
    )
}
