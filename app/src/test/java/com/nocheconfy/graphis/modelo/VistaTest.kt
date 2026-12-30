package com.nocheconfy.graphis.modelo

import org.junit.Assert.assertEquals
import org.junit.Test

class VistaTest {
    @Test
    fun ajustadaCabeYCentra() {
        val v = Vista.ajustada(1200f, 800f, 1600f, 1131f, margen = 0f)
        assertEquals(100, v.porcentaje)
        // manda el alto: 800 / 1131
        val e = 800f / 1131f
        assertEquals(e, v.escala, 1e-4f)
        assertEquals((1200f - 1600f * e) / 2f, v.dx, 1e-3f)
        assertEquals(0f, v.dy, 1e-3f)
    }

    @Test
    fun elZoomNoMueveElPuntoDelFoco() {
        val v = Vista.ajustada(1200f, 800f, 1600f, 1131f)
        val px = v.aPaginaX(300f); val py = v.aPaginaY(500f)
        val z = v.zoom(3f, 300f, 500f)
        assertEquals(300f, z.aPantallaX(px), 1e-2f)
        assertEquals(500f, z.aPantallaY(py), 1e-2f)
        assertEquals(300, z.porcentaje)
    }

    @Test
    fun zoomConLimites() {
        val v = Vista.ajustada(1200f, 800f, 1600f, 1131f)
        assertEquals(3200, v.zoom(1000f, 0f, 0f).porcentaje)
        assertEquals(25, v.zoom(0.001f, 0f, 0f).porcentaje)
    }

    @Test
    fun sujetaNoDejaPerderLaPagina() {
        val v = Vista.ajustada(1200f, 800f, 1600f, 1131f).zoom(4f, 600f, 400f)
        val lejos = v.mueve(100_000f, -100_000f).sujeta(1200f, 800f, 1600f, 1131f, margen = 96f)
        assertEquals(96f, lejos.dx, 1e-3f)
        val alto = 1131f * lejos.escala
        assertEquals(800f - alto - 96f, lejos.dy, 1e-2f)
    }

    @Test
    fun ida_y_vuelta() {
        val v = Vista(2f, 10f, 20f, 1f)
        assertEquals(7f, v.aPaginaX(v.aPantallaX(7f)), 1e-5f)
        assertEquals(9f, v.aPaginaY(v.aPantallaY(9f)), 1e-5f)
    }
}
