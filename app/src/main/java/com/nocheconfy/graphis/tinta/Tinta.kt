package com.nocheconfy.graphis.tinta

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import androidx.ink.brush.Brush
import androidx.ink.brush.InputToolType
import androidx.ink.brush.StockTextureBitmapStore
import androidx.ink.brush.TextureBitmapStore
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import com.nocheconfy.graphis.modelo.Aparato
import com.nocheconfy.graphis.modelo.Fondo
import com.nocheconfy.graphis.modelo.Herramienta
import com.nocheconfy.graphis.modelo.Punto
import com.nocheconfy.graphis.modelo.Trazo
import java.util.WeakHashMap

/** Lo que une los trazos de Graphis con androidx.ink: conversión en los dos sentidos y el dibujado. */
object Tinta {
    @Volatile private var almacen: StockTextureBitmapStore? = null

    /** Las texturas de los pinceles (el grano del lápiz). Hay que llamar a [inicia] antes de dibujar nada. */
    val texturas: TextureBitmapStore get() = almacen ?: error("Tinta.inicia no se ha llamado")

    fun inicia(context: Context) {
        if (almacen != null) return
        synchronized(this) {
            if (almacen == null) {
                almacen = StockTextureBitmapStore(context.applicationContext.resources).also { s ->
                    Herramienta.entries.forEach { runCatching { s.preloadStockBrushesTextures(Pinceles.familia(it)) } }
                }
            }
        }
    }

    /** Solo para el hilo de la pantalla. */
    val pintor: CanvasStrokeRenderer by lazy { CanvasStrokeRenderer.create(texturas) }

    // las miniaturas se hacen en el hilo del disco: con su propio renderer, que no se comparte
    private val pintorMiniaturas: CanvasStrokeRenderer by lazy { CanvasStrokeRenderer.create(texturas) }

    // Trazo de Graphis → Stroke de ink, hecho una sola vez por trazo (Trazo se compara por identidad).
    private val hechos = WeakHashMap<Trazo, Stroke>()

    fun recuerda(trazo: Trazo, stroke: Stroke) {
        synchronized(hechos) { hechos[trazo] = stroke }
    }

    fun stroke(t: Trazo): Stroke = synchronized(hechos) { hechos[t] } ?: crea(t).also { recuerda(t, it) }

    private fun tipo(a: Aparato) = when (a) {
        Aparato.LAPIZ -> InputToolType.STYLUS
        Aparato.DEDO -> InputToolType.TOUCH
        Aparato.RATON -> InputToolType.MOUSE
        Aparato.DESCONOCIDO -> InputToolType.UNKNOWN
    }

    private fun crea(t: Trazo): Stroke = strokeCon(t, Pinceles.brocha(t.herramienta, t.color, t.grosor))

    /** El Stroke de un trazo con una brocha cualquiera (las muestras de los pinceles y las pruebas). */
    fun strokeCon(t: Trazo, brocha: Brush): Stroke {
        val conTodo = runCatching { Stroke(brocha, lote(t, completo = true)) }
        // si algún dato opcional no cuadra (archivo raro), al menos la forma del trazo
        return conTodo.getOrElse { Stroke(brocha, lote(t, completo = false)) }
    }

    private fun lote(t: Trazo, completo: Boolean): MutableStrokeInputBatch {
        val lote = MutableStrokeInputBatch()
        val tipo = tipo(t.aparato)
        var ultimo = -1L
        for (p in t.puntos) {
            val tiempo = maxOf(p.t, ultimo) // el tiempo nunca va hacia atrás
            ultimo = tiempo
            if (completo) {
                lote.add(
                    tipo, p.x, p.y, tiempo,
                    StrokeInput.NO_STROKE_UNIT_LENGTH,
                    if (p.presion.isNaN()) StrokeInput.NO_PRESSURE else p.presion.coerceIn(0f, 1f),
                    if (p.inclinacion.isNaN()) StrokeInput.NO_TILT else p.inclinacion,
                    if (p.orientacion.isNaN()) StrokeInput.NO_ORIENTATION else p.orientacion,
                )
            } else {
                lote.add(tipo, p.x, p.y, tiempo)
            }
        }
        return lote
    }

    /** Un Stroke recién dibujado → Trazo de Graphis, con la herramienta, el color y el grosor que eligió el usuario. */
    fun trazo(s: Stroke, herramienta: Herramienta, color: Int, grosor: Float): Trazo? {
        val entradas = s.inputs
        if (entradas.size == 0) return null
        val aparato = when (entradas.getToolType()) {
            InputToolType.STYLUS -> Aparato.LAPIZ
            InputToolType.TOUCH -> Aparato.DEDO
            InputToolType.MOUSE -> Aparato.RATON
            else -> Aparato.DESCONOCIDO
        }
        val e = StrokeInput()
        val puntos = ArrayList<Punto>(entradas.size)
        for (i in 0 until entradas.size) {
            entradas.populate(i, e)
            puntos += Punto(
                e.x, e.y, e.elapsedTimeMillis,
                if (e.hasPressure) e.pressure else Float.NaN,
                if (e.hasTilt) e.tiltRadians else Float.NaN,
                if (e.hasOrientation) e.orientationRadians else Float.NaN,
            )
        }
        return Trazo(herramienta, color, grosor, aparato, puntos).also { recuerda(it, s) }
    }

    // ——— el papel ———

    const val PAPEL = 0xFFF3F0E8.toInt()
    private const val LINEAS = 0xFFD9D3C6.toInt()
    private const val PASO = 40f

    private val pinturaPapel = Paint().apply { color = PAPEL }
    private val pinturaLineas = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LINEAS; strokeWidth = 1.3f }

    /** El papel y su fondo, en unidades de la página (el lienzo ya tiene puesta la transformación). */
    fun papel(c: Canvas, ancho: Float, alto: Float, fondo: Fondo) {
        c.drawRect(0f, 0f, ancho, alto, pinturaPapel)
        when (fondo) {
            Fondo.LISO -> Unit
            Fondo.RAYAS -> {
                var y = PASO * 2
                while (y < alto) { c.drawLine(0f, y, ancho, y, pinturaLineas); y += PASO }
            }
            Fondo.CUADROS -> {
                var y = PASO
                while (y < alto) { c.drawLine(0f, y, ancho, y, pinturaLineas); y += PASO }
                var x = PASO
                while (x < ancho) { c.drawLine(x, 0f, x, alto, pinturaLineas); x += PASO }
            }
            Fondo.PUNTOS -> {
                var y = PASO
                while (y < alto) {
                    var x = PASO
                    while (x < ancho) { c.drawCircle(x, y, 1.8f, pinturaLineas); x += PASO }
                    y += PASO
                }
            }
        }
    }

    /**
     * Una página entera a [escala] (puntos o píxeles por unidad de la página), recortada al papel:
     * para compartirla en PDF o en imagen. Se llama desde el hilo del disco.
     */
    fun pagina(c: Canvas, trazos: List<Trazo>, ancho: Float, alto: Float, fondo: Fondo, escala: Float) {
        val m = Matrix().apply { setScale(escala, escala) }
        c.save()
        c.concat(m)
        papel(c, ancho, alto, fondo)
        c.clipRect(0f, 0f, ancho, alto)
        for (t in trazos) runCatching { pintorMiniaturas.draw(c, stroke(t), m) }
        c.restore()
    }

    /** Una página entera en pequeño, para la biblioteca y la columna de páginas. Se llama desde el hilo del disco. */
    fun miniatura(trazos: List<Trazo>, ancho: Float, alto: Float, fondo: Fondo, pixelesAncho: Int): Bitmap {
        val e = pixelesAncho / ancho
        val bmp = Bitmap.createBitmap(pixelesAncho, maxOf(1, Math.round(alto * e)), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val m = Matrix().apply { setScale(e, e) }
        // el renderer no aplica la matriz: solo la usa para la resolución; la escala va en el lienzo
        c.concat(m)
        papel(c, ancho, alto, fondo)
        for (t in trazos) runCatching { pintorMiniaturas.draw(c, stroke(t), m) }
        return bmp
    }
}
