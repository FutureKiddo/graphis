package com.nocheconfy.graphis.mudanza

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * Solo en la versión puente (el paquete de antes): da todos los datos a Graphis, y a nadie más. El permiso
 * [Mudanza.PERMISO] es de firma: solo lo tiene una app firmada con la misma clave.
 *
 *     content://com.nocheconfy.kora.mudanza/lista              ruta, tamano, sha256 de cada archivo
 *     content://com.nocheconfy.kora.mudanza/archivo?ruta=…     el archivo, solo para leer
 *     call("ajustes")  → {"json": los ajustes}     call("estado") → {"version", "mudada"}
 *     call("hecho")    → la app de antes pasa a enseñar «Ya usas Graphis»
 */
class PuenteMudanza : ContentProvider() {
    override fun onCreate() = true

    private val ctx: Context get() = context ?: throw IllegalStateException("sin contexto")
    private val raiz: File get() = File(ctx.filesDir, Mudanza.CARPETA)

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? {
        if (uri.lastPathSegment != "lista") return null
        Mudanza.pasaCarpeta(ctx.filesDir)
        val c = MatrixCursor(arrayOf("ruta", "tamano", "sha256"))
        Mudanza.lista(raiz).forEach { (ruta, tam, sha) -> c.addRow(arrayOf<Any>(ruta, tam, sha)) }
        return c
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        if (mode != "r" || uri.lastPathSegment != "archivo") throw FileNotFoundException("solo se lee")
        val ruta = Mudanza.rutaSegura(uri.getQueryParameter("ruta").orEmpty()) ?: throw FileNotFoundException("ruta mala")
        val f = File(raiz, ruta)
        if (!f.isFile || !Mudanza.dentro(raiz, f)) throw FileNotFoundException(ruta)
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val prefs = ctx.getSharedPreferences(Mudanza.PREFS, Context.MODE_PRIVATE)
        return when (method) {
            "ajustes" -> Bundle().apply {
                Mudanza.pasaAjustes(ctx)
                putString("json", Mudanza.ajustesAJson(ctx.getSharedPreferences(Mudanza.PREFS_APP, Context.MODE_PRIVATE).all))
            }
            "estado" -> Bundle().apply {
                putString("version", runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty())
                putBoolean("mudada", prefs.getBoolean("mudada", false))
            }
            "hecho" -> {
                prefs.edit().putBoolean("mudada", true).putLong("cuando", System.currentTimeMillis()).apply()
                Bundle().apply { putBoolean("ok", true) }
            }
            else -> null
        }
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
