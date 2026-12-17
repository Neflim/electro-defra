package io.github.neflim.electrodefra.nucleo

import org.json.JSONObject

const val URL_ULTIMO_RELEASE = "https://api.github.com/repos/Neflim/electro-defra/releases/latest"
private const val PREFIJO_URL_APK_CONFIABLE = "https://github.com/Neflim/electro-defra/"
private val REGEX_VERSION = Regex("""^v?(\d+)\.(\d+)(?:\.(\d+))?(?:-build\.(\d+))?$""", RegexOption.IGNORE_CASE)

/** Versión semántica + número de compilación (ej. `1.4.0-build.25`). */
data class VersionApp(
    val mayor: Int,
    val menor: Int,
    val parche: Int,
    val compilacion: Int = 0,
) : Comparable<VersionApp> {
    override fun compareTo(other: VersionApp): Int {
        if (mayor != other.mayor) return mayor.compareTo(other.mayor)
        if (menor != other.menor) return menor.compareTo(other.menor)
        if (parche != other.parche) return parche.compareTo(other.parche)
        return compilacion.compareTo(other.compilacion)
    }

    fun visible(): String = "$mayor.$menor.$parche"
}

/** Datos útiles de un release publicado en GitHub. */
data class InfoActualizacion(
    val tag: String,
    val versionVisible: String,
    val urlApk: String,
    val tamanoBytes: Long,
    val notas: String = "",
)

/** Parsea etiquetas como `v1.4.0-build.25`, `1.4.0-build.1` o `v1.4.0`. */
fun parsearVersion(texto: String): VersionApp? {
    val m = REGEX_VERSION.matchEntire(texto.trim()) ?: return null
    val mayor = m.groupValues[1].toIntOrNull() ?: return null
    val menor = m.groupValues[2].toIntOrNull() ?: return null
    val parche = m.groupValues[3].ifEmpty { "0" }.toIntOrNull() ?: return null
    val comp = m.groupValues[4].ifEmpty { "0" }.toIntOrNull() ?: return null
    return VersionApp(mayor, menor, parche, comp)
}

/** `true` si [candidataTag] es estrictamente más nueva que la versión instalada. */
fun esVersionMasNueva(instaladaNombre: String, instaladaCodigo: Int, candidataTag: String): Boolean {
    val actualBase = parsearVersion(instaladaNombre) ?: return false
    val actual = actualBase.copy(compilacion = maxOf(actualBase.compilacion, instaladaCodigo.coerceAtLeast(0)))
    val candidata = parsearVersion(candidataTag) ?: return false
    return candidata > actual
}

/**
 * Extrae el APK oficial desde la respuesta JSON de `/releases/latest` de GitHub.
 * Ignora borradores, prereleases y URLs fuera del repositorio oficial.
 */
fun parsearReleaseGitHub(jsonTexto: String): InfoActualizacion? {
    val raiz = try {
        JSONObject(jsonTexto)
    } catch (_: Exception) {
        return null
    }
    if (raiz.optBoolean("draft", false) || raiz.optBoolean("prerelease", false)) return null
    val tag = raiz.optString("tag_name", "").trim()
    val version = parsearVersion(tag) ?: return null
    val assets = raiz.optJSONArray("assets") ?: return null

    var mejorUrl: String? = null
    var mejorTamano = 0L
    for (i in 0 until assets.length()) {
        val asset = assets.optJSONObject(i) ?: continue
        val nombre = asset.optString("name", "").trim()
        val url = asset.optString("browser_download_url", "").trim()
        if (!nombre.endsWith(".apk", ignoreCase = true)) continue
        if (!url.startsWith(PREFIJO_URL_APK_CONFIABLE)) continue
        val tamano = asset.optLong("size", 0L).coerceAtLeast(0L)
        val esPreferido = nombre.equals("electro-defra.apk", ignoreCase = true)
        if (esPreferido || mejorUrl == null) {
            mejorUrl = url
            mejorTamano = tamano
            if (esPreferido) break
        }
    }
    val urlFinal = mejorUrl ?: return null
    return InfoActualizacion(
        tag = tag,
        versionVisible = version.visible(),
        urlApk = urlFinal,
        tamanoBytes = mejorTamano,
        notas = raiz.optString("body", "").trim(),
    )
}
