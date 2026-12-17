package com.fastpos.app.factura

import com.fastpos.app.datos.Emisor
import com.fastpos.app.datos.Factura
import com.fastpos.app.datos.FormaPago
import com.fastpos.app.datos.VentaLinea
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val IVA = "2"
private val FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** El SRI revisa cada línea por separado, así que el IVA se redondea línea por línea. */
private class Detalle(val linea: VentaLinea) {
    val total = linea.totalCentavos
    val base = (10_000L + linea.puntosBaseIva).let { divisor -> (total * 10_000L + divisor / 2) / divisor }
    val iva = total - base
}

/**
 * Factura 1.1.0, escrita ya en forma canónica (C14N 1.0): sin etiquetas abreviadas, sin espacios entre ellas y sin encabezado.
 * Así los bytes que se firman son los mismos que se envían.
 */
fun facturaXml(factura: Factura, emisor: Emisor, fecha: LocalDate, pago: FormaPago, lineas: List<VentaLinea>): String = buildString {
    val detalles = lineas.map(::Detalle)
    val total = detalles.sumOf { it.total }.decimal()
    append("""<factura id="comprobante" version="1.1.0">""")
    grupo("infoTributaria") {
        dato("ambiente", factura.ambiente.codigo)
        dato("tipoEmision", EMISION_NORMAL)
        dato("razonSocial", emisor.razonSocial)
        if (emisor.nombreComercial.isNotBlank()) dato("nombreComercial", emisor.nombreComercial)
        dato("ruc", emisor.ruc)
        dato("claveAcceso", factura.claveAcceso)
        dato("codDoc", TIPO_FACTURA)
        dato("estab", factura.establecimiento)
        dato("ptoEmi", factura.puntoEmision)
        dato("secuencial", factura.secuencial.comoSecuencial())
        dato("dirMatriz", emisor.direccion)
        emisor.regimen.leyenda?.let { dato("contribuyenteRimpe", it) }
    }
    grupo("infoFactura") {
        dato("fechaEmision", fecha.format(FECHA))
        if (emisor.direccionLocal.isNotBlank()) dato("dirEstablecimiento", emisor.direccionLocal)
        dato("obligadoContabilidad", if (emisor.obligadoContabilidad) "SI" else "NO")
        dato("tipoIdentificacionComprador", if (factura.identificacion.length == LARGO_RUC) "04" else "05")
        dato("razonSocialComprador", factura.nombre)
        dato("identificacionComprador", factura.identificacion)
        dato("totalSinImpuestos", detalles.sumOf { it.base }.decimal())
        dato("totalDescuento", "0.00")
        grupo("totalConImpuestos") {
            detalles.groupBy { it.linea.codigoSriIva to it.linea.puntosBaseIva }.forEach { (tarifa, iguales) ->
                grupo("totalImpuesto") {
                    dato("codigo", IVA)
                    dato("codigoPorcentaje", tarifa.first)
                    dato("baseImponible", iguales.sumOf { it.base }.decimal())
                    dato("tarifa", tarifa.second.toLong().decimal())
                    dato("valor", iguales.sumOf { it.iva }.decimal())
                }
            }
        }
        dato("propina", "0.00")
        dato("importeTotal", total)
        dato("moneda", "DOLAR")
        grupo("pagos") {
            grupo("pago") {
                dato("formaPago", pago.codigoSri)
                dato("total", total)
            }
        }
    }
    grupo("detalles") {
        detalles.forEach { d ->
            grupo("detalle") {
                dato("codigoPrincipal", d.linea.codigo.take(25))
                dato("descripcion", d.linea.nombre)
                dato("cantidad", d.linea.cantidad.toString())
                dato("precioUnitario", BigDecimal.valueOf(d.base, 2).divide(BigDecimal(d.linea.cantidad), 6, RoundingMode.HALF_UP).toPlainString())
                dato("descuento", "0.00")
                dato("precioTotalSinImpuesto", d.base.decimal())
                grupo("impuestos") {
                    grupo("impuesto") {
                        dato("codigo", IVA)
                        dato("codigoPorcentaje", d.linea.codigoSriIva)
                        dato("tarifa", d.linea.puntosBaseIva.toLong().decimal())
                        dato("baseImponible", d.base.decimal())
                        dato("valor", d.iva.decimal())
                    }
                }
            }
        }
    }
    val adicionales = listOf(
        "Artesano JNDA" to emisor.calificacionArtesanal, "Correo" to factura.correo, "RUC Proveedor" to emisor.rucProveedor,
    ).filter { it.second.isNotBlank() }
    if (adicionales.isNotEmpty()) {
        grupo("infoAdicional") {
            adicionales.forEach { (nombre, valor) -> append("""<campoAdicional nombre="$nombre">""").append(valor.comoTextoXml()).append("</campoAdicional>") }
        }
    }
    append("</factura>")
}

/** 12 -> «000000012» */
fun Long.comoSecuencial(): String = toString().padStart(9, '0')

private inline fun StringBuilder.grupo(nombre: String, contenido: StringBuilder.() -> Unit) {
    append('<').append(nombre).append('>')
    contenido()
    append("</").append(nombre).append('>')
}

private fun StringBuilder.dato(nombre: String, valor: String) {
    append('<').append(nombre).append('>').append(valor.comoTextoXml()).append("</").append(nombre).append('>')
}

/** 1250 -> «12.50» */
private fun Long.decimal(): String = BigDecimal.valueOf(this, 2).toPlainString()

/** Ningún dato de la factura pasa de 300 letras ni admite saltos de línea. */
private fun String.comoTextoXml(): String = map { if (it.isISOControl()) ' ' else it }.joinToString("").trim().take(300).escaparXml()

internal fun String.escaparXml(): String = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
