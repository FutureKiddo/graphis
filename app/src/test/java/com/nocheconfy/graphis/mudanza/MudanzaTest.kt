package com.nocheconfy.graphis.mudanza

import com.nocheconfy.graphis.modelo.Biblioteca
import com.nocheconfy.graphis.modelo.Carpeta
import com.nocheconfy.graphis.modelo.Estanteria
import com.nocheconfy.graphis.modelo.Nota
import com.nocheconfy.graphis.modelo.TipoCuaderno
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class MudanzaTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun nota(id: String, carpeta: String? = null) = Nota(id = id, titulo = "Nota $id", carpeta = carpeta, creada = 1L, cambiada = 2L)

    /** Una biblioteca con estas notas, cada una con su página (con el nombre de antes si [antes]). */
    private fun biblioteca(raiz: File, notas: List<Nota>, carpetas: List<Carpeta> = emptyList(), antes: Boolean = false) {
        Biblioteca(raiz).guarda(Estanteria(notas, carpetas))
        notas.forEach { n ->
            val d = File(raiz, "notas/${n.id}").apply { mkdirs() }
            File(d, if (antes) "pagina-0.kora" else "pagina-0.graphis").writeText("trazos de ${n.id}")
            File(d, "miniatura.png").writeText("png")
        }
    }

    @Test fun lasRutasMalasNoPasan() {
        assertEquals("notas/abc/pagina-0.graphis", Mudanza.rutaSegura("notas/abc/pagina-0.graphis"))
        assertEquals("biblioteca.json", Mudanza.rutaSegura("biblioteca.json"))
        for (mala in listOf("", "/data/x", "../fuera", "notas/../../x", "notas//x", "a\\b", "c:x", "./x", "notas/."))
            assertNull(mala, Mudanza.rutaSegura(mala))
    }

    @Test fun dentroNoDejaSalir() {
        val raiz = tmp.newFolder("raiz")
        assertTrue(Mudanza.dentro(raiz, File(raiz, "notas/a/b")))
        assertFalse(Mudanza.dentro(raiz, File(raiz, "../otra")))
        assertFalse(Mudanza.dentro(raiz, File(raiz.parentFile, "raiz-falsa/x")))
    }

    @Test fun lasPaginasDeAntesCambianDeNombre() {
        assertEquals("pagina-3.graphis", Mudanza.nombreNuevo("pagina-3.kora"))
        assertEquals("pagina-12.graphis.roto", Mudanza.nombreNuevo("pagina-12.kora.roto"))
        assertEquals("miniatura.png", Mudanza.nombreNuevo("miniatura.png"))
        assertEquals("biblioteca.json", Mudanza.nombreNuevo("biblioteca.json"))
    }

    @Test fun laCarpetaDeAntesPasaALaDeAhora() {
        val base = tmp.newFolder("files")
        biblioteca(File(base, "kora"), listOf(nota("a1"), nota("b2")), antes = true)
        assertTrue(Mudanza.pasaCarpeta(base))
        assertFalse(File(base, "kora").exists())
        assertTrue(File(base, "graphis/notas/a1/pagina-0.graphis").isFile)
        assertEquals(2, Biblioteca(File(base, "graphis")).carga().notas.size)
        // la segunda vez no hace nada
        assertFalse(Mudanza.pasaCarpeta(base))
    }

    @Test fun siYaHayCarpetaNuevaNoSeTocaLaDeAntes() {
        val base = tmp.newFolder("files")
        biblioteca(File(base, "kora"), listOf(nota("viejo")), antes = true)
        biblioteca(File(base, "graphis"), listOf(nota("nuevo")))
        assertFalse(Mudanza.pasaCarpeta(base))
        assertEquals(listOf("nuevo"), Biblioteca(File(base, "graphis")).carga().notas.map { it.id })
    }

    @Test fun laListaLlevaHuellasYNoLosTemporales() {
        val raiz = tmp.newFolder("graphis")
        biblioteca(raiz, listOf(nota("a1")))
        File(raiz, "notas/a1/pagina-1.graphis.tmp").writeText("a medias")
        val l = Mudanza.lista(raiz)
        assertEquals(listOf("biblioteca.json", "notas/a1/miniatura.png", "notas/a1/pagina-0.graphis"), l.map { it.first })
        val pagina = l.first { it.first.endsWith(".graphis") }
        assertEquals(File(raiz, "notas/a1/pagina-0.graphis").length(), pagina.second)
        assertEquals(64, pagina.third.length)
    }

    @Test fun enUnaBibliotecaVaciaLoTraidoLaSustituye() {
        val raiz = File(tmp.root, "graphis")
        val traido = tmp.newFolder("traido")
        val c = Carpeta("f1", "Física", 0xFF8FB4FF.toInt(), TipoCuaderno.ASIGNATURA)
        biblioteca(traido, listOf(nota("a1", "f1"), nota("b2")), listOf(c), antes = true)
        val j = Mudanza.junta(raiz, traido)
        assertTrue(j.sustituida)
        assertEquals(2, j.notas)
        val e = Biblioteca(raiz).carga()
        assertEquals(setOf("a1", "b2"), e.notas.map { it.id }.toSet())
        assertEquals(listOf(c), e.carpetas)
        assertTrue(File(raiz, "notas/a1/pagina-0.graphis").isFile)
        assertFalse(traido.exists())
    }

    @Test fun siYaHabiaNotasSeAnadenLasQueFaltan() {
        val raiz = tmp.newFolder("graphis")
        val traido = tmp.newFolder("traido")
        biblioteca(raiz, listOf(nota("nueva"), nota("comun")))
        File(raiz, "notas/comun/pagina-0.graphis").writeText("la de Graphis")
        biblioteca(traido, listOf(nota("vieja"), nota("comun")), listOf(Carpeta("c1", "Personal", 0, TipoCuaderno.PERSONAL)))
        val j = Mudanza.junta(raiz, traido)
        assertFalse(j.sustituida)
        assertEquals(1, j.notas)
        val e = Biblioteca(raiz).carga()
        assertEquals(listOf("nueva", "comun", "vieja"), e.notas.map { it.id })
        assertEquals(listOf("c1"), e.carpetas.map { it.id })
        // lo que ya había no se pisa
        assertEquals("la de Graphis", File(raiz, "notas/comun/pagina-0.graphis").readText())
        assertEquals("trazos de vieja", File(raiz, "notas/vieja/pagina-0.graphis").readText())
    }

    @Test fun losAjustesVanYVuelvenConSuTipo() {
        val ida = mapOf("soloLapiz" to true, "herramienta" to 3, "recientes" to "1,2", "grosor_2" to 4.5f, "cuando" to 1234567890123L, "raro" to setOf("x"))
        val vuelta = Mudanza.ajustesDeJson(Mudanza.ajustesAJson(ida))
        assertEquals(ida - "raro", vuelta)
        assertTrue(vuelta["grosor_2"] is Float)
        assertTrue(vuelta["cuando"] is Long)
        assertTrue(Mudanza.ajustesDeJson("no es json").isEmpty())
    }
}
