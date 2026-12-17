package com.fastpos.app.correo

import com.fastpos.app.datos.Emisor
import com.fastpos.app.datos.Factura
import com.fastpos.app.factura.Ambiente
import com.fastpos.app.factura.comoSecuencial
import com.fastpos.app.impresion.pdfDeFactura

/** Con el PDF para leerla y el XML autorizado, que es el que vale ante el SRI. */
fun correoDeFactura(factura: Factura, negocio: Emisor): Mensaje {
    val numero = "${factura.establecimiento}-${factura.puntoEmision}-${factura.secuencial.comoSecuencial()}"
    val dePrueba = factura.ambiente == Ambiente.PRUEBAS
    return Mensaje(
        remitente = negocio.nombreVisible,
        para = factura.correo,
        asunto = (if (dePrueba) "[PRUEBA] " else "") + "Factura $numero de ${negocio.nombreVisible}",
        texto = listOfNotNull(
            "Hola, ${factura.nombre}:",
            "Adjuntamos tu factura $numero. El PDF es para leerla o imprimirla; el XML es el documento electrónico autorizado por el SRI.",
            "Clave de acceso: ${factura.claveAcceso}",
            "Es una factura de prueba, sin validez tributaria.".takeIf { dePrueba },
            "Gracias por tu compra.\n${negocio.nombreVisible}",
        ).joinToString("\n\n"),
        adjuntos = listOf(
            Adjunto("Factura-$numero.pdf", "application/pdf", pdfDeFactura(factura)),
            Adjunto("Factura-$numero.xml", "application/xml", factura.autorizada().toByteArray()),
        ),
    )
}

/** La factura dentro de la respuesta del SRI, que es como la piden los sistemas contables. */
private fun Factura.autorizada(): String =
    """<?xml version="1.0" encoding="UTF-8"?>
<autorizacion><estado>AUTORIZADO</estado><numeroAutorizacion>$claveAcceso</numeroAutorizacion><fechaAutorizacion>$autorizadaEn</fechaAutorizacion>""" +
        "<ambiente>${if (ambiente == Ambiente.PRUEBAS) "PRUEBAS" else "PRODUCCIÓN"}</ambiente><comprobante><![CDATA[$xml]]></comprobante><mensajes/></autorizacion>"
