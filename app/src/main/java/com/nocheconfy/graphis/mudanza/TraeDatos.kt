package com.nocheconfy.graphis.mudanza

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import java.io.File
import java.io.IOException

/** En Graphis (el paquete nuevo): se trae las notas y los ajustes de la app de antes, una sola vez. */
object TraeDatos {
    sealed interface Resultado {
        /** No hay app de antes, o ya se trajo todo otra vez. */
        data object Nada : Resultado
        /** Está la de antes, pero sin la versión puente: hay que actualizarla primero (Elysium lo hace solo). */
        data object HaceFaltaPuente : Resultado
        data class Hecha(val notas: Int) : Resultado
        data class Fallo(val texto: String) : Resultado
    }

    private val base = Uri.parse("content://${Mudanza.AUTORIDAD}")

    fun hecha(ctx: Context) = ctx.getSharedPreferences(Mudanza.PREFS, Context.MODE_PRIVATE).getBoolean("hecha", false)

    fun viejaInstalada(ctx: Context): Boolean =
        runCatching { ctx.packageManager.getPackageInfo(Mudanza.VIEJO, 0); true }.getOrDefault(false)

    /** Lo que hay que hacer ahora, sin tocar nada (para enseñar el aviso adecuado). */
    fun mira(ctx: Context): Resultado {
        if (ctx.packageName != Mudanza.NUEVO || hecha(ctx) || !viejaInstalada(ctx)) return Resultado.Nada
        val p = ctx.packageManager.resolveContentProvider(Mudanza.AUTORIDAD, PackageManager.ComponentInfoFlags.of(0))
        return if (p == null || p.packageName != Mudanza.VIEJO) Resultado.HaceFaltaPuente else Resultado.Hecha(0)
    }

    /**
     * Se trae todo. Va en un hilo de disco: lee del puente, comprueba cada huella y solo entonces lo junta.
     * [fallaAdrede]: para probar el aviso de error (`--es prueba fallo-mudanza`): falla después de copiar y antes de
     * juntar nada, como si un archivo hubiera llegado mal; las notas de la app de antes no se tocan.
     */
    fun trae(ctx: Context, fallaAdrede: Boolean = false): Resultado {
        val estado = mira(ctx)
        if (estado !is Resultado.Hecha) return estado
        val cr = ctx.contentResolver
        val traido = File(ctx.filesDir, "mudanza-traido")
        return try {
            traido.deleteRecursively()
            val lista = ArrayList<Triple<String, Long, String>>()
            cr.query(Uri.withAppendedPath(base, "lista"), null, null, null, null)?.use { c ->
                while (c.moveToNext()) lista += Triple(c.getString(0), c.getLong(1), c.getString(2))
            } ?: return Resultado.HaceFaltaPuente
            for ((ruta, tam, sha) in lista) {
                val buena = Mudanza.rutaSegura(ruta) ?: continue
                val f = File(traido, buena)
                if (!Mudanza.dentro(traido, f)) continue
                f.parentFile?.mkdirs()
                val uri = Uri.withAppendedPath(base, "archivo").buildUpon().appendQueryParameter("ruta", buena).build()
                (cr.openInputStream(uri) ?: throw IOException("no se pudo leer $buena")).use { e -> f.outputStream().use { e.copyTo(it) } }
                if (f.length() != tam || Mudanza.sha256(f) != sha) throw IOException("$buena llegó distinto")
            }
            if (fallaAdrede) throw IOException("fallo de prueba")
            val ajustes = cr.call(base, "ajustes", null, null)?.getString("json").orEmpty()
            val raiz = File(ctx.filesDir, Mudanza.CARPETA)
            val junta = if (File(traido, "biblioteca.json").exists()) Mudanza.junta(raiz, traido) else Mudanza.Junta(0, sustituida = false)
            aplicaAjustes(ctx, Mudanza.ajustesDeJson(ajustes), todos = junta.sustituida)
            cr.call(base, "hecho", null, null)
            ctx.getSharedPreferences(Mudanza.PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean("hecha", true).putInt("notas", junta.notas).putBoolean("aviso", true).apply()
            avisaElysium(ctx)
            Resultado.Hecha(junta.notas)
        } catch (e: Exception) {
            traido.deleteRecursively()
            Resultado.Fallo(e.message ?: "no se pudo")
        }
    }

    private fun aplicaAjustes(ctx: Context, ajustes: Map<String, Any>, todos: Boolean) {
        val prefs = ctx.getSharedPreferences(Mudanza.PREFS_APP, Context.MODE_PRIVATE)
        val ed = prefs.edit()
        for ((k, v) in ajustes) {
            if (!todos && prefs.contains(k)) continue
            when (v) {
                is Boolean -> ed.putBoolean(k, v)
                is Int -> ed.putInt(k, v)
                is Long -> ed.putLong(k, v)
                is Float -> ed.putFloat(k, v)
                is String -> ed.putString(k, v)
            }
        }
        ed.apply()
    }

    /** Elysium (si está) ofrece entonces quitar la de antes. «quien» le dice que el aviso es de verdad nuestro. */
    fun avisaElysium(ctx: Context) {
        val quien = PendingIntent.getBroadcast(ctx, 0, Intent("${Mudanza.NUEVO}.QUIEN").setPackage(ctx.packageName), PendingIntent.FLAG_IMMUTABLE)
        runCatching {
            ctx.sendBroadcast(
                Intent(Mudanza.AVISO_ELYSIUM).setPackage(Mudanza.ELYSIUM)
                    .putExtra("de", Mudanza.VIEJO).putExtra("a", ctx.packageName).putExtra("quien", quien),
            )
        }
    }

    /** Si hay que enseñar «Tus notas ya están aquí» (una vez, hasta que se cierra). */
    fun avisoPendiente(ctx: Context): Int? {
        val p = ctx.getSharedPreferences(Mudanza.PREFS, Context.MODE_PRIVATE)
        return if (p.getBoolean("aviso", false)) p.getInt("notas", 0) else null
    }

    fun cierraAviso(ctx: Context) {
        ctx.getSharedPreferences(Mudanza.PREFS, Context.MODE_PRIVATE).edit().putBoolean("aviso", false).apply()
    }

    /** Abre la pantalla del sistema para quitar la app de antes (la confirma quien usa la app). */
    fun quitaVieja(ctx: Context) {
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${Mudanza.VIEJO}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
