@file:OptIn(ExperimentalInkCustomBrushApi::class)
@file:SuppressLint("RestrictedApi")

package com.nocheconfy.kora.tinta

import android.annotation.SuppressLint
import androidx.ink.brush.Brush
import androidx.ink.brush.BrushBehavior
import androidx.ink.brush.BrushFamily
import androidx.ink.brush.BrushPaint
import androidx.ink.brush.BrushTip
import androidx.ink.brush.ExperimentalInkCustomBrushApi
import androidx.ink.brush.StockBrushes
import com.nocheconfy.kora.modelo.Herramienta

/**
 * Los pinceles de Kora sobre androidx.ink 1.0.0. Pluma, rotulador y subrayador son los de serie. Lápiz, pincel y caligrafía
 * llevan una punta propia (en la 1.0.0 esa parte de la librería aún es experimental: por eso la versión va fijada).
 */
object Pinceles {
    /** Detalle del trazo en unidades de la página: con el zoom máximo (3200 %) sigue siendo menos de un píxel. */
    private const val EPSILON = 0.05f

    private fun presion(desde: Float, hasta: Float) = BrushBehavior(
        source = BrushBehavior.Source.NORMALIZED_PRESSURE,
        target = BrushBehavior.Target.SIZE_MULTIPLIER,
        sourceValueRangeStart = 0f,
        sourceValueRangeEnd = 1f,
        targetModifierRangeStart = desde,
        targetModifierRangeEnd = hasta,
    )

    private val lapiz: BrushFamily by lazy {
        BrushFamily(
            tip = BrushTip(behaviors = listOf(presion(0.55f, 1.05f), StockBrushes.predictionFadeOutBehavior)),
            paint = BrushPaint(),
            clientBrushFamilyId = "kora.lapiz",
        )
    }

    private val pincel: BrushFamily by lazy {
        BrushFamily(
            tip = BrushTip(
                behaviors = listOf(
                    presion(0.25f, 1.6f),
                    // deprisa, más fino: como un pincel de verdad
                    BrushBehavior(
                        source = BrushBehavior.Source.SPEED_IN_MULTIPLES_OF_BRUSH_SIZE_PER_SECOND,
                        target = BrushBehavior.Target.SIZE_MULTIPLIER,
                        sourceValueRangeStart = 0f,
                        sourceValueRangeEnd = 40f,
                        targetModifierRangeStart = 1.15f,
                        targetModifierRangeEnd = 0.55f,
                        responseTimeMillis = 60L,
                    ),
                    StockBrushes.predictionFadeOutBehavior,
                ),
            ),
            paint = BrushPaint(),
            clientBrushFamilyId = "kora.pincel",
        )
    }

    private val caligrafia: BrushFamily by lazy {
        BrushFamily(
            // una plumilla plana a 40°: gruesa en un sentido y fina en el otro
            tip = BrushTip(
                scaleX = 1f,
                scaleY = 0.2f,
                cornerRounding = 0.3f,
                rotationDegrees = 40f,
                behaviors = listOf(presion(0.75f, 1.1f), StockBrushes.predictionFadeOutBehavior),
            ),
            paint = BrushPaint(),
            clientBrushFamilyId = "kora.caligrafia",
        )
    }

    private val familias = HashMap<Herramienta, BrushFamily>()

    private fun familia(h: Herramienta): BrushFamily = synchronized(familias) { familias.getOrPut(h) {
        when (h) {
            Herramienta.PLUMA -> StockBrushes.pressurePen()
            Herramienta.LAPIZ -> lapiz
            Herramienta.PINCEL -> pincel
            Herramienta.CALIGRAFIA -> caligrafia
            Herramienta.ROTULADOR -> StockBrushes.marker()
            Herramienta.SUBRAYADOR -> StockBrushes.highlighter()
            Herramienta.BORRADOR -> StockBrushes.marker()
        }
    } }

    /** El color con el que pinta cada herramienta: el subrayador deja ver lo de debajo y el lápiz es algo más suave. */
    fun colorReal(h: Herramienta, color: Int): Int {
        val alfa = when (h) {
            Herramienta.SUBRAYADOR -> 0x6B
            Herramienta.LAPIZ -> 0xE0
            else -> 0xFF
        }
        return (color and 0x00FFFFFF) or (alfa shl 24)
    }

    fun brocha(h: Herramienta, color: Int, grosor: Float): Brush =
        Brush.createWithColorIntArgb(familia(h), colorReal(h, color), grosor, EPSILON)
}
