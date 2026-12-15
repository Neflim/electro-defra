package io.github.neflim.electrodefra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.neflim.electrodefra.Borrable
import io.github.neflim.electrodefra.ElectroViewModel
import io.github.neflim.electrodefra.nucleo.AvisoObra
import io.github.neflim.electrodefra.nucleo.EstadoCircuito
import io.github.neflim.electrodefra.nucleo.Obra
import io.github.neflim.electrodefra.nucleo.TipoCircuito
import io.github.neflim.electrodefra.nucleo.avisosSeparados
import io.github.neflim.electrodefra.nucleo.detalle
import io.github.neflim.electrodefra.nucleo.metros
import io.github.neflim.electrodefra.nucleo.plural

@Composable
fun PantallaCircuitos(vm: ElectroViewModel, obra: Obra) {
    val tipos = vm.libro.tipos
    val estados = remember(obra, tipos) { obra.estados(tipos) }
    val sueltos = remember(obra, tipos) { obra.sinCircuito(tipos) }
    val (avisosActivos, avisosOcultos) = remember(obra, tipos) { obra.avisosSeparados(tipos) }
    Pagina {
        item {
            Nota(
                "Cada circuito sale de una térmica del tablero y admite un máximo de bocas " +
                    "(15 de entrada; lo cambiás en cada uno). Suman: " +
                    tipos.filter { it.cuenta }.joinToString(", ") { plural(it.nombre, 2).lowercase() } + ".",
            )
        }
        if (sueltos.isNotEmpty()) {
            item {
                Tarjeta(borde = colores.aviso.copy(alpha = 0.6f), banda = colores.aviso) {
                    Titulo("${sueltos.size} ${plural("boca", sueltos.size)} sin circuito", color = colores.aviso)
                    Nota(
                        "Están en ambientes que no tienen circuito, o fuera de todos. En el plano, " +
                            "tocá el ambiente y elegile uno.",
                    )
                }
            }
        }
        if (avisosActivos.isNotEmpty() || avisosOcultos.isNotEmpty()) {
            item { TarjetaAvisos(vm, obra.id, avisosActivos, avisosOcultos) }
        }
        items(estados, key = { it.circuito.id }) { e ->
            if (vm.formCircuito.editando == e.circuito.id) {
                FormularioCircuito(vm, obra)
            } else {
                TarjetaCircuito(vm, obra, e)
            }
        }
        item {
            if (vm.formCircuito.abierto && vm.formCircuito.editando == null) {
                FormularioCircuito(vm, obra)
            } else if (!vm.formCircuito.abierto) {
                BotonPrincipal("Nuevo circuito", vm::nuevoCircuito, Modifier.fillMaxWidth(), icono = Iconos.Mas)
            }
        }
    }
}

@Composable
private fun TarjetaCircuito(vm: ElectroViewModel, obra: Obra, e: EstadoCircuito) {
    val col = colores
    val c = e.circuito
    val colorConteo = colorDeConteo(e.bocas, c.limite)
    Tarjeta(
        Modifier.clickable { vm.editarCircuito(c.id) }.testTag("circuito-${c.nombre}"),
        borde = if (e.pasado) col.error.copy(alpha = 0.7f) else col.borde,
        banda = color(c.color),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Titulo(c.nombre)
                val disyuntorNombre = obra.disyuntor(c.disyuntor)?.nombre
                val ficha = buildList {
                    c.tipo?.let { add(it.etiqueta) }
                    c.amperaje?.let { add("Térmica $it A") }
                    c.largoMetros?.let { add(metros(it)) }
                    disyuntorNombre?.let { add(it) }
                }.joinToString(" · ")
                if (ficha.isNotEmpty()) Nota(ficha)
            }
            Text(
                "${e.bocas} / ${c.limite}",
                color = colorConteo,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
        BarraBocas(e.bocas, c.limite)
        val estado = when {
            e.pasado -> "Te pasaste por ${-e.libres} ${plural("boca", -e.libres)}: conviene sumar otro circuito"
            e.lleno -> "Lleno: no entra ninguna boca más"
            else -> "Quedan ${e.libres} ${plural("boca", e.libres)} libres"
        }
        Nota(estado, color = if (e.pasado || e.lleno) colorConteo else col.gris)
        Nota(detalle(e.porTipo, vm.libro.tipos), color = col.texto)
        if (e.ambientes.isNotEmpty()) Nota("En: ${e.ambientes.joinToString(", ")}")
    }
}

@Composable
internal fun FormularioCircuito(vm: ElectroViewModel, obra: Obra) {
    val f = vm.formCircuito
    val editando = f.editando
    Tarjeta {
        Titulo(if (editando == null) "Nuevo circuito" else "Cambiar circuito")
        ConEtiqueta("Nombre") {
            Campo(f.nombre, { f.nombre = it }, "Tomas cocina", "circuito-nombre", Modifier.fillMaxWidth())
        }
        ConEtiqueta("Tipo (sugiere límite y térmica)") {
            Opciones(
                listOf(Opcion<TipoCircuito?>(null, "Sin tipo")) +
                    TipoCircuito.entries.map { Opcion<TipoCircuito?>(it, it.etiqueta) },
                f.tipo,
                "circuito-tipo",
            ) { f.elegirTipo(it) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ConEtiqueta("Límite de bocas", Modifier.weight(1f)) {
                Campo(
                    f.limite,
                    { nuevo -> f.limite = nuevo.filter { it.isDigit() }.take(2) },
                    "15",
                    "circuito-limite",
                    Modifier.fillMaxWidth(),
                    numerico = true,
                )
            }
            ConEtiqueta("Térmica (A)", Modifier.weight(1f)) {
                Campo(
                    f.amperaje,
                    { nuevo -> f.amperaje = nuevo.filter { it.isDigit() }.take(3) },
                    "16",
                    "circuito-amperaje",
                    Modifier.fillMaxWidth(),
                    numerico = true,
                )
            }
            ConEtiqueta("Largo (m)", Modifier.weight(1f)) {
                Campo(
                    f.largo,
                    { f.largo = it },
                    "Opcional",
                    "circuito-largo",
                    Modifier.fillMaxWidth(),
                    numerico = true,
                    alTerminar = vm::guardarCircuito,
                )
            }
        }
        if (obra.disyuntores.isNotEmpty()) {
            ConEtiqueta("Disyuntor en el tablero") {
                Opciones(
                    listOf(Opcion<Long?>(null, "Sin asignar")) +
                        obra.disyuntores.map { d ->
                            val etiqueta = if (d.amperaje != null) "${d.nombre} (${d.amperaje} A)" else d.nombre
                            Opcion<Long?>(d.id, etiqueta)
                        },
                    f.disyuntor,
                    "circuito-disyuntor",
                ) { f.disyuntor = it }
            }
        }
        ConEtiqueta("Color en el plano") { ElegirColor(f.color) { f.color = it } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            BotonPrincipal(if (editando == null) "Agregar" else "Guardar", vm::guardarCircuito)
            Boton("Cancelar", { f.cerrar() })
        }
        if (editando != null) {
            val b = Borrable(Borrable.Tipo.Circuito, editando)
            val confirmando = vm.aConfirmar == b
            BotonBorrar(confirmando, { vm.aConfirmar = b }, { vm.borrar(b) })
            if (confirmando) Nota("Los ambientes y puntos de este circuito quedan sin circuito.", color = colores.error)
        }
    }
}

/** Tarjeta ámbar con avisos de la obra, con opción de ignorar cada uno o volver a mostrar ignorados. */
@Composable
internal fun TarjetaAvisos(
    vm: ElectroViewModel,
    obraId: Long,
    activos: List<AvisoObra>,
    ocultos: List<AvisoObra>,
) {
    val c = colores
    var verOcultos by remember(obraId) { mutableStateOf(false) }

    if (activos.isEmpty() && ocultos.isEmpty()) return

    Tarjeta(
        borde = if (activos.isNotEmpty()) c.aviso.copy(alpha = 0.65f) else c.borde,
        banda = if (activos.isNotEmpty()) c.aviso else null,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Titulo(
                if (activos.isNotEmpty()) {
                    "${activos.size} ${if (activos.size == 1) "aviso" else "avisos"}"
                } else {
                    "Sin avisos activos"
                },
                Modifier.weight(1f),
                color = if (activos.isNotEmpty()) c.aviso else c.gris,
            )
            if (ocultos.isNotEmpty()) {
                Text(
                    if (verOcultos) "Ocultar ignorados" else "Ver ${ocultos.size} ${if (ocultos.size == 1) "ignorado" else "ignorados"}",
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { verOcultos = !verOcultos }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    color = c.acento,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        val forma = RoundedCornerShape(12.dp)
        for (a in activos) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(forma)
                    .background(c.superficie)
                    .border(1.dp, c.borde, forma)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(a.titulo, color = c.texto, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Nota(a.detalle)
                }
                Boton("Ignorar", { vm.ignorarAviso(a.clave) }, color = c.gris)
            }
        }
        if (verOcultos && ocultos.isNotEmpty()) {
            Nota("Ignorados en esta obra:")
            for (a in ocultos) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(forma)
                        .background(c.superficie.copy(alpha = 0.6f))
                        .border(1.dp, c.borde, forma)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(a.titulo, color = c.gris, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Nota(a.detalle)
                    }
                    Boton("Mostrar", { vm.reactivarAviso(a.clave) }, color = c.acento)
                }
            }
        }
    }
}
