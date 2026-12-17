package io.github.neflim.electrodefra.nucleo

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.roundToLong

// El formato del archivo de datos. Si alguna vez cambia, se sube `version` y se
// agrega acá cómo leer lo viejo.

private const val VERSION_ACTUAL = VERSION_DATOS

/** Dos decimales alcanzan: es un centímetro. */
private fun cm(valor: Double): Double = (valor * 100).roundToLong() / 100.0

private fun JSONObject.longONull(nombre: String): Long? = if (isNull(nombre) || !has(nombre)) null else getLong(nombre)

private fun JSONObject.intONull(nombre: String): Int? = if (isNull(nombre) || !has(nombre)) null else getInt(nombre)

private fun JSONObject.doubleONull(nombre: String): Double? = if (isNull(nombre) || !has(nombre)) null else getDouble(nombre)

private inline fun <T> JSONArray.lista(leer: (JSONObject) -> T): List<T> = (0 until length()).map { leer(getJSONObject(it)) }

fun Libro.aJson(): String {
    val raiz = JSONObject()
    raiz.put("version", VERSION_ACTUAL)
    raiz.put("ultimoId", ultimoId)
    raiz.put(
        "tipos",
        JSONArray(
            tipos.map { t ->
                JSONObject()
                    .put("id", t.id)
                    .put("nombre", t.nombre)
                    .put("letra", t.letra)
                    .put("color", t.color)
                    .put("cuenta", t.cuenta)
                    .put(
                        "materiales",
                        JSONArray(
                            t.materiales.map { m ->
                                JSONObject().put("material", m.material).put("cantidad", m.cantidad)
                            },
                        ),
                    )
            },
        ),
    )
    raiz.put("obras", JSONArray(obras.map { it.aJson() }))
    val preciosObj = JSONObject().put("diaTrabajo", precios.diaTrabajo)
    val matsObj = JSONObject()
    for ((k, v) in precios.materiales.toSortedMap()) matsObj.put(k, v)
    preciosObj.put("materiales", matsObj)
    raiz.put("precios", preciosObj)
    return raiz.toString(2)
}

private fun Obra.aJson(): JSONObject = JSONObject()
    .put("id", id)
    .put("nombre", nombre)
    .put("direccion", direccion)
    .put("creada", creada.toString())
    .put("estado", estado.codigo)
    .put("cliente", cliente)
    .put("telefono", telefono)
    .put(
        "ambientes",
        JSONArray(
            ambientes.map { a ->
                JSONObject()
                    .put("id", a.id)
                    .put("nombre", a.nombre)
                    .put("x", cm(a.x))
                    .put("y", cm(a.y))
                    .put("ancho", cm(a.ancho))
                    .put("alto", cm(a.alto))
                    .put("circuito", a.circuito ?: JSONObject.NULL)
                    .put("alturaTecho", a.alturaTecho?.let { cm(it) } ?: JSONObject.NULL)
            },
        ),
    )
    .put(
        "disyuntores",
        JSONArray(
            disyuntores.map { d ->
                JSONObject()
                    .put("id", d.id)
                    .put("nombre", d.nombre)
                    .put("amperaje", d.amperaje ?: JSONObject.NULL)
            },
        ),
    )
    .put(
        "circuitos",
        JSONArray(
            circuitos.map { c ->
                JSONObject()
                    .put("id", c.id)
                    .put("nombre", c.nombre)
                    .put("color", c.color)
                    .put("limite", c.limite)
                    .put("tipo", c.tipo?.codigo ?: JSONObject.NULL)
                    .put("amperaje", c.amperaje ?: JSONObject.NULL)
                    .put("disyuntor", c.disyuntor ?: JSONObject.NULL)
                    .put("largo", c.largoMetros?.let { cm(it) } ?: JSONObject.NULL)
            },
        ),
    )
    .put(
        "puntos",
        JSONArray(
            puntos.map { p ->
                JSONObject()
                    .put("id", p.id)
                    .put("tipo", p.tipo)
                    .put("x", cm(p.x))
                    .put("y", cm(p.y))
                    .put("circuito", p.circuito ?: JSONObject.NULL)
                    .put("nota", p.nota)
                    .put("fotos", JSONArray(p.fotos))
                    .put("alturaPiso", p.alturaPiso?.let { cm(it) } ?: JSONObject.NULL)
            },
        ),
    )
    .put(
        "fondo",
        fondo?.let { f ->
            JSONObject()
                .put("archivo", f.archivo)
                .put("x", cm(f.x))
                .put("y", cm(f.y))
                .put("escala", f.metrosPorPixel)
        } ?: JSONObject.NULL,
    )
    .put("avisosIgnorados", JSONArray(avisosIgnorados.sorted()))
    .put(
        "presupuesto",
        JSONObject()
            .put("dias", presupuesto.diasTrabajo)
            .put("ajuste", presupuesto.ajustePorcentaje)
            .put("validoHasta", presupuesto.validoHasta?.toString() ?: JSONObject.NULL),
    )
    .put(
        "puertas",
        JSONArray(
            puertas.map { pt ->
                JSONObject()
                    .put("id", pt.id)
                    .put("ambiente", pt.ambienteId)
                    .put("lado", pt.lado.codigo)
                    .put("posicion", cm(pt.posicion))
                    .put("ancho", cm(pt.ancho))
            },
        ),
    )
    .put(
        "tramos",
        JSONArray(
            tramos.map { t ->
                JSONObject()
                    .put("id", t.id)
                    .put("desde", t.desdePuntoId)
                    .put("hasta", t.hastaPuntoId)
                    .put("colores", JSONArray(t.colores.map { it.codigo }))
                    .put("distancia", t.distanciaManual?.let { cm(it) } ?: JSONObject.NULL)
                    .put("nota", t.nota)
                    .put(
                        "quiebres",
                        JSONArray(
                            t.quiebres.map { v ->
                                JSONObject().put("x", cm(v.x)).put("y", cm(v.y))
                            },
                        ),
                    )
            },
        ),
    )

/** Lanza [Aviso] si el archivo es de una versión más nueva de la app. */
fun libroDesdeJson(texto: String): Libro {
    val raiz = JSONObject(texto)
    val version = raiz.optInt("version", 0)
    if (version > VERSION_ACTUAL) throw Aviso("Estos datos son de una versión más nueva de Electro Defra: actualizá la app")
    if (version < 1 || !raiz.has("obras")) throw Aviso("Ese archivo no es una copia de Electro Defra")
    val tipos = raiz.getJSONArray("tipos").lista { t ->
        val id = t.getLong("id")
        // En versiones 1..6 no existía «materiales»: cargamos los ejemplos iniciales para los tipos base.
        val materiales = if (t.has("materiales") && !t.isNull("materiales")) {
            t.getJSONArray("materiales").lista { m ->
                Insumo(m.getString("material"), m.getInt("cantidad"))
            }
        } else {
            materialesInicialesDe(id)
        }
        TipoPunto(id, t.getString("nombre"), t.getString("letra"), t.getInt("color"), t.getBoolean("cuenta"), materiales)
    }
    val obras = raiz.getJSONArray("obras").lista { o ->
        val ambientes = o.getJSONArray("ambientes").lista { a ->
            Ambiente(
                a.getLong("id"), a.getString("nombre"),
                a.getDouble("x"), a.getDouble("y"), a.getDouble("ancho"), a.getDouble("alto"),
                a.longONull("circuito"),
                a.doubleONull("alturaTecho")?.takeIf { it.isFinite() && it > 0.0 },
            )
        }
        val puntos = o.getJSONArray("puntos").lista { p ->
            val fotosJson = p.optJSONArray("fotos")
            val fotos = if (fotosJson == null) {
                emptyList()
            } else {
                (0 until fotosJson.length()).mapNotNull { i ->
                    fotosJson.optString(i, "").takeIf { it.isNotBlank() }
                }
            }
            Punto(
                p.getLong("id"),
                p.getLong("tipo"),
                p.getDouble("x"),
                p.getDouble("y"),
                p.longONull("circuito"),
                p.optString("nota"),
                fotos,
                p.doubleONull("alturaPiso")?.takeIf { it.isFinite() && it >= 0.0 },
            )
        }
        val idsAmbientes = ambientes.map { it.id }.toSet()
        val idsPuntos = puntos.map { it.id }.toSet()
        Obra(
            id = o.getLong("id"),
            nombre = o.getString("nombre"),
            direccion = o.optString("direccion"),
            creada = LocalDate.parse(o.getString("creada")),
            // En versión 1 no existían estado, cliente ni teléfono: quedan con sus valores iniciales.
            estado = EstadoObra.desdeCodigo(o.optString("estado", "")),
            cliente = o.optString("cliente", ""),
            telefono = o.optString("telefono", ""),
            ambientes = ambientes,
            disyuntores = o.optJSONArray("disyuntores")?.lista { d ->
                Disyuntor(d.getLong("id"), d.getString("nombre"), d.intONull("amperaje"))
            }.orEmpty(),
            circuitos = o.getJSONArray("circuitos").lista { c ->
                // En versiones 1..4 no existían tipo, amperaje ni disyuntor: quedan en `null`.
                val codigoTipo = if (c.isNull("tipo") || !c.has("tipo")) null else c.optString("tipo", "")
                Circuito(
                    c.getLong("id"),
                    c.getString("nombre"),
                    c.getInt("color"),
                    c.getInt("limite"),
                    TipoCircuito.desdeCodigo(codigoTipo),
                    c.intONull("amperaje"),
                    c.longONull("disyuntor"),
                    c.doubleONull("largo"),
                )
            },
            puntos = puntos,
            // En versiones 1 y 2 no existía foto de fondo: queda en `null`.
            fondo = o.optJSONObject("fondo")?.let { f ->
                val archivo = f.optString("archivo", "")
                val escala = f.optDouble("escala", Double.NaN)
                if (archivo.isNotBlank() && !escala.isNaN() && escala > 0.0) {
                    FondoPlano(archivo, f.optDouble("x", 0.0), f.optDouble("y", 0.0), escala)
                } else {
                    null
                }
            },
            // En versiones 1..5 no existían avisos ignorados: queda vacío.
            avisosIgnorados = o.optJSONArray("avisosIgnorados")?.let { arr ->
                (0 until arr.length()).mapNotNull { i -> arr.optString(i, "").takeIf { it.isNotBlank() } }.toSet()
            }.orEmpty(),
            // En versiones 1..7 no existía presupuesto: queda con sus valores iniciales.
            presupuesto = o.optJSONObject("presupuesto")?.let { pr ->
                val validoStr = if (pr.isNull("validoHasta") || !pr.has("validoHasta")) null else pr.optString("validoHasta", "")
                val valido = validoStr?.takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) }
                val dias = pr.doubleONull("dias")?.takeIf { it.isFinite() && it >= 0.0 } ?: 1.0
                DatosPresupuesto(
                    diasTrabajo = dias,
                    ajustePorcentaje = pr.optInt("ajuste", 0),
                    validoHasta = valido,
                )
            } ?: DatosPresupuesto(),
            // En versiones 1..8 no existían puertas ni tramos de cableado: quedan vacíos y se descartan huérfanos.
            puertas = o.optJSONArray("puertas")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    val pt = arr.getJSONObject(i)
                    val ambId = pt.getLong("ambiente")
                    if (ambId !in idsAmbientes) return@mapNotNull null
                    val lado = LadoPared.desdeCodigo(pt.optString("lado", "")) ?: return@mapNotNull null
                    val pos = pt.optDouble("posicion", Double.NaN)
                    val ancho = pt.optDouble("ancho", 0.8)
                    if (!pos.isFinite() || !ancho.isFinite() || ancho <= 0.0) return@mapNotNull null
                    Puerta(pt.getLong("id"), ambId, lado, pos, ancho)
                }
            }.orEmpty(),
            tramos = o.optJSONArray("tramos")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    val t = arr.getJSONObject(i)
                    val desde = t.getLong("desde")
                    val hasta = t.getLong("hasta")
                    if (desde == hasta || desde !in idsPuntos || hasta !in idsPuntos) return@mapNotNull null
                    val colsJson = t.optJSONArray("colores")
                    val cols = if (colsJson == null) {
                        ColorCable.POR_DEFECTO
                    } else {
                        (0 until colsJson.length()).mapNotNull { j ->
                            ColorCable.desdeCodigo(colsJson.optString(j, ""))
                        }.distinct().ifEmpty { ColorCable.POR_DEFECTO }
                    }
                    val quiebresJson = t.optJSONArray("quiebres")
                    val quiebres = if (quiebresJson == null) {
                        emptyList()
                    } else {
                        (0 until quiebresJson.length()).mapNotNull { j ->
                            val q = quiebresJson.optJSONObject(j) ?: return@mapNotNull null
                            val qx = q.optDouble("x", Double.NaN)
                            val qy = q.optDouble("y", Double.NaN)
                            if (qx.isFinite() && qy.isFinite()) Vertice(qx, qy) else null
                        }.take(MAX_QUIEBRES_TRAMO)
                    }
                    TramoCable(
                        id = t.getLong("id"),
                        desdePuntoId = desde,
                        hastaPuntoId = hasta,
                        colores = cols,
                        distanciaManual = t.doubleONull("distancia")?.takeIf { it.isFinite() && it > 0.0 },
                        nota = t.optString("nota", ""),
                        quiebres = quiebres,
                    )
                }
            }.orEmpty(),
        )
    }
    val precios = raiz.optJSONObject("precios")?.let { pr ->
        val mapa = LinkedHashMap<String, Long>()
        val mats = pr.optJSONObject("materiales")
        if (mats != null) {
            val claves = mats.keys()
            while (claves.hasNext()) {
                val k = claves.next()
                val v = mats.optLong(k, 0L)
                if (v > 0L) mapa[k] = v
            }
        }
        Precios(diaTrabajo = pr.optLong("diaTrabajo", 0L), materiales = mapa)
    } ?: Precios()
    // Por si el archivo se armó a mano: que ningún id nuevo choque con uno existente.
    val mayor = (
        tipos.map { it.id } + obras.flatMap { o ->
            listOf(o.id) +
                o.ambientes.map { it.id } +
                o.disyuntores.map { it.id } +
                o.circuitos.map { it.id } +
                o.puntos.map { it.id } +
                o.puertas.map { it.id } +
                o.tramos.map { it.id }
        }
        ).maxOrNull() ?: 0
    return Libro(version = VERSION_ACTUAL, ultimoId = maxOf(raiz.getLong("ultimoId"), mayor), tipos = tipos, obras = obras, precios = precios)
}
