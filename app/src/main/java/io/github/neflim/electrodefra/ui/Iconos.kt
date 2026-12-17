package io.github.neflim.electrodefra.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

// Trazos de Lucide (licencia ISC), como en las otras apps.
private fun icono(nombre: String, vararg trazos: String): ImageVector {
    val vector = ImageVector.Builder(nombre, 24.dp, 24.dp, 24f, 24f)
    for (trazo in trazos) {
        vector.addPath(
            pathData = PathParser().parsePathString(trazo).toNodes(),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    return vector.build()
}

object Iconos {
    val Mas = icono("mas", "M5 12h14", "M12 5v14")
    val Atras = icono("atras", "m12 19-7-7 7-7", "M19 12H5")
    val Cerrar = icono("cerrar", "M18 6 6 18", "m6 6 12 12")
    val Ajustes = icono(
        "ajustes",
        "M21 4H14", "M10 4H3", "M21 12H12", "M8 12H3", "M21 20H16", "M12 20H3",
        "M14 2v4", "M8 10v4", "M16 18v4",
    )
    val Lapiz = icono(
        "lapiz",
        "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z",
        "m15 5 4 4",
    )
    val Tacho = icono(
        "tacho",
        "M3 6h18", "M19 6v14c0 1-1 2-2 2H7c-1 0-2-1-2-2V6", "M8 6V4c0-1 1-2 2-2h4c1 0 2 1 2 2v2",
    )
    /** Plano: una grilla con ambientes. */
    val Plano = icono(
        "plano",
        "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z",
        "M3 9h18", "M9 21V9",
    )
    /** Circuitos: un rayo. */
    val Rayo = icono(
        "rayo",
        "M4 14a1 1 0 0 1-.78-1.63l9.9-10.2a.5.5 0 0 1 .86.46l-1.92 6.02A1 1 0 0 0 13 10h7a1 1 0 0 1 .78 1.63l-9.9 10.2a.5.5 0 0 1-.86-.46l1.92-6.02A1 1 0 0 0 11 14z",
    )
    val Lista = icono("lista", "M3 12h.01", "M3 18h.01", "M3 6h.01", "M8 12h13", "M8 18h13", "M8 6h13")
    val Compartir = icono(
        "compartir",
        "M15 5a3 3 0 1 0 6 0a3 3 0 1 0-6 0", "M3 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
        "M15 19a3 3 0 1 0 6 0a3 3 0 1 0-6 0", "m8.59 13.51 6.83 3.98", "m15.41 6.51-6.82 3.98",
    )
    /** Documento PDF (Lucide file-text). */
    val Documento = icono(
        "documento",
        "M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z",
        "M14 2v4a2 2 0 0 0 2 2h4",
        "M10 9H8", "M16 13H8", "M16 17H8",
    )
    /** Elegir y mover: el puntero. */
    val Puntero = icono(
        "puntero",
        "M4.037 4.688a.495.495 0 0 1 .651-.651l16 6.5a.5.5 0 0 1-.063.947l-6.124 1.58a2 2 0 0 0-1.438 1.435l-1.579 6.126a.5.5 0 0 1-.947.063z",
    )
    val Cuadrado = icono("cuadrado", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", "M12 8v8", "M8 12h8")
    /** Encuadrar: cuatro esquinas. */
    val Encuadrar = icono(
        "encuadrar",
        "M8 3H5a2 2 0 0 0-2 2v3", "M21 8V5a2 2 0 0 0-2-2h-3", "M3 16v3a2 2 0 0 0 2 2h3", "M16 21h3a2 2 0 0 0 2-2v-3",
    )
    /** Deshacer: flecha curva hacia la izquierda (Lucide undo-2). */
    val Deshacer = icono(
        "deshacer",
        "M9 14 4 9l5-5",
        "M4 9h10.5a5.5 5.5 0 0 1 5.5 5.5a5.5 5.5 0 0 1-5.5 5.5H11",
    )
    /** Copiar: dos hojas superpuestas (Lucide copy). */
    val Copiar = icono(
        "copiar",
        "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H10a2 2 0 0 1-2-2V10a2 2 0 0 1 2-2z",
        "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2",
    )
    /** Foto de fondo (Lucide image). */
    val Imagen = icono(
        "imagen",
        "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z",
        "M7 9a2 2 0 1 0 4 0a2 2 0 1 0-4 0",
        "m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21",
    )
    /** Cámara para sacar foto a un punto (Lucide camera). */
    val Camara = icono(
        "camara",
        "M14.5 4h-5L7 7H4a2 2 0 0 0-2 2v9a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V9a2 2 0 0 0-2-2h-3z",
        "M12 10a3 3 0 1 0 0 6a3 3 0 1 0 0-6z",
    )
    /** Tablero eléctrico: caja con módulos DIN (Lucide layout-dashboard / tablero). */
    val Tablero = icono(
        "tablero",
        "M4 3h16a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z",
        "M2 10h20",
        "M8 10v11",
        "M14 10v11",
    )
    /** Tirador de arrastre vertical para reordenar térmicas (Lucide grip-vertical). */
    val Arrastrar = icono(
        "arrastrar",
        "M9 5h.01", "M9 12h.01", "M9 19h.01",
        "M15 5h.01", "M15 12h.01", "M15 19h.01",
    )
    /** Cableado conectando dos cajas (Lucide spline). */
    val Cable = icono(
        "cable",
        "M17 5a2 2 0 1 0 4 0a2 2 0 1 0-4 0",
        "M3 19a2 2 0 1 0 4 0a2 2 0 1 0-4 0",
        "M5 17A12 12 0 0 1 17 5",
    )
    /** Capas / atenuar fondo del plano para resaltar el cableado (Lucide layers). */
    val Capas = icono(
        "capas",
        "m12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83Z",
        "m22 17.65-9.17 4.16a2 2 0 0 1-1.66 0L2 17.65",
        "m22 12.65-9.17 4.16a2 2 0 0 1-1.66 0L2 12.65",
    )
    /** Regla para activar/desactivar todas las distancias en el plano (Lucide ruler). */
    val Regla = icono(
        "regla",
        "M21.3 15.3a2.4 2.4 0 0 1 0 3.4l-2.6 2.6a2.4 2.4 0 0 1-3.4 0L2.7 8.7a2.41 2.41 0 0 1 0-3.4l2.6-2.6a2.41 2.41 0 0 1 3.4 0Z",
        "m14.5 12.5 2-2",
        "m11.5 9.5 2-2",
        "m8.5 6.5 2-2",
        "m17.5 15.5 2-2",
    )
    /** Descargar actualización (Lucide download). */
    val Descargar = icono(
        "descargar",
        "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4",
        "m7 10 5 5 5-5",
        "M12 15V3",
    )
    /** Buscar actualización (Lucide refresh-cw). */
    val Actualizar = icono(
        "actualizar",
        "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8",
        "M21 3v5h-5",
        "M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16",
        "M8 16H3v5",
    )
}
