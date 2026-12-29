package com.nocheconfy.kora.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kora.R
import com.nocheconfy.kora.modelo.Biblioteca
import com.nocheconfy.kora.modelo.Carpeta
import com.nocheconfy.kora.modelo.Nota
import kotlinx.coroutines.Dispatchers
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
    data object NuevaCarpeta : Dialogo
    data object VaciarPapelera : Dialogo
    data class DeNota(val id: String) : Dialogo
    data class Renombrar(val id: String) : Dialogo
    data class Mover(val id: String) : Dialogo
    data class BorrarNota(val id: String) : Dialogo
    data class DeCarpeta(val id: String) : Dialogo
    data class RenombrarCarpeta(val id: String) : Dialogo
}

private val cotejo: Collator = Collator.getInstance(Locale.forLanguageTag("es")).apply { strength = Collator.PRIMARY }

private fun sinAcentos(s: String) =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase(Locale.ROOT)

private fun String.conMayuscula() = replaceFirstChar { it.titlecase(Locale.forLanguageTag("es")) }

@Composable
fun BibliotecaPantalla(kora: Kora, alAbrir: (String) -> Unit) {
    var clave by rememberSaveable { mutableStateOf("todas") }
    val seccion = Seccion.de(clave).let { s ->
        // si la carpeta ya no existe, a «Todas»
        if (s is Seccion.DeCarpeta && kora.estanteria.carpetas.none { it.id == s.id }) Seccion.Todas else s
    }
    var busca by rememberSaveable { mutableStateOf("") }
    var porNombre by rememberSaveable { mutableStateOf(false) }
    var enLista by rememberSaveable { mutableStateOf(false) }
    var dialogo by remember { mutableStateOf<Dialogo?>(null) }

    val e = kora.estanteria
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

    val titulo = when (seccion) {
        Seccion.Todas -> "Todas las notas"
        Seccion.Favoritas -> "Favoritas"
        Seccion.Papelera -> "Papelera"
        is Seccion.DeCarpeta -> e.carpetas.firstOrNull { it.id == seccion.id }?.nombre ?: "Carpeta"
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Tema.negro)) {
        val ancha = maxWidth >= 840.dp
        Row(Modifier.fillMaxSize()) {
            if (ancha) {
                Lateral(
                    kora = kora,
                    seccion = seccion,
                    alElegir = { clave = it.clave },
                    alNuevaNota = { dialogo = Dialogo.NuevaNota },
                    alNuevaCarpeta = { dialogo = Dialogo.NuevaCarpeta },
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Texto(titulo, Tema.titulo, Modifier.semantics { heading() }.widthIn(max = 420.dp), lineas = 1)
                        Texto(cuantas(enSeccion.size), Tema.estilo(15.sp, color = Tema.textoGris))
                        Spacer(Modifier.weight(1f))
                        Campo(busca, { busca = it }, "Buscar por nombre", Modifier.width(300.dp), icono = Iconos.buscar)
                        BotonIcono(if (enLista) Iconos.cuadricula else Iconos.lista, if (enLista) "Ver en cuadrícula" else "Ver en lista", { enLista = !enLista }, fondo = Tema.tarjeta)
                        Boton(if (porNombre) "Por nombre" else "Más recientes", { porNombre = !porNombre })
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Logo()
                        Spacer(Modifier.weight(1f))
                        BotonIcono(if (enLista) Iconos.cuadricula else Iconos.lista, if (enLista) "Ver en cuadrícula" else "Ver en lista", { enLista = !enLista }, fondo = Tema.tarjeta)
                        Boton("Nueva", { dialogo = Dialogo.NuevaNota }, principal = true, icono = Iconos.mas)
                    }
                    Campo(busca, { busca = it }, "Buscar por nombre", Modifier.fillMaxWidth(), icono = Iconos.buscar)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pastilla("Todas", seccion == Seccion.Todas, { clave = "todas" })
                        Pastilla("Favoritas", seccion == Seccion.Favoritas, { clave = "favoritas" })
                        e.carpetas.forEach { c -> Pastilla(c.nombre, seccion == Seccion.DeCarpeta(c.id), { clave = "c:${c.id}" }) }
                        Pastilla("Carpeta", false, { dialogo = Dialogo.NuevaCarpeta }, icono = Iconos.mas)
                        Pastilla("Papelera", seccion == Seccion.Papelera, { clave = "papelera" })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Texto(titulo, Tema.tituloPequeno, Modifier.weight(1f).semantics { heading() }, lineas = 1)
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
                            if (enLista) {
                                FilaNota(kora, n, meta, alAbrir = { abre(kora, n, alAbrir) { dialogo = Dialogo.DeNota(n.id) } }, alMenu = { dialogo = Dialogo.DeNota(n.id) })
                            } else {
                                TarjetaNota(kora, n, meta, alAbrir = { abre(kora, n, alAbrir) { dialogo = Dialogo.DeNota(n.id) } }, alMenu = { dialogo = Dialogo.DeNota(n.id) })
                            }
                        }
                        if (!enLista) item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(8.dp)) }
                    }
                }
            }
        }
    }

    Dialogos(kora, dialogo, seccion, alCerrar = { dialogo = null }, alCambiar = { dialogo = it }, alAbrir = alAbrir, alIrA = { clave = it.clave })
}

/** Una nota de la papelera no se abre: se ofrece restaurarla. */
private fun abre(kora: Kora, n: Nota, alAbrir: (String) -> Unit, enPapelera: () -> Unit) {
    if (n.papelera != null) enPapelera() else alAbrir(n.id)
}

private fun cuantas(n: Int) = if (n == 1) "1 nota" else "$n notas"

private fun metaDe(n: Nota, carpeta: Carpeta?, seccion: Seccion): String {
    if (n.papelera != null) {
        val quedan = ((n.papelera + Biblioteca.PAPELERA_MS - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0)
        return if (quedan <= 1) "Se borra mañana" else "Se borra en $quedan días"
    }
    val partes = mutableListOf(Kora.cuando(n.cambiada).conMayuscula())
    if (carpeta != null && seccion !is Seccion.DeCarpeta) partes += carpeta.nombre
    partes += if (n.paginas == 1) "1 página" else "${n.paginas} páginas"
    return partes.joinToString(" · ")
}

@Composable
private fun Logo() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(Tema.activo), contentAlignment = Alignment.Center) {
            Image(painterResource(R.drawable.icono_trazo), null, Modifier.size(34.dp))
        }
        Texto("Kora", Tema.estilo(21.sp, 700, espacio = Tema.titulo.letterSpacing))
    }
}

@Composable
private fun Lateral(
    kora: Kora,
    seccion: Seccion,
    alElegir: (Seccion) -> Unit,
    alNuevaNota: () -> Unit,
    alNuevaCarpeta: () -> Unit,
    alCarpeta: (String) -> Unit,
) {
    val e = kora.estanteria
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
            Row(Modifier.padding(start = 12.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Texto("Carpetas", Tema.estilo(13.sp, color = Tema.textoGris), Modifier.weight(1f))
                BotonIcono(Iconos.mas, "Nueva carpeta", alNuevaCarpeta, tam = 36.dp, color = Tema.textoSuave)
            }
            if (e.carpetas.isEmpty()) {
                Texto("Agrupa tus notas en carpetas con el +.", Tema.estilo(13.sp, color = Tema.textoGris), Modifier.padding(horizontal = 12.dp))
            }
            e.carpetas.forEach { c ->
                Entrada(
                    c.nombre, vivas.count { it.carpeta == c.id }, seccion == Seccion.DeCarpeta(c.id),
                    { alElegir(Seccion.DeCarpeta(c.id)) }, color = Color(c.color), alMantener = { alCarpeta(c.id) },
                )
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
            .combinedClickable(role = Role.Button, onClick = alPulsar, onLongClick = alMantener, onLongClickLabel = if (alMantener != null) "Opciones de la carpeta" else null)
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
private fun Miniatura(kora: Kora, n: Nota, modifier: Modifier = Modifier) {
    var imagen by remember(n.id) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(n.id, kora.miniaturas) {
        val f = kora.biblioteca.miniatura(n.id)
        val leida = withContext(Dispatchers.IO) {
            runCatching { if (f.exists()) BitmapFactory.decodeFile(f.path)?.asImageBitmap() else null }.getOrNull()
        }
        imagen = leida
    }
    Box(modifier.background(Tema.papel), contentAlignment = Alignment.Center) {
        imagen?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TarjetaNota(kora: Kora, n: Nota, meta: String, alAbrir: () -> Unit, alMenu: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(16.dp))
            .combinedClickable(role = Role.Button, onClick = alAbrir, onLongClick = alMenu, onLongClickLabel = "Opciones de la nota"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box {
            Miniatura(kora, n, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)))
            if (n.favorita) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(8.dp).size(30.dp).clip(RoundedCornerShape(50)).background(Tema.negro.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center,
                ) { Icono(Iconos.estrella, Tema.texto, 16.dp) }
            }
        }
        Column(Modifier.padding(horizontal = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(n.titulo, Tema.estilo(15.sp, 600), lineas = 1)
            Texto(meta, Tema.pequeno, lineas = 2)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilaNota(kora: Kora, n: Nota, meta: String, alAbrir: () -> Unit, alMenu: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Tema.panel)
            .combinedClickable(role = Role.Button, onClick = alAbrir, onLongClick = alMenu, onLongClickLabel = "Opciones de la nota")
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Miniatura(kora, n, Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(n.titulo, Tema.estilo(16.sp, 600), lineas = 1)
            Texto(meta, Tema.pequeno, lineas = 1)
        }
        if (n.favorita) Icono(Iconos.estrella, Tema.textoSuave, 18.dp)
        BotonIcono(Iconos.masOpciones, "Opciones de ${n.titulo}", alMenu)
    }
}

@Composable
private fun Vacio(seccion: Seccion, busca: String, alNueva: () -> Unit) {
    val (titulo, texto) = when {
        busca.isNotEmpty() -> "Nada con «$busca»" to "Prueba con otra palabra del nombre de la nota."
        seccion == Seccion.Todas -> "Aún no tienes notas" to "Crea la primera: una hoja en blanco para escribir o dibujar con el lápiz."
        seccion == Seccion.Favoritas -> "Sin favoritas" to "Mantén pulsada una nota y márcala como favorita para tenerla aquí a mano."
        seccion == Seccion.Papelera -> "La papelera está vacía" to "Lo que mandes aquí se puede recuperar durante 30 días."
        else -> "Esta carpeta está vacía" to "Mantén pulsada una nota y muévela aquí, o crea una nueva."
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

@Composable
private fun Dialogos(
    kora: Kora,
    dialogo: Dialogo?,
    seccion: Seccion,
    alCerrar: () -> Unit,
    alCambiar: (Dialogo) -> Unit,
    alAbrir: (String) -> Unit,
    alIrA: (Seccion) -> Unit,
) {
    when (dialogo) {
        null -> Unit
        Dialogo.NuevaNota -> Ventana("Nueva nota", alCerrar) {
            val carpeta = (seccion as? Seccion.DeCarpeta)?.id
            Opcion("Hoja horizontal", Iconos.hojaHorizontal, {
                val n = kora.nuevaNota(horizontal = true, carpeta = carpeta)
                alCerrar(); alAbrir(n.id)
            })
            Opcion("Hoja vertical", Iconos.pagina, {
                val n = kora.nuevaNota(horizontal = false, carpeta = carpeta)
                alCerrar(); alAbrir(n.id)
            })
            carpeta?.let { id -> kora.estanteria.carpetas.firstOrNull { it.id == id } }?.let {
                Texto("Se guarda en «${it.nombre}».", Tema.pequeno)
            }
        }
        Dialogo.NuevaCarpeta -> VentanaCarpeta("Nueva carpeta", "", Tema.coloresCarpeta[kora.estanteria.carpetas.size % Tema.coloresCarpeta.size], "Crear", alCerrar) { nombre, color ->
            val c = kora.nuevaCarpeta(nombre, color)
            alCerrar(); alIrA(Seccion.DeCarpeta(c.id))
        }
        Dialogo.VaciarPapelera -> Confirma(
            "¿Vaciar la papelera?",
            "Las notas de la papelera se borran para siempre.",
            "Vaciar", alCerrar,
        ) { kora.vaciaPapelera(); alCerrar() }
        is Dialogo.DeNota -> {
            val n = kora.nota(dialogo.id) ?: return alCerrar()
            Ventana(n.titulo, alCerrar) {
                if (n.papelera != null) {
                    Opcion("Restaurar", Iconos.restaurar, { kora.restaura(n.id); alCerrar() })
                    Opcion("Borrar para siempre", Iconos.papelera, { alCambiar(Dialogo.BorrarNota(n.id)) }, peligro = true)
                } else {
                    Opcion("Abrir", Iconos.pagina, { alCerrar(); alAbrir(n.id) })
                    Opcion("Cambiar el nombre", Iconos.lapizFino, { alCambiar(Dialogo.Renombrar(n.id)) })
                    Opcion(if (n.favorita) "Quitar de favoritas" else "Marcar como favorita", Iconos.estrella, {
                        kora.cambia(n.copy(favorita = !n.favorita)); alCerrar()
                    })
                    Opcion("Mover a una carpeta", Iconos.carpeta, { alCambiar(Dialogo.Mover(n.id)) })
                    Opcion("Mandar a la papelera", Iconos.papelera, { kora.aPapelera(n.id); alCerrar() }, peligro = true)
                }
            }
        }
        is Dialogo.Renombrar -> {
            val n = kora.nota(dialogo.id) ?: return alCerrar()
            VentanaNombre("Cambiar el nombre", n.titulo, alCerrar, alGuardar = {
                kora.cambia(n.copy(titulo = it.trim().ifEmpty { n.titulo })); alCerrar()
            })
        }
        is Dialogo.Mover -> {
            val n = kora.nota(dialogo.id) ?: return alCerrar()
            Ventana("Mover «${n.titulo}»", alCerrar) {
                Opcion("Sin carpeta" + if (n.carpeta == null) "  · aquí" else "", Iconos.pagina, { kora.cambia(n.copy(carpeta = null)); alCerrar() })
                kora.estanteria.carpetas.forEach { c ->
                    Opcion(c.nombre + if (n.carpeta == c.id) "  · aquí" else "", Iconos.carpeta, { kora.cambia(n.copy(carpeta = c.id)); alCerrar() })
                }
                Opcion("Nueva carpeta", Iconos.mas, { alCambiar(Dialogo.NuevaCarpeta) })
            }
        }
        is Dialogo.BorrarNota -> {
            val n = kora.nota(dialogo.id) ?: return alCerrar()
            Confirma("¿Borrar «${n.titulo}» para siempre?", "No se puede recuperar.", "Borrar", alCerrar) {
                kora.borraParaSiempre(n.id); alCerrar()
            }
        }
        is Dialogo.DeCarpeta -> {
            val c = kora.estanteria.carpetas.firstOrNull { it.id == dialogo.id } ?: return alCerrar()
            Ventana(c.nombre, alCerrar) {
                Opcion("Cambiar el nombre o el color", Iconos.lapizFino, { alCambiar(Dialogo.RenombrarCarpeta(c.id)) })
                Opcion("Borrar la carpeta", Iconos.papelera, {
                    kora.borraCarpeta(c.id); alCerrar(); alIrA(Seccion.Todas)
                }, peligro = true)
                Texto("Al borrar la carpeta sus notas no se borran: se quedan sin carpeta.", Tema.pequeno)
            }
        }
        is Dialogo.RenombrarCarpeta -> {
            val c = kora.estanteria.carpetas.firstOrNull { it.id == dialogo.id } ?: return alCerrar()
            VentanaCarpeta("Carpeta", c.nombre, c.color, "Guardar", alCerrar) { nombre, color ->
                kora.cambiaCarpeta(c.copy(nombre = nombre.trim().ifEmpty { c.nombre }, color = color)); alCerrar()
            }
        }
    }
}

@Composable
private fun VentanaCarpeta(titulo: String, nombre: String, color: Int, boton: String, alCerrar: () -> Unit, alGuardar: (String, Int) -> Unit) {
    var texto by remember { mutableStateOf(nombre) }
    var elegido by remember { mutableStateOf(color) }
    Ventana(titulo, alCerrar) {
        Campo(texto, { texto = it.take(40) }, "Nombre de la carpeta", Modifier.fillMaxWidth(), alListo = { alGuardar(texto, elegido) }, enfocar = true)
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Tema.coloresCarpeta.forEach { c -> Muestra(c, c == elegido, "Color de la carpeta", { elegido = c }, tam = 24.dp) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            Boton("Cancelar", alCerrar)
            Boton(boton, { alGuardar(texto, elegido) }, principal = true)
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
