package com.fastpos.app.factura

import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import org.xml.sax.SAXException

/** Lo que dice el SRI, con su código para poder buscarlo en la ficha técnica. */
data class MensajeSri(val codigo: String, val texto: String, val detalle: String) {
    override fun toString() = listOf("$codigo: $texto", detalle).filter { it.isNotBlank() }.joinToString(". ")
}

sealed interface RespuestaSri {
    data class Autorizada(val fecha: String) : RespuestaSri
    data class Rechazada(val mensajes: List<MensajeSri>) : RespuestaSri

    /** El SRI la tiene, pero todavía no decide. Hay que volver a consultar, no enviar otra. */
    data object EnProceso : RespuestaSri
}

/**
 * Los servicios web del SRI. No piden clave: al emisor lo identifica su firma.
 * Todos lanzan [IOException] si no hay internet o la respuesta no se entiende.
 */
class ServicioSri(private val ambiente: Ambiente) {
    /** [RespuestaSri.EnProceso] si la recibió, o por qué la devolvió. */
    suspend fun enviar(xmlFirmado: String): RespuestaSri {
        val contenido = Base64.getEncoder().encodeToString(xmlFirmado.toByteArray())
        val respuesta = pedir(
            "RecepcionComprobantesOffline", "http://ec.gob.sri.ws.recepcion",
            "<ec:validarComprobante><xml>$contenido</xml></ec:validarComprobante>",
        )
        val mensajes = respuesta.mensajes()
        val estado = respuesta.texto("estado")
        return when {
            // 43 y 70: ya la tenía de un envío anterior. No es un rechazo.
            estado == "RECIBIDA" || mensajes.any { it.codigo == "43" || it.codigo == "70" } -> RespuestaSri.EnProceso
            estado == "DEVUELTA" -> RespuestaSri.Rechazada(mensajes)
            else -> throw IOException("Estado de recepción desconocido: $estado")
        }
    }

    suspend fun consultar(claveAcceso: String): RespuestaSri {
        val respuesta = pedir(
            "AutorizacionComprobantesOffline", "http://ec.gob.sri.ws.autorizacion",
            "<ec:autorizacionComprobante><claveAccesoComprobante>$claveAcceso</claveAccesoComprobante></ec:autorizacionComprobante>",
        )
        val autorizaciones = respuesta.todos("autorizacion")
        autorizaciones.firstOrNull { it.texto("estado") == "AUTORIZADO" }?.let { return RespuestaSri.Autorizada(it.texto("fechaAutorizacion")) }
        // Un estado desconocido no es un rechazo: se sigue consultando.
        val rechazo = autorizaciones.firstOrNull { it.texto("estado") in RECHAZOS } ?: return RespuestaSri.EnProceso
        return RespuestaSri.Rechazada(rechazo.mensajes())
    }

    private suspend fun pedir(servicio: String, espacio: String, cuerpo: String): Element = withContext(Dispatchers.IO) {
        val sobre = """<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:ec="$espacio">""" +
            "<soapenv:Header/><soapenv:Body>$cuerpo</soapenv:Body></soapenv:Envelope>"
        val conexion = URL(ambiente.servidor + servicio).openConnection() as HttpURLConnection
        try {
            conexion.connectTimeout = 15_000
            conexion.readTimeout = 30_000
            conexion.doOutput = true
            conexion.setRequestProperty("Content-Type", "text/xml; charset=utf-8")
            conexion.outputStream.use { it.write(sobre.toByteArray()) }
            if (conexion.responseCode != HttpURLConnection.HTTP_OK) throw IOException("El SRI respondió ${conexion.responseCode}")
            val bytes = conexion.inputStream.use { it.readBytes() }
            try {
                DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(bytes)).documentElement
            } catch (e: SAXException) {
                throw IOException("La respuesta del SRI no es XML", e)
            }
        } finally {
            conexion.disconnect()
        }
    }

    private fun Element.todos(nombre: String): List<Element> = getElementsByTagName(nombre).let { l -> List(l.length) { l.item(it) as Element } }
    private fun Element.texto(nombre: String): String = todos(nombre).firstOrNull()?.textContent?.trim().orEmpty()

    /** El texto va en una etiqueta «mensaje» dentro de otra con el mismo nombre. */
    private fun Element.mensajes(): List<MensajeSri> = todos("mensaje").filter { it.todos("identificador").isNotEmpty() }
        .map { MensajeSri(it.texto("identificador"), it.texto("mensaje"), it.texto("informacionAdicional")) }

    private companion object {
        val RECHAZOS = setOf("NO AUTORIZADO", "RECHAZADO", "RECHAZADA", "NAT")
    }
}
