package com.nocheconfy.kora.modelo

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
