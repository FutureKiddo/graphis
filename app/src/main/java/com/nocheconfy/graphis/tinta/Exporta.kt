package com.nocheconfy.graphis.tinta

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import com.nocheconfy.graphis.modelo.Archivos
import com.nocheconfy.graphis.modelo.FormatoArchivo
import com.nocheconfy.graphis.modelo.Nota
import com.nocheconfy.graphis.modelo.Trazo
import java.io.File
import kotlin.math.roundToInt

/** Las notas en archivos para compartir: PDF (de verdad en vectores, se amplía sin perder) o imágenes. Hilo del disco. */
object Exporta {
    /** El lado largo de un A4 en puntos del PDF (1/72 de pulgada): la hoja de Graphis tiene esa proporción. */
    private const val A4_LARGO_PUNTOS = 842f

    /** Píxeles por unidad de la página en las imágenes: una hoja horizontal sale de 3200 × 2262. */
    private const val PIXELES = 2f

    /**
     * Escribe los archivos en [carpeta] (que se vacía antes) y los devuelve en orden.
     * [trazosDe] lee los trazos de una página. Con [juntar], todas las notas van en un solo PDF llamado [nombreJunto].
     */
    fun archivos(
        notas: List<Nota>,
        formato: FormatoArchivo,
        juntar: Boolean,
        nombreJunto: String,
        carpeta: File,
        trazosDe: (Nota, Int) -> List<Trazo>,
    ): List<File> {
        carpeta.deleteRecursively()
        carpeta.mkdirs()
        if (notas.isEmpty()) return emptyList()
        return if (formato == FormatoArchivo.PDF) {
            val grupos = if (juntar && notas.size > 1) listOf(nombreJunto to notas) else notas.map { it.titulo to listOf(it) }
            val nombres = Archivos.nombres(grupos.map { it.first }, formato.extension)
            grupos.mapIndexed { i, (_, deEste) -> File(carpeta, nombres[i]).also { pdf(deEste, it, trazosDe) } }
        } else {
            val paginas = notas.flatMap { n -> (0 until n.paginas).map { n to it } }
            val titulos = notas.flatMap { Archivos.titulosDePaginas(it.titulo, it.paginas) }
            val nombres = Archivos.nombres(titulos, formato.extension)
            paginas.mapIndexed { i, (n, p) -> File(carpeta, nombres[i]).also { imagen(n, trazosDe(n, p), formato, it) } }
        }
    }

    private fun pdf(notas: List<Nota>, destino: File, trazosDe: (Nota, Int) -> List<Trazo>) {
        val doc = PdfDocument()
        try {
            val e = A4_LARGO_PUNTOS / Nota.LADO_LARGO
            var numero = 1
            for (n in notas) {
                for (p in 0 until n.paginas) {
                    val info = PdfDocument.PageInfo.Builder((n.ancho * e).roundToInt(), (n.alto * e).roundToInt(), numero++).create()
                    val hoja = doc.startPage(info)
                    Tinta.pagina(hoja.canvas, trazosDe(n, p), n.ancho, n.alto, n.fondo, e)
                    doc.finishPage(hoja)
                }
            }
            destino.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
    }

    private fun imagen(n: Nota, trazos: List<Trazo>, formato: FormatoArchivo, destino: File) {
        val bmp = Bitmap.createBitmap((n.ancho * PIXELES).roundToInt(), (n.alto * PIXELES).roundToInt(), Bitmap.Config.ARGB_8888)
        try {
            Tinta.pagina(Canvas(bmp), trazos, n.ancho, n.alto, n.fondo, PIXELES)
            destino.outputStream().use {
                if (formato == FormatoArchivo.PNG) bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
                else bmp.compress(Bitmap.CompressFormat.JPEG, 92, it)
            }
        } finally {
            bmp.recycle()
        }
    }
}
