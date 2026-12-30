package com.nocheconfy.graphis.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/** Mandar archivos a otra app (WhatsApp, Drive, correo, Quick Share...) con la hoja de compartir de Android. */
object Compartir {
    /** Donde se dejan los archivos de cada envío; se vacía en el siguiente. */
    fun carpeta(context: Context) = File(context.cacheDir, "compartir")

    fun envia(context: Context, archivos: List<File>, tipo: String, titulo: String) {
        if (archivos.isEmpty()) return
        val autoridad = context.packageName + ".archivos"
        val uris = archivos.map { FileProvider.getUriForFile(context, autoridad, it) }
        val envio = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
        envio.type = tipo
        envio.putExtra(Intent.EXTRA_TITLE, titulo)
        // el permiso de leerlos va con el envío, también para la vista previa de la hoja de compartir
        envio.clipData = ClipData.newUri(context.contentResolver, archivos[0].name, uris[0]).apply {
            uris.drop(1).forEach { addItem(ClipData.Item(it)) }
        }
        envio.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(envio, titulo).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
}
