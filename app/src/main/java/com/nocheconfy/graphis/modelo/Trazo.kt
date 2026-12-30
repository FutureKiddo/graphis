package com.nocheconfy.graphis.modelo

import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Las herramientas del lienzo, en el orden de la barra. El id es el que se guarda en el archivo: no se cambia. */
enum class Herramienta(val id: Int, val nombre: String, val descripcion: String) {
    PLUMA(0, "Pluma", "Fina y acabada en punta. Engorda un poco si aprietas."),
    LAPIZ(1, "Lápiz", "Con grano, como en papel. Apretando poco deja un gris suave."),
    PINCEL(2, "Pincel", "Muy sensible: fino si vas deprisa o aprietas poco, gordo si aprietas."),
    CALIGRAFIA(3, "Caligrafía", "Plumilla plana: gruesa en un sentido y finísima en el otro."),
    ROTULADOR(4, "Rotulador", "Redondo y siempre igual de gordo."),
    SUBRAYADOR(5, "Subrayador", "Ancho y transparente, para resaltar sin tapar."),
    BORRADOR(6, "Borrador", "Quita entero cada trazo que toca.");

    val dibuja: Boolean get() = this != BORRADOR

    /** Grosor en unidades de la página para Fino, Medio y Grueso. */
    fun grosor(nivel: Int): Float {
        val base = when (this) {
            PLUMA -> floatArrayOf(2.2f, 4f, 7.5f)
            LAPIZ -> floatArrayOf(1.6f, 3f, 5.5f)
            PINCEL -> floatArrayOf(5f, 10f, 20f)
            CALIGRAFIA -> floatArrayOf(5f, 9f, 15f)
            ROTULADOR -> floatArrayOf(4f, 8f, 14f)
            SUBRAYADOR -> floatArrayOf(14f, 24f, 38f)
            BORRADOR -> floatArrayOf(10f, 22f, 44f)
        }
        return base[nivel.coerceIn(0, 2)]
    }

    /** Lo más fino que deja el deslizador (en el borrador, el radio en píxeles de la pantalla). */
    val minimo: Float
        get() = when (this) {
            PLUMA -> 0.8f
            LAPIZ -> 0.6f
            PINCEL -> 1.5f
            CALIGRAFIA -> 1.5f
            ROTULADOR -> 1.2f
            SUBRAYADOR -> 5f
            BORRADOR -> 4f
        }

    /** Lo más gordo que deja el deslizador. */
    val maximo: Float
        get() = when (this) {
            PLUMA -> 24f
            LAPIZ -> 16f
            PINCEL -> 60f
            CALIGRAFIA -> 44f
            ROTULADOR -> 44f
            SUBRAYADOR -> 90f
            BORRADOR -> 120f
        }

    /**
     * El grosor en un punto del deslizador (0 abajo, 1 arriba). Crece en proporción, no a saltos iguales:
     * así la parte fina, donde un poco se nota mucho, ocupa tanto como la gorda.
     */
    fun grosorEn(posicion: Float): Float = minimo * (maximo / minimo).pow(posicion.coerceIn(0f, 1f))

    /** Dónde cae un grosor en el deslizador, de 0 a 1. */
    fun posicionDe(grosor: Float): Float {
        if (grosor <= minimo) return 0f
        if (grosor >= maximo) return 1f
        return (ln(grosor / minimo) / ln(maximo / minimo)).coerceIn(0f, 1f)
    }

    /** El número que se enseña, de 1 a 100. */
    fun numero(grosor: Float): Int = (posicionDe(grosor) * 99f).roundToInt() + 1

    companion object {
        fun de(id: Int): Herramienta = entries.firstOrNull { it.id == id } ?: PLUMA
    }
}

/** Con qué se hizo el trazo. Sirve para saber si la presión es de verdad. */
enum class Aparato(val id: Int) {
    DESCONOCIDO(0), RATON(1), DEDO(2), LAPIZ(3);

    companion object {
        fun de(id: Int): Aparato = entries.firstOrNull { it.id == id } ?: DESCONOCIDO
    }
}

/**
 * Un punto del trazo en unidades de la página. [t] son los milisegundos desde que empezó el trazo.
 * Lo que el aparato no da (la presión con el dedo, la inclinación con el ratón) va como NaN.
 */
data class Punto(
    val x: Float,
    val y: Float,
    val t: Long = 0L,
    val presion: Float = Float.NaN,
    val inclinacion: Float = Float.NaN,
    val orientacion: Float = Float.NaN,
)

/** Un rectángulo de la página. */
data class Caja(val izq: Float, val arriba: Float, val der: Float, val abajo: Float) {
    fun crecida(d: Float) = Caja(izq - d, arriba - d, der + d, abajo + d)
    fun corta(otra: Caja) = izq <= otra.der && otra.izq <= der && arriba <= otra.abajo && otra.arriba <= abajo

    companion object {
        fun de(a: Punto, b: Punto) = Caja(min(a.x, b.x), min(a.y, b.y), max(a.x, b.x), max(a.y, b.y))
    }
}

/**
 * Un trazo terminado. Se compara por identidad (no es data class): dos trazos iguales dibujados dos veces
 * son dos trazos, y así deshacer y la goma quitan justo el que toca.
 */
class Trazo(
    val herramienta: Herramienta,
    val color: Int,
    val grosor: Float,
    val aparato: Aparato,
    val puntos: List<Punto>,
) {
    init {
        require(puntos.isNotEmpty()) { "un trazo necesita al menos un punto" }
    }

    val caja: Caja by lazy {
        var x0 = Float.MAX_VALUE
        var y0 = Float.MAX_VALUE
        var x1 = -Float.MAX_VALUE
        var y1 = -Float.MAX_VALUE
        for (p in puntos) {
            x0 = min(x0, p.x); y0 = min(y0, p.y); x1 = max(x1, p.x); y1 = max(y1, p.y)
        }
        Caja(x0, y0, x1, y1)
    }
}
