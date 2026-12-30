package com.nocheconfy.graphis.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.graphis.R
import com.nocheconfy.graphis.mudanza.Mudanza
import com.nocheconfy.graphis.mudanza.TraeDatos

/** Lo que se enseña del cambio de nombre en Graphis: abajo, sobre la biblioteca, hasta que se cierra. */
sealed interface AvisoCambio {
    /** Ya se trajo todo: [notas] notas nuevas. */
    data class Traido(val notas: Int) : AvisoCambio
    /** Está la app de antes, pero sin la versión que da los datos. */
    data object Actualiza : AvisoCambio
    /** No se pudieron traer: las notas siguen enteras en la app de antes. */
    data class Fallo(val porque: String) : AvisoCambio
}

@Composable
fun AvisoMudanza(aviso: AvisoCambio, alCerrar: () -> Unit, modifier: Modifier = Modifier, alReintentar: () -> Unit = {}) {
    val ctx = LocalContext.current
    val texto = when (aviso) {
        is AvisoCambio.Traido -> when (aviso.notas) {
            0 -> "Ya tienes aquí todo lo de la app de antes. Ahora puedes quitarla."
            1 -> "Tu nota de la app de antes ya está aquí. Ahora puedes quitarla."
            else -> "Tus ${aviso.notas} notas de la app de antes ya están aquí. Ahora puedes quitarla."
        }
        AvisoCambio.Actualiza -> "Kora ahora se llama Graphis. Para traerte tus notas, actualiza la app de antes desde la Tienda de Elysium y vuelve a abrir esta."
        is AvisoCambio.Fallo -> "No se han podido traer tus notas de la app de antes. Siguen enteras allí: vuelve a intentarlo."
    }
    Column(
        modifier.widthIn(max = 560.dp).fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(22.dp)).background(Tema.encima).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Texto(texto, Tema.estilo(16.sp, 500))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (aviso is AvisoCambio.Traido && TraeDatos.viejaInstalada(ctx)) {
                Boton("Quitar la de antes", { TraeDatos.quitaVieja(ctx); alCerrar() }, principal = true)
            }
            if (aviso is AvisoCambio.Fallo) Boton("Reintentar", alReintentar, principal = true)
            Boton(if (aviso is AvisoCambio.Traido) "Vale" else "Más tarde", alCerrar)
        }
    }
}

/** La app de antes (la versión puente), cuando Graphis ya se lo ha llevado todo. */
@Composable
fun PuentePantalla() {
    val ctx = LocalContext.current
    Box(Modifier.fillMaxSize().background(Tema.negro).safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 460.dp).padding(28.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Image(painterResource(R.drawable.icono_pluma), null, Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)).background(Tema.tarjeta))
            Texto("Ya usas Graphis", Tema.estilo(30.sp, 700, espacio = Tema.titulo.letterSpacing))
            Texto(
                "Kora ahora se llama Graphis, y tus notas ya están allí. Esta es la app de antes: ya no hace falta y puedes quitarla.",
                Tema.estilo(17.sp, 400, Tema.textoSuave),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Boton("Abrir Graphis", { abreGraphis(ctx) }, principal = true)
                Boton("Quitar esta app", { quitaEsta(ctx) })
            }
        }
    }
}

private fun abreGraphis(ctx: Context) {
    ctx.packageManager.getLaunchIntentForPackage(Mudanza.NUEVO)?.let { runCatching { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
}

private fun quitaEsta(ctx: Context) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_DELETE, android.net.Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
