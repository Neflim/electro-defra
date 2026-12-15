package io.github.neflim.electrodefra.nucleo

// Reglas de verificación eléctrica sobre una obra. Cada regla es una función pura
// para poder probarla por separado y que la persona pueda ignorar avisos puntuales.

/** Un aviso detectado en una obra, con [clave] estable para poder ignorarlo en esa obra. */
data class AvisoObra(
    val clave: String,
    val titulo: String,
    val detalle: String,
)

/** Todos los avisos que disparan las reglas actuales sobre [this] obra. */
fun Obra.avisos(tipos: List<TipoPunto>): List<AvisoObra> =
    avisosTomaEnCircuitoDeLuces(this, tipos) +
        avisosLuzEnCircuitoDeTomas(this, tipos) +
        avisosTomaEspecialEnCircuitoComun(this, tipos) +
        avisosTermicaDesproporcionada(this) +
        avisosTableroDisyuntor(this)

/** Avisos vigentes (excluyendo los que la persona eligió ignorar en esta obra). */
fun Obra.avisosActivos(tipos: List<TipoPunto>): List<AvisoObra> =
    avisos(tipos).filterNot { it.clave in avisosIgnorados }

/** Avisos que siguen aplicándose pero fueron ignorados (para poder volver a mostrarlos). */
fun Obra.avisosOcultos(tipos: List<TipoPunto>): List<AvisoObra> =
    avisos(tipos).filter { it.clave in avisosIgnorados }

/** Devuelve `(activos, ocultos)` calculando las reglas una sola vez. */
fun Obra.avisosSeparados(tipos: List<TipoPunto>): Pair<List<AvisoObra>, List<AvisoObra>> =
    avisos(tipos).partition { it.clave !in avisosIgnorados }

/** Regla 1: toma de uso general puesta en un circuito de tipo Luces. */
fun avisosTomaEnCircuitoDeLuces(obra: Obra, tipos: List<TipoPunto>): List<AvisoObra> {
    val tiposPorId = tipos.associateBy { it.id }
    val circuitosPorId = obra.circuitos.associateBy { it.id }
    val circPorAmb = obra.circuitosDeAmbientes()
    val candidatos = obra.puntos.mapNotNull { p ->
        val t = tiposPorId[p.tipo] ?: return@mapNotNull null
        if (!esTipoTomaComun(t)) return@mapNotNull null
        val amb = obra.ambienteEn(p.x, p.y)
        val cid = p.circuito?.takeIf { it in circuitosPorId } ?: amb?.let { circPorAmb[it.id] }
        val c = circuitosPorId[cid] ?: return@mapNotNull null
        if (c.tipo != TipoCircuito.Luces) return@mapNotNull null
        Triple(c, amb, t)
    }
    return candidatos.groupBy { (c, amb, t) -> Triple(c.id, amb?.id, t.id) }.values.map { grupo ->
        val (c, amb, t) = grupo.first()
        val n = grupo.size
        val donde = amb?.let { "en ${it.nombre}" } ?: "fuera de los ambientes"
        val sujeto = if (n == 1) "${t.nombre} $donde está" else "$n ${plural(t.nombre, n)} $donde están"
        AvisoObra(
            clave = "toma-en-luces:${c.id}:${amb?.id ?: 0}:${t.id}",
            titulo = "$sujeto en un circuito de Luces",
            detalle = "${c.nombre} es de Luces. Conviene pasarla a un circuito de Tomas.",
        )
    }
}

/** Regla 2: luz puesta en un circuito de tipo Tomas. */
fun avisosLuzEnCircuitoDeTomas(obra: Obra, tipos: List<TipoPunto>): List<AvisoObra> {
    val tiposPorId = tipos.associateBy { it.id }
    val circuitosPorId = obra.circuitos.associateBy { it.id }
    val circPorAmb = obra.circuitosDeAmbientes()
    val candidatos = obra.puntos.mapNotNull { p ->
        val t = tiposPorId[p.tipo] ?: return@mapNotNull null
        if (!esTipoLuz(t)) return@mapNotNull null
        val amb = obra.ambienteEn(p.x, p.y)
        val cid = p.circuito?.takeIf { it in circuitosPorId } ?: amb?.let { circPorAmb[it.id] }
        val c = circuitosPorId[cid] ?: return@mapNotNull null
        if (c.tipo != TipoCircuito.Tomas) return@mapNotNull null
        Triple(c, amb, t)
    }
    return candidatos.groupBy { (c, amb, t) -> Triple(c.id, amb?.id, t.id) }.values.map { grupo ->
        val (c, amb, t) = grupo.first()
        val n = grupo.size
        val donde = amb?.let { "en ${it.nombre}" } ?: "fuera de los ambientes"
        val sujeto = if (n == 1) "${t.nombre} $donde está" else "$n ${plural(t.nombre, n)} $donde están"
        AvisoObra(
            clave = "luz-en-tomas:${c.id}:${amb?.id ?: 0}:${t.id}",
            titulo = "$sujeto en un circuito de Tomas",
            detalle = "${c.nombre} es de Tomas. Conviene pasarla a un circuito de Luces.",
        )
    }
}

/** Regla 3: toma especial puesta en un circuito común (Luces o Tomas) en vez de Especial. */
fun avisosTomaEspecialEnCircuitoComun(obra: Obra, tipos: List<TipoPunto>): List<AvisoObra> {
    val tiposPorId = tipos.associateBy { it.id }
    val circuitosPorId = obra.circuitos.associateBy { it.id }
    val circPorAmb = obra.circuitosDeAmbientes()
    val candidatos = obra.puntos.mapNotNull { p ->
        val t = tiposPorId[p.tipo] ?: return@mapNotNull null
        if (!esTipoTomaEspecial(t)) return@mapNotNull null
        val amb = obra.ambienteEn(p.x, p.y)
        val cid = p.circuito?.takeIf { it in circuitosPorId } ?: amb?.let { circPorAmb[it.id] }
        val c = circuitosPorId[cid] ?: return@mapNotNull null
        if (c.tipo != TipoCircuito.Luces && c.tipo != TipoCircuito.Tomas) return@mapNotNull null
        Triple(c, amb, t)
    }
    return candidatos.groupBy { (c, amb, t) -> Triple(c.id, amb?.id, t.id) }.values.map { grupo ->
        val (c, amb, t) = grupo.first()
        val n = grupo.size
        val donde = amb?.let { "en ${it.nombre}" } ?: "fuera de los ambientes"
        val tipoTexto = c.tipo!!.etiqueta
        val sujeto = if (n == 1) "${t.nombre} $donde está" else "$n ${plural(t.nombre, n)} $donde están"
        AvisoObra(
            clave = "especial-en-comun:${c.id}:${amb?.id ?: 0}:${t.id}",
            titulo = "$sujeto en un circuito de $tipoTexto",
            detalle = "${c.nombre} es de $tipoTexto. Conviene asignarla a un circuito Especial.",
        )
    }
}

/** Regla 4: térmica con amperaje alto para su tipo (> 16 A en Luces o > 20 A en Tomas). */
fun avisosTermicaDesproporcionada(obra: Obra): List<AvisoObra> = obra.circuitos.mapNotNull { c ->
    val amp = c.amperaje ?: return@mapNotNull null
    when {
        c.tipo == TipoCircuito.Luces && amp > 16 -> AvisoObra(
            clave = "termica-alta:${c.id}",
            titulo = "${c.nombre} (Luces) tiene térmica de $amp A",
            detalle = "Para circuitos de luces se recomienda una térmica de hasta 16 A.",
        )
        c.tipo == TipoCircuito.Tomas && amp > 20 -> AvisoObra(
            clave = "termica-alta:${c.id}",
            titulo = "${c.nombre} (Tomas) tiene térmica de $amp A",
            detalle = "Para tomas de uso general se recomienda una térmica de hasta 20 A.",
        )
        else -> null
    }
}

/**
 * Regla 5: coherencia del tablero cuando hay disyuntores cargados:
 * - circuitos sin disyuntor asignado,
 * - térmicas cuyo amperaje supera al de su disyuntor.
 */
fun avisosTableroDisyuntor(obra: Obra): List<AvisoObra> {
    if (obra.disyuntores.isEmpty()) return emptyList()
    val resultado = mutableListOf<AvisoObra>()
    for (c in obra.circuitos) {
        val d = obra.disyuntor(c.disyuntor)
        if (d == null) {
            resultado += AvisoObra(
                clave = "sin-disyuntor:${c.id}",
                titulo = "${c.nombre} no tiene disyuntor asignado",
                detalle = "Editalo desde Circuitos o Tablero para ubicarlo debajo de un disyuntor.",
            )
        } else if (c.amperaje != null && d.amperaje != null && c.amperaje > d.amperaje) {
            resultado += AvisoObra(
                clave = "termica-supera-disyuntor:${c.id}:${d.id}",
                titulo = "Térmica de ${c.nombre} (${c.amperaje} A) supera a ${d.nombre} (${d.amperaje} A)",
                detalle = "El amperaje del disyuntor tiene que ser igual o mayor al de sus térmicas.",
            )
        }
    }
    return resultado
}

private fun esTipoLuz(t: TipoPunto): Boolean {
    if (t.id == 2L) return true
    val n = sinTildes(t.nombre)
    return "luz" in n || "ilumin" in n
}

private fun esTipoTomaEspecial(t: TipoPunto): Boolean {
    if (t.id == 5L) return true
    val n = sinTildes(t.nombre)
    return "toma" in n && "especial" in n
}

private fun esTipoTomaComun(t: TipoPunto): Boolean {
    if (esTipoTomaEspecial(t)) return false
    if (t.id == 3L) return true
    return "toma" in sinTildes(t.nombre)
}
