package com.nocheconfy.graphis.modelo

/** Qué hace el botón del lateral del lápiz (el del S Pen) mientras se mantiene pulsado. El id se guarda en los ajustes. */
enum class AccionBoton(val id: Int, val nombre: String, val explica: String) {
    BORRAR(0, "Borrar", "Mientras mantienes el botón, el lápiz borra. Al soltarlo vuelve a dibujar."),
    MOVER(1, "Mover la hoja", "Mientras mantienes el botón, el lápiz arrastra la hoja en vez de dibujar."),
    NADA(2, "Nada", "El botón no cambia nada: el lápiz dibuja igual.");

    companion object {
        fun de(id: Int): AccionBoton = entries.firstOrNull { it.id == id } ?: BORRAR
    }
}

/** Lo que hace el lápiz desde que toca la hoja hasta que se levanta. */
enum class UsoLapiz { DIBUJA, BORRA, MUEVE }

/** El botón manda sobre la herramienta: con «Borrar», el botón borra aunque esté elegido el rotulador. */
fun usoDelLapiz(herramienta: Herramienta, botonPulsado: Boolean, accion: AccionBoton): UsoLapiz = when {
    botonPulsado && accion == AccionBoton.BORRAR -> UsoLapiz.BORRA
    botonPulsado && accion == AccionBoton.MOVER -> UsoLapiz.MUEVE
    herramienta == Herramienta.BORRADOR -> UsoLapiz.BORRA
    else -> UsoLapiz.DIBUJA
}
