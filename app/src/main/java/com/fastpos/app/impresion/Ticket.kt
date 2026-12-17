package com.fastpos.app.impresion

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.common.BitMatrix
import java.io.ByteArrayOutputStream

/**
 * Arma un ticket en ESC/POS, el lenguaje común de las impresoras térmicas.
 * Todo va como imagen: las letras propias de la impresora cambian las tildes por caracteres chinos.
 */
class Ticket {
    private val bytes = ByteArrayOutputStream()

    init { orden(0x1B, 0x40) }

    fun centrado(si: Boolean) = apply { orden(0x1B, 0x61, if (si) 1 else 0) }
    fun avanzar(lineas: Int) = apply { orden(0x1B, 0x64, lineas) }

    /** Avanza hasta pasar la cuchilla y corta. Sin cuchilla, solo avanza. */
    fun cortar() = apply { orden(0x1D, 0x56, 66, 0) }

    fun imagen(puntos: BitMatrix) = imagen(puntos.width, puntos.height, puntos::get)

    /** Va por franjas: una orden larga no cabe entera en la memoria de la impresora. */
    fun imagen(dibujo: Bitmap) = apply {
        val ancho = dibujo.width
        val franja = IntArray(ancho * ALTO_FRANJA)
        for (desde in 0 until dibujo.height step ALTO_FRANJA) {
            val alto = minOf(ALTO_FRANJA, dibujo.height - desde)
            dibujo.getPixels(franja, 0, ancho, 0, desde, ancho, alto)
            imagen(ancho, alto) { x, y -> Color.green(franja[y * ancho + x]) < 128 }
        }
    }

    /** [negro] dice si se quema el punto (x, y). Hay 8 puntos por milímetro. */
    fun imagen(ancho: Int, alto: Int, negro: (Int, Int) -> Boolean) = apply {
        val porFila = (ancho + 7) / 8
        orden(0x1D, 0x76, 0x30, 0, porFila and 0xFF, porFila shr 8, alto and 0xFF, alto shr 8)
        for (y in 0 until alto) for (b in 0 until porFila) {
            var octeto = 0
            for (bit in 0 until 8) {
                val x = b * 8 + bit
                if (x < ancho && negro(x, y)) octeto = octeto or (0x80 shr bit)
            }
            bytes.write(octeto)
        }
    }

    fun listo(): ByteArray = bytes.toByteArray()

    private fun orden(vararg valores: Int) = valores.forEach(bytes::write)

    companion object {
        /** Puntos que se imprimen a lo ancho en papel de 80 mm. */
        const val ANCHO = 576
        private const val ALTO_FRANJA = 256
    }
}
