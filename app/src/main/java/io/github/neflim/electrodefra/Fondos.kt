package io.github.neflim.electrodefra

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.neflim.electrodefra.nucleo.Aviso
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.math.max
import kotlin.math.roundToInt

// Importa, orienta y achica la foto del plano en papel a filesDir/fondos/<obraId>.jpg.

const val MAX_LADO_FONDO = 2000
private const val CALIDAD_JPG = 85

/** Datos de una foto recién copiada a la carpeta de fondos. */
data class FondoImportado(val archivo: String, val anchoPx: Int, val altoPx: Int)

fun carpetaFondos(contexto: Context): File = File(contexto.filesDir, "fondos")

/**
 * Copia la imagen elegida a `filesDir/fondos/<obraId>.jpg`, corrigiendo la orientación EXIF
 * y achicándola a [MAX_LADO_FONDO] px en su lado mayor para que ocupe poco lugar y memoria.
 */
fun importarFondo(contexto: Context, obraId: Long, uri: Uri): FondoImportado {
    val resolver = contexto.contentResolver

    // 1. Leer orientación EXIF (las fotos de cámara suelen venir giradas 90°).
    val orientacion = try {
        resolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
            ?: ExifInterface.ORIENTATION_NORMAL
    } catch (_: Exception) {
        ExifInterface.ORIENTATION_NORMAL
    }

    // 2. Medir dimensiones originales sin cargar la imagen entera en RAM.
    val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, limites) }
        ?: throw Aviso("No se pudo abrir la imagen elegida")
    if (limites.outWidth <= 0 || limites.outHeight <= 0) {
        throw Aviso("Ese archivo no es una imagen válida")
    }

    var muestra = 1
    val ladoOriginal = max(limites.outWidth, limites.outHeight)
    while (ladoOriginal / (muestra * 2) >= MAX_LADO_FONDO) {
        muestra *= 2
    }

    // 3. Decodificar ya reducida y aplicar rotación/espejado si correspondía.
    val decodificado = resolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestra })
    } ?: throw Aviso("No se pudo leer la imagen")

    val orientado = aplicarOrientacion(decodificado, orientacion)
    if (orientado !== decodificado) decodificado.recycle()

    // 4. Achicar exactamente a MAX_LADO_FONDO si todavía supera ese tamaño.
    val lado = max(orientado.width, orientado.height)
    val finalBitmap = if (lado > MAX_LADO_FONDO) {
        val factor = MAX_LADO_FONDO.toFloat() / lado
        val nuevoAncho = (orientado.width * factor).roundToInt().coerceAtLeast(1)
        val nuevoAlto = (orientado.height * factor).roundToInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(orientado, nuevoAncho, nuevoAlto, true).also {
            if (it !== orientado) orientado.recycle()
        }
    } else {
        orientado
    }

    val anchoFinal = finalBitmap.width
    val altoFinal = finalBitmap.height
    val nombre = "$obraId.jpg"
    val carpeta = carpetaFondos(contexto).apply { mkdirs() }
    val destino = File(carpeta, nombre)
    val temporal = File(carpeta, "$nombre.tmp")
    try {
        FileOutputStream(temporal).use { out ->
            if (!finalBitmap.compress(Bitmap.CompressFormat.JPEG, CALIDAD_JPG, out)) {
                throw Aviso("No se pudo guardar la foto")
            }
            out.fd.sync()
        }
        Files.move(
            temporal.toPath(),
            destino.toPath(),
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE,
        )
    } finally {
        finalBitmap.recycle()
        if (temporal.exists()) temporal.delete()
    }
    return FondoImportado(nombre, anchoFinal, altoFinal)
}

/** Carga la foto desde `filesDir/fondos/`, o devuelve `null` si el archivo no está en este celular. */
fun cargarBitmapFondo(contexto: Context, archivo: String): ImageBitmap? {
    val f = File(carpetaFondos(contexto), archivo)
    if (!f.exists()) return null
    return BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap()
}

/** Borra el archivo local de la foto si existe. */
fun borrarArchivoFondo(contexto: Context, archivo: String?) {
    if (archivo.isNullOrBlank()) return
    val f = File(carpetaFondos(contexto), archivo)
    if (f.exists()) f.delete()
}

private fun aplicarOrientacion(bitmap: Bitmap, orientacion: Int): Bitmap {
    val matriz = Matrix()
    when (orientacion) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matriz.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matriz.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matriz.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matriz.preScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matriz.preScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matriz.postRotate(90f)
            matriz.preScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matriz.postRotate(270f)
            matriz.preScale(-1f, 1f)
        }
        else -> return bitmap
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matriz, true)
}
