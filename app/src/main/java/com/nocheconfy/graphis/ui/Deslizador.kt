package com.nocheconfy.graphis.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.graphis.modelo.Herramienta
import com.nocheconfy.graphis.tinta.Pinceles

private val RADIO_PULGAR = 11.dp

/**
 * El deslizador del grosor de la herramienta elegida. La pista es una cuña: fina donde el grosor es fino
 * y gorda donde es gordo, así se entiende sin palabras. Tocar en la pista salta a ese grosor.
 * En vertical, arriba es más gordo. [alArrastrar] dice cuándo empieza y acaba (para enseñar el tamaño en la hoja).
 */
@Composable
fun DeslizadorGrosor(
    graphis: Graphis,
    vertical: Boolean,
    modifier: Modifier = Modifier,
    alArrastrar: (Boolean) -> Unit = {},
) {
    val h = graphis.herramienta
    val g = graphis.grosor()
    val pos = h.posicionDe(g)
    val herramientaViva by rememberUpdatedState(h)
    val avisaViva by rememberUpdatedState(alArrastrar)

    Box(
        modifier
            .semantics {
                contentDescription = "Grosor de ${h.nombre.lowercase()}"
                stateDescription = "${h.numero(g)} de 100"
                progressBarRangeInfo = ProgressBarRangeInfo(pos, 0f..1f)
                setProgress { v -> graphis.ponGrosor(herramientaViva.grosorEn(v)); true }
            }
            .pointerInput(vertical) {
                val radio = RADIO_PULGAR.toPx()
                fun posicion(p: Offset, t: IntSize): Float {
                    val largo = (if (vertical) t.height else t.width) - 2f * radio
                    if (largo <= 0f) return 0f
                    val desde = if (vertical) t.height - radio - p.y else p.x - radio
                    return (desde / largo).coerceIn(0f, 1f)
                }
                awaitEachGesture {
                    val bajada = awaitFirstDown(requireUnconsumed = false)
                    bajada.consume()
                    avisaViva(true)
                    try {
                        graphis.ponGrosor(herramientaViva.grosorEn(posicion(bajada.position, size)), guarda = false)
                        while (true) {
                            val ev = awaitPointerEvent()
                            val c = ev.changes.firstOrNull { it.id == bajada.id } ?: break
                            if (!c.pressed) {
                                c.consume()
                                break
                            }
                            graphis.ponGrosor(herramientaViva.grosorEn(posicion(c.position, size)), guarda = false)
                            c.consume()
                        }
                    } finally {
                        // se guarda una vez, al soltar
                        graphis.ponGrosor(graphis.grosor(herramientaViva), guarda = true)
                        avisaViva(false)
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = RADIO_PULGAR.toPx()
            val fino = 4.dp.toPx()
            val gordo = minOf(18.dp.toPx(), (if (vertical) size.width else size.height) - 6.dp.toPx())
            val cuna = Path()
            val pulgar: Offset
            if (vertical) {
                val cx = size.width / 2f
                val arriba = r
                val abajo = size.height - r
                cuna.moveTo(cx - fino / 2f, abajo)
                cuna.lineTo(cx + fino / 2f, abajo)
                cuna.lineTo(cx + gordo / 2f, arriba)
                cuna.lineTo(cx - gordo / 2f, arriba)
                cuna.close()
                pulgar = Offset(cx, abajo - pos * (abajo - arriba))
            } else {
                val cy = size.height / 2f
                val izquierda = r
                val derecha = size.width - r
                cuna.moveTo(izquierda, cy - fino / 2f)
                cuna.lineTo(izquierda, cy + fino / 2f)
                cuna.lineTo(derecha, cy + gordo / 2f)
                cuna.lineTo(derecha, cy - gordo / 2f)
                cuna.close()
                pulgar = Offset(izquierda + pos * (derecha - izquierda), cy)
            }
            drawPath(cuna, Tema.encima)
            // lo que va desde lo más fino hasta el grosor elegido, en el color de Graphis
            if (vertical) {
                clipRect(top = pulgar.y) { drawPath(cuna, Tema.acento) }
            } else {
                clipRect(right = pulgar.x) { drawPath(cuna, Tema.acento) }
            }
            drawCircle(Tema.texto, r, pulgar)
            drawCircle(Tema.negro, r, pulgar, style = Stroke(2.5.dp.toPx()))
        }
    }
}

/**
 * Mientras se mueve el deslizador: cómo de gordo queda en la hoja con el zoom de ahora,
 * sobre papel y en el color de la herramienta.
 */
@Composable
fun VistaGrosor(graphis: Graphis, escala: Float, modifier: Modifier = Modifier) {
    val h = graphis.herramienta
    val g = graphis.grosor()
    val densidad = LocalDensity.current
    // en la hoja se multiplica por el zoom; el borrador ya va en píxeles de la pantalla (y es el radio)
    val px = if (h.dibuja) g * escala else g * 2f
    val tope = with(densidad) { 220.dp.toPx() }
    val diametro = px.coerceIn(2f, tope)
    val lado = with(densidad) { maxOf(diametro + 28.dp.toPx(), 76.dp.toPx()).toDp() }
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(Tema.tarjeta).padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(lado).clip(RoundedCornerShape(14.dp)).background(Tema.papel), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val centro = Offset(size.width / 2f, size.height / 2f)
                val tinta = Color(Pinceles.colorReal(h, graphis.color(h)))
                if (h == Herramienta.CALIGRAFIA) {
                    // la plumilla es plana y va inclinada (como en Pinceles): se enseña así, no como un círculo
                    val grueso = maxOf(diametro * 0.12f, 3.dp.toPx())
                    rotate(45f, centro) {
                        drawRect(tinta, Offset(centro.x - diametro / 2f, centro.y - grueso / 2f), Size(diametro, grueso))
                    }
                } else if (h.dibuja) {
                    drawCircle(tinta, diametro / 2f, centro)
                } else {
                    drawCircle(Color(0xFF1D1D1F), diametro / 2f, centro, style = Stroke(2.dp.toPx()))
                }
            }
        }
        Texto("Grosor ${h.numero(g)}", Tema.estilo(15.sp, 600))
    }
}

/** El grosor de ahora con un número, debajo del deslizador vertical: al pulsarlo se abre la ventana del pincel. */
@Composable
fun NumeroGrosor(graphis: Graphis, alPulsar: () -> Unit) {
    val h: Herramienta = graphis.herramienta
    Box(
        Modifier.size(44.dp, 32.dp).clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = alPulsar)
            .semantics { contentDescription = "Grosor ${h.numero(graphis.grosor())}. Pulsa para ver cómo pinta" },
        contentAlignment = Alignment.Center,
    ) {
        Texto("${h.numero(graphis.grosor())}", Tema.estilo(13.sp, 600, Tema.textoSuave), lineas = 1)
    }
}
