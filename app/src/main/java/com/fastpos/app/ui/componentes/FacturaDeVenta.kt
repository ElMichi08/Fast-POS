package com.fastpos.app.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fastpos.app.datos.DatosFactura
import com.fastpos.app.datos.EstadoFactura
import com.fastpos.app.datos.VentaConLineas
import com.fastpos.app.factura.Ambiente
import com.fastpos.app.ui.EstadoEntrega
import com.fastpos.app.ui.EstadoEnvio
import com.fastpos.app.ui.PosViewModel
import com.fastpos.app.ui.tema.Forma
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Tema

/** Qué pasó con la factura y, si el SRI aún no la autoriza, el botón para continuar. No ocupa espacio si no la pidieron. */
@Composable
fun FacturaDeVenta(vm: PosViewModel, venta: VentaConLineas) {
    val factura = venta.factura ?: return
    val c = Tema.colores
    val envios by vm.envios.collectAsStateWithLifecycle()
    val envio = envios[venta.venta.id]
    val estado = venta.venta.estadoFactura
    val enviando = envio == EstadoEnvio.Enviando
    val rechazada = estado == EstadoFactura.DEVUELTA || estado == EstadoFactura.NO_AUTORIZADA

    val (titulo, detalle, boton) = when {
        estado == EstadoFactura.AUTORIZADA -> Triple("Factura autorizada por el SRI", null, null)
        enviando -> Triple("Enviando al SRI…", "Puedes seguir vendiendo mientras responde.", null)
        envio is EstadoEnvio.Fallido -> Triple("Factura pendiente", envio.motivo, "Enviar otra vez")
        rechazada -> Triple("El SRI no aceptó la factura", factura.respuesta, "Corregir y reenviar")
        estado == EstadoFactura.EN_PROCESAMIENTO -> Triple("El SRI la está revisando", "Ya la recibió. No hace falta enviarla de nuevo.", "Consultar")
        else -> Triple("Factura pendiente", "Todavía no se envía al SRI.", "Enviar")
    }
    val (fondo, tinta) = when {
        estado == EstadoFactura.AUTORIZADA -> c.verdeClaro to c.verde
        !enviando && (rechazada || envio is EstadoEnvio.Fallido) -> c.errorClaro to c.error
        else -> c.azulClaro to c.azul
    }
    Column(
        Modifier.fillMaxWidth().clip(Forma.control).background(fondo).padding(14.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (estado == EstadoFactura.AUTORIZADA) Iconos.check else if (tinta == c.error) Iconos.alerta else Iconos.ventas, null, Modifier.size(22.dp), tint = tinta)
            Text(titulo, style = Letra.fuerte, color = tinta)
        }
        if (!detalle.isNullOrBlank()) Text(detalle, style = Letra.ayuda, color = c.titulo)
        Text(
            listOfNotNull(factura.numero, "PRUEBAS, sin validez tributaria".takeIf { factura.ambiente == Ambiente.PRUEBAS }).joinToString(" · ") +
                "\n${factura.nombre} · ${factura.identificacion}",
            style = Letra.ayuda, color = c.texto,
        )
        if (estado == EstadoFactura.AUTORIZADA) EntregaDeFactura(vm, factura)
        if (boton != null) Boton(boton, { vm.enviarFactura(venta.venta.id) }, Modifier.fillMaxWidth(), TipoBoton.SECUNDARIO)
    }
}

/** Qué recibió ya el cliente y qué falló. Los botones están en la pantalla de Facturas. */
@Composable
private fun EntregaDeFactura(vm: PosViewModel, factura: DatosFactura) {
    val c = Tema.colores
    val entregas by vm.entregas.collectAsStateWithLifecycle()
    val entrega = entregas[factura.ventaId] ?: EstadoEntrega()
    val papel = when {
        entrega.imprimiendo -> "Imprimiendo la factura…"
        factura.impresaEn != null -> "Factura impresa"
        factura.entrega.enPapel -> "Falta imprimirla"
        else -> null
    }
    val correo = when {
        entrega.enviando -> "Enviando a ${factura.correo}…"
        factura.correoEnviadoEn != null -> "Enviada a ${factura.correo}"
        factura.entrega.porCorreo -> "Falta enviarla a ${factura.correo}"
        else -> null
    }
    listOfNotNull(papel, correo).forEach { Text(it, style = Letra.ayuda, color = c.titulo) }
    if (entrega.falloPapel != null) Text("No se imprimió la factura. ${entrega.falloPapel}", style = Letra.ayuda, color = c.error)
    if (entrega.falloCorreo != null) Text("No se envió por correo. ${entrega.falloCorreo}", style = Letra.ayuda, color = c.error)
}
