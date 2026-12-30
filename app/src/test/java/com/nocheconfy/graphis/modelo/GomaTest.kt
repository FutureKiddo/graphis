package com.nocheconfy.graphis.modelo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GomaTest {
    private fun linea(x0: Float, y0: Float, x1: Float, y1: Float, grosor: Float = 2f) =
        Trazo(Herramienta.PLUMA, 0, grosor, Aparato.LAPIZ, listOf(Punto(x0, y0), Punto(x1, y1)))

    @Test
    fun cruzarUnaLineaLaToca() {
        val t = linea(0f, 50f, 100f, 50f)
        assertTrue(Goma.toca(t, Punto(50f, 0f), Punto(50f, 100f), 1f))
    }

    @Test
    fun pasarCercaSegunElRadio() {
        val t = linea(0f, 50f, 100f, 50f, grosor = 2f)
        // a 10 de la línea: con radio 5 no llega, con radio 10 sí
        assertFalse(Goma.toca(t, Punto(0f, 60f), Punto(100f, 60f), 5f))
        assertTrue(Goma.toca(t, Punto(0f, 60f), Punto(100f, 60f), 10f))
    }

    @Test
    fun unPunto() {
        val t = Trazo(Herramienta.PLUMA, 0, 4f, Aparato.LAPIZ, listOf(Punto(10f, 10f)))
        assertTrue(Goma.toca(t, Punto(12f, 10f), Punto(12f, 10f), 1f))
        assertFalse(Goma.toca(t, Punto(30f, 10f), Punto(30f, 10f), 1f))
    }

    @Test
    fun soloLosTocados() {
        val a = linea(0f, 0f, 100f, 0f)
        val b = linea(0f, 500f, 100f, 500f)
        assertEquals(listOf(a), Goma.tocados(listOf(a, b), Punto(50f, -10f), Punto(50f, 10f), 2f))
    }

    @Test
    fun distancias() {
        assertEquals(5f, Goma.distanciaPuntoSegmento(5f, 5f, 0f, 0f, 10f, 0f), 1e-5f)
        assertEquals(5f, Goma.distanciaPuntoSegmento(-3f, 4f, 0f, 0f, 10f, 0f), 1e-5f)
        assertEquals(0f, Goma.distanciaSegmentos(0f, 0f, 10f, 10f, 0f, 10f, 10f, 0f), 1e-5f)
        assertEquals(3f, Goma.distanciaSegmentos(0f, 0f, 10f, 0f, 0f, 3f, 10f, 3f), 1e-5f)
    }
}
