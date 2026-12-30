package com.nocheconfy.graphis.tinta

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.nocheconfy.graphis.modelo.Aparato
import com.nocheconfy.graphis.modelo.Biblioteca
import com.nocheconfy.graphis.modelo.Carpeta
import com.nocheconfy.graphis.modelo.Estanteria
import com.nocheconfy.graphis.modelo.Fondo
import com.nocheconfy.graphis.modelo.Herramienta
import com.nocheconfy.graphis.modelo.Nota
import com.nocheconfy.graphis.modelo.Punto
import com.nocheconfy.graphis.modelo.TipoCuaderno
import com.nocheconfy.graphis.modelo.Trazo
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Una biblioteca de ejemplo para las capturas de la tienda y de la web:
 * `am start -n com.nocheconfy.graphis/.MainActivity --es prueba ejemplo`, con `ejemplo.json` en
 * Android/data/com.nocheconfy.graphis/files/ (otras apps no pueden escribir ahí).
 * Solo se pone si la biblioteca está vacía: nunca toca notas de verdad.
 */
object Ejemplo {
    private const val TAG = "GraphisPrueba"

    fun pon(context: Context, raiz: File) {
        runCatching {
            val f = File(context.getExternalFilesDir(null), "ejemplo.json")
            val biblioteca = Biblioteca(raiz)
            if (!f.exists()) {
                Log.i(TAG, "ejemplo: falta ${f.name}")
                return
            }
            if (biblioteca.carga().notas.isNotEmpty()) {
                Log.i(TAG, "ejemplo: la biblioteca no está vacía, no se toca")
                return
            }
            val j = JSONObject(f.readText())
            val ahora = System.currentTimeMillis()
            val carpetas = j.getJSONArray("carpetas").objetos().map {
                Carpeta(it.getString("id"), it.getString("nombre"), it.getLong("color").toInt(), TipoCuaderno.de(it.getString("tipo")))
            }
            val notas = j.getJSONArray("notas").objetos().map { o ->
                val paginas = o.getJSONArray("paginas")
                val nota = Nota(
                    id = o.getString("id"),
                    titulo = o.getString("titulo"),
                    carpeta = o.optString("carpeta", "").ifEmpty { null },
                    favorita = o.optBoolean("favorita", false),
                    creada = ahora - o.optLong("hace", 0) * 60_000L - 3_600_000L,
                    cambiada = ahora - o.optLong("hace", 0) * 60_000L,
                    paginas = paginas.length(),
                    horizontal = o.optBoolean("horizontal", false),
                    fondo = Fondo.de(o.optString("fondo")),
                )
                for (i in 0 until paginas.length()) {
                    val trazos = paginas.getJSONArray(i).objetos().map(::trazo)
                    biblioteca.guardaPagina(nota.id, i, trazos)
                    if (i == 0) {
                        val b = Tinta.miniatura(trazos, nota.ancho, nota.alto, nota.fondo, 480)
                        biblioteca.miniatura(nota.id).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        b.recycle()
                    }
                }
                nota
            }
            biblioteca.guarda(Estanteria(notas, carpetas))
            Log.i(TAG, "ejemplo: ${notas.size} notas en ${carpetas.size} cuadernos")
        }.onFailure { Log.e(TAG, "ejemplo: falló", it) }
    }

    private fun trazo(o: JSONObject): Trazo {
        val p = o.getJSONArray("p")
        val puntos = (0 until p.length()).map {
            val q = p.getJSONArray(it)
            Punto(q.getDouble(0).toFloat(), q.getDouble(1).toFloat(), q.getLong(2), if (q.length() > 3) q.getDouble(3).toFloat() else Float.NaN)
        }
        return Trazo(Herramienta.de(o.getInt("h")), o.getLong("c").toInt(), o.getDouble("g").toFloat(), Aparato.de(o.optInt("a", Aparato.LAPIZ.id)), puntos)
    }

    private fun JSONArray.objetos(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
}
