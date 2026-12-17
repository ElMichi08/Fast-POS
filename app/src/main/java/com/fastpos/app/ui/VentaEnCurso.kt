package com.fastpos.app.ui

import android.os.Bundle
import com.fastpos.app.datos.FormaPago
import com.fastpos.app.datos.ProductoMenu
import com.fastpos.app.dominio.Carrito
import com.fastpos.app.dominio.LineaCarrito
import com.fastpos.app.dominio.MontoTecleado
import com.fastpos.app.factura.Comprador
import com.fastpos.app.factura.Entrega

/**
 * El cobro abierto. [monto] es null mientras el cajero no toque el valor recibido: se sugiere el total.
 * Los datos del [comprador] se conservan aunque se cambie a «sin factura», por si fue un error.
 */
data class Cobro(
    val pago: FormaPago = FormaPago.EFECTIVO,
    val monto: MontoTecleado? = null,
    val facturar: Boolean = false,
    val comprador: Comprador = Comprador(),
    val entrega: Entrega = Entrega.AMBAS,
)

/**
 * La orden y su cobro se guardan juntos, para que Android los devuelva si cierra la app en segundo plano.
 * De cada producto se guarda solo el id: al volver, el precio y el IVA salen del menú.
 */
fun guardarVenta(carrito: Carrito, cobro: Cobro?) = Bundle().apply {
    putLongArray("lineas", carrito.lineas.map { it.id }.toLongArray())
    putStringArray("productos", carrito.lineas.map { it.item.producto.id }.toTypedArray())
    putIntArray("cantidades", carrito.lineas.map { it.cantidad }.toIntArray())
    putStringArray("notas", carrito.lineas.map { it.nota }.toTypedArray())
    if (cobro != null) {
        putString("pago", cobro.pago.name)
        cobro.monto?.let {
            putLong("recibido", it.centavos)
            putBoolean("sugerido", it.sugerido)
        }
        putBoolean("facturar", cobro.facturar)
        putString("entrega", cobro.entrega.name)
        putStringArray("comprador", with(cobro.comprador) { arrayOf(identificacion, nombre, correo) })
    }
}

fun recuperarVenta(b: Bundle, menu: List<ProductoMenu>): Pair<Carrito, Cobro?> {
    val porId = menu.associateBy { it.producto.id }
    val ids = b.getLongArray("lineas") ?: longArrayOf()
    val productos = b.getStringArray("productos").orEmpty()
    val cantidades = b.getIntArray("cantidades") ?: intArrayOf()
    val notas = b.getStringArray("notas").orEmpty()
    val lineas = ids.indices.mapNotNull { i ->
        porId[productos.getOrNull(i)]?.let { LineaCarrito(ids[i], it, cantidades[i], notas[i].orEmpty()) }
    }
    val pago = FormaPago.entries.firstOrNull { it.name == b.getString("pago") }
    val cobro = if (pago == null || lineas.isEmpty()) null else {
        val comprador = b.getStringArray("comprador").orEmpty()
        Cobro(
            pago, if (b.containsKey("recibido")) MontoTecleado(b.getLong("recibido"), b.getBoolean("sugerido")) else null,
            b.getBoolean("facturar"), if (comprador.size == 3) Comprador(comprador[0].orEmpty(), comprador[1].orEmpty(), comprador[2].orEmpty()) else Comprador(),
            Entrega.OPCIONES.firstOrNull { it.name == b.getString("entrega") } ?: Entrega.AMBAS,
        )
    }
    return Carrito(lineas, (ids.maxOrNull() ?: 0) + 1) to cobro
}
