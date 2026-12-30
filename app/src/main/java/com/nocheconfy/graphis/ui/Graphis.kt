package com.nocheconfy.graphis.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nocheconfy.graphis.modelo.AccionBoton
import com.nocheconfy.graphis.modelo.Biblioteca
import com.nocheconfy.graphis.modelo.Carpeta
import com.nocheconfy.graphis.modelo.Estanteria
import com.nocheconfy.graphis.modelo.Fondo
import com.nocheconfy.graphis.modelo.FormatoArchivo
import com.nocheconfy.graphis.modelo.Herramienta
import com.nocheconfy.graphis.modelo.Nota
import com.nocheconfy.graphis.modelo.TipoCuaderno
import com.nocheconfy.graphis.modelo.Trazo
import com.nocheconfy.graphis.tinta.Exporta
import com.nocheconfy.graphis.tinta.Tinta
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import kotlin.math.abs

/** El estado de la app: la biblioteca y lo que se recuerda entre visitas (herramienta, colores, «Solo lápiz»). */
class Graphis(contexto: Context) {
    val biblioteca = Biblioteca(File(contexto.filesDir, "graphis"))
    private val prefs = contexto.getSharedPreferences("graphis", Context.MODE_PRIVATE)

    var estanteria by mutableStateOf(biblioteca.carga())
        private set

    /** Sube cada vez que cambia una miniatura, para que la biblioteca la vuelva a leer. */
    var miniaturas by mutableIntStateOf(0)

    var soloLapiz by mutableStateOf(prefs.getBoolean("soloLapiz", false))
        private set

    /** Si ya se avisó de que «Solo lápiz» se enciende solo al usar el lápiz. */
    var avisoLapiz by mutableStateOf(prefs.getBoolean("avisoLapiz", false))
        private set

    var herramienta by mutableStateOf(Herramienta.de(prefs.getInt("herramienta", 0)))
        private set

    /** Qué hace el botón del lateral del lápiz. */
    var accionBoton by mutableStateOf(AccionBoton.de(prefs.getInt("boton", AccionBoton.BORRAR.id)))
        private set

    /** Si ya se avisó de qué hace el botón del lápiz (la primera vez que se nota). */
    var avisoBoton by mutableStateOf(prefs.getBoolean("avisoBoton", false))
        private set

    var recientes by mutableStateOf(
        prefs.getString("recientes", "").orEmpty().split(',').mapNotNull { it.toLongOrNull()?.toInt() },
    )
        private set

    // cada herramienta recuerda su color y su grosor, como los bolígrafos de Samsung Notes
    private val colores = mutableStateOf(Herramienta.entries.associateWith { colorGuardado(it) })
    private val grosores = mutableStateOf(Herramienta.entries.associateWith { grosorGuardado(it) })

    /** El grosor guardado; si aún no hay (versiones de antes del deslizador), el de Fino, Medio o Grueso que tenía. */
    private fun grosorGuardado(h: Herramienta): Float {
        val g = prefs.getFloat("grosor_${h.id}", -1f)
        return if (g > 0f) g.coerceIn(h.minimo, h.maximo) else h.grosor(prefs.getInt("nivel_${h.id}", 1))
    }

    private fun colorGuardado(h: Herramienta): Int {
        val defecto = if (h == Herramienta.SUBRAYADOR) 0xFFE0A93B.toInt() else 0xFF1D1D1F.toInt()
        return prefs.getInt("color_${h.id}", defecto)
    }

    fun color(h: Herramienta = herramienta): Int = colores.value[h] ?: 0xFF1D1D1F.toInt()
    fun grosor(h: Herramienta = herramienta): Float = grosores.value[h] ?: h.grosor(1)

    /** Si el grosor de ahora es Fino (0), Medio (1) o Grueso (2); -1 si es otro, puesto con el deslizador. */
    fun nivel(h: Herramienta = herramienta): Int = (0..2).firstOrNull { abs(h.grosor(it) - grosor(h)) < 0.01f } ?: -1

    fun elige(h: Herramienta) {
        herramienta = h
        prefs.edit().putInt("herramienta", h.id).apply()
    }

    fun eligeColor(c: Int) {
        val h = if (herramienta.dibuja) herramienta else Herramienta.PLUMA
        colores.value = colores.value + (h to c)
        prefs.edit().putInt("color_${h.id}", c).apply()
        if (herramienta == Herramienta.BORRADOR) elige(Herramienta.PLUMA)
        recientes = (listOf(c) + recientes.filter { it != c }).take(6)
        prefs.edit().putString("recientes", recientes.joinToString(",") { (it.toLong() and 0xFFFFFFFFL).toString() }).apply()
    }

    fun eligeNivel(n: Int) = ponGrosor(herramienta.grosor(n))

    /** Mientras se arrastra el deslizador no se guarda en cada paso: solo al soltar (guarda = true). */
    fun ponGrosor(g: Float, guarda: Boolean = true) {
        val h = herramienta
        val v = g.coerceIn(h.minimo, h.maximo)
        if (grosores.value[h] != v) grosores.value = grosores.value + (h to v)
        if (guarda) prefs.edit().putFloat("grosor_${h.id}", v).apply()
    }

    fun ponSoloLapiz(v: Boolean) {
        soloLapiz = v
        prefs.edit().putBoolean("soloLapiz", v).apply()
    }

    fun vistoAvisoLapiz() {
        avisoLapiz = true
        prefs.edit().putBoolean("avisoLapiz", true).apply()
    }

    fun ponAccionBoton(a: AccionBoton) {
        accionBoton = a
        prefs.edit().putInt("boton", a.id).apply()
    }

    fun vistoAvisoBoton() {
        avisoBoton = true
        prefs.edit().putBoolean("avisoBoton", true).apply()
    }

    // ——— el disco: todo por un solo hilo, en orden (guardar, borrar una página y leer la siguiente nunca se cruzan) ———

    val disco: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val trabajo = CoroutineScope(SupervisorJob() + disco)
    private val principal = Dispatchers.Main.immediate

    /** Los trazos de una página. Si el archivo está roto se aparta (pagina-N.graphis.roto) y la página empieza vacía. */
    suspend fun leePagina(id: String, pagina: Int): List<Trazo> = withContext(disco) {
        runCatching { biblioteca.leePagina(id, pagina) }.getOrElse {
            val f = biblioteca.archivoPagina(id, pagina)
            f.renameTo(File(f.parentFile, f.name + ".roto"))
            emptyList()
        }
    }

    /** Guarda la página y, si es la primera, la miniatura de la biblioteca. [alMiniatura] recibe la página en pequeño. */
    fun guarda(n: Nota, pagina: Int, trazos: List<Trazo>, alMiniatura: (Bitmap) -> Unit = {}) {
        val copia = trazos.toList()
        trabajo.launch {
            runCatching { biblioteca.guardaPagina(n.id, pagina, copia) }
            if (pagina == 0) hazMiniatura(n, copia)
            val pequena = runCatching { Tinta.miniatura(copia, n.ancho, n.alto, n.fondo, ANCHO_RIEL) }.getOrNull()
            withContext(principal) {
                nota(n.id)?.let { cambia(it.copy(cambiada = System.currentTimeMillis())) }
                if (pagina == 0) miniaturas++
                pequena?.let(alMiniatura)
            }
        }
    }

    /** La página [pagina] en pequeño, leída del disco (para la columna de páginas). */
    suspend fun miniaturaPagina(n: Nota, pagina: Int): Bitmap? = withContext(disco) {
        val t = runCatching { biblioteca.leePagina(n.id, pagina) }.getOrDefault(emptyList())
        runCatching { Tinta.miniatura(t, n.ancho, n.alto, n.fondo, ANCHO_RIEL) }.getOrNull()
    }

    /** Vuelve a hacer la miniatura de la biblioteca (por ejemplo, al cambiar el fondo). */
    fun rehazMiniatura(id: String) {
        trabajo.launch {
            val n = withContext(principal) { nota(id) } ?: return@launch
            val t = runCatching { biblioteca.leePagina(id, 0) }.getOrDefault(emptyList())
            hazMiniatura(n, t)
            withContext(principal) { miniaturas++ }
        }
    }

    private fun hazMiniatura(n: Nota, trazos: List<Trazo>) {
        runCatching {
            val bmp = Tinta.miniatura(trazos, n.ancho, n.alto, n.fondo, ANCHO_BIBLIOTECA)
            val f = biblioteca.miniatura(n.id)
            f.parentFile?.mkdirs()
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        }
    }

    fun anadePagina(id: String): Int {
        val n = nota(id) ?: return 0
        cambia(n.copy(paginas = n.paginas + 1, cambiada = System.currentTimeMillis()))
        return n.paginas
    }

    /** Quita una página (si hay más de una): la nota cambia ya y los archivos se corren en el hilo del disco. */
    fun quitaPagina(id: String, pagina: Int) {
        val n = nota(id) ?: return
        if (n.paginas <= 1) return
        cambia(n.copy(paginas = n.paginas - 1, cambiada = System.currentTimeMillis()))
        trabajo.launch {
            runCatching { biblioteca.quitaPagina(id, pagina, n.paginas) }
            if (pagina == 0) {
                val t = runCatching { biblioteca.leePagina(id, 0) }.getOrDefault(emptyList())
                hazMiniatura(n, t)
                withContext(principal) { miniaturas++ }
            }
        }
    }

    // ——— notas y carpetas ———

    private fun ponEstanteria(e: Estanteria) {
        estanteria = e
        biblioteca.guarda(e)
    }

    fun nota(id: String): Nota? = estanteria.notas.firstOrNull { it.id == id }

    fun nuevaNota(horizontal: Boolean, carpeta: String?): Nota {
        val ahora = System.currentTimeMillis()
        val n = Nota(
            id = Biblioteca.nuevoId(),
            titulo = tituloDeHoy(),
            carpeta = carpeta,
            creada = ahora,
            cambiada = ahora,
            horizontal = horizontal,
            fondo = Fondo.LISO,
        )
        ponEstanteria(estanteria.copy(notas = listOf(n) + estanteria.notas))
        return n
    }

    fun cambia(n: Nota) {
        ponEstanteria(estanteria.copy(notas = estanteria.notas.map { if (it.id == n.id) n else it }))
    }

    fun aPapelera(id: String) = nota(id)?.let { cambia(it.copy(papelera = System.currentTimeMillis())) }
    fun restaura(id: String) = nota(id)?.let { cambia(it.copy(papelera = null)) }

    fun borraParaSiempre(id: String) {
        ponEstanteria(estanteria.copy(notas = estanteria.notas.filter { it.id != id }))
        trabajo.launch { biblioteca.borraArchivos(id) }
    }

    fun vaciaPapelera() {
        val fuera = estanteria.notas.filter { it.papelera != null }
        ponEstanteria(estanteria.copy(notas = estanteria.notas - fuera.toSet()))
        trabajo.launch { fuera.forEach { biblioteca.borraArchivos(it.id) } }
    }

    // ——— varias notas a la vez (la selección de la biblioteca) ———

    fun mueve(ids: Set<String>, carpeta: String?) = ponEstanteria(estanteria.mueve(ids, carpeta))
    fun marcaFavoritas(ids: Set<String>, favorita: Boolean) = ponEstanteria(estanteria.marcaFavoritas(ids, favorita))
    fun aPapelera(ids: Set<String>) = ponEstanteria(estanteria.aPapelera(ids, System.currentTimeMillis()))
    fun restaura(ids: Set<String>) = ponEstanteria(estanteria.restaura(ids))

    fun borraParaSiempre(ids: Set<String>) {
        ponEstanteria(estanteria.sin(ids))
        trabajo.launch { ids.forEach { biblioteca.borraArchivos(it) } }
    }

    /**
     * Las notas en archivos para compartir, en la carpeta [carpeta] (se vacía antes). Va por el hilo del disco:
     * así lo último que se dibujó ya está guardado cuando se lee.
     */
    suspend fun exporta(notas: List<Nota>, formato: FormatoArchivo, juntar: Boolean, nombreJunto: String, carpeta: File): List<File> =
        withContext(disco) {
            Exporta.archivos(notas, formato, juntar, nombreJunto, carpeta) { n, p ->
                runCatching { biblioteca.leePagina(n.id, p) }.getOrDefault(emptyList())
            }
        }

    fun nuevaCarpeta(nombre: String, color: Int, tipo: TipoCuaderno = TipoCuaderno.PERSONAL): Carpeta {
        val c = Carpeta(Biblioteca.nuevoId(), nombre.trim().ifEmpty { "Cuaderno" }, color, tipo)
        ponEstanteria(estanteria.copy(carpetas = estanteria.carpetas + c))
        return c
    }

    fun cambiaCarpeta(c: Carpeta) {
        ponEstanteria(estanteria.copy(carpetas = estanteria.carpetas.map { if (it.id == c.id) c else it }))
    }

    /** Quita la carpeta; sus notas se quedan, sin carpeta. */
    fun borraCarpeta(id: String) {
        ponEstanteria(
            Estanteria(
                notas = estanteria.notas.map { if (it.carpeta == id) it.copy(carpeta = null) else it },
                carpetas = estanteria.carpetas.filter { it.id != id },
            ),
        )
    }

    companion object {
        @Volatile private var unica: Graphis? = null

        /** Una sola Graphis por proceso: un solo hilo de disco aunque la actividad se vuelva a crear. */
        fun de(contexto: Context): Graphis = unica ?: synchronized(this) {
            unica ?: Graphis(contexto.applicationContext).also { unica = it }
        }

        /** Tras traerse las notas de la app de antes: la próxima vez se vuelve a leer todo del disco. */
        fun olvida() = synchronized(this) { unica = null }

        /** Anchos en píxeles de las miniaturas: la de la biblioteca y la de la columna de páginas. */
        const val ANCHO_BIBLIOTECA = 480
        const val ANCHO_RIEL = 200

        private val MESES = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

        fun tituloDeHoy(cal: Calendar = Calendar.getInstance()): String =
            "Nota del ${cal.get(Calendar.DAY_OF_MONTH)} ${MESES[cal.get(Calendar.MONTH)]}"

        /** «hace un momento», «hace 5 min», «hace 2 h», «ayer», «12 dic», «12 dic 2025». */
        fun cuando(ms: Long, ahora: Long = System.currentTimeMillis()): String {
            val d = (ahora - ms).coerceAtLeast(0)
            val min = d / 60_000
            if (min < 1) return "hace un momento"
            if (min < 60) return "hace $min min"
            val hoy = Calendar.getInstance().apply { timeInMillis = ahora }
            val dia = Calendar.getInstance().apply { timeInMillis = ms }
            fun mismoDia(a: Calendar, b: Calendar) = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
            if (mismoDia(hoy, dia)) return "hace ${min / 60} h"
            val ayer = (hoy.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
            if (mismoDia(ayer, dia)) return "ayer"
            val base = "${dia.get(Calendar.DAY_OF_MONTH)} ${MESES[dia.get(Calendar.MONTH)]}"
            return if (dia.get(Calendar.YEAR) == hoy.get(Calendar.YEAR)) base else "$base ${dia.get(Calendar.YEAR)}"
        }
    }
}
