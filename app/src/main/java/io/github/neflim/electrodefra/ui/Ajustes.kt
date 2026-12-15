package io.github.neflim.electrodefra.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.neflim.electrodefra.BuildConfig
import io.github.neflim.electrodefra.Borrable
import io.github.neflim.electrodefra.ElectroViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun PantallaAjustes(vm: ElectroViewModel) {
    val ambito = rememberCoroutineScope()
    val guardar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) ambito.launch { vm.guardarCopia(uri) }
    }
    val restaurar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) ambito.launch { vm.restaurarCopia(uri) }
    }
    Column(Modifier.fillMaxSize()) {
        Encabezado("Ajustes", alVolver = { vm.volver() })
        Pagina {
            item {
                Tarjeta {
                    Titulo("Apariencia")
                    Nota("En modo claro el plano se lee mejor al sol; en automático sigue el tema del celular.")
                    Opciones(
                        ModoTema.entries.map { Opcion(it, it.etiqueta) },
                        vm.modoTema,
                        "tema",
                    ) { vm.cambiarTema(it) }
                }
            }
            item {
                Tarjeta {
                    Titulo("Tipos de punto")
                    Nota(
                        "Lo que se marca en el plano. «Cuenta» quiere decir que suma para el límite de bocas " +
                            "del circuito (las luces y las tomas sí; las llaves y las térmicas, no).",
                    )
                    for (t in vm.libro.tipos) {
                        if (vm.formTipo.editando == t.id) {
                            FormularioTipo(vm)
                        } else {
                            Row(
                                Modifier.fillMaxWidth().clickable { vm.editarTipo(t.id) }.testTag("tipo-${t.nombre}").padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Marca(t.letra, color(t.color), 28)
                                Column(Modifier.weight(1f)) {
                                    Text(t.nombre, color = colores.texto, fontSize = 14.sp)
                                    val detalleMat = if (t.materiales.isEmpty()) {
                                        "Sin materiales"
                                    } else {
                                        val nombres = t.materiales.take(3).joinToString(", ") { it.material }
                                        val extra = if (t.materiales.size > 3) "…" else ""
                                        "${t.materiales.size} ${if (t.materiales.size == 1) "material" else "materiales"}: $nombres$extra"
                                    }
                                    Nota((if (t.cuenta) "Cuenta para el límite" else "No cuenta para el límite") + " · $detalleMat")
                                }
                                androidx.compose.material3.Icon(Iconos.Lapiz, null, Modifier.width(16.dp), tint = colores.gris)
                            }
                        }
                    }
                    if (vm.formTipo.abierto && vm.formTipo.editando == null) {
                        FormularioTipo(vm)
                    } else if (!vm.formTipo.abierto) {
                        Boton("Nuevo tipo", vm::nuevoTipo, icono = Iconos.Mas)
                    }
                }
            }
            item {
                Tarjeta {
                    Titulo("Copia de seguridad")
                    Nota(
                        "Los datos quedan solo en este celular. Guardá una copia completa (.zip con obras, " +
                            "fotos y fondos de plano) de vez en cuando, por ejemplo en Drive, para no perder nada si cambiás de teléfono.",
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Boton("Guardar copia", { guardar.launch("electro-defra-${LocalDate.now()}.zip") })
                        Boton("Restaurar", { restaurar.launch(arrayOf("application/zip", "application/json", "*/*")) })
                    }
                    Nota("Restaurar reemplaza todo por lo de la copia (guardando antes un respaldo). También acepta copias viejas en .json.")
                }
            }
            item {
                Tarjeta {
                    Titulo("Electro Defra")
                    Nota("Versión ${BuildConfig.VERSION_NAME}. Sin cuentas ni internet: todo queda en el celular.")
                }
            }
        }
    }
}

@Composable
private fun FormularioTipo(vm: ElectroViewModel) {
    val f = vm.formTipo
    val editando = f.editando
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ConEtiqueta("Nombre", Modifier.weight(1f)) {
                Campo(f.nombre, { f.nombre = it }, "Timbre", "tipo-nombre", Modifier.fillMaxWidth())
            }
            ConEtiqueta("Letra", Modifier.width(80.dp)) {
                Campo(
                    f.letra,
                    { f.letra = it.take(2).uppercase() },
                    "TB",
                    "tipo-letra",
                    Modifier.fillMaxWidth(),
                    mayusculas = KeyboardCapitalization.Characters,
                )
            }
        }
        ConEtiqueta("Color") { ElegirColor(f.color) { f.color = it } }
        Interruptor("Cuenta para el límite", "Suma bocas al circuito", f.cuenta) { f.cuenta = it }
        ConEtiqueta("Materiales por cada punto (ejemplos editables)") {
            val c = colores
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val forma = RoundedCornerShape(10.dp)
                f.materiales.forEachIndexed { idx, insumo ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(forma)
                            .background(c.superficie)
                            .border(1.dp, c.borde, forma)
                            .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "${insumo.cantidad} × ${insumo.material}",
                            Modifier.weight(1f),
                            color = c.texto,
                            fontSize = 13.sp,
                        )
                        BotonIcono(Iconos.Cerrar, "Quitar ${insumo.material}", { f.quitarMaterial(idx) }, c.gris)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Campo(
                        f.nuevoMaterialCantidad,
                        { f.nuevoMaterialCantidad = it.filter { ch -> ch.isDigit() }.take(3) },
                        "1",
                        "material-cantidad",
                        Modifier.width(62.dp),
                        numerico = true,
                    )
                    Campo(
                        f.nuevoMaterialNombre,
                        { f.nuevoMaterialNombre = it },
                        "Caja rectangular…",
                        "material-nombre",
                        Modifier.weight(1f),
                        alTerminar = vm::agregarMaterialAlFormTipo,
                    )
                    BotonIcono(Iconos.Mas, "Agregar material", vm::agregarMaterialAlFormTipo, c.acento)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Marca(f.letra.ifBlank { "?" }, color(f.color), 30)
            BotonPrincipal(if (editando == null) "Agregar" else "Guardar", vm::guardarTipo)
            Boton("Cancelar", { f.cerrar() })
        }
        if (editando != null) {
            val b = Borrable(Borrable.Tipo.TipoPunto, editando)
            BotonBorrar(vm.aConfirmar == b, { vm.aConfirmar = b }, { vm.borrar(b) })
        }
    }
}
