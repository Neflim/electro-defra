package io.github.neflim.electrodefra.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.neflim.electrodefra.ElectroViewModel
import io.github.neflim.electrodefra.Mensaje
import io.github.neflim.electrodefra.nucleo.Obra
import io.github.neflim.electrodefra.nucleo.detalle
import io.github.neflim.electrodefra.nucleo.metros
import io.github.neflim.electrodefra.nucleo.plural
import io.github.neflim.electrodefra.nucleo.textoResumen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PantallaResumen(vm: ElectroViewModel, obra: Obra) {
    val contexto = LocalContext.current
    val ambito = rememberCoroutineScope()
    val tipos = vm.libro.tipos
    val resumen = obra.resumenPorAmbiente()
    val totalFotos = obra.puntos.sumOf { it.fotos.size }
    var incluirFotos by remember(obra.id) { mutableStateOf(true) }
    var exportandoPdf by remember { mutableStateOf(false) }

    Pagina {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (totalFotos > 0) {
                    Tarjeta {
                        Interruptor(
                            "Incluir fotos de los puntos",
                            "$totalFotos ${plural("foto", totalFotos)} al final del PDF",
                            incluirFotos,
                        ) { incluirFotos = it }
                    }
                }
                BotonPrincipal(
                    if (exportandoPdf) "Generando PDF…" else "Exportar plano en PDF",
                    {
                        if (exportandoPdf) return@BotonPrincipal
                        exportandoPdf = true
                        ambito.launch {
                            try {
                                val archivo = withContext(Dispatchers.IO) {
                                    exportarPlanoPdf(contexto, obra, tipos, incluirFotos = totalFotos > 0 && incluirFotos)
                                }
                                compartirPdf(contexto, archivo, obra.nombre)
                            } catch (e: Exception) {
                                vm.mensaje = Mensaje("No se pudo generar el PDF: ${e.message}", true)
                            } finally {
                                exportandoPdf = false
                            }
                        }
                    },
                    Modifier.fillMaxWidth(),
                    icono = Iconos.Documento,
                )
                Boton(
                    "Compartir resumen en texto",
                    {
                        val enviar = Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_SUBJECT, obra.nombre)
                            .putExtra(Intent.EXTRA_TEXT, obra.textoResumen(tipos))
                        contexto.startActivity(Intent.createChooser(enviar, "Compartir resumen"))
                    },
                    Modifier.fillMaxWidth(),
                    icono = Iconos.Compartir,
                )
            }
        }
        item {
            val c = colores
            Tarjeta {
                Titulo("Toda la obra")
                val totales = obra.totales()
                for (t in tipos) {
                    val n = totales[t.id] ?: 0
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Marca(t.letra, color(t.color), 24)
                        Text(t.nombre, Modifier.weight(1f), color = if (n == 0) c.gris else c.texto, fontSize = 14.sp)
                        Text(
                            n.toString(),
                            color = if (n == 0) c.gris else c.texto,
                            fontSize = 15.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }
                val superficie = obra.ambientes.sumOf { it.superficie }
                if (superficie > 0) Nota("Superficie dibujada: ${"%.1f".format(superficie).replace('.', ',')} m²")
            }
        }
        if (resumen.isEmpty()) {
            item { Nota("Todavía no hay ambientes: dibujalos en «Plano».", centrada = true) }
        }
        items(resumen, key = { it.ambiente?.id ?: -1L }) { r ->
            val col = colores
            val a = r.ambiente
            val circ = a?.let { obra.circuito(obra.circuitoDeAmbiente(it)) }
            Tarjeta(
                borde = if (a == null) col.aviso.copy(alpha = 0.6f) else col.borde,
                banda = circ?.let { color(it.color) },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Titulo(a?.nombre ?: "Fuera de los ambientes", Modifier.weight(1f))
                    if (a != null) Nota("${metros(a.ancho)} × ${metros(a.alto)}")
                }
                Nota(detalle(r.porTipo, tipos), color = col.texto)
                if (a != null) {
                    Nota(if (circ != null) "Circuito: ${circ.nombre}" else "Sin circuito asignado", color = if (circ == null) col.aviso else col.gris)
                }
            }
        }
    }
}
