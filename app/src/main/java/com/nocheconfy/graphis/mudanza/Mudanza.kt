package com.nocheconfy.graphis.mudanza

import com.nocheconfy.graphis.modelo.Biblioteca
import com.nocheconfy.graphis.modelo.Estanteria
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/**
 * El cambio de nombre Kora → Graphis, también de paquete (com.nocheconfy.kora → com.nocheconfy.graphis).
 *
 * 1. [local]: en la misma app, la carpeta y los ajustes de antes («kora») pasan a llamarse «graphis».
 * 2. La app de antes se actualiza a la versión puente (mismo paquete, misma firma), que da sus datos con
 *    [PuenteMudanza] a quien tenga el permiso de firma [PERMISO].
 * 3. Graphis se los trae al abrirla por primera vez ([TraeDatos]) y avisa a Elysium ([AVISO_ELYSIUM]),
 *    que entonces ofrece quitar la de antes.
 *
 * Aquí está lo que no depende de Android, para poder probarlo.
 */
object Mudanza {
    const val VIEJO = "com.nocheconfy.kora"
    const val NUEVO = "com.nocheconfy.graphis"
    const val AUTORIDAD = "$VIEJO.mudanza"
    const val PERMISO = "com.nocheconfy.graphis.permission.MUDANZA"
    const val ELYSIUM = "com.nocheconfy.elysium"
    const val AVISO_ELYSIUM = "com.nocheconfy.elysium.MUDANZA_HECHA"

    /** Con este extra a "1", Elysium abre Graphis dentro del cambio: se trae las notas, avisa y vuelve a Elysium. */
    const val EXTRA_ELYSIUM = "elysium.mudanza"

    /** Los ajustes de la mudanza, aparte de los de la app (cada app guarda aquí lo suyo). */
    const val PREFS = "mudanza"
    const val PREFS_APP = "graphis"
    const val PREFS_ANTES = "kora"
    const val CARPETA = "graphis"
    const val CARPETA_ANTES = "kora"

    /**
     * La ruta que manda el puente, si es buena: relativa, sin «..», sin rutas absolutas ni barras invertidas.
     * Null si no: ese archivo no se copia.
     */
    fun rutaSegura(ruta: String): String? {
        if (ruta.isBlank() || ruta.length > 300) return null
        if (ruta.startsWith("/") || ruta.contains('\\') || ruta.contains('\u0000') || ruta.contains(':')) return null
        val partes = ruta.split('/')
        if (partes.any { it.isEmpty() || it == "." || it == ".." }) return null
        return ruta
    }

    /** Si [archivo] está dentro de [raiz] (después de resolver enlaces y «..»). */
    fun dentro(raiz: File, archivo: File): Boolean {
        val r = raiz.canonicalFile.path + File.separator
        return archivo.canonicalFile.path.startsWith(r)
    }

    /** Lo que vale la pena llevarse: no los temporales a medio escribir. */
    fun seLleva(ruta: String) = !ruta.endsWith(".tmp")

    /** Las páginas de antes del cambio de nombre: «pagina-3.kora» → «pagina-3.graphis». */
    fun nombreNuevo(nombre: String): String =
        Regex("""^(pagina-\d+)\.kora(\.roto)?$""").matchEntire(nombre)?.let { m -> "${m.groupValues[1]}.graphis${m.groupValues[2]}" } ?: nombre

    fun sha256(entrada: InputStream): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = entrada.read(buf)
            if (n < 0) break
            md.update(buf, 0, n)
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun sha256(f: File): String = f.inputStream().use { sha256(it) }

    /** Cada archivo de [raiz] con su ruta relativa, su tamaño y su huella (lo que enseña el puente). */
    fun lista(raiz: File): List<Triple<String, Long, String>> {
        if (!raiz.isDirectory) return emptyList()
        return raiz.walkTopDown().filter { it.isFile }.mapNotNull { f ->
            val ruta = f.relativeTo(raiz).invariantSeparatorsPath
            if (!seLleva(ruta)) null else Triple(ruta, f.length(), sha256(f))
        }.sortedBy { it.first }.toList()
    }

    /**
     * Pasa la carpeta de antes a la de ahora dentro de la misma app (las dos versiones lo hacen al arrancar).
     * Si ya existe la de ahora, no toca nada. Devuelve si cambió algo.
     */
    fun pasaCarpeta(base: File): Boolean {
        val antes = File(base, CARPETA_ANTES)
        val ahora = File(base, CARPETA)
        if (!antes.isDirectory || ahora.exists()) return false
        if (!antes.renameTo(ahora)) {
            antes.copyRecursively(ahora, overwrite = false)
            antes.deleteRecursively()
        }
        cambiaNombres(ahora)
        return true
    }

    /** Pone a las páginas su nombre de ahora (las de antes acababan en .kora). */
    fun cambiaNombres(raiz: File) {
        raiz.walkTopDown().filter { it.isFile }.toList().forEach { f ->
            val n = nombreNuevo(f.name)
            if (n != f.name) {
                val destino = File(f.parentFile, n)
                if (!destino.exists()) f.renameTo(destino)
            }
        }
    }

    /** Qué pasó al juntar lo que llegó con lo que ya había. */
    data class Junta(val notas: Int, val sustituida: Boolean)

    /**
     * Mete en [raiz] lo que se trajo a [traido] (los dos con biblioteca.json y notas/).
     * - Si en [raiz] aún no hay nada (ni notas ni cuadernos), lo traído pasa a ser la biblioteca entera.
     * - Si ya hay algo (alguien empezó a usar Graphis antes de traerse lo de antes), se añaden las notas y los
     *   cuadernos que no estén, con sus páginas; lo que ya había no se toca.
     */
    fun junta(raiz: File, traido: File): Junta {
        cambiaNombres(traido)
        val llega = Biblioteca(traido).carga()
        val hay = if (File(raiz, "biblioteca.json").exists()) Biblioteca(raiz).carga() else Estanteria()
        if (hay.notas.isEmpty() && hay.carpetas.isEmpty()) {
            raiz.deleteRecursively()
            raiz.parentFile?.mkdirs()
            if (!traido.renameTo(raiz)) {
                traido.copyRecursively(raiz, overwrite = true)
                traido.deleteRecursively()
            }
            return Junta(llega.notas.size, sustituida = true)
        }
        val idsNotas = hay.notas.map { it.id }.toSet()
        val idsCarpetas = hay.carpetas.map { it.id }.toSet()
        val notasNuevas = llega.notas.filter { it.id !in idsNotas }
        val carpetasNuevas = llega.carpetas.filter { it.id !in idsCarpetas }
        val destino = Biblioteca(raiz)
        val origen = Biblioteca(traido)
        notasNuevas.forEach { n ->
            val de = origen.carpetaDe(n.id)
            if (de.isDirectory) de.copyRecursively(destino.carpetaDe(n.id), overwrite = true)
        }
        destino.guarda(Estanteria(hay.notas + notasNuevas, hay.carpetas + carpetasNuevas))
        traido.deleteRecursively()
        return Junta(notasNuevas.size, sustituida = false)
    }

    // ——— los ajustes van como JSON: {"clave": {"t": "b|i|l|f|s", "v": valor}} ———

    fun ajustesAJson(todos: Map<String, *>): String {
        val j = JSONObject()
        for ((k, v) in todos) {
            val (t, valor) = when (v) {
                is Boolean -> "b" to v
                is Int -> "i" to v
                is Long -> "l" to v
                is Float -> "f" to v.toDouble()
                is String -> "s" to v
                else -> continue
            }
            j.put(k, JSONObject().put("t", t).put("v", valor))
        }
        return j.toString()
    }

    /** El JSON de [ajustesAJson] → pares clave/valor con su tipo de verdad. Lo que no se entiende se salta. */
    fun ajustesDeJson(json: String): Map<String, Any> {
        val j = runCatching { JSONObject(json) }.getOrNull() ?: return emptyMap()
        val out = LinkedHashMap<String, Any>()
        for (k in j.keys()) {
            val o = j.optJSONObject(k) ?: continue
            val v: Any = when (o.optString("t")) {
                "b" -> o.optBoolean("v")
                "i" -> o.optInt("v")
                "l" -> o.optLong("v")
                "f" -> o.optDouble("v").toFloat()
                "s" -> o.optString("v")
                else -> continue
            }
            out[k] = v
        }
        return out
    }
}
