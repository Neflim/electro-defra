package io.github.neflim.electrodefra.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.neflim.electrodefra.ElectroViewModel
import io.github.neflim.electrodefra.Pantalla
import io.github.neflim.electrodefra.Pestana
import kotlinx.coroutines.delay

/** El esqueleto de las pantallas de lista: una columna que se desplaza. */
@Composable
fun Pagina(contenido: LazyListScope.() -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = contenido,
    )
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class)
@Composable
fun App(vm: ElectroViewModel) {
    BackHandler(enabled = vm.pantalla != Pantalla.Obras || vm.formObra.abierto) { vm.volver() }

    Surface(
        Modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
        color = Fondo,
        contentColor = Texto,
    ) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            val obra = vm.obra
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val error = vm.errorDeCarga
                when {
                    error != null -> SinDatos(vm, error)
                    vm.pantalla == Pantalla.Ajustes -> PantallaAjustes(vm)
                    vm.pantalla == Pantalla.Obra && obra != null -> Column(Modifier.fillMaxSize()) {
                        val subtitulo = listOf(obra.cliente, obra.direccion).filter { it.isNotBlank() }.joinToString(" · ")
                        Encabezado(obra.nombre, subtitulo, alVolver = { vm.volver() })
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            when (vm.pestana) {
                                Pestana.Plano -> PantallaPlano(vm, obra)
                                Pestana.Circuitos -> PantallaCircuitos(vm, obra)
                                Pestana.Resumen -> PantallaResumen(vm, obra)
                            }
                        }
                    }
                    else -> PantallaObras(vm)
                }
                // En el plano va arriba, para no tapar las herramientas.
                val enPlano = vm.pantalla == Pantalla.Obra && vm.pestana == Pestana.Plano
                Aviso(vm, if (enPlano) Modifier.align(Alignment.TopCenter).padding(top = 104.dp) else Modifier.align(Alignment.BottomCenter))
            }
            // Con el teclado abierto la barra solo quitaría lugar.
            if (vm.errorDeCarga == null && vm.pantalla == Pantalla.Obra && obra != null && !WindowInsets.isImeVisible) {
                Barra(vm, alerta = obra.pasados(vm.libro.tipos) > 0 || obra.sinCircuito(vm.libro.tipos).isNotEmpty())
            }
        }
    }
}

/** Arriba de cada pantalla: volver, el título y, si hay, un botón a la derecha. */
@Composable
fun Encabezado(
    titulo: String,
    subtitulo: String = "",
    alVolver: (() -> Unit)? = null,
    accion: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (alVolver != null) BotonIcono(Iconos.Atras, "Volver", alVolver, Texto)
        Column(Modifier.weight(1f).padding(start = if (alVolver == null) 8.dp else 2.dp)) {
            Text(
                titulo,
                color = Texto,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitulo.isNotBlank()) {
                Text(subtitulo, color = Gris, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        accion?.invoke()
    }
}

@Composable
private fun SinDatos(vm: ElectroViewModel, error: String) {
    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.restaurarCopia(uri)
    }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Titulo("No se pudieron abrir tus datos")
        Nota(error, color = Rojo, centrada = true)
        Boton("Restaurar una copia", { elegir.launch(arrayOf("*/*")) })
    }
}

@Composable
private fun Aviso(vm: ElectroViewModel, modifier: Modifier) {
    val mensaje = vm.mensaje ?: return
    LaunchedEffect(mensaje) {
        delay(if (mensaje.error) 6000 else 3500)
        vm.mensaje = null
    }
    val forma = RoundedCornerShape(14.dp)
    Text(
        mensaje.texto,
        modifier
            .padding(14.dp)
            .clip(forma)
            .background(Color(0xFF1A1A1A))
            .border(1.dp, if (mensaje.error) Rojo else Color(0xFF333333), forma)
            .clickable { vm.mensaje = null }
            .testTag("mensaje")
            .padding(horizontal = 14.dp, vertical = 10.dp),
        color = if (mensaje.error) Rojo else Texto,
        fontSize = 13.sp,
    )
}

@Composable
private fun Barra(vm: ElectroViewModel, alerta: Boolean) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF141414)).padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val items: List<Triple<Pestana, ImageVector, String>> = listOf(
            Triple(Pestana.Plano, Iconos.Plano, "Plano"),
            Triple(Pestana.Circuitos, Iconos.Rayo, "Circuitos"),
            Triple(Pestana.Resumen, Iconos.Lista, "Resumen"),
        )
        for ((destino, icono, nombre) in items) {
            val activo = vm.pestana == destino
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (activo) Blanco else Color.Transparent)
                    .clickable { vm.irA(destino) }
                    .testTag("ir-${destino.name}")
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(icono, null, Modifier.size(20.dp), tint = if (activo) Negro else Color(0xFFB0B0B0))
                    Text(
                        nombre,
                        color = if (activo) Negro else Gris,
                        fontSize = 11.sp,
                        fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
                if (alerta && destino == Pestana.Circuitos) {
                    Box(Modifier.align(Alignment.TopCenter).offset(x = 14.dp)) { Punto(Rojo) }
                }
            }
        }
    }
}
