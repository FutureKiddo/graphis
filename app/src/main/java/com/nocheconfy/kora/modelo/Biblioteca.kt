package com.nocheconfy.kora.modelo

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

data class Carpeta(val id: String, val nombre: String, val color: Int)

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

data class Estanteria(val notas: List<Nota> = emptyList(), val carpetas: List<Carpeta> = emptyList())

/**
 * Todo lo de Kora en el aparato, sin nube:
 *
 *     biblioteca.json            notas y carpetas
 *     notas/<id>/pagina-N.kora   los trazos de cada página (ver [Formato])
 *     notas/<id>/miniatura.png   la primera página en pequeño, para la biblioteca
 */
class Biblioteca(private val raiz: File) {
    private val indice get() = File(raiz, "biblioteca.json")

    fun carga(ahora: Long = System.currentTimeMillis()): Estanteria {
        val f = indice
        if (!f.exists()) return Estanteria()
        val j = runCatching { JSONObject(f.readText()) }.getOrElse { return Estanteria() }
        val carpetas = j.optJSONArray("carpetas").objetos().map {
            Carpeta(it.getString("id"), it.optString("nombre", "Carpeta"), it.optInt("color", 0xFF8FB4FF.toInt()))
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
            e.carpetas.forEach { put(JSONObject().put("id", it.id).put("nombre", it.nombre).put("color", it.color)) }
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
    fun archivoPagina(id: String, pagina: Int) = File(carpetaDe(id), "pagina-$pagina.kora")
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
