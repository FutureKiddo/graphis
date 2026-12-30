package com.nocheconfy.graphis.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class CuandoTest {
    private fun dia(a: Int, m: Int, d: Int, h: Int = 12, min: Int = 0) =
        Calendar.getInstance().apply { set(a, m, d, h, min, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis

    @Test
    fun textos() {
        val ahora = dia(2026, Calendar.DECEMBER, 29, 18, 0)
        assertEquals("hace un momento", Graphis.cuando(ahora - 20_000, ahora))
        assertEquals("hace 5 min", Graphis.cuando(ahora - 5 * 60_000, ahora))
        assertEquals("hace 3 h", Graphis.cuando(dia(2026, Calendar.DECEMBER, 29, 15, 0), ahora))
        assertEquals("ayer", Graphis.cuando(dia(2026, Calendar.DECEMBER, 28, 9, 0), ahora))
        assertEquals("12 dic", Graphis.cuando(dia(2026, Calendar.DECEMBER, 12), ahora))
        assertEquals("3 mar 2025", Graphis.cuando(dia(2025, Calendar.MARCH, 3), ahora))
    }

    @Test
    fun tituloDeHoy() {
        val c = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 29) }
        assertEquals("Nota del 29 dic", Graphis.tituloDeHoy(c))
    }
}
