package com.fastpos.app.dominio

import com.fastpos.app.datos.ProductoMenu

data class LineaCarrito(
    val id: Long,
    val item: ProductoMenu,
    val cantidad: Int,
    val nota: String = "",
) {
    val total: Long get() = item.producto.precioCentavos * cantidad
}

/** Carrito inmutable: cada operación devuelve uno nuevo. */
data class Carrito(val lineas: List<LineaCarrito> = emptyList(), private val siguienteId: Long = 1) {
    val total: Long get() = lineas.sumOf { it.total }
    val unidades: Int get() = lineas.sumOf { it.cantidad }
    val vacio: Boolean get() = lineas.isEmpty()

    /** Unidades de cada producto, sumando sus líneas con y sin nota. */
    fun porProducto(): Map<String, Int> = buildMap { lineas.forEach { merge(it.item.producto.id, it.cantidad, Int::plus) } }

    /**
     * Pone el precio y el IVA vigentes del menú. Un producto desactivado se queda:
     * el cliente ya lo pidió, y quitarlo cambiaría el total sin que nadie lo note.
     */
    fun actualizar(productos: List<ProductoMenu>): Carrito {
        if (vacio) return this
        val porId = productos.associateBy { it.producto.id }
        return copy(lineas = lineas.map { it.copy(item = porId[it.item.producto.id] ?: it.item) })
    }

    /** Suma a la línea sin nota. Una línea con nota es un pedido distinto y no se mezcla. */
    fun agregar(item: ProductoMenu): Carrito {
        val existente = lineas.firstOrNull { it.item.producto.id == item.producto.id && it.nota.isBlank() }
        return if (existente != null) cambiarCantidad(existente.id, 1)
        else Carrito(lineas + LineaCarrito(siguienteId, item, 1), siguienteId + 1)
    }

    /** Al llegar a cero, la línea se quita. */
    fun cambiarCantidad(lineaId: Long, delta: Int): Carrito = conCantidad(lineaId) { it + delta }

    fun ponerCantidad(lineaId: Long, cantidad: Int): Carrito = conCantidad(lineaId) { cantidad }

    private fun conCantidad(lineaId: Long, nueva: (Int) -> Int): Carrito = copy(
        lineas = lineas.mapNotNull {
            if (it.id != lineaId) it
            else nueva(it.cantidad).coerceAtMost(CANTIDAD_MAXIMA).takeIf { n -> n > 0 }?.let { n -> it.copy(cantidad = n) }
        },
    )

    fun ponerNota(lineaId: Long, nota: String): Carrito =
        copy(lineas = lineas.map { if (it.id == lineaId) it.copy(nota = nota.trim()) else it })

    private companion object { const val CANTIDAD_MAXIMA = 999 }
}
