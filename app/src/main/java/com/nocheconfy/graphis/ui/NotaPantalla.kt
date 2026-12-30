package com.nocheconfy.graphis.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.nocheconfy.graphis.modelo.AccionBoton
import com.nocheconfy.graphis.modelo.Aparato
import com.nocheconfy.graphis.modelo.Editor
import com.nocheconfy.graphis.modelo.Fondo
import com.nocheconfy.graphis.modelo.Herramienta
import com.nocheconfy.graphis.modelo.Muestra
import com.nocheconfy.graphis.modelo.Nota
import com.nocheconfy.graphis.modelo.Trazo
import com.nocheconfy.graphis.modelo.Vista
import com.nocheconfy.graphis.tinta.Pinceles
import com.nocheconfy.graphis.tinta.Tinta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Una página abierta: sus trazos, su historial y si hay algo sin guardar. */
private class Hoja(val indice: Int) {
    val trazos = ArrayList<Trazo>()
    val editor = Editor(trazos)
    var sucio = false
}

private enum class Ventanita { NADA, NOMBRE, FONDO, OPCIONES, COLORES, BORRAR_PAGINA, PINCEL, BOTON }

@Composable
fun NotaPantalla(graphis: Graphis, id: String, alVolver: () -> Unit) {
    val nota = graphis.nota(id)
    if (nota == null) {
        LaunchedEffect(Unit) { alVolver() }
        return
    }
    var pagina by rememberSaveable(id) { mutableIntStateOf(0) }
    if (pagina >= nota.paginas) pagina = nota.paginas - 1
    // sube al borrar una página: la página que entra en su sitio tiene el mismo número pero es otra
    var generacion by remember { mutableIntStateOf(0) }
    val hoja = remember(id, pagina, generacion) { Hoja(pagina) }
    val vista = remember(id, pagina, generacion) { mutableStateOf<Vista?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var cargada by remember(hoja) { mutableStateOf(false) }
    val miniPaginas = remember(id) { mutableStateMapOf<Int, ImageBitmap>() }
    var completa by rememberSaveable { mutableStateOf(false) }
    var ventana by remember { mutableStateOf(Ventanita.NADA) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var avisoMs by remember { mutableStateOf(4500L) }
    fun avisa(t: String, ms: Long = 4500L) {
        avisoMs = ms
        aviso = t
    }
    var tamLienzo by remember { mutableStateOf(IntSize.Zero) }
    // mientras se mueve el deslizador del grosor se ve en la hoja cómo de gordo queda
    var ajustandoGrosor by remember { mutableStateOf(false) }
    val alArrastrarGrosor = { v: Boolean -> ajustandoGrosor = v }

    fun guardaAhora(h: Hoja) {
        if (!h.sucio) return
        h.sucio = false
        val n = graphis.nota(id) ?: return
        val i = h.indice
        graphis.guarda(n, i, h.trazos) { bmp -> miniPaginas[i] = bmp.asImageBitmap() }
    }

    fun cambio() {
        hoja.sucio = true
        revision++
    }

    LaunchedEffect(hoja) {
        val t = graphis.leePagina(id, hoja.indice)
        // los Stroke de ink se preparan fuera de la pantalla: abrir una página llena no se nota
        withContext(Dispatchers.Default) { t.forEach { runCatching { Tinta.stroke(it) } } }
        hoja.trazos.clear()
        hoja.trazos.addAll(t)
        cargada = true
        revision++
    }
    // guardado automático: 600 ms después del último cambio
    LaunchedEffect(hoja, revision) {
        if (!hoja.sucio) return@LaunchedEffect
        delay(600)
        guardaAhora(hoja)
    }
    DisposableEffect(hoja) { onDispose { guardaAhora(hoja) } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { guardaAhora(hoja) }

    // pantalla completa: fuera también las barras del sistema
    val vistaAndroid = LocalView.current
    DisposableEffect(completa) {
        val w = vistaAndroid.context.actividad()?.window
        val control = w?.let { WindowCompat.getInsetsController(it, vistaAndroid) }
        if (control != null) {
            if (completa) {
                control.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                control.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                control.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose { if (completa) control?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    LaunchedEffect(aviso) {
        if (aviso != null) {
            delay(avisoMs)
            aviso = null
        }
    }

    // la primera vez que se nota el botón del lateral del lápiz: qué hace y dónde se cambia
    DisposableEffect(Unit) {
        BotonLapiz.alNotarlo = {
            if (!graphis.avisoBoton) {
                graphis.vistoAvisoBoton()
                avisa(
                    when (graphis.accionBoton) {
                        AccionBoton.BORRAR -> "Botón del lápiz: mientras lo mantienes, borras. Puedes cambiarlo en Más opciones."
                        AccionBoton.MOVER -> "Botón del lápiz: mientras lo mantienes, mueves la hoja. Puedes cambiarlo en Más opciones."
                        AccionBoton.NADA -> "Botón del lápiz: ahora no hace nada. Puedes darle un uso en Más opciones."
                    },
                    6000L,
                )
            }
        }
        onDispose { BotonLapiz.alNotarlo = null }
    }

    BackHandler {
        if (completa) completa = false else alVolver()
    }

    val herramienta = graphis.herramienta
    val color = graphis.color()
    val grosor = graphis.grosor()
    val radioGoma = graphis.grosor(Herramienta.BORRADOR)
    val puedeDeshacer = revision >= 0 && hoja.editor.puedeDeshacer
    val puedeRehacer = revision >= 0 && hoja.editor.puedeRehacer
    val deshaz = { if (hoja.editor.deshaz()) cambio() }
    val rehaz = { if (hoja.editor.rehaz()) cambio() }
    val ajusta = { vista.value = null }
    val zoomCentro = { f: Float ->
        val v = vista.value
        if (v != null) {
            vista.value = v.zoom(f, tamLienzo.width / 2f, tamLienzo.height / 2f)
                .sujeta(tamLienzo.width.toFloat(), tamLienzo.height.toFloat(), nota.ancho, nota.alto)
        }
    }
    val irA = { p: Int ->
        guardaAhora(hoja)
        pagina = p.coerceIn(0, nota.paginas - 1)
    }

    val lienzo: @Composable (Modifier) -> Unit = { m ->
        Box(m.onSizeChanged { tamLienzo = it }) {
            Lienzo(
                nota = nota,
                trazos = hoja.trazos,
                revision = revision,
                vista = vista,
                herramienta = herramienta,
                color = color,
                grosor = grosor,
                radioGoma = radioGoma,
                soloLapiz = graphis.soloLapiz,
                accionBoton = graphis.accionBoton,
                alVerLapiz = {
                    if (!graphis.avisoLapiz) {
                        graphis.vistoAvisoLapiz()
                        graphis.ponSoloLapiz(true)
                        avisa("Lápiz detectado: ahora solo dibuja el lápiz y con los dedos mueves la hoja.")
                    }
                },
                alDibujar = { hoja.editor.pon(it); cambio() },
                alBorrar = { if (hoja.editor.quita(it) > 0) cambio() },
                alDeshacer = deshaz,
                alRehacer = rehaz,
                modifier = Modifier.fillMaxSize(),
            )
            if (!cargada) {
                // mientras se lee la página no se puede dibujar encima
                Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } })
            }
            if (ajustandoGrosor) VistaGrosor(graphis, vista.value?.escala ?: 1f, Modifier.align(Alignment.Center))
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Tema.negro)) {
        val ancho = maxWidth
        if (completa) {
            lienzo(Modifier.fillMaxSize())
            PantallaCompleta(
                graphis = graphis,
                nota = nota,
                vista = vista.value,
                tamLienzo = tamLienzo,
                miniatura = miniPaginas[pagina],
                puedeDeshacer = puedeDeshacer,
                puedeRehacer = puedeRehacer,
                alSalir = { completa = false },
                alDeshacer = deshaz,
                alRehacer = rehaz,
                alZoom = zoomCentro,
                alAjustar = ajusta,
                alMasColores = { ventana = Ventanita.COLORES },
                alPincel = { ventana = Ventanita.PINCEL },
                alArrastrarGrosor = alArrastrarGrosor,
                alSoloLapiz = {
                    val v = !graphis.soloLapiz
                    graphis.ponSoloLapiz(v)
                    avisa(
                        if (v) "Solo dibuja el lápiz. Con los dedos mueves la hoja y haces zoom."
                        else "Ahora los dedos también dibujan.",
                        2500L,
                    )
                },
                estrecha = ancho < 720.dp,
            )
        } else {
            val ancha = ancho >= 1100.dp
            val media = ancho >= 720.dp
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                BarraNota(
                    graphis = graphis,
                    nota = nota,
                    pagina = pagina,
                    conHerramientas = ancha,
                    conSoloLapiz = media,
                    puedeDeshacer = puedeDeshacer,
                    puedeRehacer = puedeRehacer,
                    alVolver = alVolver,
                    alNombre = { ventana = Ventanita.NOMBRE },
                    alDeshacer = deshaz,
                    alRehacer = rehaz,
                    alFondo = { ventana = Ventanita.FONDO },
                    alCompleta = { completa = true },
                    alOpciones = { ventana = Ventanita.OPCIONES },
                    alPincel = { ventana = Ventanita.PINCEL },
                )
                if (!media) FilaHerramientas(graphis, alMasColores = { ventana = Ventanita.COLORES }, alPincel = { ventana = Ventanita.PINCEL })
                Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (media) {
                        RielIzquierdo(
                            graphis,
                            conHerramientas = !ancha,
                            alMasColores = { ventana = Ventanita.COLORES },
                            alPincel = { ventana = Ventanita.PINCEL },
                            alArrastrarGrosor = alArrastrarGrosor,
                        )
                    }
                    lienzo(Modifier.weight(1f).fillMaxHeight())
                    if (media) {
                        RielPaginas(
                            graphis = graphis,
                            nota = nota,
                            pagina = pagina,
                            miniaturas = miniPaginas,
                            porcentaje = vista.value?.porcentaje ?: 100,
                            alElegir = irA,
                            alAnadir = {
                                guardaAhora(hoja)
                                pagina = graphis.anadePagina(id)
                            },
                            alAjustar = ajusta,
                        )
                    }
                }
            }
        }

        aviso?.let { t ->
            Box(
                Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(start = 16.dp, end = 16.dp, bottom = if (completa) 96.dp else 24.dp)
                    .widthIn(max = 520.dp)
                    .shadow(10.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(Tema.encima)
                    .clickable { aviso = null }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) { Texto(t, Tema.estilo(15.sp, 500)) }
        }
    }

    when (ventana) {
        Ventanita.NADA -> Unit
        Ventanita.NOMBRE -> VentanaNombre(
            titulo = "Cambiar el nombre",
            inicial = nota.titulo,
            alCerrar = { ventana = Ventanita.NADA },
            alGuardar = { graphis.cambia(nota.copy(titulo = it.trim().ifEmpty { nota.titulo })); ventana = Ventanita.NADA },
        )
        Ventanita.FONDO -> Ventana("Fondo de las páginas", alCerrar = { ventana = Ventanita.NADA }) {
            Fondo.entries.forEach { f ->
                Opcion(
                    texto = f.nombre + if (f == nota.fondo) "  · elegido" else "",
                    icono = if (f == nota.fondo) Iconos.listo else Iconos.fondo,
                    alPulsar = {
                        if (f != nota.fondo) {
                            graphis.cambia(nota.copy(fondo = f))
                            miniPaginas.clear()
                            graphis.rehazMiniatura(id)
                        }
                        ventana = Ventanita.NADA
                    },
                )
            }
        }
        Ventanita.COLORES -> VentanaColores(graphis, alCerrar = { ventana = Ventanita.NADA })
        Ventanita.PINCEL -> VentanaPincel(graphis, alCerrar = { ventana = Ventanita.NADA })
        Ventanita.BOTON -> Ventana("Botón del lápiz", alCerrar = { ventana = Ventanita.NADA }) {
            Texto("Mantén pulsado el botón del lateral del lápiz mientras tocas la hoja.", Tema.estilo(15.sp, color = Tema.textoSuave))
            AccionBoton.entries.forEach { a ->
                Opcion(
                    texto = a.nombre + if (a == graphis.accionBoton) "  · elegido" else "",
                    icono = if (a == graphis.accionBoton) Iconos.listo else when (a) {
                        AccionBoton.BORRAR -> Iconos.herramienta.getValue(Herramienta.BORRADOR)
                        AccionBoton.MOVER -> Iconos.dedos
                        AccionBoton.NADA -> Iconos.herramienta.getValue(Herramienta.PLUMA)
                    },
                    alPulsar = { graphis.ponAccionBoton(a); ventana = Ventanita.NADA },
                )
            }
            Texto(graphis.accionBoton.explica, Tema.pequeno)
        }
        Ventanita.OPCIONES -> Ventana("Página ${pagina + 1} de ${nota.paginas}", alCerrar = { ventana = Ventanita.NADA }) {
            Opcion("Añadir una página", Iconos.mas, {
                guardaAhora(hoja)
                pagina = graphis.anadePagina(id)
                ventana = Ventanita.NADA
            })
            if (LocalConfiguration.current.screenWidthDp < 720) {
                Opcion("Pantalla completa", Iconos.pantallaCompleta, { completa = true; ventana = Ventanita.NADA })
                Opcion("Página anterior", Iconos.atras, { irA(pagina - 1); ventana = Ventanita.NADA }, habilitada = pagina > 0)
                Opcion("Página siguiente", Iconos.pagina, { irA(pagina + 1); ventana = Ventanita.NADA }, habilitada = pagina < nota.paginas - 1)
                Opcion(
                    if (graphis.soloLapiz) "Que los dedos también dibujen" else "Que solo dibuje el lápiz",
                    if (graphis.soloLapiz) Iconos.dedos else Iconos.herramienta.getValue(Herramienta.LAPIZ),
                    { graphis.ponSoloLapiz(!graphis.soloLapiz); ventana = Ventanita.NADA },
                )
            }
            Opcion("Botón del lápiz: ${graphis.accionBoton.nombre}", Iconos.botonLapiz, { ventana = Ventanita.BOTON })
            Opcion("Cambiar el nombre", Iconos.pagina, { ventana = Ventanita.NOMBRE })
            Opcion("Vaciar esta página", Iconos.herramienta.getValue(Herramienta.BORRADOR), {
                if (hoja.editor.vacia() > 0) cambio()
                ventana = Ventanita.NADA
            }, habilitada = hoja.trazos.isNotEmpty())
            Opcion("Borrar esta página", Iconos.papelera, { ventana = Ventanita.BORRAR_PAGINA }, peligro = true, habilitada = nota.paginas > 1)
        }
        Ventanita.BORRAR_PAGINA -> Ventana("¿Borrar la página ${pagina + 1}?", alCerrar = { ventana = Ventanita.NADA }) {
            Texto("Se quita la página con todo lo que tiene. Esto no se puede deshacer.", Tema.estilo(15.sp, color = Tema.textoSuave))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                Boton("Cancelar", { ventana = Ventanita.NADA })
                Boton("Borrar la página", {
                    val p = pagina
                    hoja.sucio = false
                    graphis.quitaPagina(id, p)
                    miniPaginas.clear()
                    pagina = p.coerceAtMost(nota.paginas - 2).coerceAtLeast(0)
                    generacion++
                    ventana = Ventanita.NADA
                }, peligro = true)
            }
        }
    }
}

// ——— la barra de arriba ———

@Composable
private fun BarraNota(
    graphis: Graphis,
    nota: Nota,
    pagina: Int,
    conHerramientas: Boolean,
    conSoloLapiz: Boolean,
    puedeDeshacer: Boolean,
    puedeRehacer: Boolean,
    alVolver: () -> Unit,
    alNombre: () -> Unit,
    alDeshacer: () -> Unit,
    alRehacer: () -> Unit,
    alFondo: () -> Unit,
    alCompleta: () -> Unit,
    alOpciones: () -> Unit,
    alPincel: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(64.dp).background(Tema.panel).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BotonIcono(Iconos.atras, "Volver a la biblioteca", alVolver)
        Column(
            (if (conHerramientas) Modifier.widthIn(max = 200.dp) else Modifier.weight(1f))
                .clip(RoundedCornerShape(10.dp))
                .clickable(role = Role.Button, onClick = alNombre)
                .semantics { contentDescription = "Cambiar el nombre de la nota" }
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Texto(nota.titulo, Tema.fuerte, lineas = 1)
            Texto("Página ${pagina + 1} de ${nota.paginas}", Tema.pequeno, lineas = 1)
        }
        if (conHerramientas) {
            Spacer(Modifier.weight(1f))
            Herramientas(graphis, vertical = false, alPincel = alPincel)
            Spacer(Modifier.weight(1f))
        }
        if (conSoloLapiz) {
            Pastilla(
                texto = if (graphis.soloLapiz) "Solo lápiz" else "Dedo y lápiz",
                activa = graphis.soloLapiz,
                alPulsar = { graphis.ponSoloLapiz(!graphis.soloLapiz) },
                icono = if (graphis.soloLapiz) Iconos.herramienta.getValue(Herramienta.LAPIZ) else Iconos.dedos,
            )
        }
        BotonIcono(Iconos.deshacer, "Deshacer", alDeshacer, habilitado = puedeDeshacer)
        BotonIcono(Iconos.rehacer, "Rehacer", alRehacer, habilitado = puedeRehacer)
        if (conSoloLapiz) BotonIcono(Iconos.fondo, "Fondo de las páginas", alFondo)
        if (conSoloLapiz) BotonIcono(Iconos.pantallaCompleta, "Pantalla completa", alCompleta)
        BotonIcono(Iconos.masOpciones, "Más opciones", alOpciones)
    }
}

/**
 * Las siete herramientas en su pastilla (en fila en la barra, en columna en el riel o en pantalla completa).
 * Tocar la que ya está elegida abre su ventana: cómo pinta y los tres grosores.
 */
@Composable
private fun Herramientas(graphis: Graphis, vertical: Boolean, alPincel: () -> Unit, fondo: Color = Tema.tarjeta) {
    val botones: @Composable () -> Unit = {
        Herramienta.entries.forEach { h ->
            val elegida = graphis.herramienta == h
            BotonIcono(
                Iconos.herramienta.getValue(h),
                if (elegida) "${h.nombre}: grosor y cómo pinta" else h.nombre,
                { if (elegida) alPincel() else graphis.elige(h) },
                activo = elegida,
            )
        }
    }
    if (vertical) {
        Column(
            Modifier.clip(RoundedCornerShape(16.dp)).background(fondo).padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { botones() }
    } else {
        Row(
            Modifier.clip(RoundedCornerShape(16.dp)).background(fondo).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) { botones() }
    }
}

// ——— grosores y colores ———

private val NOMBRES_GROSOR = listOf("Fino", "Medio", "Grueso")
private val PUNTOS_GROSOR = listOf(7.dp, 11.dp, 17.dp)

/** En el móvil no cabe el deslizador: un botón con el grosor de ahora que abre la ventana del pincel. */
@Composable
private fun BotonGrosor(graphis: Graphis, alPulsar: () -> Unit) {
    val h = graphis.herramienta
    val g = graphis.grosor()
    val punto = 6.dp + 16.dp * h.posicionDe(g)
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = alPulsar)
            .semantics { contentDescription = "Grosor ${h.numero(g)}. Pulsa para cambiarlo" },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(punto).clip(RoundedCornerShape(50)).background(Tema.texto))
    }
}

/** Cómo pinta la herramienta elegida: un trazo de muestra que cambia mientras se mueve el grosor. */
@Composable
private fun VentanaPincel(graphis: Graphis, alCerrar: () -> Unit) {
    val h = graphis.herramienta
    val g = graphis.grosor(h)
    Ventana(h.nombre, alCerrar) {
        Texto(h.descripcion, Tema.estilo(15.sp, color = Tema.textoSuave))
        if (h.dibuja) MuestraPincel(h, graphis.color(h), g, Modifier.fillMaxWidth().height(96.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Texto("Grosor", Tema.estilo(14.sp, 600), lineas = 1)
            DeslizadorGrosor(graphis, vertical = false, modifier = Modifier.weight(1f).height(44.dp))
            Texto("${h.numero(g)}", Tema.estilo(15.sp, 600), modifier = Modifier.widthIn(min = 32.dp), lineas = 1)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 0..2) {
                val activo = graphis.nivel(h) == i
                Row(
                    Modifier.clip(RoundedCornerShape(12.dp))
                        .background(if (activo) Tema.encima else Color.Transparent)
                        .clickable(role = Role.Button) { graphis.eligeNivel(i) }
                        .semantics { contentDescription = NOMBRES_GROSOR[i] + if (activo) ", elegido" else "" }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(PUNTOS_GROSOR[i]).clip(RoundedCornerShape(50)).background(Tema.texto))
                    Texto(NOMBRES_GROSOR[i], Tema.estilo(14.sp, 500), lineas = 1)
                }
            }
        }
    }
}

/** Un trazo de muestra pintado con el pincel de verdad, sobre papel. */
@Composable
private fun MuestraPincel(h: Herramienta, color: Int, grosor: Float, modifier: Modifier = Modifier) {
    val trazo = remember(h, color, grosor) {
        val t = Trazo(h, color, grosor, Aparato.LAPIZ, Muestra.ondas())
        runCatching { Tinta.strokeCon(t, Pinceles.brocha(h, color, grosor)) }.getOrNull()
    }
    Canvas(modifier.clip(RoundedCornerShape(10.dp)).background(Tema.papel)) {
        val s = trazo ?: return@Canvas
        // las ondas miden 336 × 56 unidades; el margen cabe el grosor más gordo de la herramienta
        // (y es fijo: al mover el deslizador la muestra engorda de verdad, no cambia de zoom)
        val margen = h.maximo * (if (h == Herramienta.PINCEL) 0.95f else 0.55f)
        val ancho = 336f + 2f * margen
        val alto = 56f + 2f * margen
        val e = minOf(size.width / ancho, size.height / alto)
        val m = android.graphics.Matrix().apply {
            setScale(e, e)
            postTranslate((size.width - 336f * e) / 2f, (size.height - 56f * e) / 2f)
        }
        drawIntoCanvas { cc ->
            val c = cc.nativeCanvas
            c.save()
            c.concat(m)
            runCatching { Tinta.pintor.draw(c, s, m) }
            c.restore()
        }
    }
}

@Composable
private fun Colores(graphis: Graphis, cuantos: Int = 6) {
    val elegido = if (graphis.herramienta.dibuja) graphis.color() else null
    Tema.coloresLienzo.take(cuantos).forEach { (c, nombre) ->
        Muestra(c, elegida = elegido == c, nombre = nombre, alPulsar = { graphis.eligeColor(c) })
    }
}

@Composable
private fun BotonMasColores(graphis: Graphis, alPulsar: () -> Unit) {
    // si el color elegido no es de los seis, se ve aquí
    val propio = graphis.color().takeIf { c -> graphis.herramienta.dibuja && Tema.coloresLienzo.none { it.first == c } }
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = alPulsar)
            .semantics { contentDescription = "Más colores" },
        contentAlignment = Alignment.Center,
    ) {
        if (propio != null) {
            Box(Modifier.size(30.dp).clip(RoundedCornerShape(50)).background(Tema.texto).padding(2.dp).clip(RoundedCornerShape(50)).background(Tema.panel).padding(3.dp).clip(RoundedCornerShape(50)).background(Color(propio)))
        } else {
            Canvas(Modifier.size(26.dp)) {
                // una rueda de seis colores: se entiende sin palabras
                val tonos = listOf(0xFFE0573B, 0xFFE0A93B, 0xFF5FA86B, 0xFF2F9CC9, 0xFF5A82F0, 0xFFB53F80)
                tonos.forEachIndexed { i, t ->
                    drawArc(Color(t), startAngle = -90f + i * 60f, sweepAngle = 60f, useCenter = true)
                }
                drawCircle(Tema.panel, radius = size.minDimension * 0.22f)
            }
        }
    }
}

@Composable
private fun Separador(vertical: Boolean) {
    if (vertical) Box(Modifier.padding(vertical = 6.dp).width(26.dp).height(2.dp).background(Tema.raya))
    else Box(Modifier.padding(horizontal = 6.dp).width(2.dp).height(26.dp).background(Tema.raya))
}

@Composable
private fun RielIzquierdo(
    graphis: Graphis,
    conHerramientas: Boolean,
    alMasColores: () -> Unit,
    alPincel: () -> Unit,
    alArrastrarGrosor: (Boolean) -> Unit,
) {
    Column(
        Modifier.padding(start = 10.dp, end = 6.dp).width(60.dp)
            .clip(RoundedCornerShape(16.dp)).background(Tema.panel)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (conHerramientas) {
            Herramientas(graphis, vertical = true, alPincel = alPincel, fondo = Color.Transparent)
            Separador(vertical = true)
        }
        DeslizadorGrosor(graphis, vertical = true, modifier = Modifier.size(44.dp, 170.dp), alArrastrar = alArrastrarGrosor)
        NumeroGrosor(graphis, alPincel)
        Separador(vertical = true)
        Colores(graphis)
        BotonMasColores(graphis, alMasColores)
    }
}

/** En el móvil: todo en una fila que se desliza, debajo de la barra. */
@Composable
private fun FilaHerramientas(graphis: Graphis, alMasColores: () -> Unit, alPincel: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Tema.panel).horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Herramientas(graphis, vertical = false, alPincel = alPincel)
        Separador(vertical = false)
        BotonGrosor(graphis, alPincel)
        Separador(vertical = false)
        Colores(graphis)
        BotonMasColores(graphis, alMasColores)
    }
}

@Composable
private fun VentanaColores(graphis: Graphis, alCerrar: () -> Unit) {
    Ventana("Más colores", alCerrar) {
        val elegido = graphis.color()
        Tema.paleta.chunked(6).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                fila.forEach { c -> Muestra(c, elegida = c == elegido, nombre = nombreColor(c), alPulsar = { graphis.eligeColor(c); alCerrar() }, tam = 28.dp) }
            }
        }
        if (graphis.recientes.isNotEmpty()) {
            Texto("Usados hace poco", Tema.pequeno)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                graphis.recientes.forEach { c -> Muestra(c, elegida = c == elegido, nombre = nombreColor(c), alPulsar = { graphis.eligeColor(c); alCerrar() }, tam = 28.dp) }
            }
        }
    }
}

private fun nombreColor(c: Int): String =
    Tema.coloresLienzo.firstOrNull { it.first == c }?.second ?: "Color #%06X".format(c and 0xFFFFFF)

// ——— la columna de páginas ———

@Composable
private fun RielPaginas(
    graphis: Graphis,
    nota: Nota,
    pagina: Int,
    miniaturas: MutableMap<Int, ImageBitmap>,
    porcentaje: Int,
    alElegir: (Int) -> Unit,
    alAnadir: () -> Unit,
    alAjustar: () -> Unit,
) {
    val lista = rememberLazyListState()
    LaunchedEffect(pagina) { lista.animateScrollToItem(pagina) }
    Column(
        Modifier.width(104.dp).fillMaxHeight().padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Texto("Páginas", Tema.pequeno)
        LazyColumn(
            Modifier.weight(1f),
            state = lista,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(nota.paginas) { i ->
                LaunchedEffect(i, nota.fondo, miniaturas[i] == null) {
                    if (miniaturas[i] == null) graphis.miniaturaPagina(nota, i)?.let { miniaturas[i] = it.asImageBitmap() }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        Modifier.padding(4.dp).width(72.dp).aspectRatio(nota.ancho / nota.alto)
                            .then(if (i == pagina) Modifier.border(2.dp, Tema.acento, RoundedCornerShape(5.dp)).padding(4.dp) else Modifier)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Tema.papel)
                            .clickable(role = Role.Button) { alElegir(i) }
                            .semantics { contentDescription = "Página ${i + 1}" },
                    ) {
                        miniaturas[i]?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                    }
                    Texto("${i + 1}", Tema.estilo(12.sp, color = if (i == pagina) Tema.texto else Tema.textoGris))
                }
            }
            item { BotonIcono(Iconos.mas, "Añadir una página", alAnadir, fondo = Tema.tarjeta) }
        }
        Box(
            Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = alAjustar)
                .semantics { contentDescription = "Zoom al $porcentaje %. Pulsa para ver la página entera" }
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) { Texto("$porcentaje %", Tema.estilo(13.sp, 500, Tema.textoSuave)) }
    }
}

// ——— pantalla completa ———

@Composable
private fun Flotante(modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    Box(
        modifier.shadow(12.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(Tema.tarjeta),
    ) { contenido() }
}

@Composable
private fun PantallaCompleta(
    graphis: Graphis,
    nota: Nota,
    vista: Vista?,
    tamLienzo: IntSize,
    miniatura: ImageBitmap?,
    puedeDeshacer: Boolean,
    puedeRehacer: Boolean,
    alSalir: () -> Unit,
    alDeshacer: () -> Unit,
    alRehacer: () -> Unit,
    alZoom: (Float) -> Unit,
    alAjustar: () -> Unit,
    alMasColores: () -> Unit,
    alPincel: () -> Unit,
    alArrastrarGrosor: (Boolean) -> Unit,
    alSoloLapiz: () -> Unit,
    estrecha: Boolean,
) {
    val porcentaje = vista?.porcentaje ?: 100
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp)) {
        val altoPantalla = maxHeight
        // el grosor a la izquierda, a media altura: a mano sin tapar las barras de arriba y de abajo
        Flotante(Modifier.align(Alignment.CenterStart)) {
            Column(Modifier.padding(vertical = 8.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                DeslizadorGrosor(
                    graphis,
                    vertical = true,
                    modifier = Modifier.size(44.dp, minOf(220.dp, altoPantalla * 0.34f)),
                    alArrastrar = alArrastrarGrosor,
                )
                NumeroGrosor(graphis, alPincel)
            }
        }

        Flotante(Modifier.align(Alignment.TopStart)) {
            Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BotonIcono(Iconos.salirPantallaCompleta, "Salir de la pantalla completa", alSalir)
                Texto(nota.titulo, Tema.estilo(15.sp, 600), lineas = 1, modifier = Modifier.widthIn(max = if (estrecha) 120.dp else 260.dp))
                Texto("$porcentaje %", Tema.estilo(14.sp, color = Tema.textoGris))
                Separador(vertical = false)
                // «Solo lápiz» en un botón pequeño: encendido se ve el lápiz, apagado la mano
                BotonIcono(
                    if (graphis.soloLapiz) Iconos.herramienta.getValue(Herramienta.LAPIZ) else Iconos.dedos,
                    if (graphis.soloLapiz) "Solo dibuja el lápiz. Pulsa para que los dedos también dibujen" else "Los dedos también dibujan. Pulsa para que solo dibuje el lápiz",
                    alSoloLapiz,
                    activo = graphis.soloLapiz,
                )
            }
        }

        // arriba a la derecha y sin llegar al mapa de la página (que va abajo a la derecha)
        Flotante(Modifier.align(Alignment.TopEnd).padding(bottom = if (estrecha) 84.dp else 168.dp)) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Herramientas(graphis, vertical = true, alPincel = alPincel, fondo = Color.Transparent)
                Separador(vertical = true)
                Colores(graphis, cuantos = 4)
                BotonMasColores(graphis, alMasColores)
            }
        }

        Flotante(Modifier.align(Alignment.BottomCenter)) {
            Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                BotonIcono(Iconos.deshacer, "Deshacer", alDeshacer, habilitado = puedeDeshacer)
                BotonIcono(Iconos.rehacer, "Rehacer", alRehacer, habilitado = puedeRehacer)
                Separador(vertical = false)
                BotonIcono(Iconos.menos, "Alejar", { alZoom(1f / 1.6f) })
                Texto("$porcentaje %", Tema.estilo(15.sp, 600), modifier = Modifier.widthIn(min = 64.dp))
                BotonIcono(Iconos.mas, "Acercar", { alZoom(1.6f) })
                Boton(if (estrecha) "Entera" else "Ver la página entera", alAjustar)
            }
        }

        if (vista != null && tamLienzo.width > 0) {
            val l = vista.aPaginaX(0f).coerceAtLeast(0f)
            val t = vista.aPaginaY(0f).coerceAtLeast(0f)
            val r = vista.aPaginaX(tamLienzo.width.toFloat()).coerceAtMost(nota.ancho)
            val b = vista.aPaginaY(tamLienzo.height.toFloat()).coerceAtMost(nota.alto)
            val parcial = r > l && b > t && (l > 0f || t > 0f || r < nota.ancho || b < nota.alto)
            if (parcial && !estrecha) {
                Flotante(Modifier.align(Alignment.BottomEnd)) {
                    Box(
                        // como mucho 166 × 120: con la hoja vertical el mapa es más estrecho, no más alto
                        Modifier.padding(12.dp).then(if (nota.horizontal) Modifier.width(166.dp) else Modifier.height(120.dp))
                            .aspectRatio(nota.ancho / nota.alto)
                            .clip(RoundedCornerShape(3.dp)).background(Tema.papel)
                            .semantics { contentDescription = "Mapa de la página: el recuadro es lo que se ve" },
                    ) {
                        miniatura?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                        Canvas(Modifier.fillMaxSize()) {
                            val e = size.width / nota.ancho
                            val azul = Color(0xFF2F5BD3)
                            drawRect(azul.copy(alpha = 0.12f), Offset(l * e, t * e), Size((r - l) * e, (b - t) * e))
                            drawRect(azul, Offset(l * e, t * e), Size((r - l) * e, (b - t) * e), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VentanaNombre(titulo: String, inicial: String, alCerrar: () -> Unit, alGuardar: (String) -> Unit, boton: String = "Guardar") {
    var texto by remember { mutableStateOf(inicial) }
    Ventana(titulo, alCerrar) {
        Campo(texto, { texto = it.take(80) }, "Nombre", Modifier.fillMaxWidth(), alListo = { alGuardar(texto) }, enfocar = true, fondo = Tema.encima)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            Boton("Cancelar", alCerrar)
            Boton(boton, { alGuardar(texto) }, principal = true)
        }
    }
}

private fun Context.actividad(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
