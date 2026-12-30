package com.nocheconfy.graphis.modelo

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** La goma de trazos: borra el trazo entero que toca, como la de Samsung Notes. */
object Goma {

    /** Los trazos que toca la goma al pasar de [a] a [b] con este [radio] (todo en unidades de la página). */
    fun tocados(trazos: List<Trazo>, a: Punto, b: Punto, radio: Float): List<Trazo> =
        trazos.filter { toca(it, a, b, radio) }

    fun toca(trazo: Trazo, a: Punto, b: Punto, radio: Float): Boolean {
        val alcance = radio + trazo.grosor / 2f
        if (!trazo.caja.crecida(alcance).corta(Caja.de(a, b))) return false
        val p = trazo.puntos
        if (p.size == 1) return distanciaPuntoSegmento(p[0].x, p[0].y, a.x, a.y, b.x, b.y) <= alcance
        for (i in 1 until p.size) {
            if (distanciaSegmentos(p[i - 1].x, p[i - 1].y, p[i].x, p[i].y, a.x, a.y, b.x, b.y) <= alcance) return true
        }
        return false
    }

    fun distanciaPuntoSegmento(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val vx = bx - ax
        val vy = by - ay
        val largo2 = vx * vx + vy * vy
        if (largo2 == 0f) return hypot(px - ax, py - ay)
        val t = (((px - ax) * vx + (py - ay) * vy) / largo2).coerceIn(0f, 1f)
        return hypot(px - (ax + t * vx), py - (ay + t * vy))
    }

    fun distanciaSegmentos(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float, dx: Float, dy: Float): Float {
        if (secortan(ax, ay, bx, by, cx, cy, dx, dy)) return 0f
        return min(
            min(distanciaPuntoSegmento(ax, ay, cx, cy, dx, dy), distanciaPuntoSegmento(bx, by, cx, cy, dx, dy)),
            min(distanciaPuntoSegmento(cx, cy, ax, ay, bx, by), distanciaPuntoSegmento(dx, dy, ax, ay, bx, by)),
        )
    }

    private fun secortan(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float, dx: Float, dy: Float): Boolean {
        fun lado(px: Float, py: Float, qx: Float, qy: Float, rx: Float, ry: Float) = (qx - px) * (ry - py) - (qy - py) * (rx - px)
        val d1 = lado(cx, cy, dx, dy, ax, ay)
        val d2 = lado(cx, cy, dx, dy, bx, by)
        val d3 = lado(ax, ay, bx, by, cx, cy)
        val d4 = lado(ax, ay, bx, by, dx, dy)
        if (((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0)) && ((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0))) return true
        fun encima(px: Float, py: Float, qx: Float, qy: Float, rx: Float, ry: Float) =
            rx in min(px, qx)..max(px, qx) && ry in min(py, qy)..max(py, qy)
        return (d1 == 0f && encima(cx, cy, dx, dy, ax, ay)) || (d2 == 0f && encima(cx, cy, dx, dy, bx, by)) ||
            (d3 == 0f && encima(ax, ay, bx, by, cx, cy)) || (d4 == 0f && encima(ax, ay, bx, by, dx, dy))
    }
}
