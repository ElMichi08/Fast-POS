package com.fastpos.app.impresion

import com.fastpos.app.datos.Emisor
import com.fastpos.app.datos.VentaConLineas
import com.fastpos.app.dominio.comoDinero
import com.fastpos.app.ui.componentes.comoFechaHora
import com.fastpos.app.ui.componentes.comoNumeroVenta
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter

/**
 * Un solo papel para la cocina y el cliente: qué preparar, con sus notas, y cuánto se pagó.
 * No es la factura: no tiene valor tributario y lo dice al pie.
 */
fun comanda(venta: VentaConLineas, copia: Boolean, negocio: Emisor?): ByteArray {
    val v = venta.venta
    val hoja = Hoja()
    if (v.anulada) hoja.destacado("ANULADA", 44f).espacio(10)
    if (copia) hoja.destacado("COPIA", 44f).espacio(10)
    if (negocio != null) hoja.centrado(negocio.nombreVisible, 40f, negrita = true).centrado(negocio.direccion, 24f).espacio(10)
    hoja.centrado("PEDIDO", 30f)
        .centrado(v.numero.comoNumeroVenta(), 64f, negrita = true)
        .centrado(v.creadaEn.comoFechaHora(), 28f)
        .linea()
    venta.lineas.forEach { l ->
        hoja.fila("${l.cantidad} ×", l.nombre, 36f, importe = l.totalCentavos.comoDinero())
        if (l.cantidad > 1) hoja.fila("", "${l.precioCentavos.comoDinero()} c/u", 28f, negrita = false)
        if (l.nota.isNotBlank()) hoja.fila("", "→ ${l.nota}", 34f)
        hoja.espacio(12)
    }
    hoja.linea()
    if (v.ivaCentavos > 0) {
        hoja.dato("Subtotal sin IVA", v.subtotalCentavos.comoDinero(), 30f)
            .dato("IVA", v.ivaCentavos.comoDinero(), 30f)
    }
    hoja.dato("TOTAL", v.totalCentavos.comoDinero(), 52f, negrita = true)
        .espacio(6)
        .dato("Pago", v.formaPago.texto, 30f)
    if (v.recibidoCentavos != null && v.cambioCentavos > 0) {
        hoja.dato("Recibido", v.recibidoCentavos.comoDinero(), 30f)
            .dato("Cambio", v.cambioCentavos.comoDinero(), 30f)
    }
    hoja.linea()
        .centrado("¡Gracias por su compra!", 30f, negrita = true)
        .centrado("Este documento no es una factura", 24f)
    return Ticket().imagen(hoja.dibujar()).cortar().listo()
}

/** Confirma que la impresora funciona. Los códigos sirven para elegir el de la factura. */
fun ticketDePrueba(): ByteArray {
    val titulo = Hoja()
        .centrado("Fast Post", 56f, negrita = true)
        .centrado("Impresora lista", 34f)
        .centrado("Café, ñandú, piña: $5,00", 30f)
        .linea()
        .dibujar()
    // A un punto por barra entra a lo ancho; a dos puntos se lee mejor, pero solo cabe de lado.
    val barras = MultiFormatWriter().encode(CLAVE, BarcodeFormat.CODE_128, 1, 80)
    val deLado = MultiFormatWriter().encode(CLAVE, BarcodeFormat.CODE_128, 1, 1)
    return Ticket()
        .imagen(titulo)
        .centrado(true)
        .imagen(barras)
        .avanzar(1)
        .imagen(120, deLado.width * 2) { _, y -> deLado.get(y / 2, 0) }
        .avanzar(1)
        .imagen(MultiFormatWriter().encode(CLAVE, BarcodeFormat.QR_CODE, 200, 200))
        .cortar()
        .listo()
}

/** 49 dígitos, como la clave de acceso del SRI. Es inventada. */
private const val CLAVE = "1612202601179000000000110010010000000011234567811"
