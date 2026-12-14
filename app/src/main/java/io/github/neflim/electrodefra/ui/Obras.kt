package io.github.neflim.electrodefra.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.neflim.electrodefra.Borrable
import io.github.neflim.electrodefra.ElectroViewModel
import io.github.neflim.electrodefra.Pantalla
import io.github.neflim.electrodefra.nucleo.Obra
import java.time.format.DateTimeFormatter

private val FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy")

@Composable
fun PantallaObras(vm: ElectroViewModel) {
    Column(Modifier.fillMaxSize()) {
        Encabezado("Electro Defra", "Tus obras", accion = { BotonIcono(Iconos.Ajustes, "Ajustes", { vm.ir(Pantalla.Ajustes) }) })
        Pagina {
            item {
                if (vm.formObra.abierto) {
                    FormularioObra(vm)
                } else {
                    BotonPrincipal("Nueva obra", vm::nuevaObra, Modifier.fillMaxWidth(), icono = Iconos.Mas)
                }
            }
            if (vm.libro.obras.isEmpty() && !vm.formObra.abierto) {
                item {
                    Tarjeta {
                        Titulo("Todavía no hay obras")
                        Nota(
                            "Cada casa o trabajo es una obra. Adentro dibujás el plano con rectángulos, " +
                                "marcás tomas, luces y térmicas, y la app cuenta cuántas bocas lleva cada circuito.",
                        )
                    }
                }
            }
            items(vm.libro.obras, key = { it.id }) { obra ->
                if (vm.formObra.editando != obra.id) TarjetaObra(vm, obra)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TarjetaObra(vm: ElectroViewModel, obra: Obra) {
    val tipos = vm.libro.tipos
    val pasados = obra.pasados(tipos)
    val sueltos = obra.sinCircuito(tipos).size
    Tarjeta(
        Modifier.clickable { vm.abrirObra(obra.id) }.testTag("obra-${obra.nombre}"),
        borde = if (pasados > 0) Rojo.copy(alpha = 0.5f) else Color(0xFF222222),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Titulo(obra.nombre)
                if (obra.direccion.isNotBlank()) Nota(obra.direccion)
            }
            BotonIcono(Iconos.Lapiz, "Editar ${obra.nombre}", { vm.editarObra(obra.id) })
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(Gris, "${obra.ambientes.size} ${if (obra.ambientes.size == 1) "ambiente" else "ambientes"}")
            Chip(Gris, "${obra.puntos.size} ${if (obra.puntos.size == 1) "punto" else "puntos"}")
            when {
                pasados > 0 -> Chip(Rojo, "$pasados ${if (pasados == 1) "circuito pasado" else "circuitos pasados"}", Rojo)
                obra.circuitos.isNotEmpty() -> Chip(Verde, "Circuitos bien")
            }
            if (sueltos > 0) Chip(Ambar, "$sueltos sin circuito", Ambar)
        }
        Nota("Creada el ${obra.creada.format(FECHA)}")
    }
}

@Composable
private fun FormularioObra(vm: ElectroViewModel) {
    val f = vm.formObra
    val editando = f.editando
    Tarjeta {
        Titulo(if (editando == null) "Nueva obra" else "Cambiar obra")
        ConEtiqueta("Nombre") {
            Campo(f.nombre, { f.nombre = it }, "Casa de Pérez", "obra-nombre", Modifier.fillMaxWidth(), mayusculas = KeyboardCapitalization.Words)
        }
        ConEtiqueta("Dirección (si querés)") {
            Campo(f.direccion, { f.direccion = it }, "Av. Siempreviva 742", "obra-direccion", Modifier.fillMaxWidth(), alTerminar = vm::guardarObra)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            BotonPrincipal(if (editando == null) "Crear" else "Guardar", vm::guardarObra)
            Boton("Cancelar", { f.cerrar() })
        }
        if (editando != null) {
            val confirmando = vm.aConfirmar == Borrable(Borrable.Tipo.Obra, editando)
            BotonBorrar(confirmando, { vm.aConfirmar = Borrable(Borrable.Tipo.Obra, editando) }, { vm.borrar(Borrable(Borrable.Tipo.Obra, editando)) })
            if (confirmando) Nota("Se borra la obra con todo su plano. No se puede deshacer.", color = Rojo)
        }
    }
}
