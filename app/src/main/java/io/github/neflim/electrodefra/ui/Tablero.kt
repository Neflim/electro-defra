package io.github.neflim.electrodefra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.neflim.electrodefra.Borrable
import io.github.neflim.electrodefra.ElectroViewModel
import io.github.neflim.electrodefra.nucleo.Disyuntor
import io.github.neflim.electrodefra.nucleo.EstadoCircuito
import io.github.neflim.electrodefra.nucleo.Obra

@Composable
fun PantallaTablero(vm: ElectroViewModel, obra: Obra) {
    val tipos = vm.libro.tipos
    val estados = remember(obra, tipos) { obra.estados(tipos) }
    val porDisyuntor = remember(estados) { estados.groupBy { it.circuito.disyuntor } }
    val sinDisyuntor = remember(obra.disyuntores, estados) {
        val idsDisyuntores = obra.disyuntores.map { it.id }.toSet()
        estados.filter { it.circuito.disyuntor == null || it.circuito.disyuntor !in idsDisyuntores }
    }

    Pagina {
        item {
            Nota(
                "Ordená las térmicas arrastrando desde los puntos de la derecha. Tocá una térmica " +
                    "para resaltar sus ambientes en el plano, o el lápiz para cambiarla de disyuntor o amperaje.",
            )
        }

        items(obra.disyuntores, key = { it.id }) { d ->
            if (vm.formDisyuntor.editando == d.id) {
                FormularioDisyuntor(vm)
            } else {
                TarjetaDisyuntor(vm, obra, d, porDisyuntor[d.id].orEmpty())
            }
        }

        if (sinDisyuntor.isNotEmpty()) {
            item {
                val c = colores
                Tarjeta(borde = if (obra.disyuntores.isNotEmpty()) c.aviso.copy(alpha = 0.6f) else c.borde) {
                    Titulo(
                        if (obra.disyuntores.isEmpty()) "Térmicas del tablero" else "Sin disyuntor asignado",
                        color = if (obra.disyuntores.isNotEmpty()) c.aviso else c.texto,
                    )
                    if (obra.disyuntores.isEmpty()) {
                        Nota("Agregá disyuntores abajo cuando quieras agrupar estas térmicas.")
                    }
                    ListaTermicasReordenable(vm, obra, sinDisyuntor)
                }
            }
        } else if (obra.disyuntores.isEmpty()) {
            item {
                Tarjeta {
                    Titulo("Tablero vacío")
                    Nota("Agregá circuitos en «Circuitos» y disyuntores acá abajo para armar el tablero.")
                }
            }
        }

        item {
            if (vm.formDisyuntor.abierto && vm.formDisyuntor.editando == null) {
                FormularioDisyuntor(vm)
            } else if (!vm.formDisyuntor.abierto) {
                BotonPrincipal("Nuevo disyuntor", vm::nuevoDisyuntor, Modifier.fillMaxWidth(), icono = Iconos.Mas)
            }
        }
    }
}

@Composable
private fun TarjetaDisyuntor(
    vm: ElectroViewModel,
    obra: Obra,
    d: Disyuntor,
    termicas: List<EstadoCircuito>,
) {
    val c = colores
    Tarjeta {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.insigniaFondo)
                    .border(1.dp, c.insigniaRayo.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Iconos.Tablero, null, Modifier.size(18.dp), tint = c.insigniaRayo)
            }
            Column(Modifier.weight(1f)) {
                Titulo(d.nombre)
                Nota(
                    buildList {
                        d.amperaje?.let { add("$it A") }
                        add("${termicas.size} ${if (termicas.size == 1) "térmica" else "térmicas"}")
                    }.joinToString(" · "),
                )
            }
            BotonIcono(Iconos.Lapiz, "Editar ${d.nombre}", { vm.editarDisyuntor(d.id) })
        }
        if (termicas.isEmpty()) {
            Nota("Sin térmicas asignadas: tocá el lápiz de una térmica para moverla a este disyuntor.")
        } else {
            ListaTermicasReordenable(vm, obra, termicas)
        }
    }
}

/**
 * Lista de térmicas dentro de un mismo grupo (un disyuntor o «Sin asignar») que se pueden
 * reordenar arrastrando desde el tirador vertical de la derecha.
 */
@Composable
private fun ListaTermicasReordenable(
    vm: ElectroViewModel,
    obra: Obra,
    estados: List<EstadoCircuito>,
) {
    var ordenLocal by remember { mutableStateOf(estados) }
    val estadosActuales by rememberUpdatedState(estados)
    var arrastrandoId by remember { mutableStateOf<Long?>(null) }
    var desplazamientoY by remember { mutableFloatStateOf(0f) }
    val alturas = remember { mutableStateMapOf<Long, Int>() }

    LaunchedEffect(estados) {
        if (arrastrandoId == null) ordenLocal = estados
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (e in ordenLocal) {
            val id = e.circuito.id
            if (vm.formCircuito.editando == id) {
                FormularioCircuito(vm, obra)
            } else {
                val activa = arrastrandoId == id
                val modArrastre = Modifier
                    .zIndex(if (activa) 1f else 0f)
                    .graphicsLayer {
                        if (activa) {
                            translationY = desplazamientoY
                            scaleX = 1.02f
                            scaleY = 1.02f
                        }
                    }
                    .onSizeChanged { alturas[id] = it.height }

                FilaTermica(
                    e = e,
                    arrastrando = activa,
                    puedeArrastrar = ordenLocal.size > 1,
                    modifier = modArrastre,
                    alTocar = { vm.verCircuitoEnPlano(id) },
                    alEditar = { vm.editarCircuito(id) },
                    modificadorTirador = Modifier.pointerInput(id, ordenLocal.size) {
                        if (ordenLocal.size <= 1) return@pointerInput
                        detectDragGestures(
                            onDragStart = {
                                arrastrandoId = id
                                desplazamientoY = 0f
                            },
                            onDragCancel = {
                                arrastrandoId = null
                                desplazamientoY = 0f
                                ordenLocal = estadosActuales
                            },
                            onDragEnd = {
                                val nuevoOrden = ordenLocal.map { it.circuito.id }
                                arrastrandoId = null
                                desplazamientoY = 0f
                                vm.reordenarCircuitos(nuevoOrden)
                            },
                            onDrag = { cambio, delta ->
                                cambio.consume()
                                desplazamientoY += delta.y
                                val idx = ordenLocal.indexOfFirst { it.circuito.id == id }
                                if (idx < 0) return@detectDragGestures
                                if (desplazamientoY > 0f && idx < ordenLocal.lastIndex) {
                                    val sig = ordenLocal[idx + 1]
                                    val paso = (alturas[sig.circuito.id] ?: 120).toFloat()
                                    if (desplazamientoY > paso / 2f) {
                                        val lista = ordenLocal.toMutableList()
                                        lista[idx] = lista[idx + 1].also { lista[idx + 1] = lista[idx] }
                                        ordenLocal = lista
                                        desplazamientoY -= paso
                                    }
                                } else if (desplazamientoY < 0f && idx > 0) {
                                    val ant = ordenLocal[idx - 1]
                                    val paso = (alturas[ant.circuito.id] ?: 120).toFloat()
                                    if (desplazamientoY < -paso / 2f) {
                                        val lista = ordenLocal.toMutableList()
                                        lista[idx] = lista[idx - 1].also { lista[idx - 1] = lista[idx] }
                                        ordenLocal = lista
                                        desplazamientoY += paso
                                    }
                                }
                            },
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun FilaTermica(
    e: EstadoCircuito,
    arrastrando: Boolean,
    puedeArrastrar: Boolean,
    modifier: Modifier,
    alTocar: () -> Unit,
    alEditar: () -> Unit,
    modificadorTirador: Modifier,
) {
    val col = colores
    val c = e.circuito
    val forma = RoundedCornerShape(12.dp)
    val borde = when {
        arrastrando -> col.acento
        e.pasado -> col.error.copy(alpha = 0.7f)
        else -> col.borde
    }
    Row(
        modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(forma)
            .background(col.superficie)
            .border(if (arrastrando) 1.5.dp else 1.dp, borde, forma)
            .clickable(onClick = alTocar)
            .testTag("termica-${c.nombre}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(5.dp).fillMaxHeight().background(color(c.color)))

        // Pastilla de amperaje tipo módulo DIN.
        Box(
            Modifier
                .padding(start = 10.dp, top = 8.dp, bottom = 8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(col.panel)
                .border(1.dp, col.bordeFuerte, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                c.amperaje?.let { "${it}A" } ?: "--A",
                color = if (c.amperaje != null) col.texto else col.gris,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }

        Column(
            Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    c.nombre,
                    Modifier.weight(1f, fill = false),
                    color = col.texto,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${e.bocas}/${c.limite}",
                    color = colorDeConteo(e.bocas, c.limite),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
            val sub = buildList {
                c.tipo?.let { add(it.etiqueta) }
                if (e.ambientes.isNotEmpty()) add(e.ambientes.joinToString(", "))
            }.joinToString(" · ")
            if (sub.isNotEmpty()) {
                Text(sub, color = col.gris, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        BotonIcono(Iconos.Lapiz, "Editar ${c.nombre}", alEditar)

        if (puedeArrastrar) {
            Box(
                modificadorTirador
                    .size(40.dp)
                    .semantics { contentDescription = "Reordenar ${c.nombre}" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Iconos.Arrastrar, null, Modifier.size(18.dp), tint = if (arrastrando) col.acento else col.gris)
            }
        }
    }
}

@Composable
private fun FormularioDisyuntor(vm: ElectroViewModel) {
    val f = vm.formDisyuntor
    val editando = f.editando
    Tarjeta {
        Titulo(if (editando == null) "Nuevo disyuntor" else "Cambiar disyuntor")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ConEtiqueta("Nombre", Modifier.weight(1f)) {
                Campo(f.nombre, { f.nombre = it }, "Disyuntor general", "disyuntor-nombre", Modifier.fillMaxWidth())
            }
            ConEtiqueta("Amperaje (A)", Modifier.width(108.dp)) {
                Campo(
                    f.amperaje,
                    { nuevo -> f.amperaje = nuevo.filter { it.isDigit() }.take(3) },
                    "40",
                    "disyuntor-amperaje",
                    Modifier.fillMaxWidth(),
                    numerico = true,
                    alTerminar = vm::guardarDisyuntor,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            BotonPrincipal(if (editando == null) "Agregar" else "Guardar", vm::guardarDisyuntor)
            Boton("Cancelar", { f.cerrar() })
        }
        if (editando != null) {
            val b = Borrable(Borrable.Tipo.Disyuntor, editando)
            val confirmando = vm.aConfirmar == b
            BotonBorrar(confirmando, { vm.aConfirmar = b }, { vm.borrar(b) })
            if (confirmando) Nota("Las térmicas de este disyuntor quedan sin disyuntor asignado.", color = colores.error)
        }
    }
}
