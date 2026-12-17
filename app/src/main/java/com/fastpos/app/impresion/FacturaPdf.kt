package com.fastpos.app.impresion

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.fastpos.app.datos.Factura
import com.fastpos.app.datos.FormaPago
import com.fastpos.app.factura.Ambiente
import com.fastpos.app.factura.comoSecuencial
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.math.RoundingMode

/** Hoja A4, en puntos de 1/72 de pulgada. */
internal const val ANCHO_A4 = 595
internal const val ALTO_A4 = 842

/** La factura para el correo, con la distribución del modelo del SRI (ficha técnica offline, anexo 2). */
fun pdfDeFactura(factura: Factura): ByteArray {
    val documento = PdfDocument()
    try {
        var abierta: PdfDocument.Page? = null
        var numero = 0
        FacturaEnHoja(factura) {
            abierta?.let(documento::finishPage)
            documento.startPage(PdfDocument.PageInfo.Builder(ANCHO_A4, ALTO_A4, ++numero).create()).also { abierta = it }.canvas
        }.dibujar()
        abierta?.let(documento::finishPage)
        return ByteArrayOutputStream().also(documento::writeTo).toByteArray()
    } finally {
        documento.close()
    }
}

/**
 * Todo sale del documento firmado, igual que en el ticket.
 * @param abrirHoja cierra la hoja anterior y entrega la siguiente: una cuenta larga puede ocupar varias.
 */
internal class FacturaEnHoja(private val factura: Factura, private val abrirHoja: () -> Canvas) {
    private val xml = factura.documento()
    private val numero = "${factura.establecimiento}-${factura.puntoEmision}-${factura.secuencial.comoSecuencial()}"
    private lateinit var lienzo: Canvas
    private var hojas = 0
    private var y = 0f

    private val borde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.DKGRAY
        style = Paint.Style.STROKE
        strokeWidth = 0.7f
    }
    private val relleno = Paint().apply { color = 0xFFEFEFEF.toInt() }

    fun dibujar() {
        nuevaHoja()
        encabezado()
        comprador()
        productos()
        cierre()
    }

    private fun nuevaHoja() {
        lienzo = abrirHoja()
        hojas++
        lienzo.drawColor(Color.WHITE)
        escribir("Factura $numero · Página $hojas", IZQUIERDA, ALTO_A4 - 26f, ANCHO, 7f, alineado = DERECHA_DEL_TODO)
        y = MARGEN
        if (factura.ambiente == Ambiente.PRUEBAS) {
            y += escribir("FACTURA DE PRUEBA, SIN VALIDEZ TRIBUTARIA", IZQUIERDA, y, ANCHO, 9f, negrita = true, alineado = CENTRO, tinta = ROJO) + 8f
        }
    }

    /** A la izquierda, quién vende; a la derecha, los datos de la autorización. */
    private fun encabezado() {
        val arriba = y
        val xDerecha = IZQUIERDA + MITAD + SEPARACION
        val anchoDerecha = ANCHO - MITAD - SEPARACION

        val x = xDerecha + RELLENO
        val ancho = anchoDerecha - 2 * RELLENO
        var d = arriba + RELLENO
        d += escribir("R.U.C.:  ${xml.texto("ruc")}", x, d, ancho, 12f, negrita = true) + 5f
        d += escribir("FACTURA", x, d, ancho, 13f, negrita = true) + 4f
        d += escribir("No.  $numero", x, d, ancho, 10f) + 8f
        d += escribir("NÚMERO DE AUTORIZACIÓN", x, d, ancho, 8f, negrita = true) + 2f
        d += escribir(factura.claveAcceso, x, d, ancho, 7.8f) + 8f
        d += dato("FECHA Y HORA DE AUTORIZACIÓN:", factura.autorizadaEn.comoFechaDelSri(), x, d, ancho, 108f) + 5f
        d += dato("AMBIENTE:", if (factura.ambiente == Ambiente.PRUEBAS) "PRUEBAS" else "PRODUCCIÓN", x, d, ancho, 108f) + 5f
        d += dato("EMISIÓN:", "NORMAL", x, d, ancho, 108f) + 8f
        d += escribir("CLAVE DE ACCESO", x, d, ancho, 8f, negrita = true) + 4f
        d += barras(factura.claveAcceso, x, d, ancho, 34f) + 3f
        d += escribir(factura.claveAcceso, x, d, ancho, 7.8f, alineado = CENTRO) + RELLENO

        val nombreComercial = xml.texto("nombreComercial")
        val razonSocial = xml.texto("razonSocial")
        // El lugar del logo: mientras el negocio no tenga uno, va su nombre en grande.
        val altoNombre = escribir(nombreComercial.ifEmpty { razonSocial }, IZQUIERDA, arriba + 14f, MITAD, 17f, negrita = true, alineado = CENTRO)

        val xi = IZQUIERDA + RELLENO
        val anchoi = MITAD - 2 * RELLENO
        val inicio = arriba + 14f + altoNombre + 14f
        var i = inicio + RELLENO
        i += escribir(razonSocial, xi, i, anchoi, 9.5f, negrita = true) + 4f
        if (nombreComercial.isNotEmpty()) i += escribir(nombreComercial, xi, i, anchoi, 9f) + 4f
        i += 4f
        i += dato("Dirección Matriz:", xml.texto("dirMatriz"), xi, i, anchoi, 62f) + 6f
        xml.texto("dirEstablecimiento").takeIf { it.isNotEmpty() }?.let { i += dato("Dirección Sucursal:", it, xi, i, anchoi, 62f) + 6f }
        i += dato("OBLIGADO A LLEVAR CONTABILIDAD", xml.texto("obligadoContabilidad"), xi, i, anchoi, 170f) + 6f
        xml.texto("contribuyenteRimpe").takeIf { it.isNotEmpty() }?.let { i += escribir(it, xi, i, anchoi, 8f, negrita = true) + 6f }

        val abajo = maxOf(d, i + RELLENO)
        recuadro(IZQUIERDA, inicio, MITAD, abajo - inicio)
        recuadro(xDerecha, arriba, anchoDerecha, abajo - arriba)
        y = abajo + 12f
    }

    private fun comprador() {
        val arriba = y
        val x = IZQUIERDA + RELLENO
        val ancho = ANCHO - 2 * RELLENO
        var d = arriba + 7f
        d += dato("Razón Social / Nombres y Apellidos:", xml.texto("razonSocialComprador"), x, d, ancho, 150f) + 4f
        val alto = dato("Identificación:", xml.texto("identificacionComprador"), x, d, ancho / 2, 150f)
        dato("Fecha Emisión:", xml.texto("fechaEmision"), x + ancho / 2 + 40f, d, ancho / 2 - 40f, 70f)
        d += alto + 7f
        lienzo.drawRect(IZQUIERDA, arriba, IZQUIERDA + ANCHO, d, borde)
        y = d + 10f
    }

    private fun productos() {
        val titulos = listOf("Cod. Principal", "Cantidad", "Descripción", "Precio Unitario", "Descuento", "Precio Total")
        fun titulo() = fila(titulos, COLUMNAS.map { it.copy(alineado = CENTRO) }, IZQUIERDA, negrita = true)
        titulo()
        xml.todos("detalle").forEach { p ->
            val celdas = listOf(
                p.texto("codigoPrincipal"), p.texto("cantidad"), p.texto("descripcion"),
                p.texto("precioUnitario").valor(), p.texto("descuento").valor(), p.texto("precioTotalSinImpuesto").valor(),
            )
            if (y + altoDeFila(celdas, COLUMNAS) > LIMITE) {
                nuevaHoja()
                titulo()
            }
            fila(celdas, COLUMNAS, IZQUIERDA)
        }
        y += 10f
    }

    /** A la izquierda, información adicional y forma de pago; a la derecha, los totales. Van juntos en la misma hoja. */
    private fun cierre() {
        val impuestos = xml.todos("totalImpuesto")
        val totales = impuestos.map { "SUBTOTAL ${it.tarifa()}%" to it.texto("baseImponible") } +
            ("SUBTOTAL SIN IMPUESTOS" to xml.texto("totalSinImpuestos")) +
            ("TOTAL DESCUENTO" to xml.texto("totalDescuento")) +
            impuestos.map { "IVA ${it.tarifa()}%" to it.texto("valor") } +
            ("PROPINA" to xml.texto("propina"))
        val adicionales = xml.todos("campoAdicional").map { listOf(it.getAttribute("nombre"), it.textContent.trim()) }
        val columnasAdicionales = listOf(Columna(90f), Columna(215f))
        val columnasPago = listOf(Columna(235f), Columna(70f, DERECHA_DEL_TODO))
        val columnasTotal = listOf(Columna(140f), Columna(75f, DERECHA_DEL_TODO))

        val necesita = maxOf(totales.size * 15f + 22f, adicionales.sumOf { altoDeFila(it, columnasAdicionales).toDouble() }.toFloat() + 70f)
        if (y + necesita > LIMITE) nuevaHoja()

        val arriba = y
        if (adicionales.isNotEmpty()) {
            fila(listOf("Información Adicional"), listOf(Columna(305f, CENTRO)), IZQUIERDA, negrita = true)
            adicionales.forEach { fila(it, columnasAdicionales, IZQUIERDA) }
            y += 10f
        }
        fila(listOf("Forma de pago", "Valor"), columnasPago.map { it.copy(alineado = CENTRO) }, IZQUIERDA, negrita = true)
        xml.todos("pago").forEach { p ->
            val codigo = p.texto("formaPago")
            val nombre = FormaPago.entries.firstOrNull { it.codigoSri == codigo }?.nombreSri
            fila(listOf(listOfNotNull(codigo, nombre).joinToString(" - "), p.texto("total").valor()), columnasPago, IZQUIERDA)
        }

        y = arriba
        val xTotales = IZQUIERDA + ANCHO - columnasTotal.sumOf { it.ancho.toDouble() }.toFloat()
        totales.forEach { (nombre, importe) -> fila(listOf(nombre, importe.valor()), columnasTotal, xTotales) }
        fila(listOf("VALOR TOTAL", "$" + xml.texto("importeTotal").valor()), columnasTotal, xTotales, negrita = true, tamano = 10f)
    }

    // ---------- Piezas

    private data class Columna(val ancho: Float, val alineado: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL)

    private fun altoDeFila(celdas: List<String>, columnas: List<Columna>, negrita: Boolean = false, tamano: Float = 8f): Float =
        celdas.indices.maxOf { bloque(celdas[it], columnas[it].ancho - 8f, tamano, negrita).height } + 6f

    /** El título lleva fondo gris; las demás filas, solo el borde. */
    private fun fila(celdas: List<String>, columnas: List<Columna>, desde: Float, negrita: Boolean = false, tamano: Float = 8f) {
        val alto = altoDeFila(celdas, columnas, negrita, tamano)
        var x = desde
        celdas.forEachIndexed { i, texto ->
            val columna = columnas[i]
            if (negrita) lienzo.drawRect(x, y, x + columna.ancho, y + alto, relleno)
            lienzo.drawRect(x, y, x + columna.ancho, y + alto, borde)
            escribir(texto, x + 4f, y + 3f, columna.ancho - 8f, tamano, negrita, columna.alineado)
            x += columna.ancho
        }
        y += alto
    }

    /** @return el alto que ocupó. [reservado] es el ancho del nombre. */
    private fun dato(nombre: String, valor: String, x: Float, arriba: Float, ancho: Float, reservado: Float): Float = maxOf(
        escribir(nombre, x, arriba, reservado - 6f, 8f, negrita = true),
        escribir(valor, x + reservado, arriba, ancho - reservado, 8.5f),
    )

    private fun recuadro(x: Float, arriba: Float, ancho: Float, alto: Float) =
        lienzo.drawRoundRect(RectF(x, arriba, x + ancho, arriba + alto), 6f, 6f, borde)

    private fun escribir(
        texto: String, x: Float, arriba: Float, ancho: Float, tamano: Float, negrita: Boolean = false,
        alineado: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL, tinta: Int = Color.BLACK,
    ): Float {
        val bloque = bloque(texto, ancho, tamano, negrita, alineado, tinta)
        lienzo.save()
        lienzo.translate(x, arriba)
        bloque.draw(lienzo)
        lienzo.restore()
        return bloque.height.toFloat()
    }

    private fun bloque(
        texto: String, ancho: Float, tamano: Float, negrita: Boolean,
        alineado: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL, tinta: Int = Color.BLACK,
    ): StaticLayout {
        val pincel = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = tamano
            color = tinta
            typeface = if (negrita) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        return StaticLayout.Builder.obtain(texto, 0, texto.length, pincel, ancho.toInt()).setAlignment(alineado).setIncludePad(false).build()
    }

    /** Cada barra se dibuja de una vez: por módulos sueltos se verían rayas blancas al ampliar. */
    private fun barras(texto: String, x: Float, arriba: Float, ancho: Float, alto: Float): Float {
        val puntos = MultiFormatWriter().encode(texto, BarcodeFormat.CODE_128, 1, 1)
        val modulo = ancho / puntos.width
        val negro = Paint().apply { color = Color.BLACK }
        var i = 0
        while (i < puntos.width) {
            val inicio = i
            while (i < puntos.width && puntos.get(i, 0)) i++
            if (i > inicio) lienzo.drawRect(x + inicio * modulo, arriba, x + i * modulo, arriba + alto, negro)
            i++
        }
        return alto
    }

    private companion object {
        const val MARGEN = 30f
        const val IZQUIERDA = MARGEN
        const val ANCHO = ANCHO_A4 - 2 * MARGEN
        const val LIMITE = ALTO_A4 - 40f
        const val MITAD = 256f
        const val SEPARACION = 10f
        const val RELLENO = 9f
        val ROJO = 0xFFB3261E.toInt()
        val CENTRO = Layout.Alignment.ALIGN_CENTER
        val DERECHA_DEL_TODO = Layout.Alignment.ALIGN_OPPOSITE
        val COLUMNAS = listOf(
            Columna(70f), Columna(50f, CENTRO), Columna(220f), Columna(65f, DERECHA_DEL_TODO), Columna(60f, DERECHA_DEL_TODO), Columna(70f, DERECHA_DEL_TODO),
        )
    }
}

/** «12.500000» -> «12,50». Sin el signo, como en el modelo del SRI. */
private fun String.valor(): String = BigDecimal(this).setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',')
