package io.github.neflim.electrodefra

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import io.github.neflim.electrodefra.nucleo.Aviso
import io.github.neflim.electrodefra.nucleo.InfoActualizacion
import io.github.neflim.electrodefra.nucleo.URL_ULTIMO_RELEASE
import io.github.neflim.electrodefra.nucleo.esVersionMasNueva
import io.github.neflim.electrodefra.nucleo.parsearReleaseGitHub
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

// Consulta GitHub Releases y descarga el APK oficial sin librerías externas.

private const val TIMEOUT_CONEXION_MS = 10_000
private const val TIMEOUT_LECTURA_MS = 20_000

/** Busca el último release en GitHub; devuelve `null` si ya estás al día. */
fun consultarActualizacionDisponible(): InfoActualizacion? {
    val conexion = (URL(URL_ULTIMO_RELEASE).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = TIMEOUT_CONEXION_MS
        readTimeout = TIMEOUT_LECTURA_MS
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "ElectroDefra/${BuildConfig.VERSION_NAME}")
    }
    try {
        val codigo = conexion.responseCode
        if (codigo == HttpURLConnection.HTTP_NOT_FOUND) return null
        if (codigo !in 200..299) {
            throw Aviso("GitHub respondió con error $codigo al buscar actualizaciones")
        }
        val cuerpo = conexion.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val info = parsearReleaseGitHub(cuerpo) ?: return null
        return if (esVersionMasNueva(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE, info.tag)) info else null
    } finally {
        conexion.disconnect()
    }
}

/** Descarga el APK a `cacheDir/actualizaciones/` limpiando versiones anteriores. */
fun descargarApkActualizacion(
    contexto: Context,
    info: InfoActualizacion,
    alAvanzar: (descargados: Long, total: Long) -> Unit,
): File {
    val carpeta = File(contexto.cacheDir, "actualizaciones").apply { mkdirs() }
    val nombreLimpio = "electro-defra-${info.tag.replace(Regex("[^A-Za-z0-9._-]"), "_")}.apk"
    val destino = File(carpeta, nombreLimpio)
    val temporal = File(carpeta, "$nombreLimpio.part")

    // Limpia APKs viejos para no acumular megas en caché.
    carpeta.listFiles()?.forEach { f ->
        if (f.isFile && f.name != destino.name) f.delete()
    }

    val conexion = (URL(info.urlApk).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        instanceFollowRedirects = true
        connectTimeout = TIMEOUT_CONEXION_MS
        readTimeout = TIMEOUT_LECTURA_MS
        setRequestProperty("User-Agent", "ElectroDefra/${BuildConfig.VERSION_NAME}")
    }
    try {
        val codigo = conexion.responseCode
        if (codigo !in 200..299) {
            throw Aviso("No se pudo descargar el APK (HTTP $codigo)")
        }
        val total = conexion.contentLengthLong.takeIf { it > 0L } ?: info.tamanoBytes
        var leidos = 0L
        conexion.inputStream.use { entrada ->
            FileOutputStream(temporal).use { salida ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val n = entrada.read(buffer)
                    if (n <= 0) break
                    salida.write(buffer, 0, n)
                    leidos += n
                    alAvanzar(leidos, total)
                }
                salida.fd.sync()
            }
        }
        if (leidos < 1024L || !esArchivoApkValido(temporal)) {
            temporal.delete()
            throw Aviso("El archivo descargado no parece un APK válido")
        }
        if (destino.exists()) destino.delete()
        if (!temporal.renameTo(destino)) {
            temporal.copyTo(destino, overwrite = true)
            temporal.delete()
        }
        return destino
    } catch (e: Exception) {
        if (temporal.exists()) temporal.delete()
        throw e
    } finally {
        conexion.disconnect()
    }
}

/** Verifica firma mágica ZIP (`PK`) del APK descargado. */
private fun esArchivoApkValido(archivo: File): Boolean {
    if (!archivo.exists() || archivo.length() < 4L) return false
    val cabecera = ByteArray(2)
    val leidos = archivo.inputStream().use { it.read(cabecera) }
    return leidos == 2 && cabecera[0] == 'P'.code.toByte() && cabecera[1] == 'K'.code.toByte()
}

/**
 * Abre el instalador de Android con el APK descargado.
 * Si falta el permiso de «Instalar apps desconocidas», lleva al ajuste correspondiente y devuelve `false`.
 */
fun abrirInstaladorApk(contexto: Context, apk: File): Boolean {
    if (!contexto.packageManager.canRequestPackageInstalls()) {
        val ajuste = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${contexto.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        contexto.startActivity(ajuste)
        return false
    }
    val uri = FileProvider.getUriForFile(contexto, "${contexto.packageName}.archivos", apk)
    val intento = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    contexto.startActivity(intento)
    return true
}
