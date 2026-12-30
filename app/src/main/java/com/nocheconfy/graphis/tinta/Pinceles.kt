@file:OptIn(ExperimentalInkCustomBrushApi::class)
@file:SuppressLint("RestrictedApi")

package com.nocheconfy.graphis.tinta

import android.annotation.SuppressLint
import androidx.ink.brush.Brush
import androidx.ink.brush.BrushBehavior
import androidx.ink.brush.BrushCoat
import androidx.ink.brush.BrushFamily
import androidx.ink.brush.BrushPaint
import androidx.ink.brush.BrushTip
import androidx.ink.brush.ColorFunction
import androidx.ink.brush.EasingFunction
import androidx.ink.brush.ExperimentalInkCustomBrushApi
import androidx.ink.brush.SelfOverlap
import androidx.ink.brush.StockBrushes
import com.nocheconfy.graphis.modelo.Herramienta

/**
 * Los pinceles de Graphis sobre androidx.ink 1.0.0. Cada uno tiene que notarse distinto al primer trazo:
 *
 * - Pluma: fina, sigue la presión y acaba en punta.
 * - Lápiz: grano de papel, y apretar más oscurece más (no solo engorda).
 * - Pincel: muy sensible a la presión y a la velocidad, con las dos puntas afiladas.
 * - Caligrafía: plumilla plana fija a 45°: gruesa en un sentido y finísima en el otro.
 * - Rotulador: redondo y siempre igual de gordo.
 * - Subrayador: punta de cincel y transparente, sin manchas donde el trazo se cruza consigo mismo.
 *
 * En la 1.0.0 la parte de pinceles propios aún es experimental: por eso la versión de la librería va fijada.
 */
object Pinceles {
    /**
     * Detalle del borde del trazo en unidades de la página. En la tableta al 3200 % una unidad son unos 64 píxeles:
     * con 0,05 el borde se veía hecho de tramos rectos; con 0,005 es una curva (cuesta unas 3,5 veces más vértices).
     */
    private const val EPSILON = 0.005f

    /**
     * Cómo se convierten los puntos del lápiz en trazo: suaviza en una ventana de 20 ms (como la de serie) y rellena
     * entre muestra y muestra a 1000 por segundo, así un dedo o un lápiz lentos tampoco dejan tramos rectos.
     */
    val MODELO: BrushFamily.InputModel = BrushFamily.SlidingWindowModel(20L, 1000)

    private fun regla(
        fuente: BrushBehavior.Source,
        destino: BrushBehavior.Target,
        desde: Float,
        hasta: Float,
        aDesde: Float,
        aHasta: Float,
        curva: EasingFunction = EasingFunction.Predefined.LINEAR,
        respuestaMs: Long = 0L,
    ): BrushBehavior = BrushBehavior.builder()
        .setSource(fuente)
        .setTarget(destino)
        .setSourceValueRangeStart(desde)
        .setSourceValueRangeEnd(hasta)
        .setTargetModifierRangeStart(aDesde)
        .setTargetModifierRangeEnd(aHasta)
        .setResponseCurve(curva)
        .setResponseTimeMillis(respuestaMs)
        .build()

    private fun presion(desde: Float, hasta: Float, curva: EasingFunction = EasingFunction.Predefined.LINEAR) =
        regla(BrushBehavior.Source.NORMALIZED_PRESSURE, BrushBehavior.Target.SIZE_MULTIPLIER, 0f, 1f, desde, hasta, curva, 20L)

    /** El principio del trazo afilado: en [largo] veces el grosor pasa de [punta] a todo el grosor. */
    private fun entra(largo: Float, punta: Float) =
        regla(BrushBehavior.Source.DISTANCE_TRAVELED_IN_MULTIPLES_OF_BRUSH_SIZE, BrushBehavior.Target.SIZE_MULTIPLIER, 0f, largo, punta, 1f)

    /** El final afilado: igual, contando lo que queda hasta el final. */
    private fun sale(largo: Float, punta: Float) =
        regla(BrushBehavior.Source.DISTANCE_REMAINING_IN_MULTIPLES_OF_BRUSH_SIZE, BrushBehavior.Target.SIZE_MULTIPLIER, 0f, largo, punta, 1f)

    private fun deprisa(hasta: Float, gordo: Float, fino: Float) = regla(
        BrushBehavior.Source.SPEED_IN_MULTIPLES_OF_BRUSH_SIZE_PER_SECOND, BrushBehavior.Target.SIZE_MULTIPLIER,
        0f, hasta, gordo, fino, respuestaMs = 50L,
    )

    private fun pintura(sobre: SelfOverlap = SelfOverlap.ANY) = BrushPaint(emptyList(), emptyList(), sobre)

    private val pluma: BrushFamily by lazy {
        BrushFamily(
            tip = BrushTip(
                behaviors = listOf(
                    presion(0.35f, 1.2f),
                    entra(1.5f, 0.45f),
                    sale(3f, 0.25f),
                    deprisa(60f, 1f, 0.8f),
                    StockBrushes.predictionFadeOutBehavior,
                ),
            ),
            paint = pintura(),
            clientBrushFamilyId = "graphis.pluma.2",
            inputModel = MODELO,
        )
    }

    private val lapiz: BrushFamily by lazy {
        val punta = BrushTip(
            behaviors = listOf(
                presion(0.7f, 1.1f),
                // apretar poco deja un gris claro; apretar mucho, el color entero
                regla(BrushBehavior.Source.NORMALIZED_PRESSURE, BrushBehavior.Target.OPACITY_MULTIPLIER, 0f, 1f, 0.4f, 1f, respuestaMs = 20L),
                entra(0.8f, 0.6f),
                sale(0.8f, 0.6f),
                StockBrushes.predictionFadeOutBehavior,
            ),
        )
        val grano = BrushPaint.TextureLayer.builder(StockBrushes.pencilUnstableBackgroundTextureId, 14f, 14f)
            .setSizeUnit(BrushPaint.TextureSizeUnit.STROKE_COORDINATES)
            .setMapping(BrushPaint.TextureMapping.TILING)
            .setBlendMode(BrushPaint.BlendMode.MODULATE)
            .build()
        BrushFamily(
            // dos capas: un tono liso debajo (para que no quede gris claro) y el grano del papel encima
            coats = listOf(
                BrushCoat(punta, BrushPaint(emptyList(), listOf(ColorFunction.OpacityMultiplier(0.5f)), SelfOverlap.DISCARD)),
                BrushCoat(punta, BrushPaint(listOf(grano), emptyList(), SelfOverlap.DISCARD)),
            ),
            clientBrushFamilyId = "graphis.lapiz.2",
            inputModel = MODELO,
        )
    }

    private val pincel: BrushFamily by lazy {
        BrushFamily(
            tip = BrushTip(
                behaviors = listOf(
                    presion(0.12f, 1.9f, EasingFunction.Predefined.EASE_IN),
                    deprisa(30f, 1.25f, 0.5f),
                    entra(3f, 0.15f),
                    sale(4f, 0.1f),
                    StockBrushes.predictionFadeOutBehavior,
                ),
            ),
            paint = pintura(),
            clientBrushFamilyId = "graphis.pincel.2",
            inputModel = MODELO,
        )
    }

    private val caligrafia: BrushFamily by lazy {
        BrushFamily(
            // una plumilla plana a 45° respecto a la hoja (no gira con el trazo): gruesa en un sentido y fina en el otro
            tip = BrushTip(
                scaleX = 1f,
                scaleY = 0.12f,
                cornerRounding = 0.15f,
                rotationDegrees = 45f,
                behaviors = listOf(presion(0.8f, 1.15f), StockBrushes.predictionFadeOutBehavior),
            ),
            paint = pintura(),
            clientBrushFamilyId = "graphis.caligrafia.2",
            inputModel = MODELO,
        )
    }

    private fun conModelo(f: BrushFamily, id: String) = f.copy(f.coats, id, MODELO)

    private val rotulador: BrushFamily by lazy { conModelo(StockBrushes.marker(), "graphis.rotulador.2") }
    private val subrayador: BrushFamily by lazy { conModelo(StockBrushes.highlighter(SelfOverlap.DISCARD), "graphis.subrayador.2") }

    private val familias = HashMap<Herramienta, BrushFamily>()

    fun familia(h: Herramienta): BrushFamily = synchronized(familias) {
        familias.getOrPut(h) {
            when (h) {
                Herramienta.PLUMA -> pluma
                Herramienta.LAPIZ -> lapiz
                Herramienta.PINCEL -> pincel
                Herramienta.CALIGRAFIA -> caligrafia
                Herramienta.ROTULADOR -> rotulador
                Herramienta.SUBRAYADOR -> subrayador
                Herramienta.BORRADOR -> rotulador
            }
        }
    }

    /** El color con el que pinta cada herramienta: el subrayador deja ver lo de debajo. */
    fun colorReal(h: Herramienta, color: Int): Int {
        val alfa = when (h) {
            Herramienta.SUBRAYADOR -> 0x6B
            else -> 0xFF
        }
        return (color and 0x00FFFFFF) or (alfa shl 24)
    }

    fun brocha(h: Herramienta, color: Int, grosor: Float): Brush =
        Brush.createWithColorIntArgb(familia(h), colorReal(h, color), grosor, EPSILON)

    /** Para las pruebas: la misma herramienta con otro modelo de entrada. */
    internal fun brochaCon(h: Herramienta, color: Int, grosor: Float, modelo: BrushFamily.InputModel, epsilon: Float = EPSILON): Brush {
        val f = familia(h)
        return Brush.createWithColorIntArgb(f.copy(f.coats, f.clientBrushFamilyId + ".prueba", modelo), colorReal(h, color), grosor, epsilon)
    }
}
