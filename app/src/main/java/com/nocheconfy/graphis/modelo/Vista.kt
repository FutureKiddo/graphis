package com.nocheconfy.graphis.modelo

import kotlin.math.min

/**
 * Cómo se ve la página en la pantalla: pantalla = página × [escala] + ([dx], [dy]), en píxeles.
 * El zoom que ve el usuario va en relación con [ajuste], la escala con la que la página cabe entera: 100 % es la página entera.
 */
data class Vista(val escala: Float, val dx: Float, val dy: Float, val ajuste: Float) {

    val porcentaje: Int get() = Math.round(escala / ajuste * 100f)

    fun aPantallaX(x: Float) = x * escala + dx
    fun aPantallaY(y: Float) = y * escala + dy
    fun aPaginaX(px: Float) = (px - dx) / escala
    fun aPaginaY(py: Float) = (py - dy) / escala

    /** Acerca o aleja por [factor] sin que se mueva lo que está bajo ([focoX], [focoY]). */
    fun zoom(factor: Float, focoX: Float, focoY: Float): Vista {
        val nueva = (escala * factor).coerceIn(ajuste * MIN, ajuste * MAX)
        val f = nueva / escala
        return copy(escala = nueva, dx = focoX - (focoX - dx) * f, dy = focoY - (focoY - dy) * f)
    }

    fun mueve(ddx: Float, ddy: Float) = copy(dx = dx + ddx, dy = dy + ddy)

    /**
     * Que la página no se pierda: siempre queda al menos [margen] píxeles de ella dentro de la pantalla,
     * y si cabe entera en un lado, va centrada en ese lado.
     */
    fun sujeta(anchoPantalla: Float, altoPantalla: Float, anchoPagina: Float, altoPagina: Float, margen: Float = 96f): Vista {
        fun eje(d: Float, pantalla: Float, pagina: Float): Float {
            val tam = pagina * escala
            if (tam <= pantalla) return (pantalla - tam) / 2f
            return d.coerceIn(pantalla - tam - margen, margen)
        }
        return copy(dx = eje(dx, anchoPantalla, anchoPagina), dy = eje(dy, altoPantalla, altoPagina))
    }

    companion object {
        const val MIN = 0.25f
        const val MAX = 32f

        /** La página entera y centrada, dejando [margen] píxeles alrededor. */
        fun ajustada(anchoPantalla: Float, altoPantalla: Float, anchoPagina: Float, altoPagina: Float, margen: Float = 24f): Vista {
            val e = min((anchoPantalla - 2 * margen) / anchoPagina, (altoPantalla - 2 * margen) / altoPagina).coerceAtLeast(0.01f)
            return Vista(e, (anchoPantalla - anchoPagina * e) / 2f, (altoPantalla - altoPagina * e) / 2f, e)
        }
    }
}
