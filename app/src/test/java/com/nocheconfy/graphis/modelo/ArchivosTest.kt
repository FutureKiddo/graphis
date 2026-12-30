package com.nocheconfy.graphis.modelo

import org.junit.Assert.assertEquals
import org.junit.Test

class ArchivosTest {
    @Test
    fun nombreQueValeEnCualquierSitio() {
        assertEquals("Física 2_ tema 3", Archivos.nombre("Física 2_ tema 3"))
        assertEquals("Mates tema 1 apuntes", Archivos.nombre("Mates: tema 1/apuntes"))
        assertEquals("Nota", Archivos.nombre("  ...  "))
        assertEquals("Nota", Archivos.nombre("\\/:*?\"<>|"))
        assertEquals(60, Archivos.nombre("a".repeat(200)).length)
    }

    @Test
    fun dosNotasConElMismoNombreNoSePisan() {
        assertEquals(
            listOf("Física.pdf", "Física (2).pdf", "Química.pdf", "física (3).pdf"),
            Archivos.nombres(listOf("Física", "Física", "Química", "física"), "pdf"),
        )
    }

    @Test
    fun cadaPaginaLlevaSuNumero() {
        assertEquals(listOf("Física"), Archivos.titulosDePaginas("Física", 1))
        assertEquals(listOf("Física - página 1", "Física - página 2"), Archivos.titulosDePaginas("Física", 2))
    }
}
