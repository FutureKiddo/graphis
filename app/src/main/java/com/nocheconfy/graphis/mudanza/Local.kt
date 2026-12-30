package com.nocheconfy.graphis.mudanza

import android.content.Context

/** Dentro de la misma app, al arrancar: la carpeta y los ajustes de antes («kora») pasan a llamarse «graphis». */
fun Mudanza.local(ctx: Context) {
    pasaCarpeta(ctx.filesDir)
    pasaAjustes(ctx)
}

/** Los ajustes de antes («kora») → los de ahora («graphis»), sin pisar ninguno que ya exista. */
fun Mudanza.pasaAjustes(ctx: Context) {
    val antes = ctx.getSharedPreferences(PREFS_ANTES, Context.MODE_PRIVATE)
    val todos = antes.all
    if (todos.isEmpty()) return
    val ahora = ctx.getSharedPreferences(PREFS_APP, Context.MODE_PRIVATE)
    val ed = ahora.edit()
    for ((k, v) in todos) {
        if (ahora.contains(k)) continue
        when (v) {
            is Boolean -> ed.putBoolean(k, v)
            is Int -> ed.putInt(k, v)
            is Long -> ed.putLong(k, v)
            is Float -> ed.putFloat(k, v)
            is String -> ed.putString(k, v)
        }
    }
    if (ed.commit()) {
        antes.edit().clear().commit()
        ctx.deleteSharedPreferences(PREFS_ANTES)
    }
}

/** En la versión puente: si Graphis ya se lo ha llevado todo (entonces solo se enseña «Ya usas Graphis»). */
fun Mudanza.mudada(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("mudada", false)
