package com.nocheconfy.graphis.modelo

import java.text.Normalizer

/** En qué se comparten las notas. */
enum class FormatoArchivo(val nombre: String, val extension: String, val tipo: String, val explica: String) {
    PDF("PDF", "pdf", "application/pdf", "Todas las páginas en un documento. Se ve igual en cualquier sitio y se puede imprimir."),
    PNG("PNG", "png", "image/png", "Una imagen por página, con la máxima calidad."),
    JPG("JPG", "jpg", "image/jpeg", "Una imagen por página, más ligera para mandarla por mensaje.");

    val esImagen: Boolean get() = this != PDF
}

object Archivos {
    /**
     * Un nombre de archivo que vale en cualquier sitio (móvil, ordenador, nube): sin barras ni signos raros,
     * con las tildes quitadas solo donde estorban y sin pasar de 60 letras.
     */
    fun nombre(titulo: String): String {
        val limpio = Normalizer.normalize(titulo, Normalizer.Form.NFC)
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.')
            .take(60)
            .trim()
        return limpio.ifEmpty { "Nota" }
    }

    /**
     * Los nombres de los archivos de un envío, sin repetirse (dos notas con el mismo título serían
     * el mismo archivo): «Física», «Física (2)»... Con varias páginas en imágenes, «Física - página 2».
     */
    fun nombres(titulos: List<String>, extension: String): List<String> {
        val usados = HashSet<String>()
        return titulos.map { t ->
            val base = nombre(t)
            var n = 1
            var propuesto = "$base.$extension"
            while (!usados.add(propuesto.lowercase())) {
                n++
                propuesto = "$base ($n).$extension"
            }
            propuesto
        }
    }

    /** El título de cada imagen de una nota: el de la nota si tiene una página, con el número si tiene más. */
    fun titulosDePaginas(titulo: String, paginas: Int): List<String> =
        if (paginas <= 1) listOf(titulo) else (1..paginas).map { "$titulo - página $it" }
}
