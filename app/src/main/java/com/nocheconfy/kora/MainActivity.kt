package com.nocheconfy.kora

import android.graphics.Color
import android.os.Bundle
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.nocheconfy.kora.tinta.Prueba
import com.nocheconfy.kora.tinta.Tinta
import com.nocheconfy.kora.ui.BibliotecaPantalla
import com.nocheconfy.kora.ui.BotonLapiz
import com.nocheconfy.kora.ui.Kora
import com.nocheconfy.kora.ui.NotaPantalla
import com.nocheconfy.kora.ui.Tema

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        Tinta.inicia(this)
        val kora = Kora.de(this)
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
                        BibliotecaPantalla(kora, alAbrir = { abierta = it })
                    } else {
                        NotaPantalla(kora, id, alVolver = { abierta = null })
                    }
                }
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
