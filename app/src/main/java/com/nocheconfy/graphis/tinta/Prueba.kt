@file:OptIn(ExperimentalInkCustomBrushApi::class)

package com.nocheconfy.graphis.tinta

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.util.Log
import androidx.ink.brush.BrushFamily
import androidx.ink.brush.ExperimentalInkCustomBrushApi
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import com.nocheconfy.graphis.modelo.Aparato
import com.nocheconfy.graphis.modelo.Herramienta
import com.nocheconfy.graphis.modelo.Muestra
import com.nocheconfy.graphis.modelo.Trazo
import java.io.File

/**
 * Hojas de prueba de los pinceles, sin tocar la pantalla: `am start -n com.nocheconfy.graphis/.MainActivity --es prueba pinceles`.
 * Deja los PNG en Android/data/com.nocheconfy.graphis/files/prueba.
 */
object Prueba {
    private const val TAG = "GraphisPrueba"
    private const val NEGRO = 0xFF1D1D1F.toInt()

    private val texto = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF55524C.toInt(); textSize = 30f }

    fun vuelca(context: Context) {
        Thread {
            runCatching {
                val dir = File(context.getExternalFilesDir(null), "prueba").apply { mkdirs() }
                val pintor = CanvasStrokeRenderer.create(Tinta.texturas)
                guarda(hojaPinceles(pintor), File(dir, "pinceles.png"))
                guarda(hojaZoom(pintor), File(dir, "zoom.png"))
                Log.i(TAG, "listo: ${dir.absolutePath}")
            }.onFailure { Log.e(TAG, "falló", it) }
        }.start()
    }

    private fun guarda(b: Bitmap, f: File) = f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

    private fun vertices(s: Stroke): Int {
        var n = 0
        for (g in 0 until s.shape.getRenderGroupCount()) for (m in s.shape.renderGroupMeshes(g)) n += m.vertexCount
        return n
    }

    /** Cada herramienta en grosor medio: a la izquierda con lápiz (con presión), a la derecha con el dedo. */
    private fun hojaPinceles(pintor: CanvasStrokeRenderer): Bitmap {
        val e = 2.4f
        val herramientas = Herramienta.entries.filter { it.dibuja }
        val fila = 200
        val b = Bitmap.createBitmap(1640, 70 + herramientas.size * fila, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(Tinta.PAPEL)
        c.drawText("Con lápiz (presión)", 60f, 46f, texto)
        c.drawText("Con el dedo (sin presión)", 880f, 46f, texto)
        herramientas.forEachIndexed { i, h ->
            val y0 = 70f + i * fila
            c.drawText(h.nombre, 24f, y0 + 34f, texto)
            listOf(true, false).forEachIndexed { col, conPresion ->
                val t = Trazo(h, if (h == Herramienta.SUBRAYADOR) 0xFFE0A93B.toInt() else NEGRO, h.grosor(1), if (conPresion) Aparato.LAPIZ else Aparato.DEDO, Muestra.ondas(presion = conPresion))
                val s = Tinta.strokeCon(t, Pinceles.brocha(t.herramienta, t.color, t.grosor))
                val m = Matrix().apply { setScale(e, e); postTranslate(60f + col * 820f, y0 + 50f) }
                c.save(); c.concat(m); pintor.draw(c, s, m); c.restore()
                Log.i(TAG, "${h.nombre} presión=$conPresion vértices=${vertices(s)}")
            }
        }
        return b
    }

    /**
     * Un bucle pequeño visto como en la tableta al 3200 % (64 píxeles por unidad), con el modelo de antes y con
     * el nuevo y varios niveles de detalle (épsilon), para ver si el borde hace esquinas.
     */
    private fun hojaZoom(pintor: CanvasStrokeRenderer): Bitmap {
        val ventana = BrushFamily.SlidingWindowModel(20L, 1000)
        val casos: List<Triple<String, BrushFamily.InputModel, Float>> = listOf(
            Triple("Antes · ε 0,05", BrushFamily.SlidingWindowModel(), 0.05f),
            Triple("Nuevo · ε 0,02", ventana, 0.02f),
            Triple("Nuevo · ε 0,01", ventana, 0.01f),
            Triple("Nuevo · ε 0,005", ventana, 0.005f),
        )
        val e = 64f
        val celda = 640
        val b = Bitmap.createBitmap(celda * 2, celda * 2 * 2, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(Tinta.PAPEL)
        val puntos = Muestra.bucles(radio = 3.5f)
        listOf(Herramienta.ROTULADOR, Herramienta.PLUMA).forEachIndexed { k, h ->
            casos.forEachIndexed { i, (nombre, modelo, eps) ->
                val x0 = (i % 2) * celda.toFloat()
                val y0 = (k * 2 + i / 2) * celda.toFloat()
                val t = Trazo(h, NEGRO, 2.2f, Aparato.LAPIZ, puntos)
                val s = Tinta.strokeCon(t, Pinceles.brochaCon(h, NEGRO, 2.2f, modelo, eps))
                // el centro del primer bucle en el centro de la celda
                val m = Matrix().apply { setScale(e, e); postTranslate(x0 + celda / 2f - 7f * e, y0 + celda / 2f - 4.2f * e) }
                c.save(); c.clipRect(x0, y0, x0 + celda, y0 + celda); c.concat(m); pintor.draw(c, s, m); c.restore()
                c.drawText("${h.nombre} · $nombre · ${vertices(s)} vértices", x0 + 14f, y0 + 38f, texto)
                Log.i(TAG, "zoom ${h.nombre} $nombre vértices=${vertices(s)}")
            }
        }
        // y lo que cuesta: los vértices de una página de ondas con cada épsilon
        listOf(0.05f, 0.02f, 0.01f, 0.005f).forEach { eps ->
            val t = Trazo(Herramienta.PLUMA, NEGRO, 4f, Aparato.LAPIZ, Muestra.ondas())
            Log.i(TAG, "ondas pluma ε=$eps vértices=${vertices(Tinta.strokeCon(t, Pinceles.brochaCon(Herramienta.PLUMA, NEGRO, 4f, ventana, eps)))}")
        }
        val raya = Paint().apply { color = Color.argb(60, 0, 0, 0) }
        c.drawRect(celda - 1f, 0f, celda + 1f, b.height.toFloat(), raya)
        for (j in 1..3) c.drawRect(0f, j * celda - 1f, b.width.toFloat(), j * celda + 1f, raya)
        return b
    }
}
