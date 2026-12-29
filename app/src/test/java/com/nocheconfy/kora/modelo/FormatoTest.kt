package com.nocheconfy.kora.modelo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class FormatoTest {
    private fun ida(t: List<Trazo>): List<Trazo> {
        val b = ByteArrayOutputStream()
        Formato.escribe(t, b)
        return Formato.lee(ByteArrayInputStream(b.toByteArray()))
    }

    @Test
    fun vaYVuelveConTodo() {
        val t = listOf(
            Trazo(Herramienta.PINCEL, 0xFF2F5BD3.toInt(), 10f, Aparato.LAPIZ, listOf(
                Punto(1.5f, 2.5f, 0, 0.4f, 0.3f, 1.2f),
                Punto(10f, 20f, 16, 0.9f, 0.2f, 1.1f),
            )),
            Trazo(Herramienta.SUBRAYADOR, 0xFFE0A93B.toInt(), 24f, Aparato.DEDO, listOf(Punto(5f, 5f, 0))),
        )
        val v = ida(t)
        assertEquals(2, v.size)
        assertEquals(Herramienta.PINCEL, v[0].herramienta)
        assertEquals(Aparato.LAPIZ, v[0].aparato)
        assertEquals(0xFF2F5BD3.toInt(), v[0].color)
        assertEquals(10f, v[0].grosor)
        assertEquals(t[0].puntos, v[0].puntos)
        // lo que el dedo no da sigue sin estar
        assertTrue(v[1].puntos[0].presion.isNaN())
        assertEquals(Herramienta.SUBRAYADOR, v[1].herramienta)
    }

    @Test
    fun paginaVacia() {
        assertEquals(0, ida(emptyList()).size)
    }

    @Test(expected = Exception::class)
    fun noLeeBasura() {
        Formato.lee(ByteArrayInputStream("esto no es una página".toByteArray()))
    }
}
