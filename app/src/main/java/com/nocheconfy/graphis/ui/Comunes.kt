package com.nocheconfy.graphis.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

@Composable
fun Texto(t: String, estilo: TextStyle = Tema.normal, modifier: Modifier = Modifier, lineas: Int = Int.MAX_VALUE) {
    BasicText(t, modifier, style = estilo, maxLines = lineas, overflow = TextOverflow.Ellipsis)
}

@Composable
fun Icono(v: ImageVector, color: Color = Tema.texto, tam: Dp = 22.dp, modifier: Modifier = Modifier) {
    Image(rememberVectorPainter(v), contentDescription = null, modifier = modifier.size(tam), colorFilter = ColorFilter.tint(color))
}

/** Botón cuadrado con un icono. Pulsado ([activo]) va en blanco con el icono negro, como en el diseño. */
@Composable
fun BotonIcono(
    v: ImageVector,
    descripcion: String,
    alPulsar: () -> Unit,
    modifier: Modifier = Modifier,
    activo: Boolean = false,
    fondo: Color = Color.Transparent,
    color: Color = Tema.texto,
    tam: Dp = 44.dp,
    habilitado: Boolean = true,
) {
    Box(
        modifier
            .size(tam)
            .clip(RoundedCornerShape(12.dp))
            .background(if (activo) Tema.texto else fondo)
            .clickable(enabled = habilitado, role = Role.Button, onClick = alPulsar)
            .semantics { contentDescription = descripcion },
        contentAlignment = Alignment.Center,
    ) {
        Icono(v, if (activo) Color.Black else color.copy(alpha = if (habilitado) 1f else 0.3f))
    }
}

/** Botón de texto: [principal] va en el azul de Graphis; si no, en gris oscuro. */
@Composable
fun Boton(
    texto: String,
    alPulsar: () -> Unit,
    modifier: Modifier = Modifier,
    principal: Boolean = false,
    icono: ImageVector? = null,
    peligro: Boolean = false,
) {
    val tinta = when {
        principal -> Tema.sobreAcento
        peligro -> Tema.peligro
        else -> Tema.texto
    }
    Row(
        modifier
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (principal) Tema.acento else Tema.activo)
            .clickable(role = Role.Button, onClick = alPulsar)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icono != null) {
            Icono(icono, tinta, 18.dp)
            Spacer(Modifier.size(8.dp))
        }
        Texto(texto, Tema.estilo(Tema.boton.fontSize, if (principal) 600 else 500, tinta), lineas = 1)
    }
}

/** Una pastilla redonda (filtros, «Solo lápiz»...). */
@Composable
fun Pastilla(texto: String, activa: Boolean, alPulsar: () -> Unit, modifier: Modifier = Modifier, icono: ImageVector? = null, fondo: Color = Tema.tarjeta) {
    Row(
        modifier
            .height(36.dp)
            .clip(RoundedCornerShape(50))
            .background(if (activa) Tema.texto else fondo)
            .clickable(role = Role.Button, onClick = alPulsar)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icono != null) {
            Icono(icono, if (activa) Color.Black else Tema.texto, 18.dp)
            Spacer(Modifier.size(6.dp))
        }
        Texto(texto, Tema.estilo(Tema.boton.fontSize, 600, if (activa) Color.Black else Tema.texto), lineas = 1)
    }
}

@Composable
fun Campo(
    valor: String,
    alCambiar: (String) -> Unit,
    pista: String,
    modifier: Modifier = Modifier,
    alListo: () -> Unit = {},
    enfocar: Boolean = false,
    icono: ImageVector? = null,
    fondo: Color = Tema.tarjeta,
) {
    val foco = remember { FocusRequester() }
    if (enfocar) LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
    Row(
        modifier
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(fondo)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icono != null) {
            Icono(icono, Tema.textoGris, 18.dp)
            Spacer(Modifier.size(10.dp))
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (valor.isEmpty()) Texto(pista, Tema.estilo(Tema.normal.fontSize, color = Tema.textoGris), lineas = 1)
            BasicTextField(
                value = valor,
                onValueChange = alCambiar,
                singleLine = true,
                textStyle = Tema.normal,
                cursorBrush = SolidColor(Tema.acento),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { alListo() }),
                modifier = Modifier.fillMaxWidth().focusRequester(foco),
            )
        }
    }
}

/** Una ventana sobre la pantalla (renombrar, elegir color, opciones...). */
@Composable
fun Ventana(titulo: String, alCerrar: () -> Unit, contenido: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = alCerrar) {
        Column(
            Modifier
                .widthIn(max = 460.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Tema.tarjeta)
                // con muchas opciones (cuadernos, colores) la ventana se desliza en vez de salirse
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Texto(titulo, Tema.tituloPequeno)
            contenido()
        }
    }
}

/** Una fila de un menú dentro de una [Ventana]. */
@Composable
fun Opcion(texto: String, icono: ImageVector, alPulsar: () -> Unit, peligro: Boolean = false, habilitada: Boolean = true) {
    val c = if (peligro) Tema.peligro else Tema.texto
    Row(
        Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = habilitada, role = Role.Button, onClick = alPulsar)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icono(icono, c.copy(alpha = if (habilitada) 1f else 0.35f), 20.dp)
        Spacer(Modifier.size(14.dp))
        Texto(texto, Tema.estilo(Tema.normal.fontSize, 500, c.copy(alpha = if (habilitada) 1f else 0.35f)), lineas = 1)
    }
}

/** Un círculo de color para elegir (con aro blanco si es el elegido). */
@Composable
fun Muestra(color: Int, elegida: Boolean, nombre: String, alPulsar: () -> Unit, tam: Dp = 26.dp) {
    Box(
        Modifier
            .size(tam + 12.dp)
            .clip(RoundedCornerShape(50))
            .background(if (elegida) Tema.texto else Color.Transparent)
            .padding(2.dp)
            .clip(RoundedCornerShape(50))
            .background(Tema.panel)
            .padding(3.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(color))
            .clickable(role = Role.Button, onClick = alPulsar)
            .semantics { contentDescription = nombre },
    )
}
