package com.nocheconfy.graphis.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.graphis.R
import com.nocheconfy.graphis.modelo.Biblioteca
import com.nocheconfy.graphis.modelo.Carpeta
import com.nocheconfy.graphis.modelo.FormatoArchivo
import com.nocheconfy.graphis.modelo.Nota
import com.nocheconfy.graphis.modelo.TipoCuaderno
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** Qué parte de la biblioteca se ve. Se guarda como texto: «todas», «favoritas», «papelera» o «c:<id>». */
private sealed interface Seccion {
    data object Todas : Seccion
    data object Favoritas : Seccion
    data object Papelera : Seccion
    data class DeCarpeta(val id: String) : Seccion

    val clave: String
        get() = when (this) {
            Todas -> "todas"
            Favoritas -> "favoritas"
            Papelera -> "papelera"
            is DeCarpeta -> "c:$id"
        }

    companion object {
        fun de(clave: String): Seccion = when {
            clave == "favoritas" -> Favoritas
            clave == "papelera" -> Papelera
            clave.startsWith("c:") -> DeCarpeta(clave.removePrefix("c:"))
            else -> Todas
        }
    }
}

private sealed interface Dialogo {
    data object NuevaNota : Dialogo
    /** Un cuaderno nuevo; si viene de «Mover a», las notas de [mover] se meten en él. */
    data class NuevaCarpeta(val tipo: TipoCuaderno, val mover: Set<String> = emptySet()) : Dialogo
    data object VaciarPapelera : Dialogo
    data class DeNota(val id: String) : Dialogo
    data class Renombrar(val id: String) : Dialogo
    data class Mover(val ids: Set<String>) : Dialogo
    data class Compartir(val ids: Set<String>) : Dialogo
    data class BorrarNotas(val ids: Set<String>) : Dialogo
    data class DeCarpeta(val id: String) : Dialogo
    data class RenombrarCarpeta(val id: String) : Dialogo
}

private val cotejo: Collator = Collator.getInstance(Locale.forLanguageTag("es")).apply { strength = Collator.PRIMARY }

private fun sinAcentos(s: String) =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase(Locale.ROOT)

private fun String.conMayuscula() = replaceFirstChar { it.titlecase(Locale.forLanguageTag("es")) }

@Composable
fun BibliotecaPantalla(graphis: Graphis, alAbrir: (String) -> Unit) {
    var clave by rememberSaveable { mutableStateOf("todas") }
    val seccion = Seccion.de(clave).let { s ->
        // si el cuaderno ya no existe, a «Todas»
        if (s is Seccion.DeCarpeta && graphis.estanteria.carpetas.none { it.id == s.id }) Seccion.Todas else s
    }
    var busca by rememberSaveable { mutableStateOf("") }
    var porNombre by rememberSaveable { mutableStateOf(false) }
    var enLista by rememberSaveable { mutableStateOf(false) }
    var dialogo by remember { mutableStateOf<Dialogo?>(null) }
    var elegidas by remember { mutableStateOf(emptySet<String>()) }

    val e = graphis.estanteria
    val vivas = e.notas.filter { it.papelera == null }
    val enSeccion = when (seccion) {
        Seccion.Todas -> vivas
        Seccion.Favoritas -> vivas.filter { it.favorita }
        Seccion.Papelera -> e.notas.filter { it.papelera != null }
        is Seccion.DeCarpeta -> vivas.filter { it.carpeta == seccion.id }
    }
    val q = sinAcentos(busca.trim())
    val vistas = enSeccion
        .filter { q.isEmpty() || sinAcentos(it.titulo).contains(q) }
        .let { l -> if (porNombre) l.sortedWith { a, b -> cotejo.compare(a.titulo, b.titulo) } else l.sortedByDescending { it.cambiada } }

    // Selección: solo cuenta lo que se ve (una nota borrada o movida fuera deja de estar marcada).
    val idsVistas = vistas.map { it.id }.toSet()
    val marcadas = elegidas intersect idsVistas
    val eligiendo = marcadas.isNotEmpty()
    LaunchedEffect(seccion.clave) { elegidas = emptySet() }
    BackHandler(enabled = eligiendo) { elegidas = emptySet() }
    val alterna: (String) -> Unit = { id -> elegidas = if (id in marcadas) marcadas - id else marcadas + id }
    val soltar = { elegidas = emptySet() }

    val titulo = when (seccion) {
        Seccion.Todas -> "Todas las notas"
        Seccion.Favoritas -> "Favoritas"
        Seccion.Papelera -> "Papelera"
        is Seccion.DeCarpeta -> e.carpetas.firstOrNull { it.id == seccion.id }?.nombre ?: "Cuaderno"
    }
    val opcionesCuaderno: (() -> Unit)? = (seccion as? Seccion.DeCarpeta)?.let { s -> { dialogo = Dialogo.DeCarpeta(s.id) } }

    val acciones = @Composable {
        Acciones(
            notas = vistas.filter { it.id in marcadas },
            enPapelera = seccion == Seccion.Papelera,
            alMover = { dialogo = Dialogo.Mover(marcadas) },
            alCompartir = { dialogo = Dialogo.Compartir(marcadas) },
            alFavoritas = { v -> graphis.marcaFavoritas(marcadas, v); soltar() },
            alRenombrar = { dialogo = Dialogo.Renombrar(marcadas.first()) },
            alPapelera = { graphis.aPapelera(marcadas); soltar() },
            alRestaurar = { graphis.restaura(marcadas); soltar() },
            alBorrar = { dialogo = Dialogo.BorrarNotas(marcadas) },
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Tema.negro)) {
        val ancha = maxWidth >= 840.dp
        Row(Modifier.fillMaxSize()) {
            if (ancha) {
                Lateral(
                    graphis = graphis,
                    seccion = seccion,
                    alElegir = { clave = it.clave },
                    alNuevaNota = { dialogo = Dialogo.NuevaNota },
                    alNuevaCarpeta = { dialogo = Dialogo.NuevaCarpeta(it) },
                    alCarpeta = { dialogo = Dialogo.DeCarpeta(it) },
                )
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = if (ancha) 32.dp else 18.dp)
                    .padding(top = if (ancha) 26.dp else 14.dp),
                verticalArrangement = Arrangement.spacedBy(if (ancha) 20.dp else 14.dp),
            ) {
                if (ancha) {
                    // la misma altura con y sin selección: las notas no saltan al mantener pulsada una
                    Row(Modifier.height(46.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (eligiendo) {
                            Cuenta(marcadas.size, alSalir = soltar, grande = true)
                            Box(Modifier.weight(1f)) { acciones() }
                            Boton(if (marcadas.size == vistas.size) "Quitar todas" else "Elegir todas", {
                                elegidas = if (marcadas.size == vistas.size) emptySet() else idsVistas
                            })
                        } else {
                            Texto(titulo, Tema.titulo, Modifier.semantics { heading() }.widthIn(max = 420.dp), lineas = 1)
                            if (opcionesCuaderno != null) BotonIcono(Iconos.masOpciones, "Opciones del cuaderno", opcionesCuaderno, tam = 40.dp, color = Tema.textoSuave)
                            Texto(cuantas(enSeccion.size), Tema.estilo(15.sp, color = Tema.textoGris))
                            Spacer(Modifier.weight(1f))
                            Campo(busca, { busca = it }, "Buscar por nombre", Modifier.width(300.dp), icono = Iconos.buscar)
                            BotonIcono(if (enLista) Iconos.cuadricula else Iconos.lista, if (enLista) "Ver en cuadrícula" else "Ver en lista", { enLista = !enLista }, fondo = Tema.tarjeta)
                            Boton(if (porNombre) "Por nombre" else "Más recientes", { porNombre = !porNombre })
                        }
                    }
                } else {
                    Row(Modifier.height(46.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (eligiendo) {
                            Cuenta(marcadas.size, alSalir = soltar, grande = false)
                            Spacer(Modifier.weight(1f))
                            Boton(if (marcadas.size == vistas.size) "Quitar todas" else "Elegir todas", {
                                elegidas = if (marcadas.size == vistas.size) emptySet() else idsVistas
                            })
                        } else {
                            Logo()
                            Spacer(Modifier.weight(1f))
                            BotonIcono(if (enLista) Iconos.cuadricula else Iconos.lista, if (enLista) "Ver en cuadrícula" else "Ver en lista", { enLista = !enLista }, fondo = Tema.tarjeta)
                            Boton("Nueva", { dialogo = Dialogo.NuevaNota }, principal = true, icono = Iconos.mas)
                        }
                    }
                    if (eligiendo) {
                        Box(Modifier.fillMaxWidth().height(46.dp)) { acciones() }
                    } else {
                        Campo(busca, { busca = it }, "Buscar por nombre", Modifier.fillMaxWidth(), icono = Iconos.buscar)
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pastilla("Todas", seccion == Seccion.Todas, { clave = "todas" })
                        Pastilla("Favoritas", seccion == Seccion.Favoritas, { clave = "favoritas" })
                        (e.cuadernos(TipoCuaderno.ASIGNATURA) + e.cuadernos(TipoCuaderno.PERSONAL)).forEach { c ->
                            Pastilla(c.nombre, seccion == Seccion.DeCarpeta(c.id), { clave = "c:${c.id}" })
                        }
                        Pastilla("Cuaderno", false, { dialogo = Dialogo.NuevaCarpeta(TipoCuaderno.ASIGNATURA) }, icono = Iconos.mas)
                        Pastilla("Papelera", seccion == Seccion.Papelera, { clave = "papelera" })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        // el título se corta antes que el botón de orden, que va siempre al borde
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Texto(titulo, Tema.tituloPequeno, Modifier.weight(1f, fill = false).semantics { heading() }, lineas = 1)
                            if (opcionesCuaderno != null) BotonIcono(Iconos.masOpciones, "Opciones del cuaderno", opcionesCuaderno, tam = 40.dp, color = Tema.textoSuave)
                        }
                        Boton(if (porNombre) "Por nombre" else "Recientes", { porNombre = !porNombre })
                    }
                }
                if (seccion == Seccion.Papelera && enSeccion.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Texto("Lo que lleva aquí 30 días se borra solo.", Tema.estilo(15.sp, color = Tema.textoSuave), Modifier.weight(1f))
                        Boton("Vaciar la papelera", { dialogo = Dialogo.VaciarPapelera }, peligro = true)
                    }
                }

                if (vistas.isEmpty()) {
                    Vacio(seccion, busca.trim(), alNueva = { dialogo = Dialogo.NuevaNota })
                } else {
                    LazyVerticalGrid(
                        columns = if (enLista) GridCells.Fixed(1) else GridCells.Adaptive(if (ancha) 190.dp else 150.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalArrangement = Arrangement.spacedBy(if (enLista) 6.dp else 22.dp),
                    ) {
                        items(vistas, key = { it.id }) { n ->
                            val carpeta = n.carpeta?.let { id -> e.carpetas.firstOrNull { it.id == id } }
                            val meta = metaDe(n, carpeta, seccion)
                            val alPulsar = {
                                if (eligiendo) alterna(n.id) else abre(graphis, n, alAbrir) { dialogo = Dialogo.DeNota(n.id) }
                            }
                            val alMantener = { alterna(n.id) }
                            if (enLista) {
                                FilaNota(graphis, n, meta, eligiendo, n.id in marcadas, alPulsar, alMantener, alMenu = { dialogo = Dialogo.DeNota(n.id) })
                            } else {
                                TarjetaNota(graphis, n, meta, eligiendo, n.id in marcadas, alPulsar, alMantener)
                            }
                        }
                        if (!enLista) item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(8.dp)) }
                    }
                }
            }
        }
    }

    Dialogos(
        graphis, dialogo, seccion,
        alCerrar = { dialogo = null },
        alCambiar = { dialogo = it },
        alAbrir = alAbrir,
        alIrA = { clave = it.clave },
        alSoltar = soltar,
        alElegir = { elegidas = setOf(it) },
    )
}

/** Una nota de la papelera no se abre: se ofrece restaurarla. */
private fun abre(graphis: Graphis, n: Nota, alAbrir: (String) -> Unit, enPapelera: () -> Unit) {
    if (n.papelera != null) enPapelera() else alAbrir(n.id)
}

private fun cuantas(n: Int) = if (n == 1) "1\u00A0nota" else "$n\u00A0notas"

private fun metaDe(n: Nota, carpeta: Carpeta?, seccion: Seccion): String {
    if (n.papelera != null) {
        val quedan = ((n.papelera + Biblioteca.PAPELERA_MS - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0)
        return if (quedan <= 1) "Se borra mañana" else "Se borra en $quedan días"
    }
    val partes = mutableListOf(Graphis.cuando(n.cambiada).conMayuscula())
    if (carpeta != null && seccion !is Seccion.DeCarpeta) partes += carpeta.nombre
    // con espacio duro: el número no se queda solo al final de la línea («1» y «página» abajo)
    partes += if (n.paginas == 1) "1\u00A0página" else "${n.paginas}\u00A0páginas"
    return partes.joinToString(" · ")
}

@Composable
private fun Logo() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(Tema.activo), contentAlignment = Alignment.Center) {
            Image(painterResource(R.drawable.icono_pluma), null, Modifier.size(34.dp))
        }
        Texto("Graphis", Tema.estilo(21.sp, 700, espacio = Tema.titulo.letterSpacing))
    }
}

/** «✕  3 seleccionadas»: el principio de la barra de selección. */
@Composable
private fun Cuenta(n: Int, alSalir: () -> Unit, grande: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BotonIcono(Iconos.cerrar, "Salir de la selección", alSalir, fondo = Tema.tarjeta)
        Texto(
            if (n == 1) "1 seleccionada" else "$n seleccionadas",
            if (grande) Tema.tituloPequeno else Tema.estilo(18.sp, 700),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            lineas = 1,
        )
    }
}

/** Lo que se puede hacer con las notas marcadas. En la papelera, solo restaurarlas o borrarlas. */
@Composable
private fun Acciones(
    notas: List<Nota>,
    enPapelera: Boolean,
    alMover: () -> Unit,
    alCompartir: () -> Unit,
    alFavoritas: (Boolean) -> Unit,
    alRenombrar: () -> Unit,
    alPapelera: () -> Unit,
    alRestaurar: () -> Unit,
    alBorrar: () -> Unit,
) {
    BoxWithConstraints {
        // «Mover a» y «Compartir» siempre con su nombre; el resto, si no cabe, solo con el icono
        val compacta = maxWidth < 860.dp
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (enPapelera) {
                Boton("Restaurar", alRestaurar, icono = Iconos.restaurar)
                Boton("Borrar para siempre", alBorrar, icono = Iconos.papelera, peligro = true)
            } else {
                val todasFavoritas = notas.isNotEmpty() && notas.all { it.favorita }
                val favorita = if (todasFavoritas) "Quitar de favoritas" else "Marcar como favorita"
                Boton("Mover a", alMover, icono = Iconos.carpeta)
                Boton("Compartir", alCompartir, icono = Iconos.compartir)
                if (compacta) {
                    BotonIcono(Iconos.estrella, favorita, { alFavoritas(!todasFavoritas) }, fondo = Tema.activo, tam = 46.dp, activo = todasFavoritas)
                    if (notas.size == 1) BotonIcono(Iconos.lapizFino, "Cambiar el nombre", alRenombrar, fondo = Tema.activo, tam = 46.dp)
                    BotonIcono(Iconos.papelera, "Mandar a la papelera", alPapelera, fondo = Tema.activo, color = Tema.peligro, tam = 46.dp)
                } else {
                    Boton(if (todasFavoritas) "Quitar de favoritas" else "Favorita", { alFavoritas(!todasFavoritas) }, icono = Iconos.estrella)
                    if (notas.size == 1) Boton("Cambiar el nombre", alRenombrar, icono = Iconos.lapizFino)
                    Boton("Papelera", alPapelera, icono = Iconos.papelera, peligro = true)
                }
            }
        }
    }
}

@Composable
private fun Lateral(
    graphis: Graphis,
    seccion: Seccion,
    alElegir: (Seccion) -> Unit,
    alNuevaNota: () -> Unit,
    alNuevaCarpeta: (TipoCuaderno) -> Unit,
    alCarpeta: (String) -> Unit,
) {
    val e = graphis.estanteria
    val vivas = e.notas.filter { it.papelera == null }
    Column(
        Modifier.width(248.dp).fillMaxHeight().background(Tema.panel)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.padding(start = 8.dp, bottom = 14.dp)) { Logo() }
        Boton("Nueva nota", alNuevaNota, Modifier.fillMaxWidth().height(48.dp), principal = true, icono = Iconos.mas)
        Spacer(Modifier.height(8.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Entrada("Todas las notas", vivas.size, seccion == Seccion.Todas, { alElegir(Seccion.Todas) })
            Entrada("Favoritas", vivas.count { it.favorita }, seccion == Seccion.Favoritas, { alElegir(Seccion.Favoritas) })
            TipoCuaderno.entries.forEach { tipo ->
                val nuevo = if (tipo == TipoCuaderno.ASIGNATURA) "Nueva asignatura" else "Nuevo cuaderno personal"
                Row(Modifier.padding(start = 12.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Texto(tipo.grupo, Tema.estilo(13.sp, color = Tema.textoGris), Modifier.weight(1f).semantics { heading() })
                    BotonIcono(Iconos.mas, nuevo, { alNuevaCarpeta(tipo) }, tam = 36.dp, color = Tema.textoSuave)
                }
                val suyos = e.cuadernos(tipo)
                if (suyos.isEmpty()) {
                    Texto(
                        if (tipo == TipoCuaderno.ASIGNATURA) "Un cuaderno para cada asignatura: créalo con el +." else "Para lo que no es de clase: ideas, dibujos, listas.",
                        Tema.estilo(13.sp, color = Tema.textoGris), Modifier.padding(horizontal = 12.dp),
                    )
                }
                suyos.forEach { c ->
                    Entrada(
                        c.nombre, vivas.count { it.carpeta == c.id }, seccion == Seccion.DeCarpeta(c.id),
                        { alElegir(Seccion.DeCarpeta(c.id)) }, color = Color(c.color), alMantener = { alCarpeta(c.id) },
                    )
                }
            }
        }
        Entrada("Papelera", e.notas.count { it.papelera != null }.takeIf { it > 0 }, seccion == Seccion.Papelera, { alElegir(Seccion.Papelera) }, icono = Iconos.papelera)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Entrada(
    texto: String,
    cuenta: Int?,
    activa: Boolean,
    alPulsar: () -> Unit,
    color: Color? = null,
    icono: ImageVector? = null,
    alMantener: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(12.dp))
            .background(if (activa) Tema.activo else Color.Transparent)
            .combinedClickable(role = Role.Button, onClick = alPulsar, onLongClick = alMantener, onLongClickLabel = if (alMantener != null) "Opciones del cuaderno" else null)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (color != null) Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        if (icono != null) Icono(icono, Tema.textoSuave, 18.dp)
        Texto(texto, Tema.estilo(16.sp, if (activa) 600 else 400), Modifier.weight(1f), lineas = 1)
        if (cuenta != null) Texto("$cuenta", Tema.estilo(14.sp, 500, Tema.textoGris))
    }
}

@Composable
private fun Miniatura(graphis: Graphis, n: Nota, modifier: Modifier = Modifier) {
    var imagen by remember(n.id) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(n.id, graphis.miniaturas) {
        val f = graphis.biblioteca.miniatura(n.id)
        val leida = withContext(Dispatchers.IO) {
            runCatching { if (f.exists()) BitmapFactory.decodeFile(f.path)?.asImageBitmap() else null }.getOrNull()
        }
        imagen = leida
    }
    Box(modifier.background(Tema.papel), contentAlignment = Alignment.Center) {
        imagen?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
    }
}

/** El círculo de la selección: vacío mientras se elige, relleno de azul con la marca si está elegida. */
@Composable
private fun Circulo(elegida: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier.size(28.dp).clip(CircleShape)
            .background(if (elegida) Tema.acento else Color.White.copy(alpha = 0.92f))
            .border(2.dp, if (elegida) Tema.acento else Color(0xFF8A8A90), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (elegida) Icono(Iconos.listo, Tema.sobreAcento, 18.dp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TarjetaNota(graphis: Graphis, n: Nota, meta: String, eligiendo: Boolean, elegida: Boolean, alPulsar: () -> Unit, alMantener: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                role = if (eligiendo) Role.Checkbox else Role.Button,
                onClick = alPulsar,
                onLongClick = alMantener,
                onLongClickLabel = if (elegida) "Quitar de la selección" else "Seleccionar",
            )
            .semantics { if (eligiendo) selected = elegida },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box {
            val forma = RoundedCornerShape(14.dp)
            Miniatura(
                graphis, n,
                Modifier.fillMaxWidth().aspectRatio(1f).clip(forma)
                    .then(if (elegida) Modifier.border(3.dp, Tema.acento, forma) else Modifier),
            )
            if (eligiendo) Circulo(elegida, Modifier.align(Alignment.TopStart).padding(10.dp))
            if (n.favorita) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(8.dp).size(30.dp).clip(RoundedCornerShape(50)).background(Tema.negro.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center,
                ) { Icono(Iconos.estrella, Tema.texto, 16.dp) }
            }
        }
        // El margen de abajo deja la última línea fuera de la esquina redondeada de la tarjeta, que si no recorta las letras con cola (la p de «página»).
        Column(Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(n.titulo, Tema.estilo(15.sp, 600), lineas = 1)
            Texto(meta, Tema.pequeno, lineas = 2)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilaNota(graphis: Graphis, n: Nota, meta: String, eligiendo: Boolean, elegida: Boolean, alPulsar: () -> Unit, alMantener: () -> Unit, alMenu: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (elegida) Tema.activo else Tema.panel)
            .combinedClickable(
                role = if (eligiendo) Role.Checkbox else Role.Button,
                onClick = alPulsar,
                onLongClick = alMantener,
                onLongClickLabel = if (elegida) "Quitar de la selección" else "Seleccionar",
            )
            .semantics { if (eligiendo) selected = elegida }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (eligiendo) Circulo(elegida, Modifier.padding(start = 4.dp))
        Miniatura(graphis, n, Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(n.titulo, Tema.estilo(16.sp, 600), lineas = 1)
            Texto(meta, Tema.pequeno, lineas = 1)
        }
        if (n.favorita) Icono(Iconos.estrella, Tema.textoSuave, 18.dp)
        if (!eligiendo) BotonIcono(Iconos.masOpciones, "Opciones de ${n.titulo}", alMenu)
    }
}

@Composable
private fun Vacio(seccion: Seccion, busca: String, alNueva: () -> Unit) {
    val (titulo, texto) = when {
        busca.isNotEmpty() -> "Nada con «$busca»" to "Prueba con otra palabra del nombre de la nota."
        seccion == Seccion.Todas -> "Aún no tienes notas" to "Crea la primera: una hoja en blanco para escribir o dibujar con el lápiz."
        seccion == Seccion.Favoritas -> "Sin favoritas" to "Mantén pulsada una nota y márcala como favorita para tenerla aquí a mano."
        seccion == Seccion.Papelera -> "La papelera está vacía" to "Lo que mandes aquí se puede recuperar durante 30 días."
        else -> "Este cuaderno está vacío" to "Mantén pulsadas tus notas y elige «Mover a» para traerlas, o crea una nueva."
    }
    Column(Modifier.fillMaxWidth().padding(top = 60.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icono(if (seccion == Seccion.Papelera) Iconos.papelera else Iconos.pagina, Tema.textoGris, 40.dp)
        Texto(titulo, Tema.tituloPequeno.copy(textAlign = TextAlign.Center))
        Texto(texto, Tema.estilo(15.sp, color = Tema.textoSuave).copy(textAlign = TextAlign.Center), Modifier.widthIn(max = 420.dp))
        if (busca.isEmpty() && (seccion == Seccion.Todas || seccion is Seccion.DeCarpeta)) {
            Spacer(Modifier.height(4.dp))
            Boton("Nueva nota", alNueva, principal = true, icono = Iconos.mas)
        }
    }
}

private fun nombreNuevo(nombre: String, tipo: TipoCuaderno) =
    nombre.trim().ifEmpty { if (tipo == TipoCuaderno.ASIGNATURA) "Asignatura" else "Cuaderno" }

@Composable
private fun Dialogos(
    graphis: Graphis,
    dialogo: Dialogo?,
    seccion: Seccion,
    alCerrar: () -> Unit,
    alCambiar: (Dialogo) -> Unit,
    alAbrir: (String) -> Unit,
    alIrA: (Seccion) -> Unit,
    alSoltar: () -> Unit,
    alElegir: (String) -> Unit,
) {
    when (dialogo) {
        null -> Unit
        Dialogo.NuevaNota -> Ventana("Nueva nota", alCerrar) {
            val carpeta = (seccion as? Seccion.DeCarpeta)?.id
            Opcion("Hoja horizontal", Iconos.hojaHorizontal, {
                val n = graphis.nuevaNota(horizontal = true, carpeta = carpeta)
                alCerrar(); alAbrir(n.id)
            })
            Opcion("Hoja vertical", Iconos.pagina, {
                val n = graphis.nuevaNota(horizontal = false, carpeta = carpeta)
                alCerrar(); alAbrir(n.id)
            })
            carpeta?.let { id -> graphis.estanteria.carpetas.firstOrNull { it.id == id } }?.let {
                Texto("Se guarda en «${it.nombre}».", Tema.pequeno)
            }
        }
        is Dialogo.NuevaCarpeta -> {
            val color = Tema.coloresCarpeta[graphis.estanteria.carpetas.size % Tema.coloresCarpeta.size]
            VentanaCarpeta("Nuevo cuaderno", "", color, dialogo.tipo, "Crear", alCerrar) { nombre, elegido, tipo ->
                val c = graphis.nuevaCarpeta(nombreNuevo(nombre, tipo), elegido, tipo)
                if (dialogo.mover.isNotEmpty()) {
                    graphis.mueve(dialogo.mover, c.id)
                    alSoltar()
                }
                alCerrar(); alIrA(Seccion.DeCarpeta(c.id))
            }
        }
        Dialogo.VaciarPapelera -> Confirma(
            "¿Vaciar la papelera?",
            "Las notas de la papelera se borran para siempre.",
            "Vaciar", alCerrar,
        ) { graphis.vaciaPapelera(); alCerrar() }
        is Dialogo.DeNota -> {
            val n = graphis.nota(dialogo.id) ?: return alCerrar()
            Ventana(n.titulo, alCerrar) {
                if (n.papelera != null) {
                    Opcion("Restaurar", Iconos.restaurar, { graphis.restaura(n.id); alCerrar() })
                    Opcion("Borrar para siempre", Iconos.papelera, { alCambiar(Dialogo.BorrarNotas(setOf(n.id))) }, peligro = true)
                } else {
                    Opcion("Abrir", Iconos.pagina, { alCerrar(); alAbrir(n.id) })
                    Opcion("Seleccionar varias", Iconos.listo, { alCerrar(); alElegir(n.id) })
                    Opcion("Cambiar el nombre", Iconos.lapizFino, { alCambiar(Dialogo.Renombrar(n.id)) })
                    Opcion(if (n.favorita) "Quitar de favoritas" else "Marcar como favorita", Iconos.estrella, {
                        graphis.cambia(n.copy(favorita = !n.favorita)); alCerrar()
                    })
                    Opcion("Mover a un cuaderno", Iconos.carpeta, { alCambiar(Dialogo.Mover(setOf(n.id))) })
                    Opcion("Compartir", Iconos.compartir, { alCambiar(Dialogo.Compartir(setOf(n.id))) })
                    Opcion("Mandar a la papelera", Iconos.papelera, { graphis.aPapelera(n.id); alCerrar() }, peligro = true)
                }
            }
        }
        is Dialogo.Renombrar -> {
            val n = graphis.nota(dialogo.id) ?: return alCerrar()
            VentanaNombre("Cambiar el nombre", n.titulo, alCerrar, alGuardar = {
                graphis.cambia(n.copy(titulo = it.trim().ifEmpty { n.titulo })); alSoltar(); alCerrar()
            })
        }
        is Dialogo.Mover -> {
            val notas = dialogo.ids.mapNotNull { graphis.nota(it) }
            if (notas.isEmpty()) return alCerrar()
            VentanaMover(
                graphis, notas, alCerrar,
                alMover = { carpeta -> graphis.mueve(dialogo.ids, carpeta); alSoltar(); alCerrar() },
                alNuevo = { tipo -> alCambiar(Dialogo.NuevaCarpeta(tipo, dialogo.ids)) },
            )
        }
        is Dialogo.Compartir -> {
            val notas = dialogo.ids.mapNotNull { graphis.nota(it) }.sortedByDescending { it.cambiada }
            if (notas.isEmpty()) return alCerrar()
            VentanaCompartir(graphis, notas, alCerrar, alHecho = { alSoltar(); alCerrar() })
        }
        is Dialogo.BorrarNotas -> {
            val notas = dialogo.ids.mapNotNull { graphis.nota(it) }
            if (notas.isEmpty()) return alCerrar()
            val pregunta = if (notas.size == 1) "¿Borrar «${notas[0].titulo}» para siempre?" else "¿Borrar ${notas.size} notas para siempre?"
            Confirma(pregunta, "No se puede recuperar.", "Borrar", alCerrar) {
                graphis.borraParaSiempre(dialogo.ids); alSoltar(); alCerrar()
            }
        }
        is Dialogo.DeCarpeta -> {
            val c = graphis.estanteria.carpetas.firstOrNull { it.id == dialogo.id } ?: return alCerrar()
            Ventana(c.nombre, alCerrar) {
                Opcion("Cambiar el nombre, el color o el tipo", Iconos.lapizFino, { alCambiar(Dialogo.RenombrarCarpeta(c.id)) })
                Opcion("Borrar el cuaderno", Iconos.papelera, {
                    graphis.borraCarpeta(c.id); alCerrar(); alIrA(Seccion.Todas)
                }, peligro = true)
                Texto("Al borrar el cuaderno sus notas no se borran: se quedan sin cuaderno.", Tema.pequeno)
            }
        }
        is Dialogo.RenombrarCarpeta -> {
            val c = graphis.estanteria.carpetas.firstOrNull { it.id == dialogo.id } ?: return alCerrar()
            VentanaCarpeta("Cuaderno", c.nombre, c.color, c.tipo, "Guardar", alCerrar) { nombre, color, tipo ->
                graphis.cambiaCarpeta(c.copy(nombre = nombre.trim().ifEmpty { c.nombre }, color = color, tipo = tipo)); alCerrar()
            }
        }
    }
}

/** «Mover a»: sin cuaderno, los de asignatura y los personales, cada grupo con su «nuevo». */
@Composable
private fun VentanaMover(graphis: Graphis, notas: List<Nota>, alCerrar: () -> Unit, alMover: (String?) -> Unit, alNuevo: (TipoCuaderno) -> Unit) {
    val e = graphis.estanteria
    // «Aquí» solo si todas las notas ya están en ese sitio
    val todasEn = notas.map { it.carpeta }.distinct().singleOrNull()
    val todasEnAlgo = notas.map { it.carpeta }.distinct().size == 1
    val titulo = if (notas.size == 1) "Mover «${notas[0].titulo}»" else "Mover ${notas.size} notas"
    Ventana(titulo, alCerrar) {
        FilaCuaderno("Sin cuaderno", Iconos.pagina, Tema.texto, todasEnAlgo && todasEn == null) { alMover(null) }
        TipoCuaderno.entries.forEach { tipo ->
            Texto(tipo.grupo, Tema.estilo(13.sp, 600, Tema.textoGris), Modifier.padding(start = 12.dp, top = 6.dp).semantics { heading() })
            e.cuadernos(tipo).forEach { c ->
                FilaCuaderno(c.nombre, if (tipo == TipoCuaderno.ASIGNATURA) Iconos.asignatura else Iconos.carpeta, Color(c.color), todasEnAlgo && todasEn == c.id) { alMover(c.id) }
            }
            Opcion(if (tipo == TipoCuaderno.ASIGNATURA) "Nueva asignatura" else "Nuevo cuaderno personal", Iconos.mas, { alNuevo(tipo) })
        }
    }
}

@Composable
private fun FilaCuaderno(nombre: String, icono: ImageVector, color: Color, aqui: Boolean, alPulsar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(12.dp))
            .background(if (aqui) Tema.encima else Color.Transparent)
            .clickable(role = Role.Button, onClick = alPulsar)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icono(icono, color, 20.dp)
        Texto(nombre, Tema.estilo(Tema.normal.fontSize, 500), Modifier.weight(1f), lineas = 1)
        if (aqui) Texto("Está aquí", Tema.pequeno)
    }
}

/** Compartir: elegir PDF, PNG o JPG (y juntar varias notas en un PDF) y abrir la hoja de compartir de Android. */
@Composable
private fun VentanaCompartir(graphis: Graphis, notas: List<Nota>, alCerrar: () -> Unit, alHecho: () -> Unit) {
    val context = LocalContext.current
    val alcance = rememberCoroutineScope()
    var formato by rememberSaveable { mutableStateOf(FormatoArchivo.PDF) }
    var juntar by rememberSaveable { mutableStateOf(true) }
    var preparando by remember { mutableStateOf(false) }
    var fallo by remember { mutableStateOf<String?>(null) }
    val varias = notas.size > 1
    val unPdf = formato == FormatoArchivo.PDF && varias && juntar
    val archivos = when {
        formato == FormatoArchivo.PDF -> if (unPdf) 1 else notas.size
        else -> notas.sumOf { it.paginas.coerceAtLeast(1) }
    }
    val titulo = if (varias) "Compartir ${notas.size} notas" else "Compartir «${notas[0].titulo}»"
    // el PDF de varias se llama como su cuaderno si todas son del mismo
    val cuaderno = notas.map { it.carpeta }.distinct().singleOrNull()?.let { id -> graphis.estanteria.carpetas.firstOrNull { it.id == id } }
    val nombreJunto = cuaderno?.nombre ?: "Notas de Graphis"

    Ventana(titulo, { if (!preparando) alCerrar() }) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FormatoArchivo.entries.forEach { f ->
                Pastilla(f.nombre, f == formato, { formato = f; fallo = null }, fondo = Tema.encima)
            }
        }
        Texto(formato.explica, Tema.estilo(15.sp, color = Tema.textoSuave))
        if (formato == FormatoArchivo.PDF && varias) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .toggleable(value = juntar, role = Role.Checkbox, onValueChange = { juntar = it })
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(24.dp).clip(RoundedCornerShape(7.dp))
                        .background(if (juntar) Tema.acento else Color.Transparent)
                        .border(2.dp, if (juntar) Tema.acento else Tema.textoGris, RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center,
                ) { if (juntar) Icono(Iconos.listo, Tema.sobreAcento, 16.dp) }
                Column(Modifier.weight(1f)) {
                    Texto("Juntarlas en un solo PDF", Tema.estilo(16.sp, 500))
                    Texto(if (juntar) "«$nombreJunto.pdf», una nota detrás de otra" else "Un PDF por cada nota", Tema.pequeno)
                }
            }
        }
        Texto(if (archivos == 1) "Se manda 1 archivo." else "Se mandan $archivos archivos.", Tema.pequeno)
        fallo?.let { Texto(it, Tema.estilo(15.sp, color = Tema.peligro)) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            Boton("Cancelar", { if (!preparando) alCerrar() })
            Boton(if (preparando) "Preparando…" else "Compartir", {
                if (!preparando) {
                    preparando = true
                    fallo = null
                    alcance.launch {
                        val hechos = runCatching { graphis.exporta(notas, formato, unPdf, nombreJunto, Compartir.carpeta(context)) }
                        preparando = false
                        hechos.onSuccess { lista ->
                            if (lista.isEmpty()) {
                                fallo = "No hay nada que mandar."
                            } else {
                                val enviado = runCatching { Compartir.envia(context, lista, formato.tipo, titulo) }
                                if (enviado.isSuccess) alHecho() else fallo = "No hay ninguna app para recibirlo."
                            }
                        }.onFailure { fallo = "No se ha podido preparar el archivo." }
                    }
                }
            }, principal = true, icono = Iconos.compartir)
        }
    }
}

@Composable
private fun VentanaCarpeta(
    titulo: String,
    nombre: String,
    color: Int,
    tipo: TipoCuaderno,
    boton: String,
    alCerrar: () -> Unit,
    alGuardar: (String, Int, TipoCuaderno) -> Unit,
) {
    var texto by remember { mutableStateOf(nombre) }
    var elegido by remember { mutableStateOf(color) }
    var clase by remember { mutableStateOf(tipo) }
    Ventana(titulo, alCerrar) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TipoCuaderno.entries.forEach { t ->
                Pastilla(t.uno, t == clase, { clase = t }, icono = if (t == TipoCuaderno.ASIGNATURA) Iconos.asignatura else Iconos.carpeta, fondo = Tema.encima)
            }
        }
        Campo(
            texto, { texto = it.take(40) },
            if (clase == TipoCuaderno.ASIGNATURA) "Nombre de la asignatura" else "Nombre del cuaderno",
            Modifier.fillMaxWidth(), alListo = { alGuardar(texto, elegido, clase) }, enfocar = true, fondo = Tema.encima,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Tema.coloresCarpeta.forEach { c -> Muestra(c, c == elegido, "Color del cuaderno", { elegido = c }, tam = 24.dp) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            Boton("Cancelar", alCerrar)
            Boton(boton, { alGuardar(texto, elegido, clase) }, principal = true)
        }
    }
}

@Composable
private fun Confirma(titulo: String, texto: String, boton: String, alCerrar: () -> Unit, alSi: () -> Unit) {
    Ventana(titulo, alCerrar) {
        Texto(texto, Tema.estilo(15.sp, color = Tema.textoSuave))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            Boton("Cancelar", alCerrar)
            Boton(boton, alSi, peligro = true)
        }
    }
}
