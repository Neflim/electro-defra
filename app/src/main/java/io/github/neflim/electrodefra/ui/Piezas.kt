package io.github.neflim.electrodefra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.collectLatest

@Composable
fun Tarjeta(
    modifier: Modifier = Modifier,
    borde: Color = colores.borde,
    banda: Color? = null,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    val forma = RoundedCornerShape(16.dp)
    val base = modifier
        .fillMaxWidth()
        .clip(forma)
        .background(colores.panel)
        .border(1.dp, borde, forma)
    if (banda == null) {
        Column(
            base.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = contenido,
        )
    } else {
        // Banda vertical de color a la izquierda, como la etiqueta de cada térmica en el tablero.
        Row(base.height(IntrinsicSize.Min)) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(banda))
            Column(
                Modifier.weight(1f).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = contenido,
            )
        }
    }
}

@Composable
fun Titulo(texto: String, modifier: Modifier = Modifier, color: Color = colores.texto) {
    Text(texto, modifier, color = color, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
fun Nota(texto: String, modifier: Modifier = Modifier, color: Color = colores.gris, centrada: Boolean = false) {
    Text(
        texto,
        modifier,
        color = color,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        textAlign = if (centrada) TextAlign.Center else null,
    )
}

@Composable
fun Punto(color: Color, tamano: Int = 8) {
    Box(Modifier.size(tamano.dp).clip(CircleShape).background(color))
}

/** El círculo de color con la letra, igual que en el plano. */
@Composable
fun Marca(letra: String, color: Color, tamano: Int = 24) {
    val c = colores
    val borde = if (c.esOscuro) Color.Transparent else c.marcaBorde.copy(alpha = 0.28f)
    Box(
        Modifier
            .size(tamano.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, borde, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            letra,
            color = Negro,
            fontSize = (tamano * 0.42f).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

/** Píldora con un puntito de color: `● Circuito 1  13/15`. */
@Composable
fun Chip(color: Color, texto: String, colorTexto: Color = colores.texto, fondo: Color = colores.superficie) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(fondo)
            .border(1.dp, colores.borde, CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Punto(color)
        Text(texto, color = colorTexto, fontSize = 12.sp, style = TextStyle(fontFeatureSettings = "tnum"))
    }
}

@Composable
fun Campo(
    valor: String,
    alCambiar: (String) -> Unit,
    ayuda: String,
    etiqueta: String,
    modifier: Modifier = Modifier,
    numerico: Boolean = false,
    tipoTeclado: KeyboardType? = null,
    mayusculas: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    alTerminar: (() -> Unit)? = null,
    alFinal: (@Composable () -> Unit)? = null,
) {
    val c = colores
    val foco = LocalFocusManager.current
    val forma = RoundedCornerShape(12.dp)
    val teclado = tipoTeclado ?: if (numerico) KeyboardType.Decimal else KeyboardType.Text
    val estado = rememberTextFieldState(valor)
    val valorActual by rememberUpdatedState(valor)
    val alCambiarActual by rememberUpdatedState(alCambiar)
    val alTerminarActual by rememberUpdatedState(alTerminar)

    // Propaga lo que escribe la persona; si el llamador filtra o transforma el texto (ej. dígitos o mayúsculas),
    // re-sincroniza tras el frame para no dejar caracteres descartados en pantalla.
    LaunchedEffect(estado) {
        snapshotFlow { estado.text.toString() }.collectLatest { escrito ->
            if (escrito != valorActual) {
                alCambiarActual(escrito)
                withFrameNanos { }
                if (estado.text.toString() == escrito && valorActual != escrito) {
                    estado.setTextAndPlaceCursorAtEnd(valorActual)
                }
            }
        }
    }

    // Refleja cambios externos de `valor` (al elegir otro ambiente/punto, deshacer o limpiar un formulario).
    LaunchedEffect(valor) {
        if (estado.text.toString() != valor) {
            estado.setTextAndPlaceCursorAtEnd(valor)
        }
    }

    BasicTextField(
        state = estado,
        modifier = modifier.testTag(etiqueta).semantics { contentDescription = ayuda },
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = TextStyle(color = c.texto, fontSize = 16.sp),
        cursorBrush = SolidColor(c.acento),
        keyboardOptions = KeyboardOptions(
            capitalization = if (numerico || teclado == KeyboardType.Phone) KeyboardCapitalization.None else mayusculas,
            keyboardType = teclado,
            imeAction = if (alTerminar != null) ImeAction.Done else ImeAction.Next,
        ),
        onKeyboardAction = if (alTerminar != null) {
            KeyboardActionHandler {
                foco.clearFocus()
                alTerminarActual?.invoke()
            }
        } else {
            null
        },
        decorator = TextFieldDecorator { interior ->
            Row(
                Modifier
                    .clip(forma)
                    .background(c.campo)
                    .border(1.dp, c.bordeFuerte, forma)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.weight(1f)) {
                    if (estado.text.isEmpty()) Text(ayuda, color = c.gris.copy(alpha = 0.7f), fontSize = 16.sp, maxLines = 1)
                    interior()
                }
                alFinal?.invoke()
            }
        },
    )
}

/** Un campo con su nombre arriba. */
@Composable
fun ConEtiqueta(nombre: String, modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Nota(nombre)
        contenido()
    }
}

/** Una opción de [Opciones]: el valor, lo que se lee y, si tiene, su color. */
data class Opcion<T>(val valor: T, val nombre: String, val color: Color? = null)

/** Pastillas para elegir una opción. Bajan de renglón si no entran. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Opciones(
    opciones: List<Opcion<T>>,
    elegida: T,
    etiqueta: String,
    enUnaLinea: Boolean = false,
    alElegir: (T) -> Unit,
) {
    val c = colores
    val contenido: @Composable () -> Unit = {
        for (o in opciones) {
            val activa = o.valor == elegida
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(if (activa) c.acento else c.superficie)
                    .border(1.dp, if (activa) c.acento else c.borde, CircleShape)
                    .clickable { alElegir(o.valor) }
                    .testTag("$etiqueta-${o.nombre}")
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (o.color != null) Punto(if (activa && !c.esOscuro) c.sobreAcento else o.color)
                Text(
                    o.nombre,
                    color = if (activa) c.sobreAcento else c.textoSuave,
                    fontSize = 13.sp,
                    fontWeight = if (activa) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
    if (enUnaLinea) {
        // En los paneles del plano: una sola fila que se desliza, para no tapar el dibujo.
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { contenido() }
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { contenido() }
    }
}

/** Para elegir un color de la paleta. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ElegirColor(elegido: Int, alElegir: (Int) -> Unit) {
    val c = colores
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Paleta.forEachIndexed { i, muestra ->
            val activo = i == elegido
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .border(2.dp, if (activo) c.acento else Color.Transparent, CircleShape)
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(muestra)
                    .border(1.dp, if (c.esOscuro) Color.Transparent else c.marcaBorde.copy(alpha = 0.25f), CircleShape)
                    .clickable { alElegir(i) }
                    .semantics { contentDescription = NombresColores[i] }
                    .testTag("color-$i"),
            )
        }
    }
}

@Composable
fun Interruptor(texto: String, detalle: String, activo: Boolean, alCambiar: (Boolean) -> Unit) {
    val c = colores
    Row(
        Modifier.fillMaxWidth().clickable { alCambiar(!activo) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(texto, color = c.texto, fontSize = 14.sp)
            Nota(detalle)
        }
        Switch(
            checked = activo,
            onCheckedChange = alCambiar,
            colors = SwitchDefaults.colors(checkedTrackColor = c.ok, checkedThumbColor = c.panel),
        )
    }
}

@Composable
fun BotonPrincipal(texto: String, alTocar: () -> Unit, modifier: Modifier = Modifier, icono: ImageVector? = null) {
    val c = colores
    Row(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(c.acento)
            .clickable(onClick = alTocar)
            .testTag(texto)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icono != null) Icon(icono, null, Modifier.size(18.dp), tint = c.sobreAcento)
        Text(texto, color = c.sobreAcento, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun Boton(texto: String, alTocar: () -> Unit, modifier: Modifier = Modifier, color: Color = colores.texto, icono: ImageVector? = null) {
    val c = colores
    val forma = RoundedCornerShape(12.dp)
    Row(
        modifier
            .clip(forma)
            .background(c.superficie)
            .border(1.dp, c.bordeFuerte, forma)
            .clickable(onClick = alTocar)
            .testTag(texto)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icono != null) Icon(icono, null, Modifier.size(16.dp), tint = color)
        Text(texto, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun BotonIcono(
    icono: ImageVector,
    descripcion: String,
    alTocar: () -> Unit,
    color: Color = colores.textoSuave,
    habilitado: Boolean = true,
) {
    val c = colores
    Box(
        Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = habilitado, onClick = alTocar)
            .semantics { contentDescription = descripcion }
            .testTag(descripcion),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icono, null, Modifier.size(20.dp), tint = if (habilitado) color else c.deshabilitado)
    }
}

/** Primer toque: pide confirmar. Segundo toque: borra. */
@Composable
fun BotonBorrar(confirmando: Boolean, alPedir: () -> Unit, alConfirmar: () -> Unit, modifier: Modifier = Modifier) {
    if (confirmando) {
        Boton("¿Seguro? Tocá de nuevo", alConfirmar, modifier, color = colores.error, icono = Iconos.Tacho)
    } else {
        Boton("Borrar", alPedir, modifier, color = colores.error, icono = Iconos.Tacho)
    }
}

/** Barra de progreso de bocas: verde, ámbar si está lleno, rojo si se pasó. */
@Composable
fun BarraBocas(bocas: Int, limite: Int, modifier: Modifier = Modifier) {
    val c = colores
    val colorBarra = colorDeConteo(bocas, limite)
    val fraccion = if (limite <= 0) 1f else (bocas.toFloat() / limite).coerceIn(0f, 1f)
    Box(modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(c.rielBarra)) {
        if (fraccion > 0f) {
            Box(Modifier.fillMaxWidth(fraccion).height(8.dp).clip(CircleShape).background(colorBarra))
        }
    }
}

@Composable
fun colorDeConteo(bocas: Int, limite: Int): Color = when {
    bocas > limite -> colores.error
    bocas == limite -> colores.aviso
    else -> colores.ok
}
