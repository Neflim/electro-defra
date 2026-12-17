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

    @Test
    fun desplazarPolilineaMantieneParaleloEnNoventaGradosYResguardaCasosBorde() {
        // Giro de 90°: (0,0) -> (100,0) -> (100,100) desplazado +10 px queda en (0,10) -> (90,10) -> (90,100).
        val (ox, oy) = desplazarPolilineaPantalla(
            floatArrayOf(0f, 100f, 100f),
            floatArrayOf(0f, 0f, 100f),
            10f,
        )
        assertEquals(3, ox.size)
        assertEquals(0f, ox[0], 0.01f)
        assertEquals(10f, oy[0], 0.01f)
        assertEquals(90f, ox[1], 0.01f)
        assertEquals(10f, oy[1], 0.01f)
        assertEquals(90f, ox[2], 0.01f)
        assertEquals(100f, oy[2], 0.01f)

        // Filtra vértices repetidos pegados sin producir NaN.
        val (rx, ry) = desplazarPolilineaPantalla(
            floatArrayOf(0f, 0f, 100f),
            floatArrayOf(0f, 0.1f, 0f),
            6f,
        )
        assertEquals(2, rx.size)
        assertEquals(0f, rx[0], 0.01f)
        assertEquals(6f, ry[0], 0.01f)
        assertEquals(100f, rx[1], 0.01f)
        assertEquals(6f, ry[1], 0.01f)

        // Doblez extremo de 180° (ida y vuelta) no genera NaN ni picos infinitos.
        val (hx, hy) = desplazarPolilineaPantalla(
            floatArrayOf(0f, 100f, 0f),
            floatArrayOf(0f, 0f, 0f),
            5f,
        )
        assertEquals(3, hx.size)
        assertTrue(hx.all { it.isFinite() } && hy.all { it.isFinite() })
    }
}
