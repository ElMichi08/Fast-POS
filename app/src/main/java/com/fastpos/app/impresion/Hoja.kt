package com.fastpos.app.impresion

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.google.zxing.common.BitMatrix
import kotlin.math.ceil

/** Una página que crece hacia abajo. Se anota lo que lleva y al final se dibuja de una vez. */
class Hoja {
    private val trazos = mutableListOf<(Canvas) -> Unit>()
    var alto = 0f
        private set

    fun espacio(puntos: Int) = apply { alto += puntos }

    fun centrado(texto: String, tamano: Float, negrita: Boolean = false) = apply {
        val bloque = bloque(texto, tamano, negrita, Ticket.ANCHO, Layout.Alignment.ALIGN_CENTER)
        poner(bloque, 0f, alto)
        alto += bloque.height
    }

    /** Letras blancas sobre una franja negra: lo que no se puede pasar por alto. */
    fun destacado(texto: String, tamano: Float) = apply {
        val bloque = bloque(texto, tamano, true, Ticket.ANCHO, Layout.Alignment.ALIGN_CENTER, Color.WHITE)
        val desde = alto
        val hasta = desde + bloque.height + 16
        trazos += { it.drawRect(0f, desde, Ticket.ANCHO.toFloat(), hasta, Paint().apply { color = Color.BLACK }) }
        poner(bloque, 0f, desde + 8)
        alto = hasta
    }

    /** [inicio] queda en su propia columna y el texto largo baja sin meterse debajo. */
    fun fila(inicio: String, texto: String, tamano: Float, negrita: Boolean = true, importe: String = "") = apply {
        val ultimo = alDerecho(importe, tamano, negrita)
        val izquierda = bloque(inicio, tamano, negrita, COLUMNA)
        val medio = bloque(texto, tamano, negrita, Ticket.ANCHO - COLUMNA - ocupado(ultimo))
        poner(izquierda, 0f, alto)
        poner(medio, COLUMNA.toFloat(), alto)
        poner(ultimo, (Ticket.ANCHO - ultimo.width).toFloat(), alto)
        alto += maxOf(izquierda.height, medio.height)
    }

    /** Nombre a la izquierda y valor pegado al borde derecho. */
    fun dato(nombre: String, valor: String, tamano: Float, negrita: Boolean = false) = apply {
        val ultimo = alDerecho(valor, tamano, negrita)
        val primero = bloque(nombre, tamano, negrita, Ticket.ANCHO - ocupado(ultimo))
        poner(primero, 0f, alto)
        poner(ultimo, (Ticket.ANCHO - ultimo.width).toFloat(), alto)
        alto += maxOf(primero.height, ultimo.height)
    }

    fun linea() = apply {
        val y = alto + 14
        val pincel = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 3f
            pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
        }
        trazos += { it.drawLine(0f, y, Ticket.ANCHO.toFloat(), y, pincel) }
        alto += 28
    }

    /** Centrado y a un punto por módulo: si se estira, las barras se deforman y no se pueden leer. */
    fun barras(puntos: BitMatrix) = apply {
        val x0 = ((Ticket.ANCHO - puntos.width) / 2).toFloat()
        val y0 = alto
        val negro = Paint().apply { color = Color.BLACK }
        trazos += { lienzo ->
            for (x in 0 until puntos.width) if (puntos.get(x, 0)) lienzo.drawRect(x0 + x, y0, x0 + x + 1, y0 + puntos.height, negro)
        }
        alto += puntos.height
    }

    /** Sin transparencias ni colores, 565 ocupa la mitad de memoria. */
    fun dibujar(): Bitmap = Bitmap.createBitmap(Ticket.ANCHO, alto.toInt().coerceAtLeast(1), Bitmap.Config.RGB_565).also { b ->
        val lienzo = Canvas(b)
        lienzo.drawColor(Color.WHITE)
        dibujarEn(lienzo)
    }

    fun dibujarEn(lienzo: Canvas) = trazos.forEach { it(lienzo) }

    /** Del ancho justo de su texto: un importe nunca se parte en dos renglones. */
    private fun alDerecho(texto: String, tamano: Float, negrita: Boolean): StaticLayout =
        bloque(texto, tamano, negrita, ceil(Layout.getDesiredWidth(texto, pincel(tamano, negrita))).toInt())

    private fun ocupado(bloque: StaticLayout) = if (bloque.width == 0) 0 else bloque.width + SEPARACION

    private fun poner(bloque: StaticLayout, x: Float, y: Float) {
        trazos += { lienzo ->
            lienzo.save()
            lienzo.translate(x, y)
            bloque.draw(lienzo)
            lienzo.restore()
        }
    }

    private fun bloque(
        texto: String, tamano: Float, negrita: Boolean, ancho: Int,
        alineado: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL, tinta: Int = Color.BLACK,
    ): StaticLayout = StaticLayout.Builder.obtain(texto, 0, texto.length, pincel(tamano, negrita, tinta), ancho).setAlignment(alineado).build()

    private fun pincel(tamano: Float, negrita: Boolean, tinta: Int = Color.BLACK) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = tamano
        color = tinta
        typeface = if (negrita) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private companion object {
        const val COLUMNA = 80
        const val SEPARACION = 16
    }
}
