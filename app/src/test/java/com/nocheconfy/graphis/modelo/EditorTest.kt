package com.nocheconfy.graphis.modelo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorTest {
    private fun t(x: Float) = Trazo(Herramienta.PLUMA, 0, 4f, Aparato.LAPIZ, listOf(Punto(x, x)))

    @Test
    fun deshacerYRehacerPoner() {
        val e = Editor(mutableListOf())
        val a = t(1f); val b = t(2f)
        e.pon(listOf(a)); e.pon(listOf(b))
        assertTrue(e.deshaz())
        assertEquals(listOf(a), e.trazos)
        assertTrue(e.rehaz())
        assertEquals(listOf(a, b), e.trazos)
        assertFalse(e.rehaz())
    }

    @Test
    fun quitarVuelveASuSitio() {
        val a = t(1f); val b = t(2f); val c = t(3f)
        val e = Editor(mutableListOf(a, b, c))
        assertEquals(2, e.quita(listOf(a, c)))
        assertEquals(listOf(b), e.trazos)
        e.deshaz()
        assertEquals(listOf(a, b, c), e.trazos)
        e.rehaz()
        assertEquals(listOf(b), e.trazos)
    }

    @Test
    fun dosTrazosIgualesSonDos() {
        val a = t(1f); val gemelo = t(1f)
        val e = Editor(mutableListOf(a, gemelo))
        e.quita(listOf(gemelo))
        assertEquals(1, e.trazos.size)
        assertSame(a, e.trazos[0])
    }

    @Test
    fun algoNuevoBorraLoDeshecho() {
        val e = Editor(mutableListOf())
        e.pon(listOf(t(1f)))
        e.deshaz()
        assertTrue(e.puedeRehacer)
        e.pon(listOf(t(2f)))
        assertFalse(e.puedeRehacer)
    }

    @Test
    fun vaciarSeDeshace() {
        val e = Editor(mutableListOf(t(1f), t(2f)))
        assertEquals(2, e.vacia())
        assertTrue(e.trazos.isEmpty())
        e.deshaz()
        assertEquals(2, e.trazos.size)
    }

    @Test
    fun historialConTope() {
        val e = Editor(mutableListOf(), maximo = 3)
        repeat(5) { e.pon(listOf(t(it.toFloat()))) }
        var n = 0
        while (e.deshaz()) n++
        assertEquals(3, n)
        assertEquals(2, e.trazos.size)
    }
}
