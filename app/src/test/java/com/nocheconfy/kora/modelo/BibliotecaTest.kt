package com.nocheconfy.kora.modelo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BibliotecaTest {
    @get:Rule val carpeta = TemporaryFolder()

    private fun nota(id: String, papelera: Long? = null, paginas: Int = 1) =
        Nota(id = id, titulo = "Nota $id", creada = 1000, cambiada = 2000, papelera = papelera, paginas = paginas)

    @Test
    fun guardaYCarga() {
        val b = Biblioteca(carpeta.root)
        val c = Carpeta("f1", "Física", 0xFF8FB4FF.toInt())
        val n = nota("a1").copy(carpeta = "f1", favorita = true, horizontal = false, fondo = Fondo.CUADROS)
        b.guarda(Estanteria(listOf(n), listOf(c)))
        val e = Biblioteca(carpeta.root).carga(ahora = 5000)
        assertEquals(listOf(n), e.notas)
        assertEquals(listOf(c), e.carpetas)
    }

    @Test
    fun sinArchivoEstaVacia() {
        assertTrue(Biblioteca(carpeta.root).carga().notas.isEmpty())
    }

    @Test
    fun laPapeleraSeVaciaALos30Dias() {
        val b = Biblioteca(carpeta.root)
        val ahora = 100L * 86_400_000L
        val vieja = nota("v1", papelera = ahora - Biblioteca.PAPELERA_MS - 1)
        val reciente = nota("r1", papelera = ahora - 1000)
        b.guarda(Estanteria(listOf(vieja, reciente)))
        b.guardaPagina("v1", 0, emptyList())
        val e = b.carga(ahora)
        assertEquals(listOf("r1"), e.notas.map { it.id })
        assertFalse(b.carpetaDe("v1").exists())
        // y queda guardado así
        assertEquals(listOf("r1"), Biblioteca(carpeta.root).carga(ahora).notas.map { it.id })
    }

    @Test
    fun paginasYQuitarUna() {
        val b = Biblioteca(carpeta.root)
        val t = { x: Float -> listOf(Trazo(Herramienta.PLUMA, 0, 4f, Aparato.LAPIZ, listOf(Punto(x, x)))) }
        b.guardaPagina("n1", 0, t(0f))
        b.guardaPagina("n1", 1, t(1f))
        b.guardaPagina("n1", 2, t(2f))
        b.quitaPagina("n1", 1, 3)
        assertEquals(1, b.leePagina("n1", 0).size)
        assertEquals(2f, b.leePagina("n1", 1)[0].puntos[0].x)
        assertTrue(b.leePagina("n1", 2).isEmpty())
    }

    @Test
    fun unIdRaroNoSaleDeSuCarpeta() {
        val b = Biblioteca(carpeta.root)
        val f = b.carpetaDe("../../fuera")
        assertEquals(carpeta.root.resolve("notas").canonicalPath, f.parentFile!!.canonicalPath)
        assertEquals("fuera", f.name)
    }

    @Test
    fun campoQueFaltaTomaSuValor() {
        carpeta.root.resolve("biblioteca.json").writeText("""{"notas":[{"id":"x"}]}""")
        val n = Biblioteca(carpeta.root).carga(ahora = 7).notas.single()
        assertEquals("Sin título", n.titulo)
        assertNull(n.carpeta)
        assertEquals(1, n.paginas)
        assertEquals(Fondo.LISO, n.fondo)
        assertEquals(7L, n.creada)
    }
}
