package io.github.neflim.electrodefra.nucleo

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ObraTest {
    private val hoy = LocalDate.of(2026, 12, 14)
    private val luz = 2L
    private val toma = 3L
    private val llave = 4L

    /** Una obra nueva con su circuito 1 y el id de los dos. */
    private fun conObra(): Triple<Libro, Long, Long> {
        val l = Libro().agregarObra("Casa de Pérez", "Calle 123", hoy)
        val o = l.obras.first()
        return Triple(l, o.id, o.circuitos.first().id)
    }

    @Test
    fun obraNuevaTraeUnCircuitoDeQuince() {
        val (l, obra, _) = conObra()
        val c = l.obra(obra)!!.circuitos.single()
        assertEquals("Circuito 1", c.nombre)
        assertEquals(15, c.limite)
    }

    @Test
    fun losPuntosTomanElCircuitoDelAmbiente() {
        var (l, obra, c1) = conObra()
        l = l.agregarAmbiente(obra, 1.5, 1.5) // de 0 a 3
        val living = l.ultimoId
        l = l.cambiarAmbiente(obra, living, "Living", 3.0, 3.0, c1)
        l = l.agregarPunto(obra, toma, 1.0, 1.0)
        val p = l.obra(obra)!!.punto(l.ultimoId)!!
        assertEquals(c1, l.obra(obra)!!.circuitoDe(p))
        assertTrue(l.obra(obra)!!.heredaCircuito(p))
    }

    @Test
    fun laCocinaDentroDelSectorTomaElCircuitoDelSector() {
        var (l, obra, c1) = conObra()
        // Sector 2 de 0 a 6, y la cocina adentro, de 0 a 2.
        l = l.agregarAmbiente(obra, 3.0, 3.0, 6.0, 6.0)
        val sector = l.ultimoId
        l = l.cambiarAmbiente(obra, sector, "Sector 2", 6.0, 6.0, c1)
        l = l.agregarAmbiente(obra, 1.0, 1.0, 2.0, 2.0)
        val cocina = l.ultimoId
        l = l.cambiarAmbiente(obra, cocina, "Cocina", 2.0, 2.0, null)
        l = l.agregarPunto(obra, toma, 0.5, 0.5)
        val o = l.obra(obra)!!
        val p = o.puntos.single()
        assertEquals("Cocina", o.ambienteEn(p.x, p.y)!!.nombre)
        assertEquals(c1, o.circuitoDe(p))
    }

    @Test
    fun cuentaSoloLosTiposQueSuman() {
        var (l, obra, c1) = conObra()
        l = l.agregarAmbiente(obra, 1.5, 1.5)
        l = l.cambiarAmbiente(obra, l.ultimoId, "Pieza", 3.0, 3.0, c1)
        repeat(10) { l = l.agregarPunto(obra, toma, 1.0, 1.0) }
        repeat(5) { l = l.agregarPunto(obra, luz, 2.0, 2.0) }
        repeat(3) { l = l.agregarPunto(obra, llave, 2.0, 2.0) }
        val e = l.obra(obra)!!.estados(l.tipos).single()
        assertEquals(15, e.bocas)
        assertTrue(e.lleno)
        assertFalse(e.pasado)
        assertEquals(3, e.porTipo[llave])

        l = l.agregarPunto(obra, toma, 1.0, 1.0)
        val pasado = l.obra(obra)!!.estados(l.tipos).single()
        assertTrue(pasado.pasado)
        assertEquals(-1, pasado.libres)
        assertEquals(1, l.obra(obra)!!.pasados(l.tipos))
    }

    @Test
    fun unPuntoPuedeIrAOtroCircuito() {
        var (l, obra, c1) = conObra()
        l = l.agregarCircuito(obra, "Tomas cocina", 1, 15)
        val c2 = l.ultimoId
        l = l.agregarAmbiente(obra, 1.5, 1.5)
        l = l.cambiarAmbiente(obra, l.ultimoId, "Cocina", 3.0, 3.0, c1)
        l = l.agregarPunto(obra, toma, 1.0, 1.0)
        val p = l.ultimoId
        l = l.cambiarPunto(obra, p, toma, c2, "heladera")
        val o = l.obra(obra)!!
        assertEquals(c2, o.circuitoDe(o.punto(p)!!))
        assertEquals(listOf(0, 1), o.estados(l.tipos).map { it.bocas })
        assertEquals(listOf("Cocina"), o.estados(l.tipos)[1].ambientes)
    }

    @Test
    fun borrarUnCircuitoDejaLosPuntosSinCircuito() {
        var (l, obra, c1) = conObra()
        l = l.agregarAmbiente(obra, 1.5, 1.5)
        l = l.cambiarAmbiente(obra, l.ultimoId, "Baño", 3.0, 3.0, c1)
        l = l.agregarPunto(obra, luz, 1.0, 1.0)
        l = l.borrarCircuito(obra, c1)
        val o = l.obra(obra)!!
        assertNull(o.ambientes.single().circuito)
        assertEquals(1, o.sinCircuito(l.tipos).size)
    }

    @Test
    fun puntoFueraDeLosAmbientes() {
        var (l, obra, _) = conObra()
        l = l.agregarAmbiente(obra, 1.5, 1.5)
        l = l.agregarPunto(obra, luz, 10.0, 10.0)
        val r = l.obra(obra)!!.resumenPorAmbiente()
        assertEquals(2, r.size)
        assertNull(r.last().ambiente)
        assertEquals(1, r.last().total)
    }

    @Test
    fun moverAcomodaDeA25cmYNoDejaAmbientesDeCero() {
        var (l, obra, _) = conObra()
        l = l.agregarAmbiente(obra, 1.5, 1.5)
        val id = l.ultimoId
        l = l.moverAmbiente(obra, id, 1.12, 2.9, 0.1, 3.38)
        val a = l.obra(obra)!!.ambiente(id)!!
        assertEquals(1.0, a.x, 0.0)
        assertEquals(3.0, a.y, 0.0)
        assertEquals(0.5, a.ancho, 0.0)
        assertEquals(3.5, a.alto, 0.0)
    }

    @Test
    fun moverUnSectorSeLlevaLoDeAdentro() {
        var (l, obra, c1) = conObra()
        l = l.agregarAmbiente(obra, 3.0, 3.0, 6.0, 6.0) // sector de 0 a 6
        val sector = l.ultimoId
        l = l.cambiarAmbiente(obra, sector, "Sector 2", 6.0, 6.0, c1)
        l = l.agregarAmbiente(obra, 1.0, 1.0, 2.0, 2.0) // cocina de 0 a 2
        val cocina = l.ultimoId
        l = l.agregarPunto(obra, toma, 0.5, 0.5)
        val adentro = l.ultimoId
        l = l.agregarPunto(obra, toma, 8.0, 8.0)
        val afuera = l.ultimoId
        l = l.moverAmbiente(obra, sector, 10.0, 0.0, 6.0, 6.0)
        val o = l.obra(obra)!!
        assertEquals(10.0, o.ambiente(cocina)!!.x, 0.0)
        assertEquals(10.5, o.punto(adentro)!!.x, 0.0)
        assertEquals(8.0, o.punto(afuera)!!.x, 0.0)
        // La cocina sin circuito propio sigue tomando el del sector.
        assertEquals(c1, o.circuitoDeAmbiente(o.ambiente(cocina)!!))
        // Cambiar el tamaño no mueve nada más.
        l = l.moverAmbiente(obra, sector, 10.0, 0.0, 8.0, 6.0)
        assertEquals(10.5, l.obra(obra)!!.punto(adentro)!!.x, 0.0)
    }

    @Test(expected = Aviso::class)
    fun limiteFueraDeRango() {
        val (l, obra, _) = conObra()
        l.agregarCircuito(obra, "C2", 0, 0)
    }

    @Test(expected = Aviso::class)
    fun noSeBorraUnTipoEnUso() {
        var (l, obra, _) = conObra()
        l = l.agregarPunto(obra, luz, 0.0, 0.0)
        l.borrarTipo(luz)
    }

    @Test(expected = Aviso::class)
    fun letraRepetida() {
        Libro().agregarTipo("Timbre", "t", 5, false)
    }

    @Test
    fun medidas() {
        assertEquals("3 m", metros(3.0))
        assertEquals("3,5 m", metros(3.5))
        assertEquals("3,25 m", metros(3.25))
        assertEquals("0,05 m", metros(0.05))
        assertEquals(3.5, leerMetros("3,5", "ancho"), 0.0)
        assertEquals(4.25, leerMetros(" 4.25 m ", "ancho"), 0.0)
    }

    @Test
    fun plurales() {
        assertEquals("Luces", plural("Luz", 2))
        assertEquals("Tomas", plural("Toma", 3))
        assertEquals("Tomas especiales", plural("Toma especial", 2))
        assertEquals("Térmica", plural("Térmica", 1))
        assertEquals("1 Luz · 2 Tomas", detalle(mapOf(toma to 2, luz to 1), Libro().tipos))
    }

    @Test
    fun idaYVueltaPorJson() {
        var (l, obra, c1) = conObra()
        l = l.cambiarObra(obra, "Casa de Pérez", "Calle 123", EstadoObra.EnCurso, "Juan Pérez", "11 5555-1234")
        l = l.agregarAmbiente(obra, 1.5, 1.5)
        l = l.cambiarAmbiente(obra, l.ultimoId, "Living", 3.25, 4.0, c1)
        l = l.agregarPunto(obra, toma, 1.234567, 2.0)
        l = l.cambiarPunto(obra, l.ultimoId, toma, null, "al lado de la tele")
        l = l.agregarTipo("Timbre", "TB", 6, false)
        val vuelta = libroDesdeJson(l.aJson())
        assertEquals(VERSION_DATOS, vuelta.version)
        assertEquals(l.tipos, vuelta.tipos)
        assertEquals(l.ultimoId, vuelta.ultimoId)
        val o = vuelta.obra(obra)!!
        assertEquals(EstadoObra.EnCurso, o.estado)
        assertEquals("Juan Pérez", o.cliente)
        assertEquals("11 5555-1234", o.telefono)
        assertEquals(l.obra(obra)!!.ambientes, o.ambientes)
        assertEquals(1.23, o.puntos.single().x, 0.0)
        assertEquals("al lado de la tele", o.puntos.single().nota)
        assertNull(o.puntos.single().circuito)
    }

    @Test
    fun resumenParaCompartir() {
        var (l, obra, c1) = conObra()
        l = l.agregarAmbiente(obra, 1.5, 1.5)
        l = l.cambiarAmbiente(obra, l.ultimoId, "Cocina", 3.0, 3.0, c1)
        repeat(16) { l = l.agregarPunto(obra, toma, 1.0, 1.0) }
        val texto = l.obra(obra)!!.textoResumen(l.tipos)
        assertTrue(texto, texto.contains("❌ Circuito 1: 16 de 15 bocas"))
        assertTrue(texto, texto.contains("• Cocina (3 m × 3 m): 16 Tomas"))
    }

    @Test
    fun almacenGuardaYRestaura() {
        val carpeta = Files.createTempDirectory("electro").toFile()
        try {
            val almacen = Almacen(carpeta)
            assertTrue(almacen.cargar().obras.isEmpty())
            val (l, _, _) = conObra()
            almacen.guardar(l)
            assertEquals(l, almacen.cargar())
            almacen.guardar(l.agregarObra("Otra", "", hoy))
            assertTrue(File(carpeta, "respaldos").listFiles()!!.isNotEmpty())
        } finally {
            carpeta.deleteRecursively()
        }
    }

    @Test(expected = Aviso::class)
    fun versionMasNueva() {
        libroDesdeJson("""{"version": 99, "obras": []}""")
    }

    @Test
    fun historialDeshaceEnOrdenYRespetaLimite() {
        var (l, obra, _) = conObra()
        var h = Historial()
        assertFalse(h.puedeDeshacer)
        assertNull(h.deshacer())

        // 35 cambios seguidos: solo quedan los últimos 30.
        repeat(35) { i ->
            val nuevo = l.agregarPunto(obra, toma, i.toDouble(), 0.0)
            h = h.registrar(l, nuevo)
            l = nuevo
        }
        assertTrue(h.puedeDeshacer)
        assertEquals(LIMITE_HISTORIAL, h.pasos.size)

        var deshechos = 0
        while (h.puedeDeshacer) {
            val (anterior, resto) = h.deshacer()!!
            deshechos++
            assertEquals(35 - deshechos, anterior.obra(obra)!!.puntos.size)
            h = resto
        }
        assertEquals(30, deshechos)
        assertNull(h.deshacer())
    }

    @Test
    fun historialIgnoraCambiosVacios() {
        var (l, obra, _) = conObra()
        l = l.agregarAmbiente(obra, 1.5, 1.5)
        val id = l.ultimoId
        val igual = l.moverAmbiente(obra, id, 0.05, 0.05, 3.0, 3.0)
        val h = Historial().registrar(l, igual)
        assertFalse(h.puedeDeshacer)
    }

    @Test
    fun duplicarAmbienteCopiaPuntosYCircuitosAlLado() {
        var (l, obra, c1) = conObra()
        l = l.agregarCircuito(obra, "Especiales", 1, 15)
        val c2 = l.ultimoId
        l = l.agregarAmbiente(obra, 1.5, 1.5) // 0..3 x 0..3
        val cocina = l.ultimoId
        l = l.cambiarAmbiente(obra, cocina, "Cocina", 3.0, 3.0, c1)
        l = l.agregarPunto(obra, toma, 1.0, 1.0) // hereda c1
        l = l.agregarPunto(obra, toma, 2.0, 2.0) // circuito manual c2
        l = l.cambiarPunto(obra, l.ultimoId, toma, c2, "heladera")
        l = l.agregarPunto(obra, luz, 10.0, 10.0) // afuera: no debe duplicarse

        l = l.duplicarAmbiente(obra, cocina)
        val o = l.obra(obra)!!
        assertEquals(2, o.ambientes.size)
        val copia = o.ambientes.last()
        assertEquals("Cocina (2)", copia.nombre)
        assertEquals(3.5, copia.x, 0.0)
        assertEquals(0.0, copia.y, 0.0)
        assertEquals(3.0, copia.ancho, 0.0)
        assertEquals(3.0, copia.alto, 0.0)
        assertEquals(c1, copia.circuito)

        // 3 originales + 2 duplicados.
        assertEquals(5, o.puntos.size)
        val puntosCopia = o.puntos.filter { o.ambienteEn(it.x, it.y)?.id == copia.id }
        assertEquals(2, puntosCopia.size)
        val heredado = puntosCopia.first { it.nota.isEmpty() }
        val heladera = puntosCopia.first { it.nota == "heladera" }
        assertEquals(4.5, heredado.x, 0.0)
        assertEquals(1.0, heredado.y, 0.0)
        assertNull(heredado.circuito)
        assertEquals(c1, o.circuitoDe(heredado))
        assertEquals(5.5, heladera.x, 0.0)
        assertEquals(2.0, heladera.y, 0.0)
        assertEquals(c2, heladera.circuito)
        assertEquals(listOf(2, 2), o.estados(l.tipos).map { it.bocas })

        // Duplicar «Cocina (2)» y volver a duplicar «Cocina» numeran sin repetir.
        l = l.duplicarAmbiente(obra, copia.id)
        assertEquals("Cocina (3)", l.obra(obra)!!.ambientes.last().nombre)
        l = l.duplicarAmbiente(obra, cocina)
        assertEquals("Cocina (4)", l.obra(obra)!!.ambientes.last().nombre)
    }

    @Test
    fun duplicarAmbienteDentroDeSectorConservaCircuitoYNoRobaSubambientes() {
        var (l, obra, c1) = conObra()
        l = l.agregarAmbiente(obra, 3.0, 3.0, 6.0, 6.0) // Sector 2: 0..6
        val sector = l.ultimoId
        l = l.cambiarAmbiente(obra, sector, "Sector 2", 6.0, 6.0, c1)
        l = l.agregarAmbiente(obra, 1.0, 1.0, 2.0, 2.0) // Cocina: 0..2, hereda c1
        val cocina = l.ultimoId
        l = l.cambiarAmbiente(obra, cocina, "Cocina", 2.0, 2.0, null)
        l = l.agregarPunto(obra, toma, 0.5, 0.5) // en Cocina
        l = l.agregarPunto(obra, luz, 4.0, 4.0) // en Sector 2 fuera de Cocina

        // Duplicar Cocina conserva el circuito heredado del sector y su punto.
        val conCocina2 = l.duplicarAmbiente(obra, cocina)
        val cocina2 = conCocina2.obra(obra)!!.ambientes.last()
        assertEquals("Cocina (2)", cocina2.nombre)
        assertEquals(2.5, cocina2.x, 0.0)
        assertEquals(c1, cocina2.circuito)
        assertEquals(3, conCocina2.obra(obra)!!.puntos.size)

        // Duplicar Sector 2 solo copia los puntos propios del sector, no los de Cocina.
        val conSector2 = l.duplicarAmbiente(obra, sector)
        val oSector = conSector2.obra(obra)!!
        assertEquals(3, oSector.puntos.size)
        val puntoCopiado = oSector.puntos.last()
        assertEquals(10.5, puntoCopiado.x, 0.0)
        assertEquals(luz, puntoCopiado.tipo)
    }

    @Test
    fun encuadrePdfCentraTodoDentroDelRecuadro() {
        var (l, obra, _) = conObra()
        // Obra vacía no tiene encuadre.
        assertNull(encuadrarPlano(l.obra(obra)!!, 0f, 0f, 500f, 300f))

        l = l.agregarAmbiente(obra, 2.0, 2.0, 4.0, 4.0) // 0..4 x 0..4
        l = l.agregarPunto(obra, luz, 8.0, 2.0) // extiende el ancho hasta 8 m
        val o = l.obra(obra)!!
        val enc = encuadrarPlano(o, 36f, 80f, 520f, 300f, margen = 20f)!!

        // Ancho útil = 480 para 8 m → escala 60 pt/m (cabe en 260 de alto útil: 4 m * 60 = 240).
        assertEquals(60f, enc.escala, 0.01f)
        assertEquals(56f, enc.x(0.0), 0.01f)
        assertEquals(536f, enc.x(8.0), 0.01f)
        assertTrue(enc.y(0.0) >= 100f - 0.01f)
        assertTrue(enc.y(4.0) <= 360f + 0.01f)
    }

    @Test
    fun nombreArchivoPdfLimpiaAcentosYSimbolos() {
        val (l, obra, _) = conObra()
        assertEquals("plano-casa-de-perez.pdf", nombreArchivoPdf(l.obra(obra)!!))
        val l2 = l.cambiarObra(obra, "  Depto. 3°B / Ñandú  ", "")
        assertEquals("plano-depto-3-b-nandu.pdf", nombreArchivoPdf(l2.obra(obra)!!))
    }

    @Test
    fun estadoDatosDeClienteYFiltroPorEstado() {
        var l = Libro()
            .agregarObra("Casa 1", "Calle 1", hoy, EstadoObra.Relevada, "  Ana  ", " 11 1111-1111 ")
            .agregarObra("Casa 2", "Calle 2", hoy, EstadoObra.Presupuestada, "Beto", "")
            .agregarObra("Casa 3", "Calle 3", hoy, EstadoObra.Terminada)

        val casa1 = l.obras.first { it.nombre == "Casa 1" }
        assertEquals(EstadoObra.Relevada, casa1.estado)
        assertEquals("Ana", casa1.cliente)
        assertEquals("11 1111-1111", casa1.telefono)

        l = l.cambiarObra(casa1.id, "Casa 1", "Calle 1", EstadoObra.EnCurso, "Ana Gómez", "11 2222-3333")
        val actualizada = l.obra(casa1.id)!!
        assertEquals(EstadoObra.EnCurso, actualizada.estado)
        assertEquals("Ana Gómez", actualizada.cliente)
        assertEquals("11 2222-3333", actualizada.telefono)

        assertEquals(3, l.obrasPorEstado(null).size)
        assertEquals(listOf("Casa 1"), l.obrasPorEstado(EstadoObra.EnCurso).map { it.nombre })
        assertEquals(listOf("Casa 2"), l.obrasPorEstado(EstadoObra.Presupuestada).map { it.nombre })
        assertEquals(listOf("Casa 3"), l.obrasPorEstado(EstadoObra.Terminada).map { it.nombre })
        assertTrue(l.obrasPorEstado(EstadoObra.Relevada).isEmpty())

        val resumen = actualizada.textoResumen(l.tipos)
        assertTrue(resumen, resumen.contains("Cliente: Ana Gómez · 11 2222-3333"))
        assertTrue(resumen, resumen.contains("Estado: En curso"))
    }

    @Test
    fun leeJsonVersionUnoSinEstadoNiCliente() {
        val jsonViejo = """
            {
              "version": 1,
              "ultimoId": 7,
              "tipos": [
                {"id": 1, "nombre": "Térmica", "letra": "TM", "color": 1, "cuenta": false},
                {"id": 2, "nombre": "Luz", "letra": "L", "color": 0, "cuenta": true}
              ],
              "obras": [
                {
                  "id": 6,
                  "nombre": "Obra vieja",
                  "direccion": "Rivadavia 100",
                  "creada": "2026-12-01",
                  "ambientes": [],
                  "circuitos": [{"id": 7, "nombre": "Circuito 1", "color": 0, "limite": 15}],
                  "puntos": []
                }
              ]
            }
        """.trimIndent()
        val libro = libroDesdeJson(jsonViejo)
        assertEquals(VERSION_DATOS, libro.version)
        val o = libro.obras.single()
        assertEquals("Obra vieja", o.nombre)
        assertEquals(EstadoObra.Relevada, o.estado)
        assertEquals("", o.cliente)
        assertEquals("", o.telefono)
    }

    @Test
    fun engancharAlMoverPegaBordesYRespetaTolerancia() {
        var (l, obra, _) = conObra()
        // Cocina con ancho exacto 3,10 m (editado a mano, no múltiplo de 25 cm): x = 0..3.10, y = 0..3.0.
        l = l.agregarAmbiente(obra, 1.5, 1.5)
        val cocina = l.ultimoId
        l = l.cambiarAmbiente(obra, cocina, "Cocina", 3.10, 3.0, null)
        // Living de 2x2 para mover cerca de Cocina.
        l = l.agregarAmbiente(obra, 6.0, 6.0, 2.0, 2.0)
        val living = l.ultimoId
        val o = l.obra(obra)!!

        // Borde izquierdo de Living cerca del derecho de Cocina (3.10) y arriba cerca de 0.0.
        val pegado = o.engancharAlMover(living, 3.22, 0.08, 2.0, 2.0, tolerancia = 0.2)
        assertEquals(3.10, pegado.x, 0.0001)
        assertEquals(0.0, pegado.y, 0.0001)
        assertEquals(3.10, pegado.guiaX!!, 0.0001)
        assertEquals(0.0, pegado.guiaY!!, 0.0001)

        // Borde derecho de Living (x + 2 = 0.12) cerca del izquierdo de Cocina (0.0).
        val pegadoDer = o.engancharAlMover(living, -1.88, 5.12, 2.0, 2.0, tolerancia = 0.2)
        assertEquals(-2.0, pegadoDer.x, 0.0001)
        assertEquals(0.0, pegadoDer.guiaX!!, 0.0001)
        // En Y está lejos (5.12): redondea de a 25 cm sin guía.
        assertEquals(5.0, pegadoDer.y, 0.0001)
        assertNull(pegadoDer.guiaY)

        // Guardar con redondearMedidas = false conserva exactamente 3,10 m.
        val lPegado = l.moverAmbiente(obra, living, pegado.x, pegado.y, pegado.ancho, pegado.alto, redondearMedidas = false)
        assertEquals(3.10, lPegado.obra(obra)!!.ambiente(living)!!.x, 0.0001)
    }

    @Test
    fun engancharAlMoverIgnoraSubambientesArrastrados() {
        var (l, obra, _) = conObra()
        l = l.agregarAmbiente(obra, 3.0, 3.0, 6.0, 6.0) // Sector: 0..6
        val sector = l.ultimoId
        l = l.agregarAmbiente(obra, 1.0, 1.0, 2.0, 2.0) // Cocina adentro: 0..2
        val cocina = l.ultimoId
        val o = l.obra(obra)!!
        val (_, ambientesAdentro) = o.contenidoDe(o.ambiente(sector)!!)
        assertTrue(cocina in ambientesAdentro)

        // Al mover Sector ignorando Cocina, no se engancha con la propia Cocina.
        val res = o.engancharAlMover(sector, 0.1, 0.1, 6.0, 6.0, tolerancia = 0.3, ignorar = ambientesAdentro)
        assertNull(res.guiaX)
        assertNull(res.guiaY)
        assertEquals(0.0, res.x, 0.0)
    }

    @Test
    fun engancharAlRedimensionarPegaCualquierEsquinaYRespetaMinimo() {
        var (l, obra, _) = conObra()
        l = l.agregarAmbiente(obra, 1.5, 1.5, 3.0, 3.0) // A: 0..3 x 0..3
        l = l.agregarAmbiente(obra, 6.0, 1.5, 2.0, 3.0) // B: 5..7 x 0..3
        val idB = l.ultimoId
        val o = l.obra(obra)!!

        // Estirar borde izquierdo de B hacia el borde derecho de A (x = 3.0).
        val izq = o.engancharAlRedimensionar(idB, 3.12, 0.0, 7.0, 3.0, mueveIzq = true, mueveArr = false, tolerancia = 0.2)
        assertEquals(3.0, izq.x, 0.0001)
        assertEquals(4.0, izq.ancho, 0.0001)
        assertEquals(3.0, izq.guiaX!!, 0.0001)

        // Estirar borde derecho de A hacia el izquierdo de B (x = 5.0).
        val idA = o.ambientes.first().id
        val der = o.engancharAlRedimensionar(idA, 0.0, 0.0, 4.9, 3.0, mueveIzq = false, mueveArr = false, tolerancia = 0.2)
        assertEquals(0.0, der.x, 0.0001)
        assertEquals(5.0, der.ancho, 0.0001)
        assertEquals(5.0, der.guiaX!!, 0.0001)

        // No engancha a un borde que dejaría ancho < LADO_MINIMO (0.5 m).
        val muyChico = o.engancharAlRedimensionar(idA, 0.0, 0.0, 0.1, 3.0, mueveIzq = false, mueveArr = false, tolerancia = 0.5)
        assertEquals(LADO_MINIMO, muyChico.ancho, 0.0001)
        assertNull(muyChico.guiaX)
    }

    @Test
    fun redimensionarDesdeLasCuatroEsquinasFijaLaOpuestaYNoArrastraPuntos() {
        var (l, obra, _) = conObra()
        l = l.agregarAmbiente(obra, 3.0, 3.0, 4.0, 4.0) // 1..5 x 1..5
        val amb = l.ultimoId
        l = l.agregarPunto(obra, toma, 3.0, 3.0)
        val punto = l.ultimoId
        val o = l.obra(obra)!!

        // Esquina arriba-izquierda: borde derecho (5) e inferior (5) quedan quietos.
        val arrIzq = o.engancharAlRedimensionar(amb, 0.0, 0.5, 5.0, 5.0, mueveIzq = true, mueveArr = true, tolerancia = 0.0)
        assertEquals(0.0, arrIzq.x, 0.0)
        assertEquals(0.5, arrIzq.y, 0.0)
        assertEquals(5.0, arrIzq.x + arrIzq.ancho, 0.0)
        assertEquals(5.0, arrIzq.y + arrIzq.alto, 0.0)

        // Esquina arriba-derecha: izquierda (1) y abajo (5) quedan quietos.
        val arrDer = o.engancharAlRedimensionar(amb, 1.0, 0.0, 6.0, 5.0, mueveIzq = false, mueveArr = true, tolerancia = 0.0)
        assertEquals(1.0, arrDer.x, 0.0)
        assertEquals(0.0, arrDer.y, 0.0)
        assertEquals(5.0, arrDer.ancho, 0.0)
        assertEquals(5.0, arrDer.alto, 0.0)

        // Esquina abajo-izquierda: derecha (5) y arriba (1) quedan quietos.
        val abaIzq = o.engancharAlRedimensionar(amb, 2.0, 1.0, 5.0, 6.5, mueveIzq = true, mueveArr = false, tolerancia = 0.0)
        assertEquals(2.0, abaIzq.x, 0.0)
        assertEquals(1.0, abaIzq.y, 0.0)
        assertEquals(3.0, abaIzq.ancho, 0.0)
        assertEquals(5.5, abaIzq.alto, 0.0)

        // Al aplicar redimensionado desde arriba-izquierda (cambian x, y, ancho, alto), el punto queda quieto.
        val lNuevo = l.moverAmbiente(obra, amb, arrIzq.x, arrIzq.y, arrIzq.ancho, arrIzq.alto, redondearMedidas = false)
        assertEquals(3.0, lNuevo.obra(obra)!!.punto(punto)!!.x, 0.0)
        assertEquals(3.0, lNuevo.obra(obra)!!.punto(punto)!!.y, 0.0)
    }

    @Test
    fun fondoPlanoCalibracionEscalaYConservaCentro() {
        val f = FondoPlano("6.jpg", x = 0.0, y = 0.0, metrosPorPixel = 0.01)
        // Dos puntos separados 4 m en pantalla que en la realidad miden 2 m → mitad de escala, centro (4, 4) quieto.
        val mitad = f.calibrar(2.0, 4.0, 6.0, 4.0, 2.0)
        assertEquals(0.005, mitad.metrosPorPixel, 0.000001)
        assertEquals(2.0, mitad.x, 0.0001)
        assertEquals(2.0, mitad.y, 0.0001)

        // Calibración en diagonal: distancia 5 m (triángulo 3-4-5) a 10 m reales → escala ×2.
        val doble = mitad.calibrar(0.0, 0.0, 3.0, 4.0, 10.0)
        assertEquals(0.01, doble.metrosPorPixel, 0.000001)
    }

    @Test(expected = Aviso::class)
    fun calibracionConPuntosIgualesFalla() {
        FondoPlano("6.jpg", 0.0, 0.0, 0.01).calibrar(2.0, 2.0, 2.0, 2.0, 3.0)
    }

    @Test(expected = Aviso::class)
    fun calibracionConMedidaCeroFalla() {
        FondoPlano("6.jpg", 0.0, 0.0, 0.01).calibrar(0.0, 0.0, 3.0, 0.0, 0.0)
    }

    @Test
    fun ponerMoverCalibrarYQuitarFondoEnObraYJson() {
        var (l, obra, _) = conObra()
        val f = FondoPlano("$obra.jpg", 1.25, -0.5, 0.00625)
        l = l.ponerFondo(obra, f)
        assertEquals(f, l.obra(obra)!!.fondo)

        l = l.moverFondo(obra, 2.0, 1.0)
        assertEquals(2.0, l.obra(obra)!!.fondo!!.x, 0.0)
        assertEquals(1.0, l.obra(obra)!!.fondo!!.y, 0.0)

        l = l.calibrarFondo(obra, 2.0, 1.0, 6.0, 1.0, 8.0)
        assertEquals(0.0125, l.obra(obra)!!.fondo!!.metrosPorPixel, 0.000001)

        // Ida y vuelta por JSON v3 mantiene todos los decimales de la escala.
        val vuelta = libroDesdeJson(l.aJson())
        assertEquals(VERSION_DATOS, vuelta.version)
        val fVuelta = vuelta.obra(obra)!!.fondo!!
        assertEquals("$obra.jpg", fVuelta.archivo)
        assertEquals(0.0125, fVuelta.metrosPorPixel, 0.000001)

        l = l.quitarFondo(obra)
        assertNull(l.obra(obra)!!.fondo)
    }

    @Test
    fun leeJsonVersionDosSinFondo() {
        val jsonV2 = """
            {
              "version": 2,
              "ultimoId": 7,
              "tipos": [
                {"id": 1, "nombre": "Térmica", "letra": "TM", "color": 1, "cuenta": false}
              ],
              "obras": [
                {
                  "id": 6,
                  "nombre": "Obra v2",
                  "direccion": "",
                  "creada": "2026-12-15",
                  "estado": "en_curso",
                  "cliente": "Ana",
                  "telefono": "11 1234",
                  "ambientes": [],
                  "circuitos": [{"id": 7, "nombre": "Circuito 1", "color": 0, "limite": 15}],
                  "puntos": []
                }
              ]
            }
        """.trimIndent()
        val libro = libroDesdeJson(jsonV2)
        assertEquals(VERSION_DATOS, libro.version)
        val o = libro.obras.single()
        assertEquals(EstadoObra.EnCurso, o.estado)
        assertNull(o.fondo)
    }

    @Test
    fun fotosEnPuntoNombresUnicosDuplicadoYJson() {
        var (l, obra, c1) = conObra()
        l = l.agregarAmbiente(obra, 1.5, 1.5)
        val amb = l.ultimoId
        l = l.cambiarAmbiente(obra, amb, "Cocina", 3.0, 3.0, c1)
        l = l.agregarPunto(obra, toma, 1.0, 1.0)
        val p = l.ultimoId

        val f1 = l.siguienteNombreFotoPunto(obra, p)
        assertEquals("$p-1.jpg", f1)
        l = l.agregarFotoPunto(obra, p, f1)
        val f2 = l.siguienteNombreFotoPunto(obra, p)
        assertEquals("$p-2.jpg", f2)
        l = l.agregarFotoPunto(obra, p, f2)
        assertEquals(listOf(f1, f2), l.obra(obra)!!.punto(p)!!.fotos)

        // Ida y vuelta por JSON v4 conserva las fotos.
        val vuelta = libroDesdeJson(l.aJson())
        assertEquals(VERSION_DATOS, vuelta.version)
        assertEquals(listOf(f1, f2), vuelta.obra(obra)!!.punto(p)!!.fotos)

        // Duplicar el ambiente no comparte los archivos de foto del punto original.
        val duplicado = l.duplicarAmbiente(obra, amb)
        val puntoCopia = duplicado.obra(obra)!!.puntos.last()
        assertTrue(puntoCopia.fotos.isEmpty())

        // Borrar la primera foto y pedir nombre nuevo no choca con la restante.
        l = l.borrarFotoPunto(obra, p, f1)
        assertEquals(listOf(f2), l.obra(obra)!!.punto(p)!!.fotos)
        assertEquals("$p-1.jpg", l.siguienteNombreFotoPunto(obra, p))
    }

    @Test
    fun leeJsonVersionTresSinFotosEnPuntos() {
        val jsonV3 = """
            {
              "version": 3,
              "ultimoId": 8,
              "tipos": [{"id": 2, "nombre": "Luz", "letra": "L", "color": 0, "cuenta": true}],
              "obras": [
                {
                  "id": 6,
                  "nombre": "Obra v3",
                  "direccion": "",
                  "creada": "2026-12-15",
                  "estado": "relevada",
                  "cliente": "",
                  "telefono": "",
                  "ambientes": [],
                  "circuitos": [{"id": 7, "nombre": "Circuito 1", "color": 0, "limite": 15}],
                  "puntos": [{"id": 8, "tipo": 2, "x": 1.0, "y": 1.0, "circuito": null, "nota": "caja"}],
                  "fondo": null
                }
              ]
            }
        """.trimIndent()
        val libro = libroDesdeJson(jsonV3)
        assertEquals(VERSION_DATOS, libro.version)
        assertTrue(libro.obras.single().puntos.single().fotos.isEmpty())
    }

    @Test
    fun almacenExportaYRestauraZipCompletoConFotosYFondosYRespaldaLoAnterior() {
        val origen = Files.createTempDirectory("electro-origen").toFile()
        val destino = Files.createTempDirectory("electro-destino").toFile()
        try {
            val almacenOrigen = Almacen(origen)
            var (l, obra, _) = conObra()
            l = l.ponerFondo(obra, FondoPlano("$obra.jpg", 0.5, 1.0, 0.008))
            l = l.agregarPunto(obra, toma, 1.0, 1.0)
            val p = l.ultimoId
            val foto1 = l.siguienteNombreFotoPunto(obra, p)
            l = l.agregarFotoPunto(obra, p, foto1)
            almacenOrigen.guardar(l)

            val bytesFondo = byteArrayOf(1, 2, 3, 4, 5)
            val bytesFoto = byteArrayOf(9, 8, 7, 6)
            File(origen, "fondos").apply { mkdirs() }.let { File(it, "$obra.jpg").writeBytes(bytesFondo) }
            File(origen, "fotos").apply { mkdirs() }.let { File(it, foto1).writeBytes(bytesFoto) }

            val zipOut = ByteArrayOutputStream()
            almacenOrigen.exportarZip(l, zipOut)

            // El destino ya tenía otra obra vieja: debe quedar respaldada antes de pisar.
            val almacenDestino = Almacen(destino)
            almacenDestino.guardar(Libro().agregarObra("Obra previa", "", hoy))

            val restaurado = almacenDestino.restaurar(ByteArrayInputStream(zipOut.toByteArray()))
            assertEquals(l, restaurado)
            assertArrayEquals(bytesFondo, File(destino, "fondos/$obra.jpg").readBytes())
            assertArrayEquals(bytesFoto, File(destino, "fotos/$foto1").readBytes())
            val respaldos = File(destino, "respaldos").listFiles()?.map { it.name }.orEmpty()
            assertTrue(respaldos.any { it.startsWith("antes-de-restaurar-") && it.endsWith(".zip") })
        } finally {
            origen.deleteRecursively()
            destino.deleteRecursively()
        }
    }

    @Test
    fun almacenRestauraJsonViejoDesdeStreamYRechazaZipSinDatos() {
        val carpeta = Files.createTempDirectory("electro-json").toFile()
        try {
            val almacen = Almacen(carpeta)
            val (l, _, _) = conObra()
            val restaurado = almacen.restaurar(ByteArrayInputStream(l.aJson().toByteArray(Charsets.UTF_8)))
            assertEquals(l, restaurado)

            // Un ZIP sin datos.json (y con ruta peligrosa) falla con Aviso y no borra lo que había.
            val zipMalo = ByteArrayOutputStream()
            ZipOutputStream(zipMalo).use { z ->
                z.putNextEntry(ZipEntry("fotos/../escape.jpg"))
                z.write(byteArrayOf(1, 2))
                z.closeEntry()
            }
            var fallo = false
            try {
                almacen.restaurar(ByteArrayInputStream(zipMalo.toByteArray()))
            } catch (_: Aviso) {
                fallo = true
            }
            assertTrue(fallo)
            assertEquals(l, almacen.cargar())
            assertFalse(File(carpeta, "escape.jpg").exists())
        } finally {
            carpeta.deleteRecursively()
        }
    }

    @Test
    fun fotosParaPdfOrdenaPorAmbienteYDescartaSinFoto() {
        var (l, obra, _) = conObra()
        l = l.agregarAmbiente(obra, 1.5, 1.5) // 0..3: Cocina
        val cocina = l.ultimoId
        l = l.cambiarAmbiente(obra, cocina, "Cocina", 3.0, 3.0, null)
        l = l.agregarAmbiente(obra, 6.5, 1.5) // 5..8: Living
        val living = l.ultimoId
        l = l.cambiarAmbiente(obra, living, "Living", 3.0, 3.0, null)

        // Punto afuera con foto, punto en Living con 2 fotos, punto en Cocina sin foto y otro con 1 foto.
        l = l.agregarPunto(obra, luz, 20.0, 20.0)
        val pAfuera = l.ultimoId
        l = l.agregarFotoPunto(obra, pAfuera, "$pAfuera-1.jpg")

        l = l.agregarPunto(obra, toma, 6.0, 1.0)
        val pLiving = l.ultimoId
        l = l.agregarFotoPunto(obra, pLiving, "$pLiving-1.jpg")
        l = l.agregarFotoPunto(obra, pLiving, "$pLiving-2.jpg")

        l = l.agregarPunto(obra, luz, 1.0, 1.0) // sin foto: no aparece
        l = l.agregarPunto(obra, toma, 2.0, 2.0)
        val pCocina = l.ultimoId
        l = l.agregarFotoPunto(obra, pCocina, "$pCocina-1.jpg")

        val lista = l.obra(obra)!!.fotosParaPdf()
        assertEquals(4, lista.size)
        assertEquals(listOf("Cocina", "Living", "Living", "Fuera de los ambientes"), lista.map { it.ambiente })
        assertEquals(listOf(1, 1, 2, 1), lista.map { it.numero })
        assertEquals(listOf(1, 2, 2, 1), lista.map { it.totalDelPunto })
    }

    @Test
    fun puntosConNotaOFotoFiltraYOrdenaPorAmbiente() {
        var (l, obra, c1) = conObra()
        l = l.agregarAmbiente(obra, 1.5, 1.5) // Cocina: 0..3
        val cocina = l.ultimoId
        l = l.cambiarAmbiente(obra, cocina, "Cocina", 3.0, 3.0, c1)
        l = l.agregarAmbiente(obra, 6.5, 1.5) // Baño: 5..8
        val bano = l.ultimoId
        l = l.cambiarAmbiente(obra, bano, "Baño", 3.0, 3.0, null)

        // Punto sin nota ni foto: no debe aparecer.
        l = l.agregarPunto(obra, luz, 1.0, 1.0)
        // Punto en Baño solo con foto.
        l = l.agregarPunto(obra, luz, 6.0, 1.0)
        val pBano = l.ultimoId
        l = l.agregarFotoPunto(obra, pBano, "$pBano-1.jpg")
        // Punto en Cocina con nota.
        l = l.agregarPunto(obra, toma, 2.0, 2.0)
        val pCocina = l.ultimoId
        l = l.cambiarPunto(obra, pCocina, toma, null, "heladera con línea aparte")

        val o = l.obra(obra)!!
        // Sin consulta: aparecen en el orden de ambientes (Cocina primero, Baño después).
        assertEquals(listOf(pCocina, pBano), o.puntosConNotaOFoto(l.tipos).map { it.id })
        // Búsqueda por nota sin tildes ni mayúsculas.
        assertEquals(listOf(pCocina), o.puntosConNotaOFoto(l.tipos, "LINEA").map { it.id })
        // Búsqueda por nombre de ambiente sin tilde («bano» encuentra «Baño»).
        assertEquals(listOf(pBano), o.puntosConNotaOFoto(l.tipos, "bano").map { it.id })
        // Búsqueda por tipo.
        assertEquals(listOf(pBano), o.puntosConNotaOFoto(l.tipos, "luz").map { it.id })
        // Sin coincidencias.
        assertTrue(o.puntosConNotaOFoto(l.tipos, "pileta").isEmpty())
    }

    @Test
    fun tipoDeCircuitoAmperajeYRetrocompatibilidadJson() {
        assertEquals(15, TipoCircuito.Luces.limiteSugerido)
        assertEquals(10, TipoCircuito.Luces.amperajeSugerido)
        assertEquals(15, TipoCircuito.Tomas.limiteSugerido)
        assertEquals(16, TipoCircuito.Tomas.amperajeSugerido)
        assertEquals(12, TipoCircuito.Especial.limiteSugerido)
        assertEquals(20, TipoCircuito.Especial.amperajeSugerido)

        var (l, obra, _) = conObra()
        l = l.agregarCircuito(obra, "Luces planta baja", 0, 15, TipoCircuito.Luces, 10)
        val cLuces = l.ultimoId
        l = l.agregarCircuito(obra, "Aire living", 4, 1, TipoCircuito.Especial, 25)
        val cAire = l.ultimoId

        val vuelta = libroDesdeJson(l.aJson())
        assertEquals(VERSION_DATOS, vuelta.version)
        val o = vuelta.obra(obra)!!
        assertEquals(TipoCircuito.Luces, o.circuito(cLuces)!!.tipo)
        assertEquals(10, o.circuito(cLuces)!!.amperaje)
        assertEquals(TipoCircuito.Especial, o.circuito(cAire)!!.tipo)
        assertEquals(25, o.circuito(cAire)!!.amperaje)

        // Circuitos viejos sin tipo ni amperaje cargan como `null` («Sin tipo»).
        val jsonV4 = """
            {
              "version": 4,
              "ultimoId": 7,
              "tipos": [{"id": 2, "nombre": "Luz", "letra": "L", "color": 0, "cuenta": true}],
              "obras": [
                {
                  "id": 6,
                  "nombre": "Obra v4",
                  "direccion": "",
                  "creada": "2026-12-15",
                  "estado": "relevada",
                  "cliente": "",
                  "telefono": "",
                  "ambientes": [],
                  "circuitos": [{"id": 7, "nombre": "Circuito 1", "color": 0, "limite": 15}],
                  "puntos": [],
                  "fondo": null
                }
              ]
            }
        """.trimIndent()
        val viejo = libroDesdeJson(jsonV4).obras.single().circuitos.single()
        assertNull(viejo.tipo)
        assertNull(viejo.amperaje)
    }

    @Test(expected = Aviso::class)
    fun amperajeFueraDeRangoFalla() {
        val (l, obra, _) = conObra()
        l.agregarCircuito(obra, "C2", 0, 15, TipoCircuito.Tomas, 250)
    }

    @Test
    fun disyuntoresReordenDeTermicasYJson() {
        var (l, obra, c1) = conObra()
        // Obra nueva arranca sin disyuntores automáticos.
        assertTrue(l.obra(obra)!!.disyuntores.isEmpty())

        l = l.agregarDisyuntor(obra, "Disyuntor 1", 40)
        val d1 = l.ultimoId
        l = l.agregarDisyuntor(obra, "Disyuntor 2", 25)
        val d2 = l.ultimoId

        l = l.cambiarCircuito(obra, c1, "Luces", 0, 15, TipoCircuito.Luces, 10, d1)
        l = l.agregarCircuito(obra, "Tomas", 2, 15, TipoCircuito.Tomas, 16, d1)
        val c2 = l.ultimoId
        l = l.agregarCircuito(obra, "Aire", 4, 1, TipoCircuito.Especial, 25, d2)
        val c3 = l.ultimoId

        // Reordenar solo las térmicas de d1 deja a c3 (de d2) en su lugar.
        l = l.reordenarCircuitos(obra, listOf(c2, c1))
        assertEquals(listOf(c2, c1, c3), l.obra(obra)!!.circuitos.map { it.id })

        // Ida y vuelta por JSON conserva disyuntores, asignaciones y orden.
        val vuelta = libroDesdeJson(l.aJson())
        val o = vuelta.obra(obra)!!
        assertEquals(2, o.disyuntores.size)
        assertEquals(40, o.disyuntor(d1)!!.amperaje)
        assertEquals(listOf(c2, c1, c3), o.circuitos.map { it.id })
        assertEquals(d1, o.circuito(c2)!!.disyuntor)
        assertEquals(d2, o.circuito(c3)!!.disyuntor)

        // Borrar un disyuntor deja sus térmicas sin disyuntor asignado.
        l = l.borrarDisyuntor(obra, d1)
        assertNull(l.obra(obra)!!.circuito(c1)!!.disyuntor)
        assertNull(l.obra(obra)!!.circuito(c2)!!.disyuntor)
        assertEquals(d2, l.obra(obra)!!.circuito(c3)!!.disyuntor)
    }

    @Test
    fun avisoTomaEnCircuitoDeLuces() {
        var (l, obra, c1) = conObra()
        l = l.cambiarCircuito(obra, c1, "Luces PB", 0, 15, TipoCircuito.Luces, 10)
        l = l.agregarAmbiente(obra, 1.5, 1.5)
        l = l.cambiarAmbiente(obra, l.ultimoId, "Baño", 3.0, 3.0, c1)
        l = l.agregarPunto(obra, toma, 1.0, 1.0)
        l = l.agregarPunto(obra, luz, 2.0, 2.0)

        val avisos = avisosTomaEnCircuitoDeLuces(l.obra(obra)!!, l.tipos)
        assertEquals(1, avisos.size)
        assertTrue(avisos.single().titulo, avisos.single().titulo.contains("Toma en Baño"))
        assertTrue(avisos.single().titulo, avisos.single().titulo.contains("Luces"))
    }

    @Test
    fun avisoLuzEnCircuitoDeTomas() {
        var (l, obra, c1) = conObra()
        l = l.cambiarCircuito(obra, c1, "Tomas PB", 2, 15, TipoCircuito.Tomas, 16)
        l = l.agregarAmbiente(obra, 1.5, 1.5)
        l = l.cambiarAmbiente(obra, l.ultimoId, "Cocina", 3.0, 3.0, c1)
        l = l.agregarPunto(obra, luz, 1.0, 1.0)
        l = l.agregarPunto(obra, luz, 2.0, 2.0)

        val avisos = avisosLuzEnCircuitoDeTomas(l.obra(obra)!!, l.tipos)
        assertEquals(1, avisos.size)
        assertTrue(avisos.single().titulo, avisos.single().titulo.contains("2 Luces en Cocina"))
    }

    @Test
    fun avisoTomaEspecialEnCircuitoComunNoDuplicaConLuces() {
        val tomaEspecial = 5L
        var (l, obra, c1) = conObra()
        l = l.cambiarCircuito(obra, c1, "Luces", 0, 15, TipoCircuito.Luces, 10)
        l = l.agregarAmbiente(obra, 1.5, 1.5)
        l = l.cambiarAmbiente(obra, l.ultimoId, "Cocina", 3.0, 3.0, c1)
        l = l.agregarPunto(obra, tomaEspecial, 1.0, 1.0)

        val o = l.obra(obra)!!
        assertTrue(avisosTomaEnCircuitoDeLuces(o, l.tipos).isEmpty())
        val especiales = avisosTomaEspecialEnCircuitoComun(o, l.tipos)
        assertEquals(1, especiales.size)
        assertTrue(especiales.single().titulo, especiales.single().titulo.contains("Toma especial en Cocina"))

        // Si se pasa a un circuito Especial, el aviso desaparece.
        l = l.agregarCircuito(obra, "Aire", 4, 1, TipoCircuito.Especial, 20)
        val cEsp = l.ultimoId
        l = l.cambiarPunto(obra, o.puntos.single().id, tomaEspecial, cEsp, "")
        assertTrue(avisosTomaEspecialEnCircuitoComun(l.obra(obra)!!, l.tipos).isEmpty())
    }

    @Test
    fun avisoTermicaDesproporcionada() {
        var (l, obra, c1) = conObra()
        l = l.cambiarCircuito(obra, c1, "Luces", 0, 15, TipoCircuito.Luces, 20) // > 16 A
        l = l.agregarCircuito(obra, "Tomas", 2, 15, TipoCircuito.Tomas, 25) // > 20 A
        l = l.agregarCircuito(obra, "Aire", 4, 1, TipoCircuito.Especial, 32) // Especial: ok

        val avisos = avisosTermicaDesproporcionada(l.obra(obra)!!)
        assertEquals(2, avisos.size)
        assertTrue(avisos.any { it.titulo.contains("Luces") && it.titulo.contains("20 A") })
        assertTrue(avisos.any { it.titulo.contains("Tomas") && it.titulo.contains("25 A") })
    }

    @Test
    fun avisoTableroDisyuntorEIgnorarPersisteEnJson() {
        var (l, obra, c1) = conObra()
        // Sin disyuntores cargados todavía, no dispara aviso de «sin disyuntor».
        assertTrue(avisosTableroDisyuntor(l.obra(obra)!!).isEmpty())

        l = l.agregarDisyuntor(obra, "Disyuntor 1", 25)
        val d1 = l.ultimoId
        l = l.cambiarCircuito(obra, c1, "Aire", 4, 1, TipoCircuito.Especial, 32, d1) // 32 A > 25 A
        l = l.agregarCircuito(obra, "Tomas", 2, 15, TipoCircuito.Tomas, 16, null) // sin disyuntor

        val avisos = avisosTableroDisyuntor(l.obra(obra)!!)
        assertEquals(2, avisos.size)
        assertTrue(avisos.any { it.clave.startsWith("termica-supera-disyuntor:") })
        assertTrue(avisos.any { it.clave.startsWith("sin-disyuntor:") })

        // Ignorar uno lo saca de activos y lo pasa a ocultos; persiste ida y vuelta en JSON v6.
        val clave = avisos.first().clave
        l = l.ignorarAviso(obra, clave)
        assertEquals(1, l.obra(obra)!!.avisosActivos(l.tipos).size)
        assertEquals(1, l.obra(obra)!!.avisosOcultos(l.tipos).size)

        val vuelta = libroDesdeJson(l.aJson())
        assertEquals(VERSION_DATOS, vuelta.version)
        assertTrue(clave in vuelta.obra(obra)!!.avisosIgnorados)
        assertEquals(1, vuelta.obra(obra)!!.avisosActivos(vuelta.tipos).size)

        // Reactivar lo vuelve a mostrar.
        l = vuelta.reactivarAviso(obra, clave)
        assertEquals(2, l.obra(obra)!!.avisosActivos(l.tipos).size)
    }

    @Test
    fun materialesPorTipoEdicionYRetrocompatibilidadJson() {
        var l = Libro()
        // Los tipos iniciales traen materiales de ejemplo (ej. Toma = 4 insumos).
        assertEquals(4, l.tipo(toma)!!.materiales.size)
        assertEquals(2, l.tipo(luz)!!.materiales.size)

        // Editar los materiales de un tipo y agregar uno nuevo con materiales propios.
        val nuevos = listOf(Insumo("Caja mignon", 1), Insumo("Tapa doble", 2))
        l = l.cambiarTipo(toma, "Toma", "T", 2, true, nuevos)
        l = l.agregarTipo("Timbre", "TB", 6, false, listOf(Insumo("Pulsador", 1), Insumo("Campanilla", 1)))
        val idTimbre = l.ultimoId

        val vuelta = libroDesdeJson(l.aJson())
        assertEquals(VERSION_DATOS, vuelta.version)
        assertEquals(nuevos, vuelta.tipo(toma)!!.materiales)
        assertEquals(2, vuelta.tipo(idTimbre)!!.materiales.size)

        // Si en v7 alguien deja un tipo sin materiales, se respeta vacío.
        val sinMat = l.cambiarTipo(toma, "Toma", "T", 2, true, emptyList())
        assertTrue(libroDesdeJson(sinMat.aJson()).tipo(toma)!!.materiales.isEmpty())

        // Un JSON v6 (sin campo «materiales») carga los ejemplos iniciales en los tipos base.
        val jsonV6 = """
            {
              "version": 6,
              "ultimoId": 5,
              "tipos": [
                {"id": 2, "nombre": "Luz", "letra": "L", "color": 0, "cuenta": true},
                {"id": 3, "nombre": "Toma", "letra": "T", "color": 2, "cuenta": true}
              ],
              "obras": []
            }
        """.trimIndent()
        val viejo = libroDesdeJson(jsonV6)
        assertEquals(4, viejo.tipo(toma)!!.materiales.size)
        assertEquals(2, viejo.tipo(luz)!!.materiales.size)
    }

    @Test
    fun listaDeMaterialesSumaPuntosTableroYCableCano() {
        var (l, obra, c1) = conObra()
        l = l.agregarDisyuntor(obra, "Disyuntor 1", 40)
        val d1 = l.ultimoId
        l = l.cambiarCircuito(obra, c1, "Luces", 0, 15, TipoCircuito.Luces, 10, d1, largoMetros = 12.5)
        l = l.agregarCircuito(obra, "Tomas", 2, 15, TipoCircuito.Tomas, 16, d1, largoMetros = 20.0)
        l = l.agregarCircuito(obra, "Tomas 2", 3, 15, TipoCircuito.Tomas, 16, d1, largoMetros = null)
        // 2 tomas + 1 llave (comparten Caja rectangular, Bastidor y Tapa) + 3 luces.
        repeat(2) { l = l.agregarPunto(obra, toma, 1.0, 1.0) }
        l = l.agregarPunto(obra, llave, 1.5, 1.0)
        repeat(3) { l = l.agregarPunto(obra, luz, 2.0, 2.0) }

        val mats = l.obra(obra)!!.materialesDeObra(l.tipos).associateBy { it.material }
        // 2 tomas + 1 llave = 3 cajas rectangulares, 3 bastidores, 3 tapas.
        assertEquals(3, mats["Caja rectangular"]!!.cantidad)
        assertEquals(3, mats["Bastidor"]!!.cantidad)
        assertEquals(3, mats["Tapa"]!!.cantidad)
        assertEquals(2, mats["Módulo toma 10A"]!!.cantidad)
        assertEquals(1, mats["Módulo punto"]!!.cantidad)
        assertEquals(3, mats["Caja octogonal"]!!.cantidad)
        assertEquals(3, mats["Portalámpara"]!!.cantidad)
        // Tablero: 1 térmica 10A, 2 térmicas 16A y 1 disyuntor 40A.
        assertEquals(1, mats["Térmica bipolar 10A"]!!.cantidad)
        assertEquals(2, mats["Térmica bipolar 16A"]!!.cantidad)
        assertEquals(1, mats["Disyuntor diferencial 40A"]!!.cantidad)
        // Caño corrugado: ceil(12.5) + ceil(20.0) = 13 + 20 = 33 m.
        assertEquals(33, mats["Caño corrugado"]!!.cantidad)
        assertEquals("m", mats["Caño corrugado"]!!.unidad)
        // Cable 1,5 mm² (Luces): ceil(12.5 * 3) = 38 m; cable 2,5 mm² (Tomas): 60 m.
        assertEquals(38, mats["Cable unipolar 1,5 mm²"]!!.cantidad)
        assertEquals(60, mats["Cable unipolar 2,5 mm²"]!!.cantidad)

        // Largo por circuito persiste ida y vuelta en JSON.
        val vuelta = libroDesdeJson(l.aJson())
        assertEquals(12.5, vuelta.obra(obra)!!.circuito(c1)!!.largoMetros!!, 0.0)
        assertTrue(vuelta.obra(obra)!!.textoMateriales(vuelta.tipos).contains("Caño corrugado: 33 m"))
    }

    @Test
    fun presupuestoCalculaRedondeosEnPesosYPersisteEnJson() {
        var (l, obra, c1) = conObra()
        l = l.cambiarObra(obra, "Casa de Pérez", "Calle 123", EstadoObra.Presupuestada, "Juan", "11 5555")
        l = l.cambiarCircuito(obra, c1, "Tomas", 2, 15, TipoCircuito.Tomas, 16)
        l = l.agregarPunto(obra, luz, 1.0, 1.0) // 1 Caja octogonal + 1 Portalámpara

        // Precios en pesos enteros.
        l = l.cambiarPrecioDia(75001L)
        l = l.cambiarPrecioMaterial("Caja octogonal", 1250L)
        l = l.cambiarPrecioMaterial("Portalámpara", 1750L)
        l = l.cambiarPrecioMaterial("Térmica bipolar 16A", 12000L)

        // 1,5 días × $75.001 = $112.501,5 → redondea a $112.502 (entero sin centavos).
        // Materiales = 1250 + 1750 + 12000 = 15000.
        // Subtotal = 127.502. Ajuste +7% = 8925,14 → redondea a 8925. Total = 136.427.
        val validez = LocalDate.of(2026, 12, 30)
        l = l.cambiarPresupuesto(obra, diasTrabajo = 1.5, ajustePorcentaje = 7, validoHasta = validez)

        val calc = l.obra(obra)!!.calcularPresupuesto(l.tipos, l.precios)
        assertEquals(15000L, calc.totalMateriales)
        assertEquals(112502L, calc.totalManoDeObra)
        assertEquals(127502L, calc.subtotal)
        assertEquals(8925L, calc.montoAjuste)
        assertEquals(136427L, calc.totalGeneral)
        assertEquals(0, calc.sinPrecio)

        // Descuento negativo (-10%) también redondea sin centavos y no baja de 0.
        val conDesc = l.cambiarPresupuesto(obra, diasTrabajo = 1.0, ajustePorcentaje = -10, validoHasta = null)
        val cDesc = conDesc.obra(obra)!!.calcularPresupuesto(conDesc.tipos, conDesc.precios)
        assertEquals(90001L, cDesc.subtotal) // 15000 + 75001
        assertEquals(-9000L, cDesc.montoAjuste)
        assertEquals(81001L, cDesc.totalGeneral)

        // Formato argentino en pesos sin centavos.
        assertEquals("$ 0", pesos(0L))
        assertEquals("$ 136.427", pesos(136427L))
        assertEquals("- $ 9.000", pesos(-9000L))
        assertEquals(45000L, leerPesos("$ 45.000"))

        // Ida y vuelta por JSON v8 conserva precios y datos del presupuesto.
        val vuelta = libroDesdeJson(l.aJson())
        assertEquals(VERSION_DATOS, vuelta.version)
        assertEquals(75001L, vuelta.precios.diaTrabajo)
        assertEquals(1250L, vuelta.precios.precioDe("caja octogonal"))
        assertEquals(validez, vuelta.obra(obra)!!.presupuesto.validoHasta)
        assertEquals(7, vuelta.obra(obra)!!.presupuesto.ajustePorcentaje)

        // Texto de presupuesto listo para WhatsApp y nombre de archivo PDF.
        val obraVuelta = vuelta.obra(obra)!!
        val texto = obraVuelta.textoPresupuesto(vuelta.tipos, vuelta.precios, hoy)
        assertTrue(texto, texto.contains("TOTAL: $ 136.427"))
        assertTrue(texto, texto.contains("Válido hasta: 30/12/2026"))
        assertEquals("presupuesto-casa-de-perez.pdf", nombreArchivoPresupuestoPdf(obraVuelta))
        val sinLetras = obraVuelta.copy(nombre = "!!!")
        assertEquals("presupuesto-obra.pdf", nombreArchivoPresupuestoPdf(sinLetras))
    }

    @Test
    fun ofrecerPdfSoloAlPasarAPresupuestada() {
        assertTrue(debeOfrecerPdfPresupuesto(EstadoObra.Relevada, EstadoObra.Presupuestada))
        assertTrue(debeOfrecerPdfPresupuesto(EstadoObra.EnCurso, EstadoObra.Presupuestada))
        assertTrue(debeOfrecerPdfPresupuesto(EstadoObra.Terminada, EstadoObra.Presupuestada))
        assertFalse(debeOfrecerPdfPresupuesto(EstadoObra.Presupuestada, EstadoObra.Presupuestada))
        assertFalse(debeOfrecerPdfPresupuesto(EstadoObra.Relevada, EstadoObra.EnCurso))
        assertFalse(debeOfrecerPdfPresupuesto(null, EstadoObra.Presupuestada))
    }

    @Test
    fun porTipoEnAmbienteAvisosSeparadosYJsonConDiasNulo() {
        var (l, obra, c1) = conObra()
        l = l.cambiarCircuito(obra, c1, "Luces", 0, 15, TipoCircuito.Luces, 10)
        l = l.agregarAmbiente(obra, 1.5, 1.5) // Cocina: 0..3
        val cocina = l.ultimoId
        l = l.cambiarAmbiente(obra, cocina, "Cocina", 3.0, 3.0, c1)
        l = l.agregarPunto(obra, luz, 1.0, 1.0)
        l = l.agregarPunto(obra, toma, 2.0, 2.0) // dispara aviso toma-en-luces
        l = l.agregarPunto(obra, toma, 10.0, 10.0) // afuera de Cocina

        val o = l.obra(obra)!!
        assertEquals(mapOf(luz to 1, toma to 1), o.porTipoEnAmbiente(cocina))

        val (act1, ocu1) = o.avisosSeparados(l.tipos)
        assertEquals(1, act1.size)
        assertTrue(ocu1.isEmpty())

        val l2 = l.ignorarAviso(obra, act1.single().clave)
        val (act2, ocu2) = l2.obra(obra)!!.avisosSeparados(l2.tipos)
        assertTrue(act2.isEmpty())
        assertEquals(1, ocu2.size)

        // JSON con `"dias": null` no produce NaN ni falla al cargar.
        val jsonRoto = l.aJson().replace("\"dias\": 1", "\"dias\": null")
        val cargado = libroDesdeJson(jsonRoto)
        assertEquals(1.0, cargado.obra(obra)!!.presupuesto.diasTrabajo, 0.0)
    }

    @Test
    fun almacenRotaRespaldosDeRestauracionYDiarios() {
        val carpeta = Files.createTempDirectory("electro-rotacion").toFile()
        try {
            val almacen = Almacen(carpeta)
            val (l, _, _) = conObra()
            almacen.guardar(l)
            val json = l.aJson()

            // 5 restauraciones seguidas conservan como máximo MAX_RESPALDOS_RESTAURACION (.zip).
            repeat(5) { almacen.restaurar(json) }
            val dirRespaldos = File(carpeta, "respaldos")
            val zips = dirRespaldos.listFiles { f -> f.name.startsWith("antes-de-restaurar-") && f.name.endsWith(".zip") }.orEmpty()
            assertEquals(Almacen.MAX_RESPALDOS_RESTAURACION, zips.size)

            // Simulamos 16 respaldos diarios previos: al guardar hoy, recorta a MAX_RESPALDOS_DIARIOS.
            for (dia in 1..16) {
                File(dirRespaldos, "datos-2026-01-${dia.toString().padStart(2, '0')}.json").writeText(json)
            }
            File(dirRespaldos, "datos-${LocalDate.now()}.json").delete()
            almacen.guardar(l)
            val diarios = dirRespaldos.listFiles { f -> f.name.startsWith("datos-") && f.name.endsWith(".json") }.orEmpty()
            assertEquals(Almacen.MAX_RESPALDOS_DIARIOS, diarios.size)
            assertTrue(File(dirRespaldos, "datos-${LocalDate.now()}.json").exists())
        } finally {
            carpeta.deleteRecursively()
        }
    }

    @Test
    fun cableadoConColoresDistanciaManualDuplicadoYJson() {
        var (l, obra, _) = conObra()
        l = l.agregarAmbiente(obra, 2.0, 1.5, ancho = 4.0, alto = 3.0) // 0..4 x 0..3
        val living = l.ultimoId
        l = l.agregarPunto(obra, toma, 0.5, 1.0)
        val p1 = l.ultimoId
        l = l.agregarPunto(obra, luz, 3.5, 1.0)
        val p2 = l.ultimoId

        val colores = listOf(ColorCable.Negro, ColorCable.Azul, ColorCable.Tierra, ColorCable.Violeta)
        l = l.agregarTramo(obra, p1, p2, colores)
        val tramoId = l.ultimoId
        val o = l.obra(obra)!!
        val tramo = o.tramo(tramoId)!!
        assertEquals(3.0, o.distanciaPlantaDeTramo(tramo)!!, 0.001)
        assertEquals(3.0, o.distanciaDeTramo(tramo)!!, 0.001)
        assertEquals(tramoId, o.tramoEntre(p2, p1)?.id)

        // Distancia manual (ej. sube y baja por techo) pisa la automática de planta.
        l = l.cambiarTramo(obra, tramoId, listOf(ColorCable.Rojo, ColorCable.Blanco, ColorCable.Amarillo), 5.4, "Por cielorraso")
        assertEquals(5.4, l.obra(obra)!!.distanciaDeTramo(l.obra(obra)!!.tramo(tramoId)!!)!!, 0.001)

        // Duplicar ambiente copia también el tramo interno conectado a los nuevos puntos.
        val dup = l.duplicarAmbiente(obra, living)
        assertEquals(2, dup.obra(obra)!!.tramos.size)

        // Persistencia ida y vuelta en JSON v9.
        val vuelta = libroDesdeJson(l.aJson())
        assertEquals(VERSION_DATOS, vuelta.version)
        val tVuelta = vuelta.obra(obra)!!.tramo(tramoId)!!
        assertEquals(listOf(ColorCable.Rojo, ColorCable.Blanco, ColorCable.Amarillo), tVuelta.colores)
        assertEquals(5.4, tVuelta.distanciaManual!!, 0.001)
        assertEquals("Por cielorraso", tVuelta.nota)

        // Borrar un punto elimina automáticamente sus tramos conectados.
        val sinP1 = vuelta.borrarPunto(obra, p1)
        assertTrue(sinP1.obra(obra)!!.tramos.isEmpty())
    }

    @Test
    fun puertasAlturaPisoTechoYCotasDePuntoYJson() {
        var (l, obra, c1) = conObra()
        l = l.agregarAmbiente(obra, 2.0, 1.5, ancho = 4.0, alto = 3.0) // 0..4 x 0..3
        val living = l.ultimoId
        l = l.cambiarAmbiente(obra, living, "Living", 4.0, 3.0, c1, alturaTecho = 2.6, conservarAlturaTecho = false)
        l = l.agregarPuerta(obra, living, LadoPared.Arriba, posicion = 1.5, ancho = 0.8)
        val puertaId = l.ultimoId

        l = l.agregarPunto(obra, toma, 0.6, 0.8)
        val pToma = l.ultimoId
        l = l.cambiarPunto(obra, pToma, toma, null, "TV", alturaPiso = 0.3, conservarAltura = false)
        l = l.agregarPunto(obra, llave, 1.6, 0.8)
        val pLlave = l.ultimoId
        l = l.agregarTramo(obra, pToma, pLlave, listOf(ColorCable.Marron, ColorCable.Azul))

        val o = l.obra(obra)!!
        val cotas = o.cotasDePunto(o.punto(pToma)!!)
        assertEquals(living, cotas.ambiente?.id)
        assertEquals(LadoPared.Izquierda, cotas.paredHorizontal)
        assertEquals(0.6, cotas.distParedHorizontal!!, 0.001)
        assertEquals(LadoPared.Arriba, cotas.paredVertical)
        assertEquals(0.8, cotas.distParedVertical!!, 0.001)
        assertEquals(1.0, cotas.distEsquina!!, 0.001) // hypot(0.6, 0.8) = 1.0
        assertEquals("esquina sup. izq.", cotas.etiquetaEsquina)
        // Puerta va de x=1.5..2.3 en y=0; el extremo más cercano a (0.6, 0.8) es (1.5, 0.0).
        assertEquals(kotlin.math.hypot(0.9, 0.8), cotas.distPuerta!!, 0.001)
        assertEquals(0.3, cotas.alturaPiso!!, 0.001)
        assertEquals(2.6, cotas.alturaTecho!!, 0.001)
        assertEquals(2.3, cotas.distTecho!!, 0.001)
        assertEquals(1, cotas.conexiones.size)
        assertEquals(1.0, cotas.conexiones.single().distanciaMetros, 0.001)

        // Ida y vuelta por JSON v9 conserva puertas y alturas.
        val vuelta = libroDesdeJson(l.aJson())
        val oVuelta = vuelta.obra(obra)!!
        assertEquals(2.6, oVuelta.ambiente(living)!!.alturaTecho!!, 0.001)
        assertEquals(0.3, oVuelta.punto(pToma)!!.alturaPiso!!, 0.001)
        assertEquals(puertaId, oVuelta.puertas.single().id)

        // Duplicar ambiente copia sus puertas; achicar ambiente ajusta la puerta dentro de la pared.
        val dup = vuelta.duplicarAmbiente(obra, living)
        assertEquals(2, dup.obra(obra)!!.puertas.size)
        val chico = vuelta.cambiarAmbiente(obra, living, "Living", 1.8, 3.0, c1)
        assertEquals(1.0, chico.obra(obra)!!.puertas.single().posicion, 0.001)

        // Borrar ambiente borra sus puertas.
        assertTrue(vuelta.borrarAmbiente(obra, living).obra(obra)!!.puertas.isEmpty())
    }

    @Test
    fun segmentoPuertaEnParedChicaCotasEnLoteYJsonDescartaHuerfanos() {
        // Un ambiente degenerado (< 0,3 m) no debe lanzar IllegalArgumentException en segmentoEn.
        val ambChico = Ambiente(99, "Nicho", 0.0, 0.0, 0.2, 0.2)
        val puerta = Puerta(100, 99, LadoPared.Arriba, 0.0, 0.8)
        val seg = puerta.segmentoEn(ambChico)
        assertEquals(0.0, seg.x1, 0.001)
        assertEquals(0.2, seg.x2, 0.001)

        // cotasDeTodosLosPuntos coincide exactamente con cotasDePunto para cada punto.
        var (l, obra, c1) = conObra()
        l = l.agregarAmbiente(obra, 2.0, 1.5, ancho = 4.0, alto = 3.0)
        val amb = l.ultimoId
        l = l.cambiarAmbiente(obra, amb, "Living", 4.0, 3.0, c1, alturaTecho = 2.6, conservarAlturaTecho = false)
        l = l.agregarPuerta(obra, amb, LadoPared.Abajo, 1.0, 0.8)
        l = l.agregarPunto(obra, toma, 0.5, 0.5)
        val p1 = l.ultimoId
        l = l.agregarPunto(obra, luz, 2.5, 1.5)
        val p2 = l.ultimoId
        l = l.agregarTramo(obra, p1, p2, listOf(ColorCable.Azul, ColorCable.Negro))
        val o = l.obra(obra)!!
        val lote = o.cotasDeTodosLosPuntos()
        assertEquals(2, lote.size)
        for ((p, cotas) in lote) {
            assertEquals(o.cotasDePunto(p), cotas)
        }

        // JSON con puerta de ambiente inexistente y tramo con punto inexistente o lazo se limpian al leer.
        val jsonConHuerfanos = """
            {
              "version": $VERSION_DATOS,
              "ultimoId": 50,
              "tipos": [{"id": 2, "nombre": "Luz", "letra": "L", "color": 0, "cuenta": true, "materiales": []}],
              "obras": [
                {
                  "id": 10,
                  "nombre": "Casa",
                  "direccion": "",
                  "creada": "2026-12-15",
                  "estado": "relevada",
                  "cliente": "",
                  "telefono": "",
                  "ambientes": [{"id": 11, "nombre": "A", "x": 0, "y": 0, "ancho": 3, "alto": 3, "circuito": null}],
                  "disyuntores": [],
                  "circuitos": [],
                  "puntos": [{"id": 12, "tipo": 2, "x": 1, "y": 1, "circuito": null, "nota": "", "fotos": []}],
                  "fondo": null,
                  "avisosIgnorados": [],
                  "presupuesto": {"dias": 1, "ajuste": 0, "validoHasta": null},
                  "puertas": [
                    {"id": 20, "ambiente": 11, "lado": "arriba", "posicion": 1, "ancho": 0.8},
                    {"id": 21, "ambiente": 999, "lado": "arriba", "posicion": 0, "ancho": 0.8}
                  ],
                  "tramos": [
                    {"id": 30, "desde": 12, "hasta": 12, "colores": ["azul"], "distancia": null, "nota": ""},
                    {"id": 31, "desde": 12, "hasta": 999, "colores": ["negro"], "distancia": null, "nota": ""}
                  ]
                }
              ]
            }
        """.trimIndent()
        val limpia = libroDesdeJson(jsonConHuerfanos).obras.single()
        assertEquals(listOf(20L), limpia.puertas.map { it.id })
        assertTrue(limpia.tramos.isEmpty())
    }

    @Test
    fun quiebresDeCableadoEnLEngancheDistanciaYPersistenciaJson() {
        var (l, obra, _) = conObra()
        // Habitación de 4 × 3 m en (0..4, 0..3).
        l = l.agregarAmbiente(obra, 2.0, 1.5, ancho = 4.0, alto = 3.0)
        val living = l.ultimoId
        l = l.agregarPunto(obra, toma, 0.0, 0.0)
        val p1 = l.ultimoId
        l = l.agregarPunto(obra, toma, 4.0, 3.0)
        val p2 = l.ultimoId
        l = l.agregarTramo(obra, p1, p2, listOf(ColorCable.Azul, ColorCable.Marron, ColorCable.Tierra))
        val tramoId = l.ultimoId

        // Recto en diagonal mide 5 m.
        val oRecto = l.obra(obra)!!
        assertEquals(5.0, oRecto.distanciaDeTramo(oRecto.tramo(tramoId)!!)!!, 0.001)

        // Atajo «En L» bordeando paredes (0,0) -> (4,0) -> (4,3) mide 4 + 3 = 7 m.
        val enL = oRecto.quiebresEnL(oRecto.tramo(tramoId)!!, horizontalPrimero = true)
        assertEquals(listOf(Vertice(4.0, 0.0)), enL)
        l = l.cambiarQuiebresTramo(obra, tramoId, enL)
        val oEnL = l.obra(obra)!!
        val tramoEnL = oEnL.tramo(tramoId)!!
        assertEquals(7.0, oEnL.distanciaDeTramo(tramoEnL)!!, 0.001)
        // Las cotas del punto también reflejan la distancia real de la polilínea (7 m, no 5 m).
        assertEquals(7.0, oEnL.cotasDePunto(oEnL.punto(p1)!!).conexiones.single().distanciaMetros, 0.001)
        // El punto medio real de (0,0) -> (4,0) -> (4,3) está a 3,5 m sobre el primer tramo: (3.5, 0.0).
        val medio = puntoMedioPolilinea(oEnL.recorridoDeTramo(tramoEnL)!!)
        assertEquals(3.5, medio.x, 0.001)
        assertEquals(0.0, medio.y, 0.001)

        // Agregar quiebre inserta en el segmento más largo (0,0 -> 4,0) en (2,0).
        val conMas = oEnL.agregarQuiebreEnMedio(tramoEnL)
        assertEquals(listOf(Vertice(2.0, 0.0), Vertice(4.0, 0.0)), conMas)

        // Enganche magnético de quiebre pega a la pared x=4 y a la alineación y=0 del vecino.
        val eng = oEnL.engancharQuiebre(3.92, 0.06, listOf(Vertice(0.0, 0.0), Vertice(4.0, 3.0)), tolerancia = 0.15)
        assertEquals(4.0, eng.x, 0.001)
        assertEquals(0.0, eng.y, 0.001)
        assertEquals(4.0, eng.guiaX!!, 0.001)
        assertEquals(0.0, eng.guiaY!!, 0.001)

        // Mover el ambiente desplaza también los quiebres de los tramos internos (+2 m en X, +1 m en Y).
        val movido = l.moverAmbiente(obra, living, 2.0, 1.0, 4.0, 3.0)
        assertEquals(listOf(Vertice(6.0, 1.0)), movido.obra(obra)!!.tramo(tramoId)!!.quiebres)

        // Duplicar el ambiente desplaza también los quiebres del tramo copiado.
        val duplicado = l.duplicarAmbiente(obra, living)
        assertEquals(2, duplicado.obra(obra)!!.tramos.size)
        assertEquals(listOf(Vertice(8.5, 0.0)), duplicado.obra(obra)!!.tramos.last().quiebres)

        // Persistencia ida y vuelta en JSON v10 conserva los quiebres.
        val vuelta = libroDesdeJson(l.aJson())
        assertEquals(VERSION_DATOS, vuelta.version)
        assertEquals(listOf(Vertice(4.0, 0.0)), vuelta.obra(obra)!!.tramo(tramoId)!!.quiebres)

        // Retrocompatibilidad con JSON v9 (sin campo «quiebres») carga vacío sin errores.
        val jsonV9SinQuiebres = l.aJson()
            .replace("\"version\": $VERSION_DATOS", "\"version\": 9")
            .replace(Regex(",\\s*\"quiebres\":\\s*\\[[^\\]]*\\]"), "")
        val desdeV9 = libroDesdeJson(jsonV9SinQuiebres)
        assertTrue(desdeV9.obra(obra)!!.tramo(tramoId)!!.quiebres.isEmpty())
    }

    @Test
    fun siguienteNombrePuntoYAgregarPuntoConNota() {
        var (l, obra, _) = conObra()
        val tipoLuz = l.tipo(luz)!!
        val tipoToma = l.tipo(toma)!!

        assertEquals("Luz 1", l.obra(obra)!!.siguienteNombrePunto(tipoLuz))
        l = l.agregarPunto(obra, luz, 1.0, 1.0, nota = "  luz 1 ")
        assertEquals("luz 1", l.obra(obra)!!.punto(l.ultimoId)!!.nota)
        // Sin distinguir mayúsculas ni tildes, salta al siguiente libre.
        assertEquals("Luz 2", l.obra(obra)!!.siguienteNombrePunto(tipoLuz))
        l = l.agregarPunto(obra, luz, 2.0, 1.0, nota = "Luz 3")
        assertEquals("Luz 2", l.obra(obra)!!.siguienteNombrePunto(tipoLuz))
        l = l.agregarPunto(obra, luz, 3.0, 1.0, nota = "Luz 2")
        assertEquals("Luz 4", l.obra(obra)!!.siguienteNombrePunto(tipoLuz))
        // Otro tipo mantiene su propia numeración.
        assertEquals("Toma 1", l.obra(obra)!!.siguienteNombrePunto(tipoToma))
    }

    @Test
    fun parseoDeVersionYReleaseDeGitHub() {
        assertEquals(VersionApp(1, 4, 0, 25), parsearVersion("v1.4.0-build.25"))
        assertEquals(VersionApp(1, 3, 0, 1), parsearVersion("1.3.0-build.1"))
        assertEquals(VersionApp(2, 0, 0, 0), parsearVersion("v2.0"))
        assertNull(parsearVersion("beta"))

        assertTrue(esVersionMasNueva("1.3.0-build.24", 24, "v1.4.0-build.25"))
        assertTrue(esVersionMasNueva("1.4.0-build.25", 25, "v1.4.0-build.26"))
        assertFalse(esVersionMasNueva("1.4.0-build.25", 25, "v1.4.0-build.25"))
        assertFalse(esVersionMasNueva("1.4.0-build.1", 1, "v1.3.0-build.24"))

        val jsonValido = """
            {
              "tag_name": "v1.4.0-build.30",
              "draft": false,
              "prerelease": false,
              "body": "Mejoras de obra",
              "assets": [
                {"name": "notas.txt", "size": 120, "browser_download_url": "https://github.com/Neflim/electro-defra/releases/download/v1.4.0-build.30/notas.txt"},
                {"name": "electro-defra.apk", "size": 1350000, "browser_download_url": "https://github.com/Neflim/electro-defra/releases/download/v1.4.0-build.30/electro-defra.apk"}
              ]
            }
        """.trimIndent()
        val info = parsearReleaseGitHub(jsonValido)!!
        assertEquals("v1.4.0-build.30", info.tag)
        assertEquals("1.4.0", info.versionVisible)
        assertEquals(1350000L, info.tamanoBytes)
        assertTrue(info.urlApk.endsWith("electro-defra.apk"))

        // Rechaza borradores, prereleases y URLs fuera del repositorio oficial.
        assertNull(parsearReleaseGitHub(jsonValido.replace("\"draft\": false", "\"draft\": true")))
        assertNull(parsearReleaseGitHub(jsonValido.replace("\"prerelease\": false", "\"prerelease\": true")))
        assertNull(parsearReleaseGitHub(jsonValido.replace("https://github.com/Neflim/electro-defra/", "https://otro.ejemplo/")))
        assertNull(parsearReleaseGitHub("{invalido"))
    }
}
