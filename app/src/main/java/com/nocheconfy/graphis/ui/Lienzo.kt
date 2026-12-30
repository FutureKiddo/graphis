package com.nocheconfy.graphis.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.setFrom
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.IntSize
import androidx.ink.authoring.compose.InProgressStrokes
import androidx.ink.brush.Brush
import com.nocheconfy.graphis.modelo.AccionBoton
import com.nocheconfy.graphis.modelo.Caja
import com.nocheconfy.graphis.modelo.Goma
import com.nocheconfy.graphis.modelo.Herramienta
import com.nocheconfy.graphis.modelo.Nota
import com.nocheconfy.graphis.modelo.Punto
import com.nocheconfy.graphis.modelo.Trazo
import com.nocheconfy.graphis.modelo.UsoLapiz
import com.nocheconfy.graphis.modelo.Vista
import com.nocheconfy.graphis.modelo.usoDelLapiz
import com.nocheconfy.graphis.tinta.Pinceles
import com.nocheconfy.graphis.tinta.Tinta
import kotlin.math.hypot
import androidx.compose.ui.graphics.drawscope.Stroke as Linea

/** Qué hace cada dedo, lápiz o ratón desde que toca hasta que se levanta. */
private enum class Rol { DIBUJA, MUEVE, BORRA, IGNORA }

/** Lo que el lienzo recuerda entre eventos (no es estado de Compose: no repinta nada). */
private class Gestos {
    val roles = HashMap<PointerId, Rol>()
    val tipos = HashMap<PointerId, PointerType>()
    val bajada = HashMap<PointerId, Offset>()
    var ultimoLapiz = -100_000L
    var inicio = 0L
    var maxDedos = 0
    var soloDedos = true
    var movido = false
}

/**
 * La página con sus trazos. El lápiz (o el dedo, si «Solo lápiz» está apagado) dibuja con androidx.ink;
 * los dedos mueven y hacen zoom; dos dedos tocando deshacen y tres rehacen; la rueda del ratón hace zoom.
 *
 * [trazos] es la lista viva del editor: [revision] sube cada vez que cambia, para repintar.
 */
@Composable
fun Lienzo(
    nota: Nota,
    trazos: List<Trazo>,
    revision: Int,
    vista: MutableState<Vista?>,
    herramienta: Herramienta,
    color: Int,
    grosor: Float,
    radioGoma: Float,
    soloLapiz: Boolean,
    accionBoton: AccionBoton,
    alVerLapiz: () -> Unit,
    alDibujar: (List<Trazo>) -> Unit,
    alBorrar: (List<Trazo>) -> Unit,
    alDeshacer: () -> Unit,
    alRehacer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var tam by remember { mutableStateOf(IntSize.Zero) }
    // los trazos que la goma va tocando: se esconden en vivo y se quitan de verdad al levantar
    var ocultos by remember { mutableStateOf(emptySet<Trazo>()) }
    var cursorGoma by remember { mutableStateOf<Offset?>(null) }

    val hoy by rememberUpdatedState(Ajustes(herramienta, color, grosor, radioGoma, soloLapiz, accionBoton))
    val avisos by rememberUpdatedState(Avisos(alVerLapiz, alDibujar, alBorrar, alDeshacer, alRehacer))
    val listaViva by rememberUpdatedState(trazos)
    val notaViva by rememberUpdatedState(nota)
    val holgura = LocalViewConfiguration.current.touchSlop * 1.5f

    // página nueva (o vuelta a ajustar): entera y centrada
    LaunchedEffect(vista.value == null, tam) {
        if (vista.value == null && tam.width > 0 && tam.height > 0) {
            vista.value = Vista.ajustada(tam.width.toFloat(), tam.height.toFloat(), nota.ancho, nota.alto)
        }
    }

    val v = vista.value
    // de qué herramienta, color y grosor salió cada brocha (para guardar el trazo con la suya)
    // (con el deslizador sale una brocha en cada paso: se guardan solo las últimas)
    val origen = remember {
        object : LinkedHashMap<Brush, Ajustes>() {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Brush, Ajustes>?) = size > 48
        }
    }
    val brocha = remember(herramienta, color, grosor) {
        if (!herramienta.dibuja) null else Pinceles.brocha(herramienta, color, grosor).also {
            origen[it] = Ajustes(herramienta, color, grosor, radioGoma, soloLapiz, accionBoton)
        }
    }
    // InProgressStrokes guarda la primera función que recibe y no la cambia nunca:
    // la nuestra lee la brocha del momento, así cada trazo nuevo sale con el pincel elegido
    val brochaViva by rememberUpdatedState(brocha)
    val aMundo = remember(v) {
        Matrix().apply {
            if (v != null) setFrom(android.graphics.Matrix().apply { setTranslate(-v.dx, -v.dy); postScale(1f / v.escala, 1f / v.escala) })
        }
    }
    // fuera del papel no se ve la tinta mientras se dibuja (luego tampoco: el lienzo recorta)
    val mascara = remember(v, tam) {
        if (v == null || tam.width == 0) null else Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(androidx.compose.ui.geometry.Rect(0f, 0f, tam.width.toFloat(), tam.height.toFloat()))
            addRect(
                androidx.compose.ui.geometry.Rect(
                    v.aPantallaX(0f), v.aPantallaY(0f), v.aPantallaX(nota.ancho), v.aPantallaY(nota.alto),
                ),
            )
        }
    }
    val gestos = remember { Gestos() }

    Box(
        modifier
            // con zoom la hoja es mucho más grande que el hueco: sin recortar, tapaba las barras
            .clipToBounds()
            .background(Tema.negro)
            .onSizeChanged { nuevo ->
                val viejo = tam
                tam = nuevo
                val actual = vista.value
                if (actual != null && viejo.width > 0 && nuevo.width > 0 && nuevo.height > 0 && viejo != nuevo) {
                    // mismo sitio de la página en el centro y el mismo zoom relativo (girar, pantalla completa)
                    val n = notaViva
                    val base = Vista.ajustada(nuevo.width.toFloat(), nuevo.height.toFloat(), n.ancho, n.alto)
                    val cx = actual.aPaginaX(viejo.width / 2f)
                    val cy = actual.aPaginaY(viejo.height / 2f)
                    val e = base.ajuste * (actual.escala / actual.ajuste)
                    vista.value = Vista(e, nuevo.width / 2f - cx * e, nuevo.height / 2f - cy * e, base.ajuste)
                        .sujeta(nuevo.width.toFloat(), nuevo.height.toFloat(), n.ancho, n.alto)
                }
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        procesa(
                            ev, gestos, vista, hoy, avisos, holgura,
                            tamPantalla = size,
                            nota = { notaViva },
                            trazosVivos = { listaViva },
                            ocultos = { ocultos },
                            ponOcultos = { ocultos = it },
                            ponCursor = { cursorGoma = it },
                        )
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_EXPRESSION") revision
            val vv = vista.value ?: return@Canvas
            val fuera = ocultos
            drawIntoCanvas { cc ->
                val c = cc.nativeCanvas
                c.save()
                c.translate(vv.dx, vv.dy)
                c.scale(vv.escala, vv.escala)
                Tinta.papel(c, nota.ancho, nota.alto, nota.fondo)
                c.clipRect(0f, 0f, nota.ancho, nota.alto)
                val m = android.graphics.Matrix().apply { setScale(vv.escala, vv.escala); postTranslate(vv.dx, vv.dy) }
                val visible = Caja(vv.aPaginaX(0f), vv.aPaginaY(0f), vv.aPaginaX(size.width), vv.aPaginaY(size.height))
                for (t in trazos) {
                    if (t in fuera) continue
                    if (!t.caja.crecida(t.grosor).corta(visible)) continue
                    runCatching { Tinta.pintor.draw(c, Tinta.stroke(t), m) }
                }
                c.restore()
            }
            cursorGoma?.let { p ->
                val r = radioGoma
                drawCircle(Tema.negro.copy(alpha = 0.55f), r, p, style = Linea(3f))
                drawCircle(Tema.texto, r, p, style = Linea(1.5f))
            }
        }
        if (v != null) {
            InProgressStrokes(
                defaultBrush = brocha,
                nextBrush = { brochaViva },
                pointerEventToWorldTransform = aMundo,
                maskPath = mascara,
                textureBitmapStore = Tinta.texturas,
                onStrokesFinished = { hechos ->
                    val ahora = hoy
                    val nuevos = hechos.mapNotNull {
                        // el trazo se guarda con el pincel con el que empezó, no con el de ahora
                        val a = origen[it.brush] ?: ahora
                        Tinta.trazo(it, a.herramienta, a.color, a.grosor)
                    }
                    if (nuevos.isNotEmpty()) avisos.alDibujar(nuevos)
                },
            )
        }
    }
}

private data class Ajustes(
    val herramienta: Herramienta,
    val color: Int,
    val grosor: Float,
    val radioGoma: Float,
    val soloLapiz: Boolean,
    val accionBoton: AccionBoton,
)

private class Avisos(
    val alVerLapiz: () -> Unit,
    val alDibujar: (List<Trazo>) -> Unit,
    val alBorrar: (List<Trazo>) -> Unit,
    val alDeshacer: () -> Unit,
    val alRehacer: () -> Unit,
)

private const val PALMA_MS = 700L

private fun esLapiz(t: PointerType) = t == PointerType.Stylus || t == PointerType.Eraser

private fun procesa(
    ev: PointerEvent,
    g: Gestos,
    vista: MutableState<Vista?>,
    hoy: Ajustes,
    avisos: Avisos,
    holgura: Float,
    tamPantalla: IntSize,
    nota: () -> Nota,
    trazosVivos: () -> List<Trazo>,
    ocultos: () -> Set<Trazo>,
    ponOcultos: (Set<Trazo>) -> Unit,
    ponCursor: (Offset?) -> Unit,
) {
    val v = vista.value ?: return
    val n = nota()
    val ancho = tamPantalla.width.toFloat()
    val alto = tamPantalla.height.toFloat()

    // la rueda del ratón: zoom donde está la flecha
    if (ev.type == PointerEventType.Scroll) {
        val c = ev.changes.firstOrNull() ?: return
        val d = c.scrollDelta.y
        if (d != 0f) {
            val f = if (d > 0) 1f / 1.15f else 1.15f
            vista.value = v.zoom(f, c.position.x, c.position.y).sujeta(ancho, alto, n.ancho, n.alto)
            c.consume()
        }
        return
    }

    val ahora = ev.changes.maxOfOrNull { it.uptimeMillis } ?: 0L
    // el lápiz cerca o tocando: los dedos no cuentan durante un momento (la mano apoyada)
    if (ev.changes.any { esLapiz(it.type) }) g.ultimoLapiz = ahora

    // ——— quién empieza ———
    for (c in ev.changes) {
        if (!c.changedToDownIgnoreConsumed()) continue
        if (g.roles.isEmpty()) {
            g.inicio = c.uptimeMillis
            g.maxDedos = 0
            g.soloDedos = true
            g.movido = false
        }
        val rol = when (c.type) {
            PointerType.Eraser -> Rol.BORRA
            PointerType.Stylus -> {
                if (!hoy.soloLapiz) avisos.alVerLapiz()
                // la mano que ya estaba apoyada deja de mover o de dibujar
                for ((id, r) in g.roles) if (g.tipos[id] == PointerType.Touch && r != Rol.IGNORA) g.roles[id] = Rol.IGNORA
                // con el botón del lateral pulsado, lo que diga el ajuste «Botón del lápiz»
                when (usoDelLapiz(hoy.herramienta, BotonLapiz.pulsado, hoy.accionBoton)) {
                    UsoLapiz.DIBUJA -> Rol.DIBUJA
                    UsoLapiz.BORRA -> Rol.BORRA
                    UsoLapiz.MUEVE -> Rol.MUEVE
                }
            }
            PointerType.Mouse -> when {
                ev.buttons.isSecondaryPressed || ev.buttons.isTertiaryPressed -> Rol.MUEVE
                hoy.herramienta == Herramienta.BORRADOR -> Rol.BORRA
                else -> Rol.DIBUJA
            }
            else -> {
                val lapizCerca = g.roles.any { (id, r) -> esLapiz(g.tipos[id] ?: PointerType.Unknown) && r != Rol.IGNORA } ||
                    ahora - g.ultimoLapiz < PALMA_MS
                val otrosDedos = g.roles.filter { (id, r) -> g.tipos[id] == PointerType.Touch && r != Rol.IGNORA }
                when {
                    lapizCerca -> Rol.IGNORA
                    hoy.soloLapiz -> Rol.MUEVE
                    otrosDedos.isNotEmpty() -> {
                        // segundo dedo: lo que iba dibujando el primero se cancela y los dos mueven
                        for (id in otrosDedos.keys) g.roles[id] = Rol.MUEVE
                        termina(g, avisos, ocultos, ponOcultos, ponCursor, soloSiNadieBorra = false)
                        Rol.MUEVE
                    }
                    hoy.herramienta == Herramienta.BORRADOR -> Rol.BORRA
                    else -> Rol.DIBUJA
                }
            }
        }
        g.roles[c.id] = rol
        g.tipos[c.id] = c.type
        g.bajada[c.id] = c.position
        if (c.type != PointerType.Touch) g.soloDedos = false
    }
    g.maxDedos = maxOf(g.maxDedos, g.roles.count { (id, r) -> g.tipos[id] == PointerType.Touch && r != Rol.IGNORA })

    // ——— mover y hacer zoom ———
    val mueven = ev.changes.filter { g.roles[it.id] == Rol.MUEVE && it.pressed && it.previousPressed }
    if (mueven.isNotEmpty()) {
        val ahoraC = centro(mueven) { it.position }
        val antesC = centro(mueven) { it.previousPosition }
        val zoom = if (mueven.size >= 2) {
            val a = separacion(mueven, antesC) { it.previousPosition }
            val b = separacion(mueven, ahoraC) { it.position }
            if (a > 1f) b / a else 1f
        } else 1f
        vista.value = v.mueve(ahoraC.x - antesC.x, ahoraC.y - antesC.y)
            .zoom(zoom, ahoraC.x, ahoraC.y)
            .sujeta(ancho, alto, n.ancho, n.alto)
    }

    // ——— la goma ———
    for (c in ev.changes) {
        if (g.roles[c.id] != Rol.BORRA) continue
        ponCursor(if (c.pressed) c.position else null)
        val r = hoy.radioGoma / v.escala
        val a = Punto(v.aPaginaX(c.previousPosition.x), v.aPaginaY(c.previousPosition.y))
        val b = Punto(v.aPaginaX(c.position.x), v.aPaginaY(c.position.y))
        val ya = ocultos()
        val tocados = Goma.tocados(trazosVivos().filter { it !in ya }, a, b, r)
        if (tocados.isNotEmpty()) ponOcultos(ya + tocados)
    }

    // ——— consumir: lo que no dibuja no le llega a la tinta ———
    for (c in ev.changes) {
        val rol = g.roles[c.id] ?: continue
        val d = g.bajada[c.id]
        if (d != null && hypot(c.position.x - d.x, c.position.y - d.y) > holgura) g.movido = true
        if (rol != Rol.DIBUJA) c.consume()
    }

    // ——— quién termina ———
    var algunoSube = false
    for (c in ev.changes) {
        if (!c.changedToUpIgnoreConsumed() && c.pressed) continue
        if (g.roles.remove(c.id) != null) algunoSube = true
        g.tipos.remove(c.id)
        g.bajada.remove(c.id)
    }
    if (algunoSube) {
        termina(g, avisos, ocultos, ponOcultos, ponCursor, soloSiNadieBorra = true)
        if (g.roles.isEmpty()) {
            // toques rápidos sin mover: dos dedos deshacen, tres rehacen
            val rapido = ahora - g.inicio < 320
            if (g.soloDedos && rapido && !g.movido) {
                when (g.maxDedos) {
                    2 -> avisos.alDeshacer()
                    3 -> avisos.alRehacer()
                }
            }
        }
    }
}

/** Lo que la goma escondió se quita de verdad (cuando ya no queda ningún puntero borrando). */
private fun termina(
    g: Gestos,
    avisos: Avisos,
    ocultos: () -> Set<Trazo>,
    ponOcultos: (Set<Trazo>) -> Unit,
    ponCursor: (Offset?) -> Unit,
    soloSiNadieBorra: Boolean,
) {
    if (soloSiNadieBorra && g.roles.values.any { it == Rol.BORRA }) return
    ponCursor(null)
    val fuera = ocultos()
    if (fuera.isNotEmpty()) {
        avisos.alBorrar(fuera.toList())
        ponOcultos(emptySet())
    }
}

private inline fun centro(cs: List<PointerInputChange>, pos: (PointerInputChange) -> Offset): Offset {
    var x = 0f
    var y = 0f
    for (c in cs) { val p = pos(c); x += p.x; y += p.y }
    return Offset(x / cs.size, y / cs.size)
}

private inline fun separacion(cs: List<PointerInputChange>, centro: Offset, pos: (PointerInputChange) -> Offset): Float {
    var s = 0f
    for (c in cs) { val p = pos(c); s += hypot(p.x - centro.x, p.y - centro.y) }
    return s / cs.size
}
