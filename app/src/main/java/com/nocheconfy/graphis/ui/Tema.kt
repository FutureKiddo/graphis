package com.nocheconfy.graphis.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.nocheconfy.graphis.R

/** El estilo Dylancius de la familia: fondo negro, letra blanca Inter Tight y el azul de Graphis. */
object Tema {
    val negro = Color(0xFF000000)
    val panel = Color(0xFF0E0E10)
    val tarjeta = Color(0xFF161618)
    val activo = Color(0xFF1F1F22)
    val encima = Color(0xFF26262A)
    val raya = Color(0xFF2C2C31)
    val texto = Color(0xFFF4F4F5)
    val textoSuave = Color(0xFFD2D2D7)
    val textoGris = Color(0xFFA6A6AD)
    val acento = Color(0xFF8FB4FF)
    val sobreAcento = Color(0xFF0A1020)
    val papel = Color(0xFFF3F0E8)
    val peligro = Color(0xFFFF8A80)

    @OptIn(ExperimentalTextApi::class)
    private fun peso(p: Int) = Font(R.font.inter_tight, FontWeight(p), variationSettings = FontVariation.Settings(FontVariation.weight(p)))

    val letra = FontFamily(peso(400), peso(500), peso(600), peso(700))

    fun estilo(tam: TextUnit, peso: Int = 400, color: Color = texto, espacio: TextUnit = 0.em) =
        TextStyle(fontFamily = letra, fontSize = tam, fontWeight = FontWeight(peso), color = color, letterSpacing = espacio)

    val titulo = estilo(30.sp, 700, espacio = (-0.02).em)
    val tituloPequeno = estilo(21.sp, 700, espacio = (-0.02).em)
    val normal = estilo(16.sp)
    val fuerte = estilo(16.sp, 600)
    val pequeno = estilo(13.sp, color = textoGris)
    val boton = estilo(15.sp, 500)

    /** Los colores de las carpetas: los de la familia. */
    val coloresCarpeta = listOf(
        0xFF8FB4FF, 0xFFB5CF8E, 0xFFF2A97F, 0xFFCDB4F5, 0xFFE9C46A, 0xFF6FD3D3, 0xFFF2704F, 0xFFE6E6EA,
    ).map { it.toInt() }

    /** Los seis colores a mano en el lienzo (como en el diseño). */
    val coloresLienzo = listOf(
        0xFF1D1D1F to "Negro", 0xFF2F5BD3 to "Azul", 0xFFB5452F to "Ocre rojo",
        0xFFE0A93B to "Ocre amarillo", 0xFF3F7D4E to "Verde", 0xFFFFFFFF to "Blanco",
    ).map { it.first.toInt() to it.second }

    /** «Más colores»: una paleta amplia, de claros a oscuros. */
    val paleta: List<Int> = listOf(
        0xFF1D1D1F, 0xFF4A4A4F, 0xFF8A8A90, 0xFFC8C8CC, 0xFFFFFFFF, 0xFFF3F0E8,
        0xFF7A1F1F, 0xFFB5452F, 0xFFE0573B, 0xFFF28B6B, 0xFFF7B9A3, 0xFFFFE0D6,
        0xFF7A4A12, 0xFFC27A1E, 0xFFE0A93B, 0xFFF2CE6B, 0xFFF7E3A3, 0xFFFFF5D6,
        0xFF1F4D2B, 0xFF3F7D4E, 0xFF5FA86B, 0xFF94CF8E, 0xFFC4E6BD, 0xFFE6F5E1,
        0xFF0F3D5C, 0xFF1E6F99, 0xFF2F9CC9, 0xFF6FC6E3, 0xFFA8E0F0, 0xFFDDF3FA,
        0xFF1A2A6C, 0xFF2F5BD3, 0xFF5A82F0, 0xFF8FB4FF, 0xFFC3D6FF, 0xFFE6EEFF,
        0xFF3D1F6C, 0xFF6A3FB5, 0xFF9A6FE0, 0xFFCDB4F5, 0xFFE3D6FA, 0xFFF3EDFD,
        0xFF6C1F4D, 0xFFB53F80, 0xFFE06FAE, 0xFFF4A6C0, 0xFFF9D0DE, 0xFFFDEEF3,
    ).map { it.toInt() }
}
