package io.github.neflim.electrodefra

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import io.github.neflim.electrodefra.nucleo.Aviso
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.math.max
import kotlin.math.roundToInt

// Importa, orienta y achica imágenes locales:
// - fondos de plano en filesDir/fondos/<obraId>.jpg (máx. 2000 px)
// - fotos de puntos en filesDir/fotos/<puntoId>-<n>.jpg (máx. 1600 px)

const val MAX_LADO_FONDO = 2000
const val MAX_LADO_FOTO_PUNTO = 1600
private const val CALIDAD_JPG = 85

/** Datos de una foto recién copiada a la carpeta privada de la app. */
data class FondoImportado(val archivo: String, val anchoPx: Int, val altoPx: Int)

fun carpetaFondos(contexto: Context): File = File(contexto.filesDir, "fondos")
fun carpetaFotos(contexto: Context): File = File(contexto.filesDir, "fotos")

/**
 * Copia la imagen elegida a `filesDir/fondos/<obraId>.jpg`, corrigiendo la orientación EXIF
 * y achicándola a [MAX_LADO_FONDO] px en su lado mayor.
 */
fun importarFondo(contexto: Context, obraId: Long, uri: Uri): FondoImportado {
    val nombre = "$obraId.jpg"
    val (w, h) = importarImagen(contexto, uri, carpetaFondos(contexto), nombre, MAX_LADO_FONDO)
    return FondoImportado(nombre, w, h)
}

/**
 * Copia la foto elegida o recién sacada a `filesDir/fotos/<nombre>`, corrigiendo EXIF
 * y achicándola a [MAX_LADO_FOTO_PUNTO] px en su lado mayor.
 */
fun importarFotoPunto(contexto: Context, uri: Uri, nombreArchivo: String): String {
    importarImagen(contexto, uri, carpetaFotos(contexto), nombreArchivo, MAX_LADO_FOTO_PUNTO)
    return nombreArchivo
}

/** Crea un archivo temporal en `cacheDir/camara/` y su Uri de FileProvider para `TakePicture`. */
fun crearDestinoCamara(contexto: Context): Pair<File, Uri> {
    val carpeta = File(contexto.cacheDir, "camara").apply { mkdirs() }
    val corte = System.currentTimeMillis() - 60 * 60 * 1000L
    carpeta.listFiles()?.forEach { if (it.isFile && it.lastModified() < corte) it.delete() }
    val archivo = File(carpeta, "captura-${System.currentTimeMillis()}.jpg")
    val uri = FileProvider.getUriForFile(contexto, "${contexto.packageName}.archivos", archivo)
    return archivo to uri
}

/** Carga la foto de fondo desde `filesDir/fondos/`, o `null` si no existe. */
fun cargarBitmapFondo(contexto: Context, archivo: String): ImageBitmap? =
    cargarBitmapEn(carpetaFondos(contexto), archivo, maxLado = 0)

/** Carga una foto de punto desde `filesDir/fotos/` (con [maxLado] > 0 decodifica miniatura liviana). */
fun cargarBitmapFotoPunto(contexto: Context, archivo: String, maxLado: Int = 0): ImageBitmap? =
    cargarBitmapEn(carpetaFotos(contexto), archivo, maxLado)

fun borrarArchivoFondo(contexto: Context, archivo: String?) {
    if (archivo.isNullOrBlank()) return
    File(carpetaFondos(contexto), archivo).takeIf { it.exists() }?.delete()
}

fun borrarArchivoFotoPunto(contexto: Context, archivo: String?) {
    if (archivo.isNullOrBlank()) return
    File(carpetaFotos(contexto), archivo).takeIf { it.exists() }?.delete()
}

private fun cargarBitmapEn(carpeta: File, archivo: String, maxLado: Int): ImageBitmap? {
    val f = File(carpeta, archivo)
    if (!f.exists()) return null
    val opts = BitmapFactory.Options()
    if (maxLado > 0) {
        opts.inJustDecodeBounds = true
        BitmapFactory.decodeFile(f.absolutePath, opts)
        val lado = max(opts.outWidth, opts.outHeight)
        var muestra = 1
        while (lado / (muestra * 2) >= maxLado) muestra *= 2
        opts.inJustDecodeBounds = false
        opts.inSampleSize = muestra
    }
    return BitmapFactory.decodeFile(f.absolutePath, opts)?.asImageBitmap()
}

private fun importarImagen(
    contexto: Context,
    uri: Uri,
    carpeta: File,
    nombre: String,
    maxLado: Int,
): Pair<Int, Int> {
    val resolver = contexto.contentResolver

    // 1. Leer orientación EXIF (las fotos de cámara suelen venir giradas 90°).
    val orientacion = try {
        resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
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
    while (ladoOriginal / (muestra * 2) >= maxLado) {
        muestra *= 2
    }

    // 3. Decodificar ya reducida y aplicar rotación/espejado si correspondía.
    val decodificado = resolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestra })
    } ?: throw Aviso("No se pudo leer la imagen")

    val orientado = aplicarOrientacion(decodificado, orientacion)
    if (orientado !== decodificado) decodificado.recycle()

    // 4. Achicar exactamente a maxLado si todavía supera ese tamaño.
    val lado = max(orientado.width, orientado.height)
    val finalBitmap = if (lado > maxLado) {
        val factor = maxLado.toFloat() / lado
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
    carpeta.mkdirs()
    val destino = File(carpeta, nombre)
    val temporal = File(carpeta, "$nombre.tmp")
    try {
        FileOutputStream(temporal).use { out ->
            if (!finalBitmap.compress(Bitmap.CompressFormat.JPEG, CALIDAD_JPG, out)) {
                throw Aviso("No se pudo guardar la foto")
            }
            out.fd.sync()
        }
        try {
            Files.move(
                temporal.toPath(),
                destino.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temporal.toPath(), destino.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    } finally {
        finalBitmap.recycle()
        if (temporal.exists()) temporal.delete()
    }
    return anchoFinal to altoFinal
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
