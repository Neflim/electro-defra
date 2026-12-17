package io.github.neflim.electrodefra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.neflim.electrodefra.Borrable
import io.github.neflim.electrodefra.ElectroViewModel
import io.github.neflim.electrodefra.EstadoActualizacion
import io.github.neflim.electrodefra.Mensaje
import io.github.neflim.electrodefra.Pantalla
import io.github.neflim.electrodefra.nucleo.EstadoObra
import io.github.neflim.electrodefra.nucleo.Obra
import io.github.neflim.electrodefra.nucleo.calcularPresupuesto
import io.github.neflim.electrodefra.nucleo.pesos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.format.DateTimeFormatter

private val FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy")

@Composable
private fun colorDeEstado(estado: EstadoObra): Color {
    val c = colores
    return when (estado) {
        EstadoObra.Relevada -> colorDeTrazo(0, c.esOscuro)
        EstadoObra.Presupuestada -> c.aviso
        EstadoObra.EnCurso -> colorDeTrazo(2, c.esOscuro)
        EstadoObra.Terminada -> c.ok
    }
}

@Composable
fun PantallaObras(vm: ElectroViewModel) {
    val c = colores
    val visibles = remember(vm.libro.obras, vm.filtroEstado) { vm.libro.obrasPorEstado(vm.filtroEstado) }
    Column(Modifier.fillMaxSize()) {
        Encabezado(
            "Electro Defra",
            "Tus obras",
            insignia = {
                val forma = RoundedCornerShape(12.dp)
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(forma)
                        .background(c.insigniaFondo)
                        .border(1.dp, c.insigniaRayo.copy(alpha = 0.35f), forma),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Iconos.Rayo, null, Modifier.size(20.dp), tint = c.insigniaRayo)
                }
            },
            accion = { BotonIcono(Iconos.Ajustes, "Ajustes", { vm.ir(Pantalla.Ajustes) }) },
        )
        Pagina {
            val estadoAct = vm.estadoActualizacion
            if (!vm.formObra.abierto && !vm.avisoActualizacionOculto &&
                (estadoAct is EstadoActualizacion.Disponible || estadoAct is EstadoActualizacion.Descargando)
            ) {
                item { TarjetaActualizacionDisponible(vm) }
            }
            val obraOfrecida = vm.ofrecerPdfPresupuestoId?.let { vm.libro.obra(it) }
            if (obraOfrecida != null && !vm.formObra.abierto) {
                item { TarjetaOfrecerPdf(vm, obraOfrecida) }
            }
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
    val c = colores
    val tipos = vm.libro.tipos
    val pasados = remember(obra, tipos) { obra.pasados(tipos) }
    val sueltos = remember(obra, tipos) { obra.sinCircuito(tipos).size }
    val colorEstado = colorDeEstado(obra.estado)
    val datosCliente = listOf(obra.cliente, obra.telefono).filter { it.isNotBlank() }.joinToString(" · ")
    Tarjeta(
        Modifier.clickable { vm.abrirObra(obra.id) }.testTag("obra-${obra.nombre}"),
        borde = if (pasados > 0) c.error.copy(alpha = 0.65f) else c.borde,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Titulo(obra.nombre)
                if (datosCliente.isNotEmpty()) Nota(datosCliente, color = c.texto)
                if (obra.direccion.isNotBlank()) Nota(obra.direccion)
            }
            BotonIcono(Iconos.Lapiz, "Editar ${obra.nombre}", { vm.editarObra(obra.id) })
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(colorEstado, obra.estado.etiqueta, colorEstado)
            Chip(c.gris, "${obra.ambientes.size} ${if (obra.ambientes.size == 1) "ambiente" else "ambientes"}")
            Chip(c.gris, "${obra.puntos.size} ${if (obra.puntos.size == 1) "punto" else "puntos"}")
            when {
                pasados > 0 -> Chip(c.error, "$pasados ${if (pasados == 1) "circuito pasado" else "circuitos pasados"}", c.error)
                obra.circuitos.isNotEmpty() -> Chip(c.ok, "Circuitos bien", c.ok)
            }
            if (sueltos > 0) Chip(c.aviso, "$sueltos sin circuito", c.aviso)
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
            if (confirmando) Nota("Se borra la obra con todo su plano. No se puede deshacer.", color = colores.error)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TarjetaOfrecerPdf(vm: ElectroViewModel, obra: Obra) {
    val c = colores
    val contexto = LocalContext.current
    val ambito = rememberCoroutineScope()
    val tipos = vm.libro.tipos
    val precios = vm.libro.precios
    val calc = remember(obra, tipos, precios) { obra.calcularPresupuesto(tipos, precios) }
    var exportando by remember { mutableStateOf(false) }

    Tarjeta(borde = c.acento, banda = c.acento) {
        Titulo("¿Generar PDF de presupuesto?")
        Nota(
            "«${obra.nombre}» pasó a Presupuestada · Total estimado: ${pesos(calc.totalGeneral)}",
            color = c.texto,
        )
        if (calc.precioDia == 0L || calc.sinPrecio > 0) {
            Nota("Falta cargar algún precio en Ajustes o ajustar días en Resumen.", color = c.aviso)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonPrincipal(
                if (exportando) "Generando…" else "Generar PDF",
                {
                    if (exportando) return@BotonPrincipal
                    val tiposActuales = vm.libro.tipos
                    val preciosActuales = vm.libro.precios
                    exportando = true
                    ambito.launch {
                        try {
                            val archivo = withContext(Dispatchers.IO) {
                                exportarPresupuestoPdf(contexto, obra, tiposActuales, preciosActuales)
                            }
                            compartirPdf(
                                contexto,
                                archivo,
                                "Presupuesto — ${obra.nombre}",
                                "Compartir presupuesto en PDF",
                            )
                            vm.descartarOfrecimientoPdf()
                        } catch (e: Exception) {
                            vm.mensaje = Mensaje("No se pudo generar el presupuesto en PDF: ${e.message}", true)
                        } finally {
                            exportando = false
                        }
                    }
                },
                icono = Iconos.Documento,
            )
            Boton("Revisar presupuesto", { vm.abrirResumenDeObra(obra.id) })
            Boton("Ahora no", vm::descartarOfrecimientoPdf)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TarjetaActualizacionDisponible(vm: ElectroViewModel) {
    val c = colores
    val contexto = LocalContext.current
    val estado = vm.estadoActualizacion
    Tarjeta(borde = c.acento, banda = c.acento) {
        when (estado) {
            is EstadoActualizacion.Disponible -> {
                Titulo("Nueva versión disponible: v${estado.info.versionVisible}")
                Nota(
                    if (estado.apkLocal != null) {
                        "Ya descargada. Tocá Instalar para actualizar encima sin perder tus obras."
                    } else {
                        "Actualizá directo desde acá sin perder tus obras ni fotos."
                    },
                    color = c.texto,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BotonPrincipal(
                        if (estado.apkLocal != null) "Instalar" else "Actualizar",
                        { vm.descargarEInstalarActualizacion(contexto) },
                        icono = Iconos.Descargar,
                    )
                    Boton("Ahora no", vm::ocultarBannerActualizacion)
                }
            }
            is EstadoActualizacion.Descargando -> {
                val pct = (estado.progreso * 100).toInt().coerceIn(0, 100)
                Titulo("Descargando v${estado.info.versionVisible}… $pct%")
                Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(c.rielBarra)) {
                    Box(Modifier.fillMaxWidth(estado.progreso.coerceIn(0.04f, 1f)).fillMaxHeight().background(c.acento))
                }
            }
            else -> Unit
        }
    }
}
