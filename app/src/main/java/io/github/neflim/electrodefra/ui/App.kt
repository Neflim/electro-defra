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
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import io.github.neflim.electrodefra.nucleo.avisosActivos
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    BackHandler(enabled = vm.fotoAbierta != null || vm.pantalla != Pantalla.Obras || vm.formObra.abierto) { vm.volver() }
    LaunchedEffect(Unit) { vm.buscarActualizacion(silenciosa = true) }

    val c = colores
    Surface(
        Modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
        color = c.fondo,
        contentColor = c.texto,
    ) {
        Box(Modifier.fillMaxSize()) {
            val obra = vm.obra
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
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
                                Pestana.Tablero -> PantallaTablero(vm, obra)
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
                val tipos = vm.libro.tipos
                val alerta = remember(obra, tipos) {
                    obra.pasados(tipos) > 0 ||
                        obra.sinCircuito(tipos).isNotEmpty() ||
                        obra.avisosActivos(tipos).isNotEmpty()
                }
                Barra(vm, alerta = alerta)
            }
            }
            val foto = vm.fotoAbierta
            if (foto != null && obra != null) {
                VisorFoto(vm, obra, foto)
            }
        }
    }
}

/** Arriba de cada pantalla: volver (o insignia), el título y, si hay, un botón a la derecha. */
@Composable
fun Encabezado(
    titulo: String,
    subtitulo: String = "",
    alVolver: (() -> Unit)? = null,
    insignia: (@Composable () -> Unit)? = null,
    accion: (@Composable () -> Unit)? = null,
) {
    val c = colores
    Row(
        Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (alVolver != null) BotonIcono(Iconos.Atras, "Volver", alVolver, c.texto)
        if (insignia != null) Box(Modifier.padding(start = 8.dp, end = 6.dp)) { insignia() }
        Column(Modifier.weight(1f).padding(start = if (alVolver == null && insignia == null) 8.dp else 2.dp)) {
            Text(
                titulo,
                color = c.texto,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitulo.isNotBlank()) {
                Text(subtitulo, color = c.gris, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        accion?.invoke()
    }
}

@Composable
private fun SinDatos(vm: ElectroViewModel, error: String) {
    val ambito = rememberCoroutineScope()
    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) ambito.launch { vm.restaurarCopia(uri) }
    }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Titulo("No se pudieron abrir tus datos")
        Nota(error, color = colores.error, centrada = true)
        Boton("Restaurar una copia", { elegir.launch(arrayOf("*/*")) })
    }
}

@Composable
private fun Aviso(vm: ElectroViewModel, modifier: Modifier) {
    val mensaje = vm.mensaje ?: return
    val c = colores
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
            .background(c.panel)
            .border(1.dp, if (mensaje.error) c.error else c.bordeFuerte, forma)
            .clickable { vm.mensaje = null }
            .testTag("mensaje")
            .padding(horizontal = 14.dp, vertical = 10.dp),
        color = if (mensaje.error) c.error else c.texto,
        fontSize = 13.sp,
    )
}

@Composable
private fun Barra(vm: ElectroViewModel, alerta: Boolean) {
    val c = colores
    Column(Modifier.fillMaxWidth().background(c.barraFondo)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.borde))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val items: List<Triple<Pestana, ImageVector, String>> = listOf(
                Triple(Pestana.Plano, Iconos.Plano, "Plano"),
                Triple(Pestana.Circuitos, Iconos.Rayo, "Circuitos"),
                Triple(Pestana.Tablero, Iconos.Tablero, "Tablero"),
                Triple(Pestana.Resumen, Iconos.Lista, "Resumen"),
            )
            for ((destino, icono, nombre) in items) {
                val activo = vm.pestana == destino
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (activo) c.acento else Color.Transparent)
                        .clickable { vm.irA(destino) }
                        .testTag("ir-${destino.name}")
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(icono, null, Modifier.size(20.dp), tint = if (activo) c.sobreAcento else c.gris)
                        Text(
                            nombre,
                            color = if (activo) c.sobreAcento else c.gris,
                            fontSize = 11.sp,
                            fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                        )
                    }
                    if (alerta && destino == Pestana.Circuitos) {
                        Box(Modifier.align(Alignment.TopCenter).offset(x = 14.dp)) { Punto(c.error) }
                    }
                }
            }
        }
    }
}
