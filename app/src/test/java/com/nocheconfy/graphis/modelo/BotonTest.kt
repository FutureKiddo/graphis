package com.nocheconfy.graphis.modelo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BotonTest {
    @Test
    fun sinBotonManda_laHerramienta() {
        assertEquals(UsoLapiz.DIBUJA, usoDelLapiz(Herramienta.ROTULADOR, botonPulsado = false, AccionBoton.BORRAR))
        assertEquals(UsoLapiz.BORRA, usoDelLapiz(Herramienta.BORRADOR, botonPulsado = false, AccionBoton.MOVER))
    }

    @Test
    fun conBoton_mandaElAjuste() {
        assertEquals(UsoLapiz.BORRA, usoDelLapiz(Herramienta.PINCEL, botonPulsado = true, AccionBoton.BORRAR))
        assertEquals(UsoLapiz.MUEVE, usoDelLapiz(Herramienta.PINCEL, botonPulsado = true, AccionBoton.MOVER))
        assertEquals(UsoLapiz.MUEVE, usoDelLapiz(Herramienta.BORRADOR, botonPulsado = true, AccionBoton.MOVER))
    }

    @Test
    fun conBotonYNada_dibujaComoSiempre() {
        assertEquals(UsoLapiz.DIBUJA, usoDelLapiz(Herramienta.LAPIZ, botonPulsado = true, AccionBoton.NADA))
        assertEquals(UsoLapiz.BORRA, usoDelLapiz(Herramienta.BORRADOR, botonPulsado = true, AccionBoton.NADA))
    }

    @Test
    fun elAjusteGuardadoSeLeeYUnoRaroEsBorrar() {
        AccionBoton.entries.forEach { assertEquals(it, AccionBoton.de(it.id)) }
        assertEquals(AccionBoton.BORRAR, AccionBoton.de(99))
    }
}

class MuestraTest {
    @Test
    fun lasOndasCabenEnSuCajaYElTiempoNoVuelveAtras() {
        val p = Muestra.ondas()
        assertTrue(p.size > 200)
        p.forEach {
            assertTrue("x=${it.x}", it.x in 0f..336.5f)
            assertTrue("y=${it.y}", it.y in 0f..56f)
        }
        p.zipWithNext().forEach { (a, b) -> assertTrue(b.t >= a.t) }
    }

    @Test
    fun laPresionEmpiezaSuaveYAprietaEnElMedio() {
        val p = Muestra.ondas()
        assertTrue(p.first().presion < 0.2f)
        assertTrue(p[p.size / 2].presion > 0.95f)
        assertTrue(Muestra.ondas(presion = false).all { it.presion.isNaN() })
    }
}

class GrosorTest {
    @Test
    fun losExtremosDelDeslizadorSonElMinimoYElMaximo() {
        for (h in Herramienta.entries) {
            assertEquals(h.minimo, h.grosorEn(0f), 1e-4f)
            assertEquals(h.maximo, h.grosorEn(1f), 1e-3f)
            assertEquals(1, h.numero(h.minimo))
            assertEquals(100, h.numero(h.maximo))
        }
    }

    @Test
    fun irYVolverDaLaMismaPosicion() {
        for (h in Herramienta.entries) {
            for (p in listOf(0f, 0.1f, 0.33f, 0.5f, 0.77f, 1f)) {
                assertEquals(p, h.posicionDe(h.grosorEn(p)), 1e-4f)
            }
        }
    }

    @Test
    fun finoMedioYGruesoCabenEnElDeslizadorYVanEnOrden() {
        for (h in Herramienta.entries) {
            val p = (0..2).map { h.posicionDe(h.grosor(it)) }
            assertTrue("$h", p[0] > 0f && p[2] < 1f)
            assertTrue("$h", p[0] < p[1] && p[1] < p[2])
        }
    }

    @Test
    fun fueraDelDeslizadorSeQuedaEnElBorde() {
        val h = Herramienta.PLUMA
        assertEquals(0f, h.posicionDe(0.01f), 0f)
        assertEquals(1f, h.posicionDe(999f), 0f)
        assertEquals(h.maximo, h.grosorEn(3f), 1e-3f)
    }
}
