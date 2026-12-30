package com.nocheconfy.graphis.modelo

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * Trazos de muestra, hechos como los haría una mano: para enseñar cómo pinta cada pincel y para las pruebas.
 * Los puntos llegan a [hz] muestras por segundo, como los da un lápiz de verdad.
 */
object Muestra {
    /**
     * Ondas con bucles de izquierda a derecha, de [largo] × [alto] unidades. Con [presion], la presión empieza
     * suave, aprieta en el medio y vuelve a soltar.
     */
    fun ondas(
        largo: Float = 300f,
        alto: Float = 56f,
        presion: Boolean = true,
        vueltas: Int = 4,
        duracionMs: Int = 1300,
        hz: Int = 240,
    ): List<Punto> {
        val n = (duracionMs * hz / 1000).coerceAtLeast(2)
        val r = alto * 0.32f
        val medio = alto / 2f
        return List(n + 1) { i ->
            val t = i.toFloat() / n
            val a = 2.0 * PI * vueltas * t
            val x = largo * t - r * sin(a).toFloat()
            val y = medio - medio * 0.82f * cos(a).toFloat()
            val p = if (presion) (0.12 + 0.88 * sin(PI * t).pow(0.8)).toFloat() else Float.NaN
            Punto(x + r, y, (i * 1000.0 / hz).roundToLong(), p)
        }
    }

    /** Bucles pequeños seguidos, como una letra «e» escrita deprisa: para ver de cerca si el trazo hace esquinas. */
    fun bucles(radio: Float = 6f, vueltas: Int = 2, msPorVuelta: Int = 160, hz: Int = 240): List<Punto> {
        val n = (vueltas * msPorVuelta * hz / 1000).coerceAtLeast(2)
        val avance = radio * 0.9f
        return List(n + 1) { i ->
            val t = i.toFloat() / n
            val a = 2.0 * PI * vueltas * t
            val x = radio + avance * (a / (2 * PI)).toFloat() + radio * cos(a + PI).toFloat()
            val y = radio + radio * sin(a + PI).toFloat()
            Punto(x + radio, y + radio * 0.2f, (i * 1000.0 / hz).roundToLong(), 0.7f)
        }
    }
}
