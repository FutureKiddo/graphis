package com.nocheconfy.graphis.ui

import android.view.KeyEvent
import android.view.MotionEvent

/**
 * Si el botón del lateral del lápiz está pulsado ahora mismo. Cada fabricante lo cuenta a su manera, así que se miran
 * las tres: el bit BUTTON_STYLUS_PRIMARY del evento (lo normal en Android), las acciones propias de Samsung
 * (211, 212 y 213, que llegan en vez de DOWN, UP y MOVE cuando se toca con el botón pulsado) y, desde Android 14,
 * la tecla KEYCODE_STYLUS_BUTTON_PRIMARY. La actividad le pasa todos los eventos antes que a Compose.
 */
object BotonLapiz {
    private const val SAMSUNG_BAJA = 211
    private const val SAMSUNG_SUBE = 212
    private const val SAMSUNG_MUEVE = 213
    private const val TECLA_BOTON = 308 // KeyEvent.KEYCODE_STYLUS_BUTTON_PRIMARY (API 34)

    private var porBit = false
    private var porSamsung = false
    private var porTecla = false

    val pulsado: Boolean get() = porBit || porSamsung || porTecla

    /** Se avisa la primera vez que se nota el botón (para decir qué hace y dónde se cambia). */
    var alNotarlo: (() -> Unit)? = null

    private fun nota(antes: Boolean) {
        if (!antes && pulsado) alNotarlo?.invoke()
    }

    /**
     * Mira un evento táctil. Si es una de las acciones de Samsung devuelve una copia con la acción normal,
     * que es la que hay que pasar a la vista (y reciclar después); si no, null.
     */
    fun mira(ev: MotionEvent): MotionEvent? {
        val antes = pulsado
        val normal = when (ev.actionMasked) {
            SAMSUNG_BAJA -> MotionEvent.ACTION_DOWN
            SAMSUNG_SUBE -> MotionEvent.ACTION_UP
            SAMSUNG_MUEVE -> MotionEvent.ACTION_MOVE
            else -> -1
        }
        if (normal >= 0) {
            porSamsung = normal != MotionEvent.ACTION_UP
            nota(antes)
            return MotionEvent.obtain(ev).apply { action = normal }
        }
        val tipo = ev.getToolType(0)
        if (tipo == MotionEvent.TOOL_TYPE_STYLUS || tipo == MotionEvent.TOOL_TYPE_ERASER) {
            porBit = ev.buttonState and MotionEvent.BUTTON_STYLUS_PRIMARY != 0
            if (ev.actionMasked == MotionEvent.ACTION_DOWN) porSamsung = false
        }
        if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) porSamsung = false
        nota(antes)
        return null
    }

    /** Mira una tecla. Devuelve true si era la del botón del lápiz (y entonces ya está atendida). */
    fun tecla(ev: KeyEvent): Boolean {
        if (ev.keyCode != TECLA_BOTON) return false
        val antes = pulsado
        porTecla = ev.action == KeyEvent.ACTION_DOWN
        nota(antes)
        return true
    }
}
