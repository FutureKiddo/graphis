package com.nocheconfy.graphis.modelo

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** El fondo de la página. El id es el que se guarda: no se cambia. */
enum class Fondo(val id: String, val nombre: String) {
    LISO("liso", "Liso"), RAYAS("rayas", "Rayas"), CUADROS("cuadros", "Cuadros"), PUNTOS("puntos", "Puntos");

    companion object {
        fun de(id: String?): Fondo = entries.firstOrNull { it.id == id } ?: LISO
    }
}

/** Los cuadernos van en dos grupos: los de cada asignatura y los personales. El id es el que se guarda. */
enum class TipoCuaderno(val id: String, val grupo: String, val uno: String) {
    ASIGNATURA("asignatura", "Asignaturas", "Asignatura"),
    PERSONAL("personal", "Personales", "Personal");

    companion object {
        // los cuadernos de antes de los grupos (y los que no se entienden) son personales
        fun de(id: String?): TipoCuaderno = entries.firstOrNull { it.id == id } ?: PERSONAL
    }
}

/** Un cuaderno (en el código y en el archivo se sigue llamando carpeta). */
data class Carpeta(val id: String, val nombre: String, val color: Int, val tipo: TipoCuaderno = TipoCuaderno.PERSONAL)

data class Nota(
    val id: String,
    val titulo: String,
    val carpeta: String? = null,
    val favorita: Boolean = false,
    /** Cuándo se mandó a la papelera (null = no está en la papelera). */
    val papelera: Long? = null,
    val creada: Long,
    val cambiada: Long,
    val paginas: Int = 1,
    val horizontal: Boolean = true,
    val fondo: Fondo = Fondo.LISO,
) {
    val ancho: Float get() = if (horizontal) LADO_LARGO else LADO_CORTO
    val alto: Float get() = if (horizontal) LADO_CORTO else LADO_LARGO

    companion object {
        // Proporción A4 (297 × 210), en unidades de la página.
        const val LADO_LARGO = 1600f
        const val LADO_CORTO = 1131f
    }
}

data class Estanteria(val notas: List<Nota> = emptyList(), val carpetas: List<Carpeta> = emptyList()) {
    // ——— lo que se hace con varias notas elegidas a la vez ———

    private fun cambiaEstas(ids: Set<String>, cambio: (Nota) -> Nota) =
        copy(notas = notas.map { if (it.id in ids) cambio(it) else it })

    /** A un cuaderno ([carpeta] = null: sin cuaderno). Un cuaderno que no existe no mueve nada. */
    fun mueve(ids: Set<String>, carpeta: String?): Estanteria {
        if (carpeta != null && carpetas.none { it.id == carpeta }) return this
        return cambiaEstas(ids) { it.copy(carpeta = carpeta) }
    }

    fun marcaFavoritas(ids: Set<String>, favorita: Boolean) = cambiaEstas(ids) { it.copy(favorita = favorita) }

    /** A la papelera; las que ya estaban se quedan con su fecha (no se les alarga el plazo). */
    fun aPapelera(ids: Set<String>, ahora: Long) = cambiaEstas(ids) { if (it.papelera == null) it.copy(papelera = ahora) else it }

    fun restaura(ids: Set<String>) = cambiaEstas(ids) { it.copy(papelera = null) }

    fun sin(ids: Set<String>) = copy(notas = notas.filter { it.id !in ids })

    /** Los cuadernos de un grupo, en el orden en que se crearon. */
    fun cuadernos(tipo: TipoCuaderno) = carpetas.filter { it.tipo == tipo }
}

/**
 * Todo lo de Graphis en el aparato, sin nube:
 *
 *     biblioteca.json            notas y carpetas
 *     notas/<id>/pagina-N.graphis   los trazos de cada página (ver [Formato])
 *     notas/<id>/miniatura.png   la primera página en pequeño, para la biblioteca
 */
class Biblioteca(private val raiz: File) {
    private val indice get() = File(raiz, "biblioteca.json")

    fun carga(ahora: Long = System.currentTimeMillis()): Estanteria {
        val f = indice
        if (!f.exists()) return Estanteria()
        val j = runCatching { JSONObject(f.readText()) }.getOrElse { return Estanteria() }
        val carpetas = j.optJSONArray("carpetas").objetos().map {
            Carpeta(
                it.getString("id"),
                it.optString("nombre", "Cuaderno"),
                it.optInt("color", 0xFF8FB4FF.toInt()),
                TipoCuaderno.de(it.optString("tipo")),
            )
        }
        val notas = j.optJSONArray("notas").objetos().map {
            Nota(
                id = it.getString("id"),
                titulo = it.optString("titulo", "Sin título"),
                carpeta = it.optString("carpeta", "").ifEmpty { null },
                favorita = it.optBoolean("favorita", false),
                papelera = if (it.has("papelera")) it.optLong("papelera") else null,
                creada = it.optLong("creada", ahora),
                cambiada = it.optLong("cambiada", ahora),
                paginas = it.optInt("paginas", 1).coerceAtLeast(1),
                horizontal = it.optBoolean("horizontal", true),
                fondo = Fondo.de(it.optString("fondo")),
            )
        }
        // lo que lleva más de 30 días en la papelera se borra de verdad
        val caducadas = notas.filter { n -> n.papelera != null && ahora - n.papelera > PAPELERA_MS }
        caducadas.forEach { borraArchivos(it.id) }
        val estanteria = Estanteria(notas - caducadas.toSet(), carpetas)
        if (caducadas.isNotEmpty()) guarda(estanteria)
        return estanteria
    }

    fun guarda(e: Estanteria) {
        val j = JSONObject()
        j.put("version", 1)
        j.put("carpetas", JSONArray().apply {
            e.carpetas.forEach { put(JSONObject().put("id", it.id).put("nombre", it.nombre).put("color", it.color).put("tipo", it.tipo.id)) }
        })
        j.put("notas", JSONArray().apply {
            e.notas.forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id)
                    put("titulo", n.titulo)
                    n.carpeta?.let { put("carpeta", it) }
                    put("favorita", n.favorita)
                    n.papelera?.let { put("papelera", it) }
                    put("creada", n.creada)
                    put("cambiada", n.cambiada)
                    put("paginas", n.paginas)
                    put("horizontal", n.horizontal)
                    put("fondo", n.fondo.id)
                })
            }
        })
        escribeSeguro(indice) { it.write(j.toString(1).toByteArray(Charsets.UTF_8)) }
    }

    fun carpetaDe(id: String) = File(raiz, "notas/${seguro(id)}")
    fun archivoPagina(id: String, pagina: Int) = File(carpetaDe(id), "pagina-$pagina.graphis")
    fun miniatura(id: String) = File(carpetaDe(id), "miniatura.png")

    fun leePagina(id: String, pagina: Int): List<Trazo> {
        val f = archivoPagina(id, pagina)
        if (!f.exists()) return emptyList()
        return f.inputStream().use { Formato.lee(it) }
    }

    fun guardaPagina(id: String, pagina: Int, trazos: List<Trazo>) {
        escribeSeguro(archivoPagina(id, pagina)) { Formato.escribe(trazos, it) }
    }

    /** Quita la página [pagina] y corre las de detrás un sitio hacia delante. */
    fun quitaPagina(id: String, pagina: Int, total: Int) {
        archivoPagina(id, pagina).delete()
        for (i in pagina + 1 until total) {
            val f = archivoPagina(id, i)
            if (f.exists()) f.renameTo(archivoPagina(id, i - 1))
        }
    }

    fun borraArchivos(id: String) {
        carpetaDe(id).deleteRecursively()
    }

    private fun escribeSeguro(destino: File, escribe: (java.io.OutputStream) -> Unit) {
        destino.parentFile?.mkdirs()
        val tmp = File(destino.parentFile, destino.name + ".tmp")
        tmp.outputStream().use(escribe)
        if (!tmp.renameTo(destino)) {
            destino.delete()
            if (!tmp.renameTo(destino)) throw java.io.IOException("no se pudo guardar ${destino.name}")
        }
    }

    private fun JSONArray?.objetos(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    companion object {
        const val PAPELERA_MS = 30L * 24 * 60 * 60 * 1000

        fun nuevoId(): String = UUID.randomUUID().toString().replace("-", "").take(16)

        /** Un id solo con letras y números: nunca sale de la carpeta de notas. */
        fun seguro(id: String): String = id.filter { it.isLetterOrDigit() }.take(40).ifEmpty { "nota" }
    }
}
