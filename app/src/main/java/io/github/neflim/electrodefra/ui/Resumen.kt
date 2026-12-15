package io.github.neflim.electrodefra.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import io.github.neflim.electrodefra.nucleo.textoResumen

@Composable
fun PantallaResumen(vm: ElectroViewModel, obra: Obra) {
    val contexto = LocalContext.current
    val tipos = vm.libro.tipos
    val resumen = obra.resumenPorAmbiente()
    Pagina {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BotonPrincipal(
                    "Exportar plano en PDF",
                    {
                        try {
                            val archivo = exportarPlanoPdf(contexto, obra, tipos)
                            compartirPdf(contexto, archivo, obra.nombre)
                        } catch (e: Exception) {
                            vm.mensaje = Mensaje("No se pudo generar el PDF: ${e.message}", true)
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
