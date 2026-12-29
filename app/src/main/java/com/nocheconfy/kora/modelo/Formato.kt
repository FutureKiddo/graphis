package com.nocheconfy.kora.modelo

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * El archivo de una página (.kora), comprimido con gzip:
 *
 *     "KORA"  versión (short)  número de trazos (int)
 *     por trazo: herramienta (byte), aparato (byte), color ARGB (int), grosor (float), número de puntos (int)
 *     por punto: x, y (float), t (int, ms desde el principio del trazo), presión, inclinación, orientación (float, NaN si no hay)
 *
 * Es nuestro y no depende de androidx.ink, así las notas se pueden leer siempre, cambie lo que cambie la librería.
 */
object Formato {
    private val MAGIA = byteArrayOf('K'.code.toByte(), 'O'.code.toByte(), 'R'.code.toByte(), 'A'.code.toByte())
    const val VERSION: Short = 1
    private const val MAX_TRAZOS = 200_000
    private const val MAX_PUNTOS = 2_000_000

    fun escribe(trazos: List<Trazo>, salida: OutputStream) {
        val d = DataOutputStream(BufferedOutputStream(GZIPOutputStream(salida)))
        d.write(MAGIA)
        d.writeShort(VERSION.toInt())
        d.writeInt(trazos.size)
        for (s in trazos) {
            d.writeByte(s.herramienta.id)
            d.writeByte(s.aparato.id)
            d.writeInt(s.color)
            d.writeFloat(s.grosor)
            d.writeInt(s.puntos.size)
            for (p in s.puntos) {
                d.writeFloat(p.x)
                d.writeFloat(p.y)
                d.writeInt(p.t.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt())
                d.writeFloat(p.presion)
                d.writeFloat(p.inclinacion)
                d.writeFloat(p.orientacion)
            }
        }
        d.flush()
        d.close()
    }

    fun lee(entrada: InputStream): List<Trazo> {
        val d = DataInputStream(BufferedInputStream(GZIPInputStream(entrada)))
        val magia = ByteArray(4)
        d.readFully(magia)
        if (!magia.contentEquals(MAGIA)) throw IOException("no es una página de Kora")
        val version = d.readShort()
        if (version < 1 || version > VERSION) throw IOException("página de una versión de Kora más nueva ($version)")
        val n = d.readInt()
        if (n < 0 || n > MAX_TRAZOS) throw IOException("número de trazos imposible: $n")
        var total = 0
        val trazos = ArrayList<Trazo>(n)
        repeat(n) {
            val herramienta = Herramienta.de(d.readByte().toInt())
            val aparato = Aparato.de(d.readByte().toInt())
            val color = d.readInt()
            val grosor = d.readFloat()
            val m = d.readInt()
            total += m
            if (m < 1 || total > MAX_PUNTOS) throw IOException("número de puntos imposible: $m")
            val puntos = ArrayList<Punto>(m)
            repeat(m) {
                puntos += Punto(d.readFloat(), d.readFloat(), d.readInt().toLong(), d.readFloat(), d.readFloat(), d.readFloat())
            }
            trazos += Trazo(herramienta, color, grosor, aparato, puntos)
        }
        return trazos
    }
}
