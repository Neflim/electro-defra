package io.github.neflim.electrodefra.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import io.github.neflim.electrodefra.carpetaFotos
import io.github.neflim.electrodefra.nucleo.EstadoCircuito
import io.github.neflim.electrodefra.nucleo.FotoParaPdf
import io.github.neflim.electrodefra.nucleo.Obra
import io.github.neflim.electrodefra.nucleo.ResumenAmbiente
import io.github.neflim.electrodefra.nucleo.TipoPunto
import io.github.neflim.electrodefra.nucleo.avisosActivos
import io.github.neflim.electrodefra.nucleo.detalle
import io.github.neflim.electrodefra.nucleo.encuadrarPlano
import io.github.neflim.electrodefra.nucleo.fotosParaPdf
import io.github.neflim.electrodefra.nucleo.metros
import io.github.neflim.electrodefra.nucleo.nombreArchivoPdf
import io.github.neflim.electrodefra.nucleo.plural
import java.io.File
import java.io.FileOutputStream
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Genera el PDF A4 del plano y resumen con PdfDocument (sin librerías externas) y lo comparte vía FileProvider.

private const val PAGINA_ANCHO = 595
private const val PAGINA_ALTO = 842
private const val MARGEN = 36f
private const val ANCHO_UTIL = PAGINA_ANCHO - 2 * MARGEN
private const val LIMITE_INFERIOR = PAGINA_ALTO - MARGEN

private const val COLOR_TEXTO = 0xFF141414.toInt()
private const val COLOR_GRIS = 0xFF555555.toInt()
private const val COLOR_BORDE = 0xFFD0D0D0.toInt()
private const val COLOR_VERDE = 0xFF15803D.toInt()
private const val COLOR_AMBAR = 0xFFB45309.toInt()
private const val COLOR_ROJO = 0xFFB91C1C.toInt()

private val FECHA_PDF = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** Crea el PDF en caché y devuelve el archivo listo para compartir. */
fun exportarPlanoPdf(
    contexto: Context,
    obra: Obra,
    tipos: List<TipoPunto>,
    incluirFotos: Boolean = false,
): File {
    val carpeta = File(contexto.cacheDir, "exportados").apply { mkdirs() }
    // Limpia exportados viejos para no juntar archivos temporales en caché.
    carpeta.listFiles()?.forEach { it.delete() }
    val archivo = File(carpeta, nombreArchivoPdf(obra))

    val doc = PdfDocument()
    try {
        val escritor = EscritorPdf(doc, contexto, obra, tipos, incluirFotos)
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
) {
    private var numeroPagina = 0
    private var pagina: PdfDocument.Page? = null
    private var canvas: Canvas? = null
    private var y = MARGEN

    private val pTitulo = paintTexto(17f, COLOR_TEXTO, negrita = true)
    private val pMarcaApp = paintTexto(9f, COLOR_GRIS, negrita = true).apply { textAlign = Paint.Align.RIGHT }
    private val pSubtitulo = paintTexto(10f, COLOR_GRIS)
    private val pSeccion = paintTexto(11f, COLOR_TEXTO, negrita = true)
    private val pCuerpo = paintTexto(9.5f, COLOR_TEXTO)
    private val pCuerpoNegrita = paintTexto(9.5f, COLOR_TEXTO, negrita = true)
    private val pChico = paintTexto(8.5f, COLOR_GRIS)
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
        dibujarCircuitos()
        dibujarTablero()
        dibujarAvisos()
        dibujarResumenAmbientes()
        dibujarTotales()
        if (incluirFotos) dibujarFotosPuntos()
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
            c.drawText("Electro Defra", PAGINA_ANCHO - MARGEN, y + 12f, pMarcaApp)
            c.drawText(truncar(obra.nombre, pTitulo, ANCHO_UTIL - 90f), MARGEN, y + 14f, pTitulo)
            y += 22f
            val sub = buildList {
                add(obra.estado.etiqueta)
                if (obra.direccion.isNotBlank()) add(obra.direccion)
                add("Relevado el ${obra.creada.format(FECHA_PDF)}")
            }.joinToString(" · ")
            c.drawText(truncar(sub, pSubtitulo, ANCHO_UTIL), MARGEN, y + 8f, pSubtitulo)
            y += 14f
            val datosCliente = listOf(obra.cliente, obra.telefono).filter { it.isNotBlank() }.joinToString(" · ")
            if (datosCliente.isNotEmpty()) {
                c.drawText(truncar("Cliente: $datosCliente", pSubtitulo, ANCHO_UTIL), MARGEN, y + 8f, pSubtitulo)
                y += 14f
            }
            y += 2f
            c.drawLine(MARGEN, y, PAGINA_ANCHO - MARGEN, y, pLinea)
            y += 12f
        } else {
            c.drawText(truncar("${obra.nombre} (cont.)", pSubtitulo, ANCHO_UTIL - 60f), MARGEN, y + 8f, pSubtitulo)
            c.drawText("Pág. $numeroPagina", PAGINA_ANCHO - MARGEN, y + 8f, pMarcaApp)
            y += 14f
            c.drawLine(MARGEN, y, PAGINA_ANCHO - MARGEN, y, pLinea)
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
        val rect = RectF(MARGEN, y, MARGEN + ANCHO_UTIL, y + altoCaja)

        pRelleno.color = 0xFFFAFAFA.toInt()
        c.drawRoundRect(rect, 6f, 6f, pRelleno)
        c.drawRoundRect(rect, 6f, 6f, pLinea)

        val encuadre = encuadrarPlano(obra, rect.left, rect.top, rect.width(), rect.height(), margen = 22f)
        if (encuadre == null) {
            val pVacio = paintTexto(10.5f, COLOR_GRIS).apply { textAlign = Paint.Align.CENTER }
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

        val pAmbNombre = paintTexto(8.5f, COLOR_TEXTO, negrita = true)
        val pAmbMedida = paintTexto(7.5f, COLOR_GRIS)

        // Ambientes más grandes primero para que los contenidos queden encima.
        for (a in obra.ambientes.sortedByDescending { it.superficie }) {
            val x1 = encuadre.x(a.x)
            val y1 = encuadre.y(a.y)
            val x2 = encuadre.x(a.x + a.ancho)
            val y2 = encuadre.y(a.y + a.alto)
            val circuito = obra.circuito(obra.circuitoDeAmbiente(a))
            val colorBase = circuito?.let { color(it.color) }

            pRelleno.color = colorBase?.let { conAlpha(it, 34) } ?: 0xFFF2F2F2.toInt()
            c.drawRect(x1, y1, x2, y2, pRelleno)

            pTrazo.color = colorBase?.let { oscurecer(it, 0.72f) } ?: 0xFF666666.toInt()
            pTrazo.strokeWidth = 1.3f
            c.drawRect(x1, y1, x2, y2, pTrazo)

            val anchoDisp = (x2 - x1) - 8f
            val altoDisp = y2 - y1
            if (anchoDisp > 16f && altoDisp > 13f) {
                c.drawText(truncar(a.nombre, pAmbNombre, anchoDisp), x1 + 4f, y1 + 10.5f, pAmbNombre)
                if (altoDisp > 24f) {
                    val med = "${metros(a.ancho).removeSuffix(" m")} × ${metros(a.alto)}"
                    c.drawText(truncar(med, pAmbMedida, anchoDisp), x1 + 4f, y1 + 19.5f, pAmbMedida)
                }
            }
        }

        // Puntos con su color y letra.
        val pasados = obra.estados(tipos).filter { it.pasado }.map { it.circuito.id }.toSet()
        val radio = 8.2f
        val pLetraUna = paintTexto(7.8f, 0xFF0A0A0A.toInt(), negrita = true).apply { textAlign = Paint.Align.CENTER }
        val pLetraDos = paintTexto(6.6f, 0xFF0A0A0A.toInt(), negrita = true).apply { textAlign = Paint.Align.CENTER }

        for (p in obra.puntos) {
            val tipo = tipos.firstOrNull { it.id == p.tipo } ?: continue
            val cx = encuadre.x(p.x)
            val cy = encuadre.y(p.y)
            val circ = obra.circuitoDe(p)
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
            if (!obra.heredaCircuito(p)) {
                val mx = cx + radio * 0.72f
                val my = cy - radio * 0.72f
                pRelleno.color = COLOR_TEXTO
                c.drawCircle(mx, my, 2.3f, pRelleno)
                pRelleno.color = AColor.WHITE
                c.drawCircle(mx, my, 1.2f, pRelleno)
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
            val pEscala = paintTexto(7.5f, COLOR_GRIS).apply { textAlign = Paint.Align.CENTER }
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
        c.drawText("LEYENDA DE TIPOS", MARGEN, y + 9f, pSeccion)
        y += 16f

        val anchoCol = ANCHO_UTIL / columnas
        val pLetra = paintTexto(6.2f, 0xFF0A0A0A.toInt(), negrita = true).apply { textAlign = Paint.Align.CENTER }
        val fm = pLetra.fontMetrics

        tipos.forEachIndexed { idx, t ->
            val col = idx % columnas
            val fila = idx / columnas
            val ix = MARGEN + col * anchoCol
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
            c.drawText(truncar(etiqueta, pCuerpo, anchoCol - 22f), ix + 18f, iy + 9.5f, pCuerpo)
        }
        y += filas * 18f

        if (hayManuales) {
            val cx = MARGEN + 6f
            val cy = y + 5f
            pRelleno.color = COLOR_TEXTO
            c.drawCircle(cx, cy, 2.5f, pRelleno)
            pRelleno.color = AColor.WHITE
            c.drawCircle(cx, cy, 1.3f, pRelleno)
            c.drawText("Punto con circuito elegido a mano (no el del ambiente)", MARGEN + 14f, y + 8.5f, pChico)
            y += 14f
        }
        y += 8f
    }

    private fun dibujarCircuitos() {
        val estados = obra.estados(tipos)
        val sueltos = obra.sinCircuito(tipos)
        asegurarEspacio(48f)

        canvas!!.drawText("CIRCUITOS", MARGEN, y + 9f, pSeccion)
        y += 16f

        if (estados.isEmpty()) {
            canvas!!.drawText("Sin circuitos cargados.", MARGEN, y + 9f, pChico)
            y += 18f
        } else {
            for (e in estados) {
                dibujarFilaCircuito(e)
            }
        }

        if (sueltos.isNotEmpty()) {
            asegurarEspacio(18f)
            val pAlerta = paintTexto(9f, COLOR_AMBAR, negrita = true)
            canvas!!.drawText(
                "Atención: ${sueltos.size} ${plural("boca", sueltos.size)} sin circuito asignado.",
                MARGEN,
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
        val rect = RectF(MARGEN, y, MARGEN + ANCHO_UTIL, y + altoCaja)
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
        c.drawText(truncar(nombreCircuito, pCuerpoNegrita, 260f), rect.left + 22f, rect.top + 15f, pCuerpoNegrita)

        // Conteo y estado a la derecha.
        val colorEstado = when {
            e.pasado -> COLOR_ROJO
            e.lleno -> COLOR_AMBAR
            else -> COLOR_VERDE
        }
        val estadoTexto = when {
            e.pasado -> "Pasado por ${-e.libres}"
            e.lleno -> "Lleno"
            else -> "${e.libres} libres"
        }
        val pDerecha = paintTexto(9f, colorEstado, negrita = true).apply { textAlign = Paint.Align.RIGHT }
        c.drawText("${e.bocas} / ${e.circuito.limite} bocas · $estadoTexto", rect.right - 10f, rect.top + 15f, pDerecha)

        // Detalle por tipo y ambientes.
        c.drawText(truncar(detalle(e.porTipo, tipos), pChico, ANCHO_UTIL - 24f), rect.left + 22f, rect.top + 27f, pChico)
        if (tieneAmbientes) {
            c.drawText(
                truncar("En: ${e.ambientes.joinToString(", ")}", pChico, ANCHO_UTIL - 24f),
                rect.left + 22f,
                rect.top + 38f,
                pChico,
            )
        }
        y += altoCaja + 6f
    }

    private fun dibujarTablero() {
        val estados = obra.estados(tipos)
        if (obra.disyuntores.isEmpty() && estados.isEmpty()) return

        asegurarEspacio(48f)
        canvas!!.drawText("TABLERO", MARGEN, y + 9f, pSeccion)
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
        val rect = RectF(MARGEN, y, MARGEN + ANCHO_UTIL, y + altoBloque)
        pRelleno.color = 0xFFFAFAFA.toInt()
        c.drawRoundRect(rect, 5f, 5f, pRelleno)
        pTrazo.color = if (esAlerta) COLOR_AMBAR else COLOR_BORDE
        pTrazo.strokeWidth = 0.8f
        c.drawRoundRect(rect, 5f, 5f, pTrazo)

        val pCab = paintTexto(9.5f, if (esAlerta) COLOR_AMBAR else COLOR_TEXTO, negrita = true)
        c.drawText(truncar(titulo, pCab, ANCHO_UTIL - 20f), rect.left + 10f, rect.top + 14f, pCab)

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
                c.drawText(truncar(textoIzq, pCuerpo, ANCHO_UTIL - 120f), rect.left + 25f, fy + 10f, pCuerpo)
                val colorConteo = when {
                    e.pasado -> COLOR_ROJO
                    e.lleno -> COLOR_AMBAR
                    else -> COLOR_VERDE
                }
                val pDer = paintTexto(8.5f, colorConteo, negrita = true).apply { textAlign = Paint.Align.RIGHT }
                c.drawText("${e.bocas}/${circ.limite} bocas", rect.right - 10f, fy + 10f, pDer)
                fy += altoFila
            }
        }
        y += altoBloque + 6f
    }

    private fun dibujarAvisos() {
        val avisos = obra.avisosActivos(tipos)
        if (avisos.isEmpty()) return
        asegurarEspacio(44f)
        canvas!!.drawText("AVISOS", MARGEN, y + 9f, pSeccion)
        y += 16f
        val pTitAviso = paintTexto(9f, COLOR_AMBAR, negrita = true)
        for (a in avisos) {
            val alto = 28f
            asegurarEspacio(alto + 4f)
            val c = canvas!!
            val rect = RectF(MARGEN, y, MARGEN + ANCHO_UTIL, y + alto)
            pRelleno.color = 0xFFFFFBEB.toInt()
            c.drawRoundRect(rect, 4f, 4f, pRelleno)
            pTrazo.color = COLOR_AMBAR
            pTrazo.strokeWidth = 0.7f
            c.drawRoundRect(rect, 4f, 4f, pTrazo)
            c.drawText(truncar(a.titulo, pTitAviso, ANCHO_UTIL - 16f), rect.left + 8f, rect.top + 11f, pTitAviso)
            c.drawText(truncar(a.detalle, pChico, ANCHO_UTIL - 16f), rect.left + 8f, rect.top + 22f, pChico)
            y += alto + 5f
        }
        y += 6f
    }

    private fun dibujarResumenAmbientes() {
        val resumen = obra.resumenPorAmbiente()
        asegurarEspacio(44f)

        canvas!!.drawText("RESUMEN POR AMBIENTE", MARGEN, y + 9f, pSeccion)
        y += 16f

        if (resumen.isEmpty()) {
            canvas!!.drawText("Sin ambientes cargados.", MARGEN, y + 9f, pChico)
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

        c.drawText(truncar(titulo, pCuerpoNegrita, 330f), MARGEN, y + 10f, pCuerpoNegrita)
        if (circuitoTexto.isNotEmpty()) {
            val pCirc = paintTexto(8.5f, if (circuitoTexto == "Sin circuito") COLOR_AMBAR else COLOR_GRIS).apply {
                textAlign = Paint.Align.RIGHT
            }
            c.drawText(truncar(circuitoTexto, pCirc, 180f), PAGINA_ANCHO - MARGEN, y + 10f, pCirc)
        }
        c.drawText(truncar(detalle(r.porTipo, tipos), pChico, ANCHO_UTIL), MARGEN, y + 21f, pChico)
        c.drawLine(MARGEN, y + altoFila, PAGINA_ANCHO - MARGEN, y + altoFila, pLinea)
        y += altoFila + 4f
    }

    private fun dibujarTotales() {
        val totales = obra.totales()
        val superficie = obra.ambientes.sumOf { it.superficie }
        val altoCaja = if (superficie > 0) 42f else 30f
        asegurarEspacio(altoCaja + 4f)

        val c = canvas!!
        val rect = RectF(MARGEN, y, MARGEN + ANCHO_UTIL, y + altoCaja)
        pRelleno.color = 0xFFF3F4F6.toInt()
        c.drawRoundRect(rect, 5f, 5f, pRelleno)
        c.drawRoundRect(rect, 5f, 5f, pLinea)

        c.drawText(
            truncar("TOTAL: ${detalle(totales, tipos)}", pCuerpoNegrita, ANCHO_UTIL - 20f),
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

    private fun dibujarFotosPuntos() {
        val fotos = obra.fotosParaPdf()
        if (fotos.isEmpty()) return
        val dirFotos = carpetaFotos(contexto)
        val pImagen = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val pLetra = paintTexto(7f, 0xFF0A0A0A.toInt(), negrita = true).apply { textAlign = Paint.Align.CENTER }
        val fm = pLetra.fontMetrics

        nuevaPagina(completa = false)
        canvas!!.drawText("FOTOS DE LOS PUNTOS", MARGEN, y + 9f, pSeccion)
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
        val rect = RectF(MARGEN, y, MARGEN + ANCHO_UTIL, y + altoTarjeta)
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
        val anchoTitulo = ANCHO_UTIL - 100f
        c.drawText(truncar(titulo, pCuerpoNegrita, anchoTitulo), izqTexto, cabeceraY + 10.5f, pCuerpoNegrita)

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
            c.drawText(truncar(lineaDetalle, pChico, ANCHO_UTIL - 42f), izqTexto, cabeceraY + 7f, pChico)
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
            val pFalta = paintTexto(9f, COLOR_GRIS).apply { textAlign = Paint.Align.CENTER }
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
