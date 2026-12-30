package com.nocheconfy.graphis

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.lifecycle.lifecycleScope
import com.nocheconfy.graphis.mudanza.Mudanza
import com.nocheconfy.graphis.mudanza.TraeDatos
import com.nocheconfy.graphis.mudanza.local
import com.nocheconfy.graphis.mudanza.mudada
import com.nocheconfy.graphis.tinta.Ejemplo
import com.nocheconfy.graphis.tinta.Prueba
import com.nocheconfy.graphis.ui.AvisoCambio
import com.nocheconfy.graphis.ui.AvisoMudanza
import com.nocheconfy.graphis.ui.PuentePantalla
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.nocheconfy.graphis.tinta.Tinta
import com.nocheconfy.graphis.ui.BibliotecaPantalla
import com.nocheconfy.graphis.ui.BotonLapiz
import com.nocheconfy.graphis.ui.Graphis
import com.nocheconfy.graphis.ui.NotaPantalla
import com.nocheconfy.graphis.ui.Tema

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // la carpeta y los ajustes de cuando la app se llamaba Kora pasan a llamarse «graphis» (una vez)
        Mudanza.local(this)
        if (BuildConfig.PUENTE && Mudanza.mudada(this)) {
            // la app de antes, cuando Graphis ya se lo ha llevado todo
            setContent { PuentePantalla() }
            return
        }
        Tinta.inicia(this)
        if (intent?.getStringExtra("prueba") == "fallo-mudanza") fallaUnaVez = true
        // la biblioteca de ejemplo de las capturas (solo con la biblioteca vacía; ver Ejemplo)
        if (intent?.getStringExtra("prueba") == "ejemplo") Ejemplo.pon(this, java.io.File(filesDir, Mudanza.CARPETA))
        val graphis = Graphis.de(this)
        aviso.value = TraeDatos.avisoPendiente(this)?.let { AvisoCambio.Traido(it) }
        if (!BuildConfig.PUENTE) traeLoDeAntes(desdeElysium(intent))
        // hojas de prueba de los pinceles, sin tocar la pantalla (ver Prueba)
        if (intent?.getStringExtra("prueba") == "pinceles") Prueba.vuelca(this)
        setContent {
            // la nota abierta (null = la biblioteca); se recuerda al girar la pantalla
            var abierta by rememberSaveable { mutableStateOf<String?>(null) }
            Box(Modifier.fillMaxSize().background(Tema.negro)) {
                AnimatedContent(
                    targetState = abierta,
                    transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                    label = "pantalla",
                ) { id ->
                    if (id == null) {
                        BibliotecaPantalla(graphis, alAbrir = { abierta = it })
                    } else {
                        NotaPantalla(graphis, id, alVolver = { abierta = null })
                    }
                }
                val a = aviso.value
                if (a != null && abierta == null) {
                    AvisoMudanza(
                        a,
                        alCerrar = { TraeDatos.cierraAviso(this@MainActivity); aviso.value = null },
                        Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
                        alReintentar = { aviso.value = null; traeLoDeAntes(desdeElysium(intent)) },
                    )
                }
            }
        }
    }

    /** Lo que se enseña abajo del cambio de nombre (null = nada). */
    private val aviso = mutableStateOf<AvisoCambio?>(null)

    /** Elysium la abre así dentro del cambio de nombre: al acabar, se vuelve a Elysium, que es quien ofrece quitar Kora. */
    private fun desdeElysium(i: Intent?) = i?.getStringExtra(Mudanza.EXTRA_ELYSIUM) == "1"

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getStringExtra("prueba") == "fallo-mudanza") fallaUnaVez = true
        if (!BuildConfig.PUENTE && desdeElysium(intent)) traeLoDeAntes(true)
    }

    /** Si ya se están trayendo las notas (no se empieza otra vez a la vez: las dos usarían la misma carpeta). */
    private var trayendo = false
    /** Si Elysium la pidió mientras ya se traían: al acabar, se cierra igual que si la hubiera abierto él. */
    private var cerrarAlAcabar = false
    /** Para probar el aviso de error: el próximo intento falla adrede (ver [TraeDatos.trae]). */
    private var fallaUnaVez = false

    /**
     * Se trae las notas de la app de antes (Kora) si está la versión puente; al acabar, la app vuelve a empezar con
     * ellas, o se cierra si la abrió Elysium. Si falla, no se avisa a nadie: se enseña el error y se puede reintentar.
     */
    private fun traeLoDeAntes(desdeElysium: Boolean) {
        if (trayendo) {
            if (desdeElysium) cerrarAlAcabar = true
            return
        }
        when (TraeDatos.mira(this)) {
            TraeDatos.Resultado.HaceFaltaPuente -> aviso.value = AvisoCambio.Actualiza
            is TraeDatos.Resultado.Hecha -> {
                trayendo = true
                trae()
            }
            TraeDatos.Resultado.Nada -> if (desdeElysium && TraeDatos.hecha(this)) {
                // ya se trajo antes y Elysium no se enteró: se le vuelve a avisar
                TraeDatos.avisaElysium(this)
                TraeDatos.cierraAviso(this)
                finish()
            }
            is TraeDatos.Resultado.Fallo -> Unit
        }
    }

    /** Lo de [traeLoDeAntes] cuando está el puente: en un hilo de disco; [trayendo] ya está puesto. */
    private fun trae() {
        lifecycleScope.launch {
            val falla = fallaUnaVez.also { fallaUnaVez = false }
            val r = try {
                withContext(Dispatchers.IO) { TraeDatos.trae(this@MainActivity, fallaAdrede = falla) }
            } finally {
                trayendo = false
            }
            when (r) {
                is TraeDatos.Resultado.Hecha -> {
                    Graphis.olvida()
                    // se mira al acabar: Elysium puede haberla pedido mientras tanto (onNewIntent)
                    if (desdeElysium(intent) || cerrarAlAcabar) {
                        TraeDatos.cierraAviso(this@MainActivity)
                        finish()
                    } else {
                        recreate()
                    }
                }
                is TraeDatos.Resultado.Fallo -> {
                    Log.w("Graphis", "No se trajeron las notas de la app de antes: ${r.texto}")
                    aviso.value = AvisoCambio.Fallo(r.texto)
                }
                TraeDatos.Resultado.HaceFaltaPuente -> aviso.value = AvisoCambio.Actualiza
                TraeDatos.Resultado.Nada -> Unit
            }
        }
    }

    // el botón del lateral del lápiz: se mira antes de que el evento llegue a Compose
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val traducido = BotonLapiz.mira(ev) ?: return super.dispatchTouchEvent(ev)
        return try {
            super.dispatchTouchEvent(traducido)
        } finally {
            traducido.recycle()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        BotonLapiz.tecla(event) || super.dispatchKeyEvent(event)
}
