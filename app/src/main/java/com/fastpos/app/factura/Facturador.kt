package com.fastpos.app.factura

import com.fastpos.app.datos.EstadoFactura
import com.fastpos.app.datos.Factura
import com.fastpos.app.datos.Repositorio
import com.fastpos.app.datos.VentaConLineas
import com.fastpos.app.firma.AlmacenFirma
import com.fastpos.app.firma.FirmaInvalida
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Lleva una factura desde la venta guardada hasta la respuesta del SRI.
 * Cada paso queda en la base antes de seguir, así que se puede interrumpir y retomar sin duplicarla.
 */
class Facturador(private val repo: Repositorio, private val firmas: AlmacenFirma) {
    /** De una en una: el SRI pide recibirlas en orden. */
    private val turno = Mutex()

    /**
     * Continúa desde donde se quedó. Sirve para el primer envío y para cualquier reintento.
     * @throws java.io.IOException si no se pudo hablar con el SRI. La factura queda pendiente.
     * @throws FirmaInvalida si falta la firma o los datos del negocio.
     */
    suspend fun emitir(ventaId: String): Unit = turno.withLock {
        val venta = repo.venta(ventaId).first() ?: return@withLock
        val guardada = repo.factura(ventaId) ?: return@withLock
        when (venta.venta.estadoFactura) {
            EstadoFactura.SIN_FACTURA, EstadoFactura.AUTORIZADA -> Unit
            // Ya la tiene el SRI: solo falta saber qué decidió.
            EstadoFactura.EN_PROCESAMIENTO -> esperarRespuesta(guardada)
            EstadoFactura.PENDIENTE_ENVIO -> enviar(if (guardada.xml.isEmpty()) preparar(guardada, venta) else guardada)
            EstadoFactura.DEVUELTA, EstadoFactura.NO_AUTORIZADA -> enviar(preparar(guardada, venta))
        }
    }

    /** Al corregir un rechazo se conserva el mismo número, como pide la ficha técnica. */
    private suspend fun preparar(previa: Factura, venta: VentaConLineas): Factura {
        val emisor = repo.emisor.first() ?: throw FirmaInvalida("Completa los datos del negocio en Ajustes.")
        val numerada = previa.copy(
            establecimiento = emisor.establecimiento,
            puntoEmision = emisor.puntoEmision,
            // Si ese número ya es de otra factura, insistir no sirve: se toma el siguiente libre.
            secuencial = if (previa.respuesta.startsWith(NUMERO_REPETIDO)) repo.siguienteSecuencial(previa.ambiente, emisor) else previa.secuencial,
        )
        val fecha = Instant.ofEpochMilli(previa.creadaEn).atZone(ECUADOR).toLocalDate()
        val conClave = numerada.copy(
            claveAcceso = with(numerada) { claveAcceso(fecha, emisor.ruc, ambiente, establecimiento, puntoEmision, secuencial.comoSecuencial(), codigoNumerico) },
        )
        val firmada = withContext(Dispatchers.IO) {
            val firma = firmas.leer() ?: throw FirmaInvalida("Carga la firma electrónica en Ajustes.")
            conClave.copy(xml = firma.firmar(facturaXml(conClave, emisor, fecha, venta.venta.formaPago, venta.lineas), OffsetDateTime.now(ECUADOR)), respuesta = "")
        }
        // Se guarda antes de enviarla: si se corta el internet, se reenvía exactamente esta.
        repo.guardar(firmada, EstadoFactura.PENDIENTE_ENVIO)
        return firmada
    }

    private suspend fun enviar(factura: Factura) {
        val respuesta = ServicioSri(factura.ambiente).enviar(factura.xml)
        if (respuesta is RespuestaSri.Rechazada) {
            repo.guardar(factura.copy(respuesta = respuesta.texto()), EstadoFactura.DEVUELTA)
        } else {
            repo.guardar(factura, EstadoFactura.EN_PROCESAMIENTO)
            esperarRespuesta(factura)
        }
    }

    /** Alrededor de un minuto. Si no alcanza, queda en proceso y se consulta después. */
    private suspend fun esperarRespuesta(factura: Factura) {
        val servicio = ServicioSri(factura.ambiente)
        for (espera in ESPERAS) {
            delay(espera)
            when (val r = servicio.consultar(factura.claveAcceso)) {
                RespuestaSri.EnProceso -> continue
                is RespuestaSri.Autorizada -> repo.guardar(factura.copy(autorizadaEn = r.fecha, respuesta = ""), EstadoFactura.AUTORIZADA)
                is RespuestaSri.Rechazada -> repo.guardar(factura.copy(respuesta = r.texto()), EstadoFactura.NO_AUTORIZADA)
            }
            return
        }
    }

    private fun RespuestaSri.Rechazada.texto() = mensajes.joinToString("\n").ifEmpty { "El SRI no explicó el motivo." }

    private companion object {
        val ECUADOR: ZoneId = ZoneId.of("America/Guayaquil")
        val ESPERAS = listOf(2_000L, 3_000L, 5_000L, 10_000L, 15_000L, 20_000L)
        const val NUMERO_REPETIDO = "45:"
    }
}
