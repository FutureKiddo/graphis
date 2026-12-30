package com.nocheconfy.graphis.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.nocheconfy.graphis.modelo.Herramienta

/** Iconos de línea (24 × 24), los mismos trazos que el diseño. Nunca emojis. */
object Iconos {
    private fun linea(d: String, grosor: Float = 1.8f): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                pathData = addPathNodes(d),
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = grosor,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()

    val atras = linea("M15 5l-7 7 7 7", 2f)
    val mas = linea("M12 5v14M5 12h14", 2.2f)
    val menos = linea("M5 12h14", 2.2f)
    val buscar = linea("M11 4.5a6.5 6.5 0 1 1 0 13a6.5 6.5 0 1 1 0-13z M16 16l4 4", 2f)
    val deshacer = linea("M9 14L4 9l5-5 M4 9h11a5 5 0 0 1 0 10h-3")
    val rehacer = linea("M15 14l5-5-5-5 M20 9H9a5 5 0 0 0 0 10h3")
    val pantallaCompleta = linea("M4 9V4h5 M20 9V4h-5 M4 15v5h5 M20 15v5h-5", 1.9f)
    val salirPantallaCompleta = linea("M9 4v5H4 M15 4v5h5 M9 20v-5H4 M15 20v-5h5", 1.9f)
    val masOpciones = linea("M5 12h.01 M12 12h.01 M19 12h.01", 3f)
    val estrella = linea("M12 3.5l2.6 5.3 5.9.9-4.3 4.1 1 5.8-5.2-2.7-5.2 2.7 1-5.8-4.3-4.1 5.9-.9z")
    val papelera = linea("M4 7h16 M10 11v6 M14 11v6 M6 7l1 13h10l1-13 M9 7V4h6v3")
    val carpeta = linea("M3 6h6l2 2h10v11H3z")
    val cerrar = linea("M6 6l12 12M18 6L6 18", 2f)
    val listo = linea("M5 12l5 5 9-10", 2.2f)
    val restaurar = linea("M4 12a8 8 0 1 0 3-6.2 M4 4v4h4")
    val pagina = linea("M6 3h9l4 4v14H6z M15 3v4h4")
    val soloLapiz = linea("M4 20l1-4L16 5l3 3L8 19z M14 7l3 3 M3 3l18 18", 1.8f)
    val dedos = linea("M8 13V5.5a1.5 1.5 0 0 1 3 0V12 M11 11V4.5a1.5 1.5 0 0 1 3 0V12 M14 11.5V6a1.5 1.5 0 0 1 3 0v8c0 4-2.5 7-6.5 7-3 0-4.5-1.5-6-4l-2-3.5a1.5 1.5 0 0 1 2.5-1.5L8 13")
    val fondo = linea("M4 4h16v16H4z M4 9h16 M4 14h16 M9 4v16 M14 4v16", 1.6f)
    val lista = linea("M4 6h16M4 12h16M4 18h16", 2f)
    val cuadricula = linea("M4 4h7v7H4z M13 4h7v7h-7z M4 13h7v7H4z M13 13h7v7h-7z", 1.8f)
    val hojaHorizontal = linea("M3 6h14l4 4v8H3z M17 6v4h4")
    val lapizFino = linea("M4 20l1-4L16 5l3 3L8 19z M14 7l3 3")
    val compartir = linea("M12 3v12 M7.5 7.5L12 3l4.5 4.5 M5 12v8h14v-8")
    /** Un libro abierto: los cuadernos de asignatura. */
    val asignatura = linea("M4 5.5c2.5-1 5.5-1 8 .5v14c-2.5-1.5-5.5-1.5-8-.5z M20 5.5c-2.5-1-5.5-1-8 .5v14c2.5-1.5 5.5-1.5 8-.5z", 1.8f)
    /** Un lápiz de pie con el botón del lateral marcado. */
    val botonLapiz = linea("M10 3h4v13l-2 5-2-5z M14 7.5h2.5v3H14", 1.8f)

    val herramienta: Map<Herramienta, ImageVector> = mapOf(
        Herramienta.PLUMA to linea("M12 3l5 7-5 11-5-11z M12 10v5"),
        Herramienta.LAPIZ to linea("M4 20l1-4L16 5l3 3L8 19z M14 7l3 3"),
        Herramienta.PINCEL to linea("M20 4l-8 9 M12 13c-2-1-4 0-5 2-1 2-1 4-3 5 4 1 8 0 9-3 .5-1.5 0-3-1-4"),
        Herramienta.CALIGRAFIA to linea("M14 4l6 6-9 9-6 1 1-6z M11 9l4 4 M5 19l4-4"),
        Herramienta.ROTULADOR to linea("M15 3l6 6-9 9H6v-6z M6 18l-2 3"),
        Herramienta.SUBRAYADOR to linea("M14 3l6 6-7 7-6-6z M7 10l-2 6 3 3 6-2 M5 16l-2 5h5"),
        Herramienta.BORRADOR to linea("M15 4l5 5-9 10H7l-4-4z M8 9l7 7 M12 20h8"),
    )
}
