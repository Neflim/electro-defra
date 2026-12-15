package io.github.neflim.electrodefra.ui

import io.github.neflim.electrodefra.nucleo.CANTIDAD_COLORES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TemaTest {
    @Test
    fun modoTemaDesdeCodigo() {
        assertEquals(ModoTema.Sistema, ModoTema.desdeCodigo(null))
        assertEquals(ModoTema.Sistema, ModoTema.desdeCodigo(""))
        assertEquals(ModoTema.Sistema, ModoTema.desdeCodigo("desconocido"))
        assertEquals(ModoTema.Oscuro, ModoTema.desdeCodigo("oscuro"))
        assertEquals(ModoTema.Claro, ModoTema.desdeCodigo("claro"))
        assertEquals(ModoTema.Sistema, ModoTema.desdeCodigo("sistema"))
    }

    @Test
    fun paletaMantieneOchoColoresYColorDeTrazoOscureceEnClaro() {
        assertEquals(CANTIDAD_COLORES, Paleta.size)
        for (i in 0 until CANTIDAD_COLORES) {
            val oscuro = colorDeTrazo(i, oscuro = true)
            val claro = colorDeTrazo(i, oscuro = false)
            assertEquals(color(i), oscuro)
            assertTrue(claro.red <= oscuro.red)
            assertTrue(claro.green <= oscuro.green)
            assertTrue(claro.blue <= oscuro.blue)
        }
    }
}
