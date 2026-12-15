package io.github.neflim.electrodefra.nucleo

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Guarda todo en la carpeta privada de la app (`datos.json`, `fondos/` y `fotos/`),
 * con copias de respaldo diarias y exportación/restauración completa en `.zip` (y lectura de `.json` viejos).
 */
class Almacen(private val carpeta: File) {
    private val archivo = File(carpeta, "datos.json")
    private val respaldos = File(carpeta, "respaldos")
    private val carpetaFondos = File(carpeta, "fondos")
    private val carpetaFotos = File(carpeta, "fotos")

    /** Si el archivo está dañado lanza [Aviso] y no lo toca. */
    fun cargar(): Libro {
        if (!archivo.exists()) return Libro()
        return try {
            libroDesdeJson(archivo.readText())
        } catch (e: Aviso) {
            throw e
        } catch (e: Exception) {
            throw Aviso("El archivo de datos está dañado. No se modificó.")
        }
    }

    fun guardar(libro: Libro) {
        respaldarDelDia()
        escribir(libro)
    }

    /** Escribe una copia completa en `.zip` con `datos.json`, fondos de plano y fotos de puntos. */
    fun exportarZip(libro: Libro, salida: OutputStream) {
        ZipOutputStream(salida).use { zip ->
            zip.putNextEntry(ZipEntry("datos.json"))
            zip.write(libro.aJson().toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            val fondos = libro.obras.mapNotNull { it.fondo?.archivo }.distinct()
            for (nombre in fondos) {
                val f = File(carpetaFondos, nombre)
                if (f.isFile) agregarArchivoAlZip(zip, "fondos/$nombre", f)
            }

            val fotos = libro.obras.flatMap { it.puntos }.flatMap { it.fotos }.distinct()
            for (nombre in fotos) {
                val f = File(carpetaFotos, nombre)
                if (f.isFile) agregarArchivoAlZip(zip, "fotos/$nombre", f)
            }
        }
    }

    /**
     * Restaura una copia desde un stream: detecta automáticamente si es un `.zip` completo
     * o un `.json` viejo, guardando antes un respaldo de lo que había.
     */
    fun restaurar(entrada: InputStream): Libro {
        carpeta.mkdirs()
        val temporal = File(carpeta, "restaurar-${System.currentTimeMillis()}.tmp")
        try {
            FileOutputStream(temporal).use { out -> entrada.copyTo(out) }
            return if (esZip(temporal)) {
                restaurarZip(temporal)
            } else {
                val texto = temporal.readText(Charsets.UTF_8).removePrefix("\uFEFF")
                restaurar(texto)
            }
        } finally {
            if (temporal.exists()) temporal.delete()
        }
    }

    /** Reemplaza todo por una copia en JSON elegida por la persona, guardando antes lo que había. */
    fun restaurar(texto: String): Libro {
        val libro = try {
            libroDesdeJson(texto)
        } catch (e: Aviso) {
            throw e
        } catch (e: Exception) {
            throw Aviso("Ese archivo no es una copia de Electro Defra")
        }
        respaldarAntesDeRestaurar()
        escribir(libro)
        return libro
    }

    private fun restaurarZip(archivoZip: File): Libro {
        val dirTemp = File(carpeta, "extraer-${System.currentTimeMillis()}")
        val fondosTemp = File(dirTemp, "fondos")
        val fotosTemp = File(dirTemp, "fotos")
        var jsonTexto: String? = null
        try {
            ZipInputStream(FileInputStream(archivoZip)).use { zip ->
                var entrada = zip.nextEntry
                while (entrada != null) {
                    if (!entrada.isDirectory) {
                        val ruta = entrada.name.replace('\\', '/').trimStart('/')
                        when {
                            ruta == "datos.json" -> {
                                jsonTexto = zip.readBytes().decodeToString().removePrefix("\uFEFF")
                            }
                            ruta.startsWith("fondos/") -> {
                                val nombre = nombreSeguro(ruta.removePrefix("fondos/"))
                                if (nombre != null) {
                                    fondosTemp.mkdirs()
                                    FileOutputStream(File(fondosTemp, nombre)).use { zip.copyTo(it) }
                                }
                            }
                            ruta.startsWith("fotos/") -> {
                                val nombre = nombreSeguro(ruta.removePrefix("fotos/"))
                                if (nombre != null) {
                                    fotosTemp.mkdirs()
                                    FileOutputStream(File(fotosTemp, nombre)).use { zip.copyTo(it) }
                                }
                            }
                        }
                    }
                    zip.closeEntry()
                    entrada = zip.nextEntry
                }
            }
            val texto = jsonTexto ?: throw Aviso("Ese archivo no es una copia de Electro Defra")
            val libro = try {
                libroDesdeJson(texto)
            } catch (e: Aviso) {
                throw e
            } catch (e: Exception) {
                throw Aviso("Ese archivo no es una copia de Electro Defra")
            }

            // Solo después de validar el contenido del ZIP respaldamos y reemplazamos los datos reales.
            respaldarAntesDeRestaurar()
            reemplazarCarpeta(fondosTemp, carpetaFondos)
            reemplazarCarpeta(fotosTemp, carpetaFotos)
            escribir(libro)
            return libro
        } catch (e: Aviso) {
            throw e
        } catch (e: Exception) {
            throw Aviso("Ese archivo no es una copia de Electro Defra")
        } finally {
            dirTemp.deleteRecursively()
        }
    }

    /** Guarda un respaldo completo `.zip` de lo que había en disco antes de restaurar encima. */
    private fun respaldarAntesDeRestaurar() {
        val tieneFondos = carpetaFondos.listFiles()?.isNotEmpty() == true
        val tieneFotos = carpetaFotos.listFiles()?.isNotEmpty() == true
        if (!archivo.exists() && !tieneFondos && !tieneFotos) return
        respaldos.mkdirs()
        val marca = System.currentTimeMillis()
        var respaldo = File(respaldos, "antes-de-restaurar-$marca-00.zip")
        var n = 1
        while (respaldo.exists()) {
            respaldo = File(respaldos, "antes-de-restaurar-$marca-${n.toString().padStart(2, '0')}.zip")
            n++
        }
        ZipOutputStream(FileOutputStream(respaldo)).use { zip ->
            if (archivo.isFile) agregarArchivoAlZip(zip, "datos.json", archivo)
            carpetaFondos.listFiles()?.filter { it.isFile }?.forEach {
                agregarArchivoAlZip(zip, "fondos/${it.name}", it)
            }
            carpetaFotos.listFiles()?.filter { it.isFile }?.forEach {
                agregarArchivoAlZip(zip, "fotos/${it.name}", it)
            }
        }
        recortarRespaldos("antes-de-restaurar-", ".zip", MAX_RESPALDOS_RESTAURACION)
    }

    private fun reemplazarCarpeta(origen: File, destino: File) {
        if (destino.exists()) {
            destino.listFiles()?.forEach { it.deleteRecursively() }
        }
        val archivos = origen.listFiles()?.filter { it.isFile }.orEmpty()
        if (archivos.isEmpty()) return
        destino.mkdirs()
        for (f in archivos) {
            f.copyTo(File(destino, f.name), overwrite = true)
        }
    }

    /** Una copia por día, tomada antes del primer cambio de ese día. */
    private fun respaldarDelDia() {
        if (!archivo.exists()) return
        respaldos.mkdirs()
        val copia = File(respaldos, "datos-${LocalDate.now()}.json")
        if (!copia.exists()) {
            archivo.copyTo(copia)
            recortarRespaldos("datos-", ".json", MAX_RESPALDOS_DIARIOS)
        }
    }

    /** Conserva solo los últimos [maximo] respaldos de ese tipo para no llenar el celular. */
    private fun recortarRespaldos(prefijo: String, sufijo: String, maximo: Int) {
        val lista = respaldos.listFiles { f ->
            f.isFile && f.name.startsWith(prefijo) && f.name.endsWith(sufijo)
        }?.sortedByDescending { it.name } ?: return
        for (viejo in lista.drop(maximo)) {
            viejo.delete()
        }
    }

    /** Escribe aparte y recién ahí reemplaza, así un corte no deja los datos por la mitad. */
    private fun escribir(libro: Libro) {
        carpeta.mkdirs()
        val temporal = File(carpeta, "datos.json.tmp")
        FileOutputStream(temporal).use {
            it.write(libro.aJson().toByteArray(Charsets.UTF_8))
            it.fd.sync()
        }
        try {
            Files.move(
                temporal.toPath(),
                archivo.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temporal.toPath(), archivo.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    companion object {
        const val MAX_RESPALDOS_DIARIOS = 14
        const val MAX_RESPALDOS_RESTAURACION = 3
    }
}

private fun esZip(archivo: File): Boolean {
    if (archivo.length() < 2) return false
    FileInputStream(archivo).use {
        val b0 = it.read()
        val b1 = it.read()
        return b0 == 0x50 && b1 == 0x4B // 'P', 'K'
    }
}

/** Acepta solo un nombre de archivo simple (sin subcarpetas ni `..`, protección contra Zip Slip). */
private fun nombreSeguro(nombre: String): String? {
    if (nombre.isBlank() || '/' in nombre || '\\' in nombre || nombre == "." || nombre == ".." || nombre.contains("..")) {
        return null
    }
    return nombre
}

private fun agregarArchivoAlZip(zip: ZipOutputStream, ruta: String, archivo: File) {
    zip.putNextEntry(ZipEntry(ruta))
    FileInputStream(archivo).use { it.copyTo(zip) }
    zip.closeEntry()
}
