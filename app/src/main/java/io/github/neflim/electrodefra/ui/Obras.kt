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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.neflim.electrodefra.Borrable
import io.github.neflim.electrodefra.ElectroViewModel
import io.github.neflim.electrodefra.Pantalla
import io.github.neflim.electrodefra.nucleo.EstadoObra
import io.github.neflim.electrodefra.nucleo.Obra
import java.time.format.DateTimeFormatter

private val FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy")

private fun colorDeEstado(estado: EstadoObra): Color = when (estado) {
    EstadoObra.Relevada -> Paleta[0]
    EstadoObra.Presupuestada -> Ambar
    EstadoObra.EnCurso -> Paleta[2]
    EstadoObra.Terminada -> Verde
}

@Composable
fun PantallaObras(vm: ElectroViewModel) {
    val visibles = vm.libro.obrasPorEstado(vm.filtroEstado)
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
            if (vm.libro.obras.isNotEmpty() && !vm.formObra.abierto) {
                item {
                    Opciones(
                        listOf(Opcion<EstadoObra?>(null, "Todas")) +
                            EstadoObra.entries.map { Opcion<EstadoObra?>(it, it.etiqueta, colorDeEstado(it)) },
                        vm.filtroEstado,
                        "filtro-estado",
                        enUnaLinea = true,
                    ) { vm.filtroEstado = it }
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
            } else if (visibles.isEmpty() && !vm.formObra.abierto) {
                item {
                    val filtro = vm.filtroEstado
                    Tarjeta {
                        Titulo("No hay obras en «${filtro?.etiqueta.orEmpty()}»")
                        Nota("Cambiá el filtro o elegí «Todas» para ver el resto.")
                        Boton("Ver todas", { vm.filtroEstado = null })
                    }
                }
            }
            items(visibles, key = { it.id }) { obra ->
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
    val colorEstado = colorDeEstado(obra.estado)
    val datosCliente = listOf(obra.cliente, obra.telefono).filter { it.isNotBlank() }.joinToString(" · ")
    Tarjeta(
        Modifier.clickable { vm.abrirObra(obra.id) }.testTag("obra-${obra.nombre}"),
        borde = if (pasados > 0) Rojo.copy(alpha = 0.5f) else Color(0xFF222222),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Titulo(obra.nombre)
                if (datosCliente.isNotEmpty()) Nota(datosCliente, color = Texto)
                if (obra.direccion.isNotBlank()) Nota(obra.direccion)
            }
            BotonIcono(Iconos.Lapiz, "Editar ${obra.nombre}", { vm.editarObra(obra.id) })
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(colorEstado, obra.estado.etiqueta, colorEstado)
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
            Campo(f.direccion, { f.direccion = it }, "Av. Siempreviva 742", "obra-direccion", Modifier.fillMaxWidth())
        }
        ConEtiqueta("Cliente (si querés)") {
            Campo(f.cliente, { f.cliente = it }, "Juan Pérez", "obra-cliente", Modifier.fillMaxWidth(), mayusculas = KeyboardCapitalization.Words)
        }
        ConEtiqueta("Teléfono (si querés)") {
            Campo(
                f.telefono,
                { f.telefono = it },
                "11 5555-1234",
                "obra-telefono",
                Modifier.fillMaxWidth(),
                tipoTeclado = KeyboardType.Phone,
                alTerminar = vm::guardarObra,
            )
        }
        ConEtiqueta("Estado") {
            Opciones(
                EstadoObra.entries.map { Opcion(it, it.etiqueta, colorDeEstado(it)) },
                f.estado,
                "obra-estado",
            ) { f.estado = it }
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
