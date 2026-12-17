package com.fastpos.app.impresion

import com.fastpos.app.datos.Factura
import com.fastpos.app.datos.FormaPago
import com.fastpos.app.dominio.comoDinero
import com.fastpos.app.factura.Ambiente
import com.fastpos.app.factura.comoSecuencial
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/** La representación impresa que pide el SRI (RIDE), en el ancho de la impresora de tickets. La del correo es [pdfDeFactura]. */
fun ticketDeFactura(factura: Factura): ByteArray = Ticket().imagen(hojaDeFactura(factura).dibujar()).cortar().listo()

/** Todo sale del documento firmado: aunque después cambien los datos del negocio, la copia es fiel a lo que recibió el SRI. */
private fun hojaDeFactura(factura: Factura): Hoja {
    val xml = factura.documento()
    val hoja = Hoja()
    if (factura.ambiente == Ambiente.PRUEBAS) hoja.destacado("PRUEBA: SIN VALIDEZ TRIBUTARIA", 30f).espacio(10)

    val razonSocial = xml.texto("razonSocial")
    val nombreComercial = xml.texto("nombreComercial")
    hoja.centrado(nombreComercial.ifEmpty { razonSocial }, 38f, negrita = true)
    if (nombreComercial.isNotEmpty()) hoja.centrado(razonSocial, 26f)
    hoja.centrado("RUC ${xml.texto("ruc")}", 28f, negrita = true)
    val direccionLocal = xml.texto("dirEstablecimiento")
    if (direccionLocal.isEmpty()) {
        hoja.centrado(xml.texto("dirMatriz"), 24f)
    } else {
        hoja.centrado("Matriz: ${xml.texto("dirMatriz")}", 24f).centrado("Local: $direccionLocal", 24f)
    }
    hoja.centrado("Obligado a llevar contabilidad: ${xml.texto("obligadoContabilidad")}", 24f)
    xml.texto("contribuyenteRimpe").takeIf { it.isNotEmpty() }?.let { hoja.centrado(it, 24f) }

    hoja.linea()
        .centrado("FACTURA", 34f, negrita = true)
        .centrado("${factura.establecimiento}-${factura.puntoEmision}-${factura.secuencial.comoSecuencial()}", 34f, negrita = true)
        .espacio(8)
        .dato("Fecha de emisión", xml.texto("fechaEmision"), 26f)
        .dato("Autorizada", factura.autorizadaEn.comoFechaDelSri(), 26f)
        .dato("Ambiente", if (factura.ambiente == Ambiente.PRUEBAS) "Pruebas" else "Producción", 26f)
        .dato("Emisión", "Normal", 26f)
        .linea()
        .centrado("Cliente: ${xml.texto("razonSocialComprador")}", 28f, negrita = true)
        .centrado("Cédula o RUC: ${xml.texto("identificacionComprador")}", 26f)
        .linea()

    xml.todos("detalle").forEach { d ->
        val cantidad = d.texto("cantidad")
        hoja.fila("$cantidad ×", d.texto("descripcion"), 30f, negrita = false, importe = d.texto("precioTotalSinImpuesto").comoDinero())
        if (cantidad != "1") hoja.fila("", "${d.texto("precioUnitario").comoDinero()} c/u", 24f, negrita = false)
        hoja.espacio(6)
    }
    hoja.linea()

    val impuestos = xml.todos("totalImpuesto")
    impuestos.forEach { hoja.dato("Subtotal IVA ${it.tarifa()} %", it.texto("baseImponible").comoDinero(), 28f) }
    hoja.dato("Descuento", xml.texto("totalDescuento").comoDinero(), 28f)
    impuestos.filter { it.tarifa() != "0" }.forEach { hoja.dato("IVA ${it.tarifa()} %", it.texto("valor").comoDinero(), 28f) }
    hoja.dato("TOTAL", xml.texto("importeTotal").comoDinero(), 46f, negrita = true)
    val codigoPago = xml.texto("formaPago")
    hoja.dato("Forma de pago", FormaPago.entries.firstOrNull { it.codigoSri == codigoPago }?.texto ?: codigoPago, 26f)

    val adicionales = xml.todos("campoAdicional")
    if (adicionales.isNotEmpty()) hoja.linea()
    adicionales.forEach { hoja.dato(it.getAttribute("nombre"), it.textContent.trim(), 24f) }

    // La clave de acceso es también el número de autorización. Partida en dos, para que se pueda copiar a mano.
    return hoja.linea()
        .centrado("Clave de acceso y autorización", 24f, negrita = true)
        .espacio(8)
        .barras(MultiFormatWriter().encode(factura.claveAcceso, BarcodeFormat.CODE_128, 1, 90))
        .espacio(6)
        .centrado(factura.claveAcceso.chunked(25).joinToString("\n"), 28f)
        .espacio(10)
        .centrado("Consúltala en srienlinea.sri.gob.ec", 24f)
}

internal fun Factura.documento(): Element =
    DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream()).documentElement

private val FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

/** El SRI no siempre la escribe igual: si no se entiende, se muestra tal cual. */
internal fun String.comoFechaDelSri(): String = runCatching { OffsetDateTime.parse(this).format(FECHA_HORA) }.getOrDefault(this)

/** «12.50» -> $12,50 */
private fun String.comoDinero(): String = BigDecimal(this).setScale(2, RoundingMode.HALF_UP).movePointRight(2).toLong().comoDinero()

/** «15.00» -> «15» */
internal fun Element.tarifa(): String = BigDecimal(texto("tarifa")).stripTrailingZeros().toPlainString()

internal fun Element.todos(nombre: String): List<Element> = getElementsByTagName(nombre).let { l -> List(l.length) { l.item(it) as Element } }
internal fun Element.texto(nombre: String): String = getElementsByTagName(nombre).item(0)?.textContent?.trim().orEmpty()
