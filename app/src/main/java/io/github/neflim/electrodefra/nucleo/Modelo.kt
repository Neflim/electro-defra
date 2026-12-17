package io.github.neflim.electrodefra.nucleo

import java.text.Normalizer
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToLong

// Qué se guarda y cómo se cuenta. No sabe nada de Android, así se puede probar en la PC.
// Las medidas van en metros; x crece hacia la derecha e y hacia abajo.

/** Error pensado para mostrárselo tal cual a la persona. */
class Aviso(mensaje: String) : Exception(mensaje)

/** Versión actual del formato de datos en disco (nucleo/Json.kt). */
const val VERSION_DATOS = 10

/** Cuántos colores tiene la paleta (ui/Tema.kt). Los datos guardan solo el número. */
const val CANTIDAD_COLORES = 8

/** Límite de bocas con el que arranca cada circuito nuevo. Se puede cambiar en cada uno. */
const val LIMITE_INICIAL = 15

/** Lo más chico que puede ser un ambiente, de cada lado. */
const val LADO_MINIMO = 0.5

/** Lo más grande, para que un número mal escrito no deje un plano gigante. */
const val LADO_MAXIMO = 100.0

/** Cuántos cambios se guardan en memoria para deshacer en la obra abierta. */
const val LIMITE_HISTORIAL = 30

/** Separación en metros a la derecha cuando se duplica un ambiente. */
const val SEPARACION_DUPLICADO = 0.5

/**
 * Una clase de punto: toma, luz, térmica… Cada una con su color y una letra,
 * porque con el sol en la pantalla los colores solos se confunden.
 * [cuenta] dice si suma para el límite de bocas del circuito.
 */
data class TipoPunto(
    val id: Long,
    val nombre: String,
    val letra: String,
    val color: Int,
    val cuenta: Boolean,
    val materiales: List<Insumo> = emptyList(),
)

/** Un rectángulo del plano: un ambiente o un sector de la casa. */
data class Ambiente(
    val id: Long,
    val nombre: String,
    val x: Double,
    val y: Double,
    val ancho: Double,
    val alto: Double,
    /** El circuito que toman los puntos de adentro, salvo que se les elija otro. */
    val circuito: Long? = null,
    /** Altura del techo en metros (opcional, ej. `2.6`), para calcular distancia al techo de cada caja. */
    val alturaTecho: Double? = null,
) {
    val superficie: Double get() = ancho * alto

    /** Si [otro] queda entero adentro de este. */
    fun rodea(otro: Ambiente): Boolean = contiene(otro.x, otro.y) && contiene(otro.x + otro.ancho, otro.y + otro.alto)

    fun contiene(px: Double, py: Double): Boolean =
        px >= x - BORDE && px <= x + ancho + BORDE && py >= y - BORDE && py <= y + alto + BORDE

    private companion object {
        /** Un punto justo sobre la pared cuenta para el ambiente. */
        const val BORDE = 0.001
    }
}

/**
 * Clase de circuito del tablero. Al crear uno nuevo sugiere el límite de bocas y el amperaje
 * de la térmica, pero todo queda editable. Los circuitos viejos quedan con tipo `null` («Sin tipo»).
 */
enum class TipoCircuito(
    val etiqueta: String,
    val codigo: String,
    val limiteSugerido: Int,
    val amperajeSugerido: Int,
) {
    Luces("Luces", "luces", limiteSugerido = 15, amperajeSugerido = 10),
    Tomas("Tomas", "tomas", limiteSugerido = 15, amperajeSugerido = 16),
    Especial("Especial", "especial", limiteSugerido = 12, amperajeSugerido = 20);

    companion object {
        fun desdeCodigo(codigo: String?): TipoCircuito? =
            entries.firstOrNull { it.codigo == codigo }
    }
}

/** Un disyuntor (interruptor diferencial) del tablero que agrupa térmicas. */
data class Disyuntor(
    val id: Long,
    val nombre: String,
    /** Amperaje nominal en amperes (ej. 40 A), o `null` si no se cargó. */
    val amperaje: Int? = null,
)

/** Un circuito del tablero, con su térmica, y cuántas bocas admite. */
data class Circuito(
    val id: Long,
    val nombre: String,
    val color: Int,
    val limite: Int,
    /** `null`: sin tipo asignado (por ejemplo, circuitos cargados antes de esta versión). */
    val tipo: TipoCircuito? = null,
    /** Amperaje de la térmica en amperes (ej. 10, 16, 20), o `null` si no se cargó. */
    val amperaje: Int? = null,
    /** Id del [Disyuntor] del que cuelga en el tablero, o `null` si todavía no se asignó. */
    val disyuntor: Long? = null,
    /** Largo aproximado del tendido en metros (opcional, para estimar caño y cable). */
    val largoMetros: Double? = null,
)

/** Una boca, una térmica, una llave… puesta en el plano. */
data class Punto(
    val id: Long,
    val tipo: Long,
    val x: Double,
    val y: Double,
    /** `null`: el del ambiente donde está. */
    val circuito: Long? = null,
    val nota: String = "",
    /** Nombres de archivo dentro de `filesDir/fotos/`, por ejemplo `14-1.jpg`. */
    val fotos: List<String> = emptyList(),
    /** Altura desde el piso en metros (opcional, ej. `0.3` para toma, `1.1` para llave). */
    val alturaPiso: Double? = null,
)

/** Cómo está un circuito: cuántas bocas lleva contra su límite. */
data class EstadoCircuito(
    val circuito: Circuito,
    val bocas: Int,
    /** Cuántos puntos de cada tipo tiene (también los que no cuentan, como las llaves). */
    val porTipo: Map<Long, Int>,
    /** Los ambientes donde tiene puntos o que lo tienen asignado. */
    val ambientes: List<String>,
) {
    val libres: Int get() = circuito.limite - bocas
    val pasado: Boolean get() = bocas > circuito.limite
    val lleno: Boolean get() = bocas == circuito.limite
}

/** Lo que hay en un ambiente. `ambiente` en `null` es lo que quedó fuera de todos. */
data class ResumenAmbiente(val ambiente: Ambiente?, val porTipo: Map<Long, Int>) {
    val total: Int get() = porTipo.values.sum()
}

/** En qué etapa está una obra. */
enum class EstadoObra(val etiqueta: String, val codigo: String) {
    Relevada("Relevada", "relevada"),
    Presupuestada("Presupuestada", "presupuestada"),
    EnCurso("En curso", "en_curso"),
    Terminada("Terminada", "terminada");

    companion object {
        fun desdeCodigo(codigo: String?): EstadoObra =
            entries.firstOrNull { it.codigo == codigo } ?: Relevada
    }
}

/** Foto de fondo de un plano en papel para calcar sobre la grilla. */
data class FondoPlano(
    /** Nombre del archivo dentro de `filesDir/fondos/`, por ejemplo `12.jpg`. */
    val archivo: String,
    /** Esquina superior izquierda de la foto, en metros del plano. */
    val x: Double = 0.0,
    val y: Double = 0.0,
    /** Cuántos metros del plano representa cada píxel de la imagen guardada. */
    val metrosPorPixel: Double = 0.01,
) {
    /**
     * Ajusta la escala a partir de dos puntos tocados en el plano (en metros actuales) y la
     * medida real entre ellos, dejando quieto el punto medio para que la foto no se escape.
     */
    fun calibrar(ax: Double, ay: Double, bx: Double, by: Double, metrosReales: Double): FondoPlano {
        if (metrosReales.isNaN() || metrosReales < 0.05 || metrosReales > 500.0) {
            throw Aviso("Escribí una medida real entre 0,05 m y 500 m")
        }
        val distActual = hypot(bx - ax, by - ay)
        if (distActual < 0.001) {
            throw Aviso("Tocá dos puntos separados sobre la foto para medir la escala")
        }
        val factor = metrosReales / distActual
        val nuevaEscala = metrosPorPixel * factor
        if (nuevaEscala < 0.00005 || nuevaEscala > 1.0) {
            throw Aviso("Esa medida deja la foto demasiado grande o chica: revisá los puntos y el número")
        }
        val cx = (ax + bx) / 2.0
        val cy = (ay + by) / 2.0
        return copy(
            x = cx - (cx - x) * factor,
            y = cy - (cy - y) * factor,
            metrosPorPixel = nuevaEscala,
        )
    }
}

/** Una casa o un trabajo. */
data class Obra(
    val id: Long,
    val nombre: String,
    val direccion: String = "",
    val creada: LocalDate,
    val estado: EstadoObra = EstadoObra.Relevada,
    val cliente: String = "",
    val telefono: String = "",
    val ambientes: List<Ambiente> = emptyList(),
    val disyuntores: List<Disyuntor> = emptyList(),
    val circuitos: List<Circuito> = emptyList(),
    val puntos: List<Punto> = emptyList(),
    /** Foto del plano en papel para calcar (el archivo queda solo en este celular). */
    val fondo: FondoPlano? = null,
    /** Claves de avisos que la persona decidió ignorar en esta obra. */
    val avisosIgnorados: Set<String> = emptySet(),
    /** Días de trabajo, ajuste % y validez del presupuesto de esta obra. */
    val presupuesto: DatosPresupuesto = DatosPresupuesto(),
    /** Puertas ubicadas en las paredes de los ambientes (para referencia de distancias). */
    val puertas: List<Puerta> = emptyList(),
    /** Tramos de cableado con colores reales conectando cajas/puntos entre sí. */
    val tramos: List<TramoCable> = emptyList(),
) {
    fun ambiente(id: Long): Ambiente? = ambientes.firstOrNull { it.id == id }
    fun disyuntor(id: Long?): Disyuntor? = disyuntores.firstOrNull { it.id == id }
    fun circuito(id: Long?): Circuito? = circuitos.firstOrNull { it.id == id }
    fun punto(id: Long): Punto? = puntos.firstOrNull { it.id == id }
    fun puerta(id: Long): Puerta? = puertas.firstOrNull { it.id == id }
    fun tramo(id: Long): TramoCable? = tramos.firstOrNull { it.id == id }

    /** Los ambientes que tienen adentro ese lugar, del más chico al más grande. */
    fun ambientesEn(x: Double, y: Double): List<Ambiente> =
        ambientes.filter { it.contiene(x, y) }.sortedBy { it.superficie }

    /**
     * El ambiente de un lugar. Si hay uno adentro de otro (la cocina dentro del
     * sector 2), es el más chico.
     */
    fun ambienteEn(x: Double, y: Double): Ambiente? {
        var mejor: Ambiente? = null
        var mejorSup = Double.POSITIVE_INFINITY
        for (a in ambientes) {
            if (a.contiene(x, y)) {
                val sup = a.superficie
                if (sup < mejorSup) {
                    mejor = a
                    mejorSup = sup
                }
            }
        }
        return mejor
    }

    /**
     * El circuito de un punto: el que se le eligió, o el del ambiente donde está.
     * Si ese ambiente no tiene, se busca en el que lo contiene (la cocina sin
     * circuito propio toma el del sector 2).
     */
    fun circuitoDe(p: Punto): Long? {
        if (p.circuito != null && circuito(p.circuito) != null) return p.circuito
        return ambienteEn(p.x, p.y)?.let { circuitoDeAmbiente(it) }
    }

    /**
     * El circuito de un ambiente: el suyo, o el del que lo contiene (la cocina
     * dentro del sector 2). `null` si no tiene ninguno.
     */
    fun circuitoDeAmbiente(a: Ambiente): Long? {
        val idsValidos = circuitos.map { it.id }.toSet()
        return circuitoDeAmbienteConIds(a, idsValidos)
    }

    internal fun circuitoDeAmbienteConIds(a: Ambiente, idsCircuitos: Set<Long>): Long? {
        if (a.circuito != null && a.circuito in idsCircuitos) return a.circuito
        var mejorCircuito: Long? = null
        var mejorSup = Double.POSITIVE_INFINITY
        val supA = a.superficie
        for (c in ambientes) {
            val idCirc = c.circuito
            if (c.id != a.id && idCirc != null && idCirc in idsCircuitos) {
                val supC = c.superficie
                if (supC >= supA && supC < mejorSup && c.rodea(a)) {
                    mejorCircuito = idCirc
                    mejorSup = supC
                }
            }
        }
        return mejorCircuito
    }

    /** Mapa `ambienteId -> circuitoId` ya resuelto (incluyendo herencia de sectores). */
    fun circuitosDeAmbientes(): Map<Long, Long?> {
        val idsCircuitos = circuitos.map { it.id }.toSet()
        return ambientes.associate { it.id to circuitoDeAmbienteConIds(it, idsCircuitos) }
    }

    /** Los ambientes que tienen adentro a este, del más chico al más grande. */
    fun contenedores(a: Ambiente): List<Ambiente> =
        ambientes.filter { it.id != a.id && it.superficie >= a.superficie && it.rodea(a) }.sortedBy { it.superficie }

    /**
     * Lo que se lleva un ambiente cuando se lo arrastra: los puntos que tiene
     * adentro y los ambientes más chicos que están enteros adentro suyo.
     */
    fun contenidoDe(a: Ambiente): Pair<Set<Long>, Set<Long>> {
        val puntosAdentro = puntos.filter { a.contiene(it.x, it.y) }.map { it.id }.toSet()
        val ambientesAdentro = ambientes.filter { it.id != a.id && it.superficie < a.superficie && a.rodea(it) }.map { it.id }.toSet()
        return puntosAdentro to ambientesAdentro
    }

    /** Si el circuito del punto viene del ambiente y no se le eligió a mano. */
    fun heredaCircuito(p: Punto): Boolean = p.circuito == null || circuito(p.circuito) == null

    fun estados(tipos: List<TipoPunto>): List<EstadoCircuito> {
        val cuentan = tipos.filter { it.cuenta }.map { it.id }.toSet()
        val idsCircuitos = circuitos.map { it.id }.toSet()
        val circPorAmb = ambientes.associate { it.id to circuitoDeAmbienteConIds(it, idsCircuitos) }
        val puntosPorCirc = HashMap<Long, MutableList<Punto>>()
        val ambsPorCirc = HashMap<Long, LinkedHashMap<Long, String>>()
        for (a in ambientes) {
            val cid = a.circuito ?: continue
            if (cid in idsCircuitos) {
                ambsPorCirc.getOrPut(cid) { LinkedHashMap() }[a.id] = a.nombre
            }
        }
        for (p in puntos) {
            val amb = ambienteEn(p.x, p.y)
            val cid = if (p.circuito != null && p.circuito in idsCircuitos) {
                p.circuito
            } else {
                amb?.let { circPorAmb[it.id] }
            } ?: continue
            puntosPorCirc.getOrPut(cid) { mutableListOf() }.add(p)
            if (amb != null) {
                ambsPorCirc.getOrPut(cid) { LinkedHashMap() }.putIfAbsent(amb.id, amb.nombre)
            }
        }
        return circuitos.map { c ->
            val suyos = puntosPorCirc[c.id].orEmpty()
            EstadoCircuito(
                circuito = c,
                bocas = suyos.count { it.tipo in cuentan },
                porTipo = suyos.groupingBy { it.tipo }.eachCount(),
                ambientes = ambsPorCirc[c.id]?.values?.toList().orEmpty(),
            )
        }
    }

    /** Los puntos que suman bocas pero no tienen ningún circuito. */
    fun sinCircuito(tipos: List<TipoPunto>): List<Punto> {
        val cuentan = tipos.filter { it.cuenta }.map { it.id }.toSet()
        val idsCircuitos = circuitos.map { it.id }.toSet()
        val circPorAmb = ambientes.associate { it.id to circuitoDeAmbienteConIds(it, idsCircuitos) }
        return puntos.filter { p ->
            if (p.tipo !in cuentan) return@filter false
            if (p.circuito != null && p.circuito in idsCircuitos) return@filter false
            val amb = ambienteEn(p.x, p.y)
            amb == null || circPorAmb[amb.id] == null
        }
    }

    /** Cuántos circuitos se pasaron del límite. */
    fun pasados(tipos: List<TipoPunto>): Int = estados(tipos).count { it.pasado }

    /** Cantidad de puntos por tipo que pertenecen a un único ambiente. */
    fun porTipoEnAmbiente(ambienteId: Long): Map<Long, Int> {
        val conteo = LinkedHashMap<Long, Int>()
        for (p in puntos) {
            if (ambienteEn(p.x, p.y)?.id == ambienteId) {
                conteo[p.tipo] = (conteo[p.tipo] ?: 0) + 1
            }
        }
        return conteo
    }

    /** Lo que hay en cada ambiente, más lo que quedó afuera (si hay algo). */
    fun resumenPorAmbiente(): List<ResumenAmbiente> {
        val dondeEsta = puntos.groupBy { ambienteEn(it.x, it.y)?.id }
        val lista = ambientes.map { a ->
            ResumenAmbiente(a, dondeEsta[a.id].orEmpty().groupingBy { it.tipo }.eachCount())
        }
        val afuera = dondeEsta[null].orEmpty()
        return if (afuera.isEmpty()) lista else lista + ResumenAmbiente(null, afuera.groupingBy { it.tipo }.eachCount())
    }

    /** Totales de toda la obra por tipo. */
    fun totales(): Map<Long, Int> = puntos.groupingBy { it.tipo }.eachCount()

    /**
     * Próximo nombre sugerido para un punto de ese tipo (ej. «Luz 1», «Luz 2», «Toma 3»),
     * evitando repetir nombres existentes en la obra sin distinguir tildes ni mayúsculas.
     */
    fun siguienteNombrePunto(tipo: TipoPunto): String {
        val base = tipo.nombre.trim().ifEmpty { "Punto" }
        val usados = puntos.map { sinTildes(it.nota) }.filter { it.isNotEmpty() }.toSet()
        var n = 1
        while (sinTildes("$base $n") in usados) n++
        return "$base $n"
    }

    /**
     * Puntos que tienen nota o alguna foto, ordenados por ambiente.
     * Si [consulta] no está vacía, filtra por nota, ambiente, tipo o circuito (sin importar tildes).
     */
    fun puntosConNotaOFoto(tipos: List<TipoPunto>, consulta: String = ""): List<Punto> {
        val ordenAmbiente = ambientes.mapIndexed { idx, a -> a.id to idx }.toMap()
        val tiposPorId = tipos.associateBy { it.id }
        val circuitosPorId = circuitos.associateBy { it.id }
        val circPorAmb = circuitosDeAmbientes()
        val q = sinTildes(consulta)
        val candidatos = mutableListOf<Pair<Punto, Int>>()
        for (p in puntos) {
            if (p.nota.isBlank() && p.fotos.isEmpty()) continue
            val amb = ambienteEn(p.x, p.y)
            if (q.isNotEmpty()) {
                val nombreAmb = amb?.nombre ?: "Fuera de los ambientes"
                val tipo = tiposPorId[p.tipo]
                val cid = p.circuito?.takeIf { it in circuitosPorId } ?: amb?.let { circPorAmb[it.id] }
                val nombreCirc = cid?.let { circuitosPorId[it]?.nombre }.orEmpty()
                val texto = "${p.nota} $nombreAmb ${tipo?.nombre.orEmpty()} ${tipo?.letra.orEmpty()} $nombreCirc"
                if (!sinTildes(texto).contains(q)) continue
            }
            candidatos.add(p to (amb?.let { ordenAmbiente[it.id] } ?: Int.MAX_VALUE))
        }
        candidatos.sortBy { it.second }
        return candidatos.map { it.first }
    }
}

/**
 * Todos los datos. Es inmutable: cada operación devuelve un libro nuevo, así
 * un error a mitad de camino nunca deja nada a medias.
 */
data class Libro(
    val version: Int = VERSION_DATOS,
    val ultimoId: Long = TIPOS_INICIALES.maxOf { it.id },
    val tipos: List<TipoPunto> = TIPOS_INICIALES,
    val obras: List<Obra> = emptyList(),
    val precios: Precios = Precios(),
) {
    fun obra(id: Long?): Obra? = obras.firstOrNull { it.id == id }
    fun tipo(id: Long): TipoPunto? = tipos.firstOrNull { it.id == id }

    /** Devuelve las obras en ese estado, o todas si [estado] es `null`. */
    fun obrasPorEstado(estado: EstadoObra?): List<Obra> =
        if (estado == null) obras else obras.filter { it.estado == estado }

    private fun conObra(id: Long, cambio: (Obra) -> Obra): Libro {
        if (obra(id) == null) throw Aviso("Esa obra ya no existe")
        return copy(obras = obras.map { if (it.id == id) cambio(it) else it })
    }

    // ---- Obras ----

    fun agregarObra(
        nombre: String,
        direccion: String,
        hoy: LocalDate,
        estado: EstadoObra = EstadoObra.Relevada,
        cliente: String = "",
        telefono: String = "",
    ): Libro {
        if (nombre.isBlank()) throw Aviso("Ponele un nombre a la obra (por ejemplo, el del cliente)")
        val id = ultimoId + 1
        val circuito = Circuito(id + 1, "Circuito 1", 0, LIMITE_INICIAL)
        val obra = Obra(
            id = id,
            nombre = nombre.trim(),
            direccion = direccion.trim(),
            creada = hoy,
            estado = estado,
            cliente = cliente.trim(),
            telefono = telefono.trim(),
            circuitos = listOf(circuito),
        )
        return copy(ultimoId = id + 1, obras = listOf(obra) + obras)
    }

    fun cambiarObra(
        id: Long,
        nombre: String,
        direccion: String,
        estado: EstadoObra? = null,
        cliente: String? = null,
        telefono: String? = null,
    ): Libro {
        if (nombre.isBlank()) throw Aviso("Ponele un nombre a la obra")
        return conObra(id) { o ->
            o.copy(
                nombre = nombre.trim(),
                direccion = direccion.trim(),
                estado = estado ?: o.estado,
                cliente = cliente?.trim() ?: o.cliente,
                telefono = telefono?.trim() ?: o.telefono,
            )
        }
    }

    fun borrarObra(id: Long): Libro = copy(obras = obras.filterNot { it.id == id })

    // ---- Foto de fondo ----

    fun ponerFondo(obraId: Long, fondo: FondoPlano): Libro =
        conObra(obraId) { it.copy(fondo = fondo) }

    fun moverFondo(obraId: Long, x: Double, y: Double): Libro = conObra(obraId) { o ->
        val f = o.fondo ?: throw Aviso("Esta obra no tiene foto de fondo")
        o.copy(fondo = f.copy(x = x, y = y))
    }

    fun calibrarFondo(obraId: Long, ax: Double, ay: Double, bx: Double, by: Double, metrosReales: Double): Libro =
        conObra(obraId) { o ->
            val f = o.fondo ?: throw Aviso("Esta obra no tiene foto de fondo")
            o.copy(fondo = f.calibrar(ax, ay, bx, by, metrosReales))
        }

    fun quitarFondo(obraId: Long): Libro =
        conObra(obraId) { it.copy(fondo = null) }

    // ---- Avisos ignorados ----

    fun ignorarAviso(obraId: Long, clave: String): Libro =
        conObra(obraId) { it.copy(avisosIgnorados = it.avisosIgnorados + clave) }

    fun reactivarAviso(obraId: Long, clave: String): Libro =
        conObra(obraId) { it.copy(avisosIgnorados = it.avisosIgnorados - clave) }

    // ---- Precios y presupuesto ----

    fun cambiarPrecioDia(pesosPorDia: Long): Libro {
        if (pesosPorDia < 0L || pesosPorDia > 100_000_000L) {
            throw Aviso("El valor del día tiene que estar entre $ 0 y $ 100.000.000")
        }
        return copy(precios = precios.copy(diaTrabajo = pesosPorDia))
    }

    fun cambiarPrecioMaterial(nombreMaterial: String, precio: Long): Libro {
        val clave = claveMaterial(nombreMaterial)
        if (clave.isEmpty()) throw Aviso("Falta el nombre del material")
        if (precio < 0L || precio > 100_000_000L) {
            throw Aviso("El precio tiene que estar entre $ 0 y $ 100.000.000")
        }
        val nuevos = if (precio == 0L) precios.materiales - clave else precios.materiales + (clave to precio)
        return copy(precios = precios.copy(materiales = nuevos))
    }

    fun cambiarPresupuesto(
        obraId: Long,
        diasTrabajo: Double,
        ajustePorcentaje: Int,
        validoHasta: LocalDate?,
    ): Libro {
        if (diasTrabajo.isNaN() || diasTrabajo < 0.0 || diasTrabajo > 365.0) {
            throw Aviso("Los días de trabajo tienen que estar entre 0 y 365")
        }
        if (ajustePorcentaje !in -90..300) {
            throw Aviso("El ajuste tiene que estar entre -90% y 300%")
        }
        return conObra(obraId) {
            it.copy(presupuesto = DatosPresupuesto(diasTrabajo, ajustePorcentaje, validoHasta))
        }
    }

    // ---- Ambientes ----

    /** Agrega un ambiente con el centro en ese lugar. El nuevo es el de id [ultimoId]. */
    fun agregarAmbiente(obraId: Long, cx: Double, cy: Double, ancho: Double = 3.0, alto: Double = 3.0): Libro {
        val id = ultimoId + 1
        return conObra(obraId) { o ->
            val numero = o.ambientes.size + 1
            val a = Ambiente(id, "Ambiente $numero", redondear(cx - ancho / 2), redondear(cy - alto / 2), ancho, alto)
            o.copy(ambientes = o.ambientes + a)
        }.copy(ultimoId = id)
    }

    fun cambiarAmbiente(
        obraId: Long,
        id: Long,
        nombre: String,
        ancho: Double,
        alto: Double,
        circuito: Long?,
        alturaTecho: Double? = null,
        conservarAlturaTecho: Boolean = true,
    ): Libro {
        if (nombre.isBlank()) throw Aviso("Ponele un nombre al ambiente")
        validarLado(ancho, "ancho")
        validarLado(alto, "largo")
        if (!conservarAlturaTecho && alturaTecho != null && (alturaTecho.isNaN() || alturaTecho < 1.5 || alturaTecho > 15.0)) {
            throw Aviso("La altura del techo tiene que estar entre 1,5 m y 15 m")
        }
        return conObra(obraId) { o ->
            val a = o.ambiente(id) ?: throw Aviso("Ese ambiente ya no existe")
            val nuevo = a.copy(
                nombre = nombre.trim(),
                ancho = ancho,
                alto = alto,
                circuito = circuito,
                alturaTecho = if (conservarAlturaTecho) a.alturaTecho else alturaTecho,
            )
            // Ajustamos puertas existentes para que no se salgan si se achicó alguna pared.
            val puertasAjustadas = o.puertas.map { p ->
                if (p.ambienteId == id) ajustarPuertaA(p, nuevo) else p
            }
            o.copy(
                ambientes = o.ambientes.map { if (it.id == id) nuevo else it },
                puertas = puertasAjustadas,
            )
        }
    }

    /**
     * Lo que se cambia arrastrando en el plano: lugar y tamaño. Si se mueve
     * (sin cambiar el tamaño), se lleva lo que tiene adentro.
     * Con [redondearMedidas] en `false` respeta coordenadas exactas ya enganchadas a otro borde.
     */
    fun moverAmbiente(
        obraId: Long,
        id: Long,
        x: Double,
        y: Double,
        ancho: Double,
        alto: Double,
        redondearMedidas: Boolean = true,
    ): Libro = conObra(obraId) { o ->
        val a = o.ambiente(id) ?: throw Aviso("Ese ambiente ya no existe")
        val nuevo = a.copy(
            x = if (redondearMedidas) redondear(x) else x,
            y = if (redondearMedidas) redondear(y) else y,
            ancho = (if (redondearMedidas) redondear(ancho) else ancho).coerceIn(LADO_MINIMO, LADO_MAXIMO),
            alto = (if (redondearMedidas) redondear(alto) else alto).coerceIn(LADO_MINIMO, LADO_MAXIMO),
        )
        val dx = nuevo.x - a.x
        val dy = nuevo.y - a.y
        val mueve = (dx != 0.0 || dy != 0.0) && nuevo.ancho == a.ancho && nuevo.alto == a.alto
        val (puntosAdentro, ambientesAdentro) = if (mueve) o.contenidoDe(a) else emptySet<Long>() to emptySet()
        val puertasAjustadas = if (nuevo.ancho != a.ancho || nuevo.alto != a.alto) {
            o.puertas.map { p -> if (p.ambienteId == id) ajustarPuertaA(p, nuevo) else p }
        } else {
            o.puertas
        }
        val tramosMovidos = if (mueve && puntosAdentro.isNotEmpty() && o.tramos.isNotEmpty()) {
            o.tramos.map { t ->
                if (t.quiebres.isNotEmpty() && t.desdePuntoId in puntosAdentro && t.hastaPuntoId in puntosAdentro) {
                    t.copy(quiebres = t.quiebres.map { v -> Vertice(v.x + dx, v.y + dy) })
                } else {
                    t
                }
            }
        } else {
            o.tramos
        }
        o.copy(
            ambientes = o.ambientes.map {
                when {
                    it.id == id -> nuevo
                    it.id in ambientesAdentro -> it.copy(x = it.x + dx, y = it.y + dy)
                    else -> it
                }
            },
            puntos = o.puntos.map { if (it.id in puntosAdentro) it.copy(x = it.x + dx, y = it.y + dy) else it },
            puertas = puertasAjustadas,
            tramos = tramosMovidos,
        )
    }

    fun borrarAmbiente(obraId: Long, id: Long): Libro =
        conObra(obraId) { o ->
            o.copy(
                ambientes = o.ambientes.filterNot { it.id == id },
                puertas = o.puertas.filterNot { it.ambienteId == id },
            )
        }

    /**
     * Duplica un ambiente y los puntos que pertenecen a él, 0,5 m a la derecha.
     * La copia queda al final de [Obra.ambientes] con nombre «Nombre (2)» (o el siguiente libre)
     * y el mismo circuito. Si heredaba el circuito de un sector contenedor, conserva ese circuito.
     */
    fun duplicarAmbiente(obraId: Long, id: Long): Libro {
        val o = obra(obraId) ?: throw Aviso("Esa obra ya no existe")
        val a = o.ambiente(id) ?: throw Aviso("Ese ambiente ya no existe")
        val nuevoX = redondear(a.x + a.ancho + SEPARACION_DUPLICADO)
        val dx = nuevoX - a.x
        var siguienteId = ultimoId + 1
        val copiaAmbiente = a.copy(
            id = siguienteId,
            nombre = nombreCopia(a.nombre, o.ambientes.map { it.nombre }),
            x = nuevoX,
            circuito = a.circuito ?: o.circuitoDeAmbiente(a),
        )
        val mapaPuntos = HashMap<Long, Long>()
        val puntosCopia = o.puntos
            .filter { o.ambienteEn(it.x, it.y)?.id == a.id }
            .map { p ->
                siguienteId++
                mapaPuntos[p.id] = siguienteId
                // Las fotos pertenecen a la caja física del punto original, no a la copia.
                p.copy(id = siguienteId, x = p.x + dx, fotos = emptyList())
            }
        val puertasCopia = o.puertas
            .filter { it.ambienteId == a.id }
            .map { puerta ->
                siguienteId++
                puerta.copy(id = siguienteId, ambienteId = copiaAmbiente.id)
            }
        val tramosCopia = o.tramos.mapNotNull { t ->
            val d = mapaPuntos[t.desdePuntoId] ?: return@mapNotNull null
            val h = mapaPuntos[t.hastaPuntoId] ?: return@mapNotNull null
            siguienteId++
            t.copy(
                id = siguienteId,
                desdePuntoId = d,
                hastaPuntoId = h,
                quiebres = t.quiebres.map { v -> Vertice(v.x + dx, v.y) },
            )
        }
        return conObra(obraId) { actual ->
            actual.copy(
                ambientes = actual.ambientes + copiaAmbiente,
                puntos = actual.puntos + puntosCopia,
                puertas = actual.puertas + puertasCopia,
                tramos = actual.tramos + tramosCopia,
            )
        }.copy(ultimoId = siguienteId)
    }

    private fun ajustarPuertaA(p: Puerta, a: Ambiente): Puerta {
        val largo = a.largoPared(p.lado)
        val ancho = p.ancho.coerceAtMost(largo)
        val pos = p.posicion.coerceIn(0.0, (largo - ancho).coerceAtLeast(0.0))
        return p.copy(posicion = pos, ancho = ancho)
    }

    // ---- Puertas ----

    fun agregarPuerta(obraId: Long, ambienteId: Long, lado: LadoPared, posicion: Double, ancho: Double = 0.8): Libro {
        val id = ultimoId + 1
        return conObra(obraId) { o ->
            val a = o.ambiente(ambienteId) ?: throw Aviso("Ese ambiente ya no existe")
            val (posValida, anchoValido) = validarPuertaEnAmbiente(a, lado, posicion, ancho)
            o.copy(puertas = o.puertas + Puerta(id, ambienteId, lado, posValida, anchoValido))
        }.copy(ultimoId = id)
    }

    fun borrarPuerta(obraId: Long, puertaId: Long): Libro =
        conObra(obraId) { o -> o.copy(puertas = o.puertas.filterNot { it.id == puertaId }) }

    // ---- Cableado ----

    fun agregarTramo(
        obraId: Long,
        desdePuntoId: Long,
        hastaPuntoId: Long,
        colores: List<ColorCable> = ColorCable.POR_DEFECTO,
        distanciaManual: Double? = null,
        nota: String = "",
    ): Libro {
        val id = ultimoId + 1
        val coloresLimpios = colores.distinct()
        if (coloresLimpios.isEmpty()) throw Aviso("Elegí al menos un color de cable")
        if (desdePuntoId == hastaPuntoId) throw Aviso("Elegí dos puntos distintos para conectar")
        if (distanciaManual != null && (distanciaManual.isNaN() || distanciaManual < 0.05 || distanciaManual > 500.0)) {
            throw Aviso("La distancia tiene que estar entre 0,05 m y 500 m")
        }
        return conObra(obraId) { o ->
            if (o.punto(desdePuntoId) == null || o.punto(hastaPuntoId) == null) {
                throw Aviso("Alguno de los puntos ya no existe")
            }
            if (o.tramoEntre(desdePuntoId, hastaPuntoId) != null) {
                throw Aviso("Esos dos puntos ya están conectados por un cable")
            }
            val nuevo = TramoCable(id, desdePuntoId, hastaPuntoId, coloresLimpios, distanciaManual, nota.trim())
            o.copy(tramos = o.tramos + nuevo)
        }.copy(ultimoId = id)
    }

    fun cambiarTramo(
        obraId: Long,
        tramoId: Long,
        colores: List<ColorCable>,
        distanciaManual: Double?,
        nota: String,
    ): Libro {
        val coloresLimpios = colores.distinct()
        if (coloresLimpios.isEmpty()) throw Aviso("Elegí al menos un color de cable")
        if (distanciaManual != null && (distanciaManual.isNaN() || distanciaManual < 0.05 || distanciaManual > 500.0)) {
            throw Aviso("La distancia tiene que estar entre 0,05 m y 500 m")
        }
        return conObra(obraId) { o ->
            if (o.tramo(tramoId) == null) throw Aviso("Ese cable ya no existe")
            o.copy(
                tramos = o.tramos.map { t ->
                    if (t.id == tramoId) t.copy(colores = coloresLimpios, distanciaManual = distanciaManual, nota = nota.trim()) else t
                },
            )
        }
    }

    fun cambiarQuiebresTramo(obraId: Long, tramoId: Long, quiebres: List<Vertice>): Libro {
        if (quiebres.size > MAX_QUIEBRES_TRAMO) {
            throw Aviso("Un tramo admite hasta $MAX_QUIEBRES_TRAMO quiebres")
        }
        if (quiebres.any { !it.x.isFinite() || !it.y.isFinite() }) {
            throw Aviso("Coordenadas inválidas en el recorrido del cable")
        }
        return conObra(obraId) { o ->
            if (o.tramo(tramoId) == null) throw Aviso("Ese cable ya no existe")
            o.copy(tramos = o.tramos.map { t -> if (t.id == tramoId) t.copy(quiebres = quiebres) else t })
        }
    }

    fun borrarTramo(obraId: Long, tramoId: Long): Libro =
        conObra(obraId) { o -> o.copy(tramos = o.tramos.filterNot { it.id == tramoId }) }

    // ---- Disyuntores ----

    fun agregarDisyuntor(obraId: Long, nombre: String, amperaje: Int? = null): Libro {
        val id = ultimoId + 1
        return conObra(obraId) { o ->
            validarDisyuntor(o, null, nombre, amperaje)
            o.copy(disyuntores = o.disyuntores + Disyuntor(id, nombre.trim(), amperaje))
        }.copy(ultimoId = id)
    }

    fun cambiarDisyuntor(obraId: Long, id: Long, nombre: String, amperaje: Int? = null): Libro = conObra(obraId) { o ->
        if (o.disyuntor(id) == null) throw Aviso("Ese disyuntor ya no existe")
        validarDisyuntor(o, id, nombre, amperaje)
        o.copy(
            disyuntores = o.disyuntores.map {
                if (it.id == id) it.copy(nombre = nombre.trim(), amperaje = amperaje) else it
            },
        )
    }

    /** Las térmicas que colgaban de este disyuntor quedan sin disyuntor asignado. */
    fun borrarDisyuntor(obraId: Long, id: Long): Libro = conObra(obraId) { o ->
        o.copy(
            disyuntores = o.disyuntores.filterNot { it.id == id },
            circuitos = o.circuitos.map { if (it.disyuntor == id) it.copy(disyuntor = null) else it },
        )
    }

    private fun validarDisyuntor(o: Obra, id: Long?, nombre: String, amperaje: Int?) {
        if (nombre.isBlank()) throw Aviso("Ponele un nombre al disyuntor")
        if (o.disyuntores.any { it.id != id && it.nombre.equals(nombre.trim(), ignoreCase = true) }) {
            throw Aviso("Ya hay un disyuntor que se llama «${nombre.trim()}»")
        }
        if (amperaje != null && amperaje !in 1..200) throw Aviso("El amperaje del disyuntor tiene que ser entre 1 y 200 A")
    }

    // ---- Circuitos ----

    fun agregarCircuito(
        obraId: Long,
        nombre: String,
        color: Int,
        limite: Int,
        tipo: TipoCircuito? = null,
        amperaje: Int? = null,
        disyuntor: Long? = null,
        largoMetros: Double? = null,
    ): Libro {
        val id = ultimoId + 1
        return conObra(obraId) { o ->
            validarCircuito(o, null, nombre, limite, amperaje, largoMetros)
            val disyValido = disyuntor?.takeIf { o.disyuntor(it) != null }
            val nuevo = Circuito(id, nombre.trim(), color.mod(CANTIDAD_COLORES), limite, tipo, amperaje, disyValido, largoMetros)
            o.copy(circuitos = o.circuitos + nuevo)
        }.copy(ultimoId = id)
    }

    fun cambiarCircuito(
        obraId: Long,
        id: Long,
        nombre: String,
        color: Int,
        limite: Int,
        tipo: TipoCircuito? = null,
        amperaje: Int? = null,
        disyuntor: Long? = null,
        largoMetros: Double? = null,
    ): Libro = conObra(obraId) { o ->
        if (o.circuito(id) == null) throw Aviso("Ese circuito ya no existe")
        validarCircuito(o, id, nombre, limite, amperaje, largoMetros)
        val disyValido = disyuntor?.takeIf { o.disyuntor(it) != null }
        o.copy(
            circuitos = o.circuitos.map {
                if (it.id == id) {
                    it.copy(
                        nombre = nombre.trim(),
                        color = color.mod(CANTIDAD_COLORES),
                        limite = limite,
                        tipo = tipo,
                        amperaje = amperaje,
                        disyuntor = disyValido,
                        largoMetros = largoMetros,
                    )
                } else {
                    it
                }
            },
        )
    }

    /**
     * Reordena un subconjunto (o todos) los circuitos según [idsEnOrden], dejando en sus lugares
     * relativos a los demás circuitos de la obra.
     */
    fun reordenarCircuitos(obraId: Long, idsEnOrden: List<Long>): Libro = conObra(obraId) { o ->
        val porId = o.circuitos.associateBy { it.id }
        val validos = idsEnOrden.distinct().mapNotNull { porId[it] }
        if (validos.size < 2) return@conObra o
        val conjunto = validos.map { it.id }.toSet()
        val iter = validos.iterator()
        o.copy(circuitos = o.circuitos.map { if (it.id in conjunto) iter.next() else it })
    }

    /** Los ambientes y puntos que lo tenían quedan sin circuito. */
    fun borrarCircuito(obraId: Long, id: Long): Libro = conObra(obraId) { o ->
        o.copy(
            circuitos = o.circuitos.filterNot { it.id == id },
            ambientes = o.ambientes.map { if (it.circuito == id) it.copy(circuito = null) else it },
            puntos = o.puntos.map { if (it.circuito == id) it.copy(circuito = null) else it },
        )
    }

    private fun validarCircuito(o: Obra, id: Long?, nombre: String, limite: Int, amperaje: Int?, largoMetros: Double?) {
        if (nombre.isBlank()) throw Aviso("Ponele un nombre al circuito")
        if (o.circuitos.any { it.id != id && it.nombre.equals(nombre.trim(), ignoreCase = true) }) {
            throw Aviso("Ya hay un circuito que se llama «${nombre.trim()}»")
        }
        if (limite !in 1..99) throw Aviso("El límite tiene que ser un número entre 1 y 99")
        if (amperaje != null && amperaje !in 1..200) throw Aviso("La térmica tiene que ser un número entre 1 y 200 A")
        if (largoMetros != null && (largoMetros.isNaN() || largoMetros < 0.5 || largoMetros > 500.0)) {
            throw Aviso("El largo aproximado tiene que ser entre 0,5 m y 500 m")
        }
    }

    // ---- Puntos ----

    /** El nuevo es el de id [ultimoId]. Toma el circuito del ambiente donde cae. */
    fun agregarPunto(obraId: Long, tipo: Long, x: Double, y: Double, nota: String = ""): Libro {
        if (tipo(tipo) == null) throw Aviso("Ese tipo de punto ya no existe")
        val id = ultimoId + 1
        return conObra(obraId) { o -> o.copy(puntos = o.puntos + Punto(id, tipo, x, y, nota = nota.trim())) }.copy(ultimoId = id)
    }

    fun moverPunto(obraId: Long, id: Long, x: Double, y: Double): Libro =
        conPunto(obraId, id) { it.copy(x = x, y = y) }

    /** [circuito] en `null` vuelve a tomar el del ambiente. */
    fun cambiarPunto(
        obraId: Long,
        id: Long,
        tipo: Long,
        circuito: Long?,
        nota: String,
        alturaPiso: Double? = null,
        conservarAltura: Boolean = true,
    ): Libro {
        if (tipo(tipo) == null) throw Aviso("Ese tipo de punto ya no existe")
        if (!conservarAltura && alturaPiso != null && (alturaPiso.isNaN() || alturaPiso < 0.0 || alturaPiso > 15.0)) {
            throw Aviso("La altura desde el piso tiene que estar entre 0 m y 15 m")
        }
        return conPunto(obraId, id) {
            it.copy(
                tipo = tipo,
                circuito = circuito,
                nota = nota.trim(),
                alturaPiso = if (conservarAltura) it.alturaPiso else alturaPiso,
            )
        }
    }

    fun borrarPunto(obraId: Long, id: Long): Libro =
        conObra(obraId) { o ->
            o.copy(
                puntos = o.puntos.filterNot { it.id == id },
                tramos = o.tramos.filterNot { it.desdePuntoId == id || it.hastaPuntoId == id },
            )
        }

    /** Agrega el nombre de una foto guardada en `filesDir/fotos/` al punto. */
    fun agregarFotoPunto(obraId: Long, puntoId: Long, archivo: String): Libro {
        if (archivo.isBlank()) throw Aviso("Falta el archivo de la foto")
        return conPunto(obraId, puntoId) { p ->
            if (archivo in p.fotos) p else p.copy(fotos = p.fotos + archivo)
        }
    }

    /** Quita una foto de un punto. */
    fun borrarFotoPunto(obraId: Long, puntoId: Long, archivo: String): Libro =
        conPunto(obraId, puntoId) { p -> p.copy(fotos = p.fotos.filterNot { it == archivo }) }

    /**
     * Próximo nombre de archivo `<puntoId>-<n>.jpg` que no choque con las fotos actuales del punto.
     */
    fun siguienteNombreFotoPunto(obraId: Long, puntoId: Long): String {
        val p = obra(obraId)?.punto(puntoId) ?: throw Aviso("Ese punto ya no existe")
        val prefijo = "$puntoId-"
        val usados = p.fotos.mapNotNull { nombre ->
            if (nombre.startsWith(prefijo) && nombre.endsWith(".jpg")) {
                nombre.removePrefix(prefijo).removeSuffix(".jpg").toIntOrNull()
            } else {
                null
            }
        }.toSet()
        var n = 1
        while (n in usados) n++
        return "$puntoId-$n.jpg"
    }

    private fun conPunto(obraId: Long, id: Long, cambio: (Punto) -> Punto): Libro = conObra(obraId) { o ->
        if (o.punto(id) == null) throw Aviso("Ese punto ya no existe")
        o.copy(puntos = o.puntos.map { if (it.id == id) cambio(it) else it })
    }

    // ---- Tipos de punto ----

    fun agregarTipo(
        nombre: String,
        letra: String,
        color: Int,
        cuenta: Boolean,
        materiales: List<Insumo> = emptyList(),
    ): Libro {
        validarTipo(null, nombre, letra)
        val limpios = validarInsumos(materiales)
        val id = ultimoId + 1
        val t = TipoPunto(id, nombre.trim(), letra.trim().uppercase(), color.mod(CANTIDAD_COLORES), cuenta, limpios)
        return copy(ultimoId = id, tipos = tipos + t)
    }

    fun cambiarTipo(
        id: Long,
        nombre: String,
        letra: String,
        color: Int,
        cuenta: Boolean,
        materiales: List<Insumo>? = null,
    ): Libro {
        if (tipo(id) == null) throw Aviso("Ese tipo ya no existe")
        validarTipo(id, nombre, letra)
        val limpios = materiales?.let { validarInsumos(it) }
        return copy(
            tipos = tipos.map {
                if (it.id == id) {
                    it.copy(
                        nombre = nombre.trim(),
                        letra = letra.trim().uppercase(),
                        color = color.mod(CANTIDAD_COLORES),
                        cuenta = cuenta,
                        materiales = limpios ?: it.materiales,
                    )
                } else {
                    it
                }
            },
        )
    }

    /** Solo si no hay ningún punto de ese tipo en ninguna obra. */
    fun borrarTipo(id: Long): Libro {
        val usados = obras.sumOf { o -> o.puntos.count { it.tipo == id } }
        if (usados > 0) {
            throw Aviso("Hay $usados ${if (usados == 1) "punto" else "puntos"} de ese tipo en las obras: cambialos o borralos antes")
        }
        if (tipos.size == 1) throw Aviso("Tiene que quedar al menos un tipo de punto")
        return copy(tipos = tipos.filterNot { it.id == id })
    }

    private fun validarTipo(id: Long?, nombre: String, letra: String) {
        if (nombre.isBlank()) throw Aviso("Ponele un nombre al tipo de punto")
        val l = letra.trim()
        if (l.isEmpty() || l.length > 2) throw Aviso("La letra tiene que ser de 1 o 2 caracteres")
        if (tipos.any { it.id != id && it.nombre.equals(nombre.trim(), ignoreCase = true) }) {
            throw Aviso("Ya hay un tipo que se llama «${nombre.trim()}»")
        }
        if (tipos.any { it.id != id && it.letra.equals(l, ignoreCase = true) }) {
            throw Aviso("La letra «${l.uppercase()}» ya la usa otro tipo")
        }
    }
}

/** Pila de libros anteriores para deshacer los últimos cambios de la obra abierta. */
data class Historial(
    val pasos: List<Libro> = emptyList(),
    val maximo: Int = LIMITE_HISTORIAL,
) {
    val puedeDeshacer: Boolean get() = pasos.isNotEmpty()

    /** Guarda [anterior] solo si [nuevo] realmente cambió algo. */
    fun registrar(anterior: Libro, nuevo: Libro): Historial {
        if (nuevo == anterior) return this
        val lista = pasos + anterior
        return copy(pasos = if (lista.size > maximo) lista.drop(lista.size - maximo) else lista)
    }

    /** Devuelve el último libro guardado y el historial restante, o `null` si no hay nada. */
    fun deshacer(): Pair<Libro, Historial>? {
        if (pasos.isEmpty()) return null
        return pasos.last() to copy(pasos = pasos.dropLast(1))
    }
}

/** Con los que arranca la app. Se pueden cambiar en «Ajustes». */
val TIPOS_INICIALES = listOf(
    TipoPunto(1, "Térmica", "TM", 1, cuenta = false, materiales = materialesInicialesDe(1)),
    TipoPunto(2, "Luz", "L", 0, cuenta = true, materiales = materialesInicialesDe(2)),
    TipoPunto(3, "Toma", "T", 2, cuenta = true, materiales = materialesInicialesDe(3)),
    TipoPunto(4, "Llave", "LL", 3, cuenta = false, materiales = materialesInicialesDe(4)),
    TipoPunto(5, "Toma especial", "TE", 4, cuenta = true, materiales = materialesInicialesDe(5)),
)

private fun validarLado(valor: Double, cual: String) {
    if (valor.isNaN() || valor < LADO_MINIMO) throw Aviso("El $cual tiene que ser de al menos ${metros(LADO_MINIMO)}")
    if (valor > LADO_MAXIMO) throw Aviso("El $cual no puede pasar de ${metros(LADO_MAXIMO)}")
}

/** Las paredes se acomodan de a 25 cm, así los ambientes quedan alineados. */
fun redondear(valor: Double, paso: Double = 0.25): Double = (valor / paso).roundToLong() * paso

/** `3.5` → `3,5 m`; `3.25` → `3,25 m`; `4.0` → `4 m`. */
fun metros(valor: Double): String {
    val centimetros = (valor * 100).roundToLong()
    val enteros = abs(centimetros) / 100
    val resto = abs(centimetros) % 100
    val signo = if (centimetros < 0) "-" else ""
    val decimales = when {
        resto == 0L -> ""
        resto % 10 == 0L -> ",${resto / 10}"
        else -> ",${resto.toString().padStart(2, '0')}"
    }
    return "$signo$enteros$decimales m"
}

/** Lee una medida escrita a mano: `3`, `3,5`, `3.5`, `3,5 m`. */
fun leerMetros(texto: String, cual: String): Double {
    val limpio = texto.trim().lowercase().removeSuffix("m").trim().replace(',', '.')
    if (limpio.isEmpty()) throw Aviso("Escribí el $cual en metros")
    return limpio.toDoubleOrNull() ?: throw Aviso("El $cual tiene que ser un número (por ejemplo 3,5)")
}

/** `"15"` → 15. */
fun leerLimite(texto: String): Int =
    texto.trim().toIntOrNull() ?: throw Aviso("Escribí el límite de bocas en números")

/** `""` → `null`; `"16"` o `"16 A"` → 16. */
fun leerAmperaje(texto: String, cual: String = "térmica"): Int? {
    val limpio = texto.trim().lowercase().removeSuffix("a").trim()
    if (limpio.isEmpty()) return null
    return limpio.toIntOrNull() ?: throw Aviso("Escribí el amperaje de la $cual en números (por ejemplo 16)")
}

/** `""` → `null`; `"18,5"` → `18.5`. */
fun leerLargoOpcional(texto: String): Double? =
    if (texto.isBlank()) null else leerMetros(texto, "largo")

private val REGEX_TILDES = Regex("\\p{InCombiningDiacriticalMarks}+")
private val REGEX_ESPACIOS = Regex("\\s+")

/** Normaliza texto para comparaciones y búsquedas sin distinguir mayúsculas ni tildes. */
internal fun sinTildes(texto: String): String =
    Normalizer.normalize(texto.trim(), Normalizer.Form.NFD)
        .replace(REGEX_TILDES, "")
        .lowercase()

/** Como [sinTildes], además colapsando espacios repetidos en uno solo. */
internal fun normalizarEspacios(texto: String): String =
    sinTildes(texto).replace(REGEX_ESPACIOS, " ")

private val SUFIJO_COPIA = Regex("""\s+\(\d+\)$""")

/** «Cocina» → «Cocina (2)», o el siguiente número libre si ese nombre ya existe. */
private fun nombreCopia(nombre: String, existentes: List<String>): String {
    val base = nombre.trim().replace(SUFIJO_COPIA, "").ifBlank { nombre.trim() }
    var n = 2
    while (existentes.any { it.equals("$base ($n)", ignoreCase = true) }) n++
    return "$base ($n)"
}
