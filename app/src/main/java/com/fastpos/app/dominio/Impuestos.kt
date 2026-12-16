package com.fastpos.app.dominio

data class ImporteGravado(val totalCentavos: Long, val puntosBase: Int)

data class Desglose(val subtotal: Long, val iva: Long) {
    val total: Long get() = subtotal + iva
}

/**
 * Separa la base y el IVA de precios que ya incluyen el impuesto.
 * Redondea una sola vez por tarifa, no por línea, para que la suma cuadre con lo cobrado.
 */
fun desglosarIvaIncluido(importes: List<ImporteGravado>): Desglose {
    var subtotal = 0L
    var iva = 0L
    importes.groupBy { it.puntosBase }.forEach { (puntosBase, grupo) ->
        val total = grupo.sumOf { it.totalCentavos }
        val divisor = 10_000L + puntosBase
        val base = (total * 10_000L + divisor / 2) / divisor
        subtotal += base
        iva += total - base
    }
    return Desglose(subtotal, iva)
}
