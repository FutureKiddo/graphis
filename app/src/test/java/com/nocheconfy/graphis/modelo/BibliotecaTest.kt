package com.nocheconfy.graphis.modelo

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

    @Test
    fun elTipoDelCuadernoSeGuardaYSinElEsPersonal() {
        val b = Biblioteca(carpeta.root)
        val mates = Carpeta("m1", "Matemáticas", 1, TipoCuaderno.ASIGNATURA)
        val ideas = Carpeta("i1", "Ideas", 2, TipoCuaderno.PERSONAL)
        b.guarda(Estanteria(emptyList(), listOf(mates, ideas)))
        assertEquals(listOf(mates, ideas), Biblioteca(carpeta.root).carga().carpetas)
        // las carpetas de antes no tenían tipo
        carpeta.root.resolve("biblioteca.json").writeText("""{"notas":[],"carpetas":[{"id":"v","nombre":"Vieja","color":3}]}""")
        assertEquals(TipoCuaderno.PERSONAL, Biblioteca(carpeta.root).carga().carpetas.single().tipo)
        assertEquals(TipoCuaderno.PERSONAL, TipoCuaderno.de("otra cosa"))
    }

    @Test
    fun variasALaVez() {
        val mates = Carpeta("m1", "Matemáticas", 1, TipoCuaderno.ASIGNATURA)
        val ideas = Carpeta("i1", "Ideas", 2)
        val e = Estanteria(listOf(nota("a"), nota("b"), nota("c", papelera = 50)), listOf(mates, ideas))

        val movidas = e.mueve(setOf("a", "b"), "m1")
        assertEquals(listOf("m1", "m1", null), movidas.notas.map { it.carpeta })
        assertEquals(listOf(null, "m1", null), movidas.mueve(setOf("a"), null).notas.map { it.carpeta })
        // a un cuaderno que no existe no se mueve nada
        assertEquals(movidas, movidas.mueve(setOf("a"), "no-existe"))

        assertEquals(listOf(true, false, true), e.marcaFavoritas(setOf("a", "c"), true).notas.map { it.favorita })

        // la que ya estaba en la papelera guarda su fecha (sus 30 días no vuelven a empezar)
        val tiradas = e.aPapelera(setOf("a", "c"), 900)
        assertEquals(listOf(900L, null, 50L), tiradas.notas.map { it.papelera })
        assertEquals(listOf(null, null, null), tiradas.restaura(setOf("a", "c")).notas.map { it.papelera })

        assertEquals(listOf("b"), e.sin(setOf("a", "c", "zz")).notas.map { it.id })
        assertEquals(listOf(mates), e.cuadernos(TipoCuaderno.ASIGNATURA))
        assertEquals(listOf(ideas), e.cuadernos(TipoCuaderno.PERSONAL))
    }
}
