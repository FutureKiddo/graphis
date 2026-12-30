package com.nocheconfy.graphis.modelo

/** Lo que se puede deshacer. */
sealed interface Cambio {
    /** Trazos que se pusieron al final de la página. */
    class Puestos(val trazos: List<Trazo>) : Cambio

    /** Trazos que se quitaron, con el sitio que tenían (de menor a mayor), para volverlos a poner igual. */
    class Quitados(val trazos: List<Pair<Int, Trazo>>) : Cambio
}

/**
 * Los trazos de una página y su historial. Trabaja sobre la lista que le pasan (en la app, la lista que pinta el lienzo),
 * así lo que se ve y lo que se deshace son siempre lo mismo.
 */
class Editor(val trazos: MutableList<Trazo>, private val maximo: Int = 300) {
    private val hecho = ArrayDeque<Cambio>()
    private val deshecho = ArrayDeque<Cambio>()

    val puedeDeshacer: Boolean get() = hecho.isNotEmpty()
    val puedeRehacer: Boolean get() = deshecho.isNotEmpty()

    fun pon(nuevos: List<Trazo>) {
        if (nuevos.isEmpty()) return
        trazos.addAll(nuevos)
        apunta(Cambio.Puestos(nuevos.toList()))
    }

    /** Quita estos trazos (los que no estén en la página se ignoran). Devuelve cuántos ha quitado. */
    fun quita(fuera: Collection<Trazo>): Int {
        if (fuera.isEmpty()) return 0
        val quitar = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Trazo, Boolean>()).apply { addAll(fuera) }
        val sitios = ArrayList<Pair<Int, Trazo>>()
        trazos.forEachIndexed { i, s -> if (s in quitar) sitios += i to s }
        if (sitios.isEmpty()) return 0
        for (k in sitios.indices.reversed()) trazos.removeAt(sitios[k].first)
        apunta(Cambio.Quitados(sitios))
        return sitios.size
    }

    /** Deja la página en blanco (se puede deshacer). */
    fun vacia(): Int = quita(trazos.toList())

    fun deshaz(): Boolean {
        val c = hecho.removeLastOrNull() ?: return false
        aplica(c, alReves = true)
        deshecho.addLast(c)
        return true
    }

    fun rehaz(): Boolean {
        val c = deshecho.removeLastOrNull() ?: return false
        aplica(c, alReves = false)
        hecho.addLast(c)
        return true
    }

    private fun apunta(c: Cambio) {
        hecho.addLast(c)
        while (hecho.size > maximo) hecho.removeFirst()
        deshecho.clear()
    }

    private fun aplica(c: Cambio, alReves: Boolean) {
        when (c) {
            is Cambio.Puestos ->
                if (alReves) {
                    val fuera = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Trazo, Boolean>()).apply { addAll(c.trazos) }
                    trazos.removeAll { it in fuera }
                } else trazos.addAll(c.trazos)
            is Cambio.Quitados ->
                if (alReves) {
                    for ((i, s) in c.trazos) trazos.add(i.coerceAtMost(trazos.size), s)
                } else {
                    val fuera = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Trazo, Boolean>()).apply { c.trazos.forEach { add(it.second) } }
                    trazos.removeAll { it in fuera }
                }
        }
    }
}
