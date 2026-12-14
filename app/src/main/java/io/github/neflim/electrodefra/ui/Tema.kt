package io.github.neflim.electrodefra.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.neflim.electrodefra.nucleo.CANTIDAD_COLORES

// Los mismos colores que Cuentas Claras y la Mezcladora.
val Fondo = Color(0xFF000000)
val Panel = Color(0xFF111111)
val Borde = Color(0xFF262626)
val Texto = Color(0xFFEDEDED)
val Gris = Color(0xFF8A8A8A)
val Ambar = Color(0xFFF5B942)
val Rojo = Color(0xFFFF8C97)
val Verde = Color(0xFF6EE7A8)
val Blanco = Color(0xFFF2F2F2)
val Negro = Color(0xFF0A0A0A)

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

@Composable
fun Tema(contenido: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Blanco,
            onPrimary = Negro,
            primaryContainer = Color(0xFF2E2E2E),
            onPrimaryContainer = Texto,
            secondaryContainer = Color(0xFF2E2E2E),
            onSecondaryContainer = Texto,
            background = Fondo,
            onBackground = Texto,
            surface = Panel,
            onSurface = Texto,
            onSurfaceVariant = Gris,
            surfaceContainerHigh = Color(0xFF161616),
            surfaceContainerHighest = Color(0xFF222222),
            outline = Color(0xFF3A3A3A),
            error = Rojo,
        ),
        content = contenido,
    )
}
