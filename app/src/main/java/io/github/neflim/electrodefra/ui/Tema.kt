package io.github.neflim.electrodefra.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import io.github.neflim.electrodefra.nucleo.CANTIDAD_COLORES

/** Cómo se elige el tema de la app: según el teléfono, siempre oscuro o siempre claro. */
enum class ModoTema(val etiqueta: String, val codigo: String) {
    Sistema("Automático", "sistema"),
    Oscuro("Oscuro", "oscuro"),
    Claro("Claro", "claro");

    companion object {
        fun desdeCodigo(codigo: String?): ModoTema =
            entries.firstOrNull { it.codigo == codigo } ?: Sistema
    }
}

/** Colores semánticos de Electro Defra (estilo Plano Técnico) para modo oscuro y modo claro. */
data class Colores(
    val esOscuro: Boolean,
    val fondo: Color,
    val panel: Color,
    val superficie: Color,
    val campo: Color,
    val borde: Color,
    val bordeFuerte: Color,
    val texto: Color,
    val textoSuave: Color,
    val gris: Color,
    val acento: Color,
    val sobreAcento: Color,
    val ok: Color,
    val aviso: Color,
    val error: Color,
    val insigniaFondo: Color,
    val insigniaRayo: Color,
    val planoFondo: Color,
    val grillaFina: Color,
    val grillaFuerte: Color,
    val ambienteVacio: Color,
    val ambienteBorde: Color,
    val flotante: Color,
    val etiquetaFondo: Color,
    val barraFondo: Color,
    val rielBarra: Color,
    val deshabilitado: Color,
    val marcaBorde: Color,
    val marcaManual: Color,
)

val ColoresOscuro = Colores(
    esOscuro = true,
    fondo = Color(0xFF0B1017),
    panel = Color(0xFF131B26),
    superficie = Color(0xFF1B2636),
    campo = Color(0xFF0E1520),
    borde = Color(0xFF243449),
    bordeFuerte = Color(0xFF334763),
    texto = Color(0xFFF0F6FC),
    textoSuave = Color(0xFFC9D7E8),
    gris = Color(0xFF8FA3BC),
    acento = Color(0xFF38BDF8),
    sobreAcento = Color(0xFF08121E),
    ok = Color(0xFF34D399),
    aviso = Color(0xFFF5B942),
    error = Color(0xFFF87171),
    insigniaFondo = Color(0xFF272010),
    insigniaRayo = Color(0xFFF5B942),
    planoFondo = Color(0xFF080D14),
    grillaFina = Color(0xFF132030),
    grillaFuerte = Color(0xFF20334C),
    ambienteVacio = Color(0xFF101722),
    ambienteBorde = Color(0xFF5A6E87),
    flotante = Color(0xEB131B26),
    etiquetaFondo = Color(0xEB0E1520),
    barraFondo = Color(0xFF111822),
    rielBarra = Color(0xFF202E40),
    deshabilitado = Color(0xFF47576C),
    marcaBorde = Color(0xFF080D14),
    marcaManual = Color(0xFFF0F6FC),
)

val ColoresClaro = Colores(
    esOscuro = false,
    fondo = Color(0xFFF2F6FA),
    panel = Color(0xFFFFFFFF),
    superficie = Color(0xFFE6EEF7),
    campo = Color(0xFFF8FAFD),
    borde = Color(0xFFCFDCEB),
    bordeFuerte = Color(0xFFB3C5DC),
    texto = Color(0xFF0F172A),
    textoSuave = Color(0xFF334155),
    gris = Color(0xFF53657B),
    acento = Color(0xFF0284C7),
    sobreAcento = Color(0xFFFFFFFF),
    ok = Color(0xFF15803D),
    aviso = Color(0xFFB45309),
    error = Color(0xFFB91C1C),
    insigniaFondo = Color(0xFFFEF3C7),
    insigniaRayo = Color(0xFFB45309),
    planoFondo = Color(0xFFFAFBFD),
    grillaFina = Color(0xFFE3ECF6),
    grillaFuerte = Color(0xFFC4D5E8),
    ambienteVacio = Color(0xFFF1F5F9),
    ambienteBorde = Color(0xFF64748B),
    flotante = Color(0xF2FFFFFF),
    etiquetaFondo = Color(0xF5FFFFFF),
    barraFondo = Color(0xFFFFFFFF),
    rielBarra = Color(0xFFDCE6F1),
    deshabilitado = Color(0xFF94A3B8),
    marcaBorde = Color(0xFF1E293B),
    marcaManual = Color(0xFF0F172A),
)

/** Negro de alto contraste para letras sobre los círculos de la paleta. */
val Negro = Color(0xFF0A0A0A)

val LocalColores = staticCompositionLocalOf { ColoresOscuro }

/** Colores del tema activo (oscuro o claro). */
val colores: Colores
    @Composable
    @ReadOnlyComposable
    get() = LocalColores.current

/**
 * Los colores para elegir en puntos y circuitos. Los datos guardan solo la
 * posición, así que el orden no se cambia: se agregan al final.
 */
val Paleta = listOf(
    Color(0xFF4CB8FF), // azul (luz)
    Color(0xFF6EE7A8), // verde (térmica)
    Color(0xFFFB923C), // naranja (toma)
    Color(0xFFB084F5), // violeta (llave)
    Color(0xFFFF8C97), // rojo (toma especial)
    Color(0xFFF5B942), // ámbar
    Color(0xFFF472B6), // rosa
    Color(0xFF2DD4BF), // turquesa
).also { check(it.size == CANTIDAD_COLORES) }

val NombresColores = listOf("Azul", "Verde", "Naranja", "Violeta", "Rojo", "Ámbar", "Rosa", "Turquesa")

fun color(indice: Int): Color = Paleta[indice.mod(Paleta.size)]

/** Versión de un color de la paleta pensada para trazos y textos (más profunda en modo claro). */
fun colorDeTrazo(indice: Int, oscuro: Boolean): Color {
    val base = color(indice)
    if (oscuro) return base
    return Color(base.red * 0.68f, base.green * 0.68f, base.blue * 0.68f, base.alpha)
}

@Composable
fun Tema(oscuro: Boolean = true, contenido: @Composable () -> Unit) {
    val c = if (oscuro) ColoresOscuro else ColoresClaro
    val esquema = if (oscuro) {
        darkColorScheme(
            primary = c.acento,
            onPrimary = c.sobreAcento,
            primaryContainer = c.superficie,
            onPrimaryContainer = c.texto,
            secondaryContainer = c.superficie,
            onSecondaryContainer = c.texto,
            background = c.fondo,
            onBackground = c.texto,
            surface = c.panel,
            onSurface = c.texto,
            onSurfaceVariant = c.gris,
            surfaceContainerHigh = c.panel,
            surfaceContainerHighest = c.superficie,
            outline = c.bordeFuerte,
            error = c.error,
        )
    } else {
        lightColorScheme(
            primary = c.acento,
            onPrimary = c.sobreAcento,
            primaryContainer = c.superficie,
            onPrimaryContainer = c.texto,
            secondaryContainer = c.superficie,
            onSecondaryContainer = c.texto,
            background = c.fondo,
            onBackground = c.texto,
            surface = c.panel,
            onSurface = c.texto,
            onSurfaceVariant = c.gris,
            surfaceContainerHigh = c.panel,
            surfaceContainerHighest = c.superficie,
            outline = c.bordeFuerte,
            error = c.error,
        )
    }
    CompositionLocalProvider(LocalColores provides c) {
        MaterialTheme(colorScheme = esquema, content = contenido)
    }
}
