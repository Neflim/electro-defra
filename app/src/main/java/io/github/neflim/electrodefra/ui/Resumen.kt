package io.github.neflim.electrodefra.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.neflim.electrodefra.ElectroViewModel
import io.github.neflim.electrodefra.Mensaje
import io.github.neflim.electrodefra.nucleo.Obra
import io.github.neflim.electrodefra.nucleo.RenglonMaterial
import io.github.neflim.electrodefra.nucleo.avisosSeparados
import io.github.neflim.electrodefra.nucleo.calcularPresupuesto
import io.github.neflim.electrodefra.nucleo.detalle
import io.github.neflim.electrodefra.nucleo.formatearFecha
import io.github.neflim.electrodefra.nucleo.formatoDias
import io.github.neflim.electrodefra.nucleo.materialesDeObra
import io.github.neflim.electrodefra.nucleo.metros
import io.github.neflim.electrodefra.nucleo.pesos
import io.github.neflim.electrodefra.nucleo.plural
import io.github.neflim.electrodefra.nucleo.textoMateriales
import io.github.neflim.electrodefra.nucleo.textoPresupuesto
import io.github.neflim.electrodefra.nucleo.textoResumen
import io.github.neflim.electrodefra.nucleo.tieneCableadoOCotas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.roundToLong

@Composable
fun PantallaResumen(vm: ElectroViewModel, obra: Obra) {
    val contexto = LocalContext.current
    val ambito = rememberCoroutineScope()
    val tipos = vm.libro.tipos
    val resumen = remember(obra) { obra.resumenPorAmbiente() }
    val totales = remember(obra) { obra.totales() }
    val superficie = remember(obra) { obra.ambientes.sumOf { it.superficie } }
    val totalFotos = remember(obra) { obra.puntos.sumOf { it.fotos.size } }
    val todosDestacados = remember(obra, tipos) { obra.puntosConNotaOFoto(tipos) }
    val materiales = remember(obra, tipos) { obra.materialesDeObra(tipos) }
    val (avisosActivos, avisosOcultos) = remember(obra, tipos) { obra.avisosSeparados(tipos) }
    val tieneLargos = remember(obra) { obra.circuitos.any { (it.largoMetros ?: 0.0) > 0.0 } }
    val tieneCableado = remember(obra) { obra.tieneCableadoOCotas() }
    val mostrarOpcionCotas = remember(obra, tieneCableado) { tieneCableado || (obra.ambientes.isNotEmpty() && obra.puntos.isNotEmpty()) }
    var incluirFotos by remember(obra.id) { mutableStateOf(true) }
    var incluirCableado by remember(obra.id, tieneCableado) { mutableStateOf(tieneCableado) }
    var exportandoPdf by remember { mutableStateOf(false) }
    var busqueda by remember(obra.id) { mutableStateOf("") }

    Pagina {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (totalFotos > 0 || mostrarOpcionCotas) {
                    Tarjeta {
                        if (mostrarOpcionCotas) {
                            val detalleCableado = buildList {
                                if (obra.tramos.isNotEmpty()) add("${obra.tramos.size} ${plural("tramo", obra.tramos.size)} de cable")
                                if (obra.puertas.isNotEmpty()) add("${obra.puertas.size} ${plural("puerta", obra.puertas.size)}")
                                add("planilla de cotas por caja")
                            }.joinToString(" · ")
                            Interruptor(
                                "Incluir cableado y cotas",
                                detalleCableado,
                                incluirCableado,
                            ) { incluirCableado = it }
                        }
                        if (totalFotos > 0) {
                            Interruptor(
                                "Incluir fotos de los puntos",
                                "$totalFotos ${plural("foto", totalFotos)} al final del PDF",
                                incluirFotos,
                            ) { incluirFotos = it }
                        }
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
                                    exportarPlanoPdf(
                                        contexto,
                                        obra,
                                        tipos,
                                        incluirFotos = totalFotos > 0 && incluirFotos,
                                        incluirCableadoYCotas = mostrarOpcionCotas && incluirCableado,
                                    )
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
                if (superficie > 0) Nota("Superficie dibujada: ${"%.1f".format(superficie).replace('.', ',')} m²")
            }
        }
        if (avisosActivos.isNotEmpty() || avisosOcultos.isNotEmpty()) {
            item { TarjetaAvisos(vm, obra.id, avisosActivos, avisosOcultos) }
        }
        item { TarjetaPresupuesto(vm, obra, materiales) }
        if (materiales.isNotEmpty()) {
            item {
                val c = colores
                Tarjeta {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Titulo("Lista de materiales", Modifier.weight(1f))
                        Boton(
                            "Compartir",
                            {
                                val enviar = Intent(Intent.ACTION_SEND)
                                    .setType("text/plain")
                                    .putExtra(Intent.EXTRA_SUBJECT, "Materiales — ${obra.nombre}")
                                    .putExtra(Intent.EXTRA_TEXT, obra.textoMateriales(tipos))
                                contexto.startActivity(Intent.createChooser(enviar, "Compartir lista de materiales"))
                            },
                            icono = Iconos.Compartir,
                        )
                    }
                    for (r in materiales) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(r.material, Modifier.weight(1f), color = c.texto, fontSize = 14.sp)
                            Text(
                                "${r.cantidad} ${r.unidad}",
                                color = c.texto,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                    Nota(
                        if (tieneLargos) {
                            "Cable estimado en 3 conductores por metro (fase, neutro y tierra). Editá los materiales por punto en Ajustes."
                        } else {
                            "Si cargás el largo aprox. en cada circuito, también calcula metros de caño y cable. Editá los insumos en Ajustes."
                        },
                    )
                }
            }
        }
        if (todosDestacados.isNotEmpty()) {
            item {
                val c = colores
                val filtrados = remember(obra, tipos, busqueda) { obra.puntosConNotaOFoto(tipos, busqueda) }
                Tarjeta {
                    Titulo("Puntos con nota o foto (${todosDestacados.size})")
                    Campo(
                        busqueda,
                        { busqueda = it },
                        "Buscar por nota, ambiente o tipo…",
                        "buscar-puntos",
                        Modifier.fillMaxWidth(),
                        alFinal = if (busqueda.isNotEmpty()) {
                            { BotonIcono(Iconos.Cerrar, "Limpiar búsqueda", { busqueda = "" }, c.gris) }
                        } else {
                            null
                        },
                    )
                    if (filtrados.isEmpty()) {
                        Nota("Ningún punto coincide con «${busqueda.trim()}».")
                    } else {
                        for (p in filtrados) {
                            val tipo = vm.libro.tipo(p.tipo)
                            val amb = obra.ambienteEn(p.x, p.y)?.nombre ?: "Fuera de los ambientes"
                            val circ = obra.circuito(obra.circuitoDe(p))?.nombre
                            val forma = RoundedCornerShape(12.dp)
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(forma)
                                    .background(c.superficie)
                                    .border(1.dp, c.borde, forma)
                                    .clickable { vm.irAlPunto(p.id) }
                                    .testTag("punto-resumen-${p.id}")
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (tipo != null) Marca(tipo.letra, color(tipo.color), 26)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        p.nota.ifBlank { tipo?.nombre ?: "Punto" },
                                        color = c.texto,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val detalleUbicacion = buildList {
                                        if (p.nota.isNotBlank() && tipo != null) add(tipo.nombre)
                                        add(amb)
                                        if (circ != null) add(circ)
                                    }.joinToString(" · ")
                                    Nota(detalleUbicacion)
                                }
                                if (p.fotos.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Iconos.Camara, null, Modifier.size(15.dp), tint = c.acento)
                                        Text(
                                            p.fotos.size.toString(),
                                            color = c.acento,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            style = TextStyle(fontFeatureSettings = "tnum"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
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

@Composable
private fun TarjetaPresupuesto(vm: ElectroViewModel, obra: Obra, materiales: List<RenglonMaterial>) {
    val c = colores
    val contexto = LocalContext.current
    val ambito = rememberCoroutineScope()
    val tipos = vm.libro.tipos
    val precios = vm.libro.precios
    val calc = remember(obra, tipos, precios, materiales) { obra.calcularPresupuesto(tipos, precios, materiales) }
    val p = obra.presupuesto
    val diasInicial = remember(obra.id, p.diasTrabajo) {
        val dec = (p.diasTrabajo * 10).roundToLong()
        if (dec % 10L == 0L) (dec / 10L).toString() else "${dec / 10L},${dec % 10L}"
    }
    var dias by remember(obra.id, p.diasTrabajo) { mutableStateOf(diasInicial) }
    var ajuste by remember(obra.id, p.ajustePorcentaje) { mutableStateOf(p.ajustePorcentaje.toString()) }
    var validoHasta by remember(obra.id, p.validoHasta) { mutableStateOf(formatearFecha(p.validoHasta)) }
    var exportandoPdf by remember { mutableStateOf(false) }
    val cambioPendiente = dias != diasInicial || ajuste != p.ajustePorcentaje.toString() || validoHasta != formatearFecha(p.validoHasta)
    val guardar = { vm.guardarPresupuesto(dias, ajuste, validoHasta) }

    Tarjeta {
        Titulo("Presupuesto")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ConEtiqueta("Días de trabajo", Modifier.weight(1f)) {
                Campo(dias, { dias = it }, "1", "presupuesto-dias", Modifier.fillMaxWidth(), numerico = true)
            }
            ConEtiqueta("Ajuste (%)", Modifier.weight(1f)) {
                Campo(
                    ajuste,
                    { ajuste = it.filter { ch -> ch.isDigit() || ch == '-' || ch == '+' }.take(4) },
                    "0 o -10",
                    "presupuesto-ajuste",
                    Modifier.fillMaxWidth(),
                )
            }
        }
        ConEtiqueta("Válido hasta (dd/mm/aaaa)") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Campo(
                    validoHasta,
                    { validoHasta = it },
                    "Opcional",
                    "presupuesto-validez",
                    Modifier.weight(1f),
                    alTerminar = { guardar() },
                )
                Boton("+15 d", {
                    val nueva = formatearFecha(LocalDate.now().plusDays(15))
                    validoHasta = nueva
                    vm.guardarPresupuesto(dias, ajuste, nueva)
                })
                Boton("+30 d", {
                    val nueva = formatearFecha(LocalDate.now().plusDays(30))
                    validoHasta = nueva
                    vm.guardarPresupuesto(dias, ajuste, nueva)
                })
            }
        }
        if (cambioPendiente) {
            BotonPrincipal("Guardar presupuesto", { guardar() })
        }

        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(c.superficie)
                .border(1.dp, c.borde, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilaMonto("Materiales", pesos(calc.totalMateriales), c.texto)
            FilaMonto(
                "Mano de obra (${formatoDias(calc.diasTrabajo)} × ${pesos(calc.precioDia)})",
                pesos(calc.totalManoDeObra),
                c.texto,
            )
            if (calc.ajustePorcentaje != 0) {
                val signo = if (calc.ajustePorcentaje > 0) "+" else ""
                FilaMonto("Ajuste ($signo${calc.ajustePorcentaje}%)", pesos(calc.montoAjuste), c.gris)
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Total estimado", color = c.texto, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    pesos(calc.totalGeneral),
                    color = c.acento,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        }

        if (calc.precioDia == 0L || calc.sinPrecio > 0) {
            val faltan = buildList {
                if (calc.precioDia == 0L) add("el valor por día")
                if (calc.sinPrecio > 0) add("${calc.sinPrecio} ${if (calc.sinPrecio == 1) "material" else "materiales"}")
            }.joinToString(" y ")
            Nota("Falta cargar precio de $faltan en Ajustes → Precios.", color = c.aviso)
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonPrincipal(
                if (exportandoPdf) "Generando presupuesto…" else "PDF de presupuesto",
                {
                    if (exportandoPdf) return@BotonPrincipal
                    if (cambioPendiente && !guardar()) return@BotonPrincipal
                    val obraActual = vm.libro.obra(obra.id) ?: obra
                    val tiposActuales = vm.libro.tipos
                    val preciosActuales = vm.libro.precios
                    exportandoPdf = true
                    ambito.launch {
                        try {
                            val archivo = withContext(Dispatchers.IO) {
                                exportarPresupuestoPdf(contexto, obraActual, tiposActuales, preciosActuales)
                            }
                            compartirPdf(
                                contexto,
                                archivo,
                                "Presupuesto — ${obraActual.nombre}",
                                "Compartir presupuesto en PDF",
                            )
                        } catch (e: Exception) {
                            vm.mensaje = Mensaje("No se pudo generar el presupuesto en PDF: ${e.message}", true)
                        } finally {
                            exportandoPdf = false
                        }
                    }
                },
                Modifier.fillMaxWidth(),
                icono = Iconos.Documento,
            )
            Boton(
                "Compartir presupuesto en texto",
                {
                    if (cambioPendiente && !guardar()) return@Boton
                    val obraActual = vm.libro.obra(obra.id) ?: obra
                    val enviar = Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, "Presupuesto — ${obraActual.nombre}")
                        .putExtra(Intent.EXTRA_TEXT, obraActual.textoPresupuesto(vm.libro.tipos, vm.libro.precios))
                    contexto.startActivity(Intent.createChooser(enviar, "Compartir presupuesto"))
                },
                Modifier.fillMaxWidth(),
                icono = Iconos.Compartir,
            )
        }
    }
}

@Composable
private fun FilaMonto(etiqueta: String, monto: String, colorTexto: Color) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(etiqueta, Modifier.weight(1f), color = colorTexto, fontSize = 13.sp)
        Text(
            monto,
            color = colorTexto,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}
