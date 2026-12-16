package com.fastpos.app.datos

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

// Los identificadores son UUID para poder sincronizar varias cajas más adelante sin choques.

@Entity(tableName = "tarifa_iva")
data class TarifaIva(
    @PrimaryKey val id: String,
    val puntosBase: Int,
    /** Código de la tabla 17 de la ficha técnica del SRI. */
    val codigoSri: String,
)

/** Qué productos llevan IVA. Lo decide el dueño en Ajustes. */
enum class ModoIva { CON_IVA, SIN_IVA, POR_PRODUCTO }

/** Ajustes del negocio. Hay una sola fila; mientras no exista valen estos valores. */
@Entity(tableName = "negocio")
data class Negocio(
    @PrimaryKey val id: Int = 1,
    val iva: ModoIva = ModoIva.SIN_IVA,
    /** Tarifa general vigente. Es un dato para poder cambiarla sin actualizar la aplicación. */
    val tarifaId: String = BaseDatos.TARIFA_15,
)

@Entity(tableName = "categoria", indices = [Index("nombre", unique = true)])
data class Categoria(
    @PrimaryKey val id: String,
    val nombre: String,
    val orden: Int,
    /** Vacío mientras el dueño no elija uno: se sugiere por el nombre. */
    @ColumnInfo(defaultValue = "") val dibujo: String = "",
)

fun Categoria.dibujoVisible(): String = dibujo.ifEmpty { dibujoSugerido("", nombre) }

@Entity(
    tableName = "producto",
    foreignKeys = [ForeignKey(Categoria::class, ["id"], ["categoriaId"])],
    indices = [Index("categoriaId"), Index("codigo", unique = true)],
)
data class Producto(
    @PrimaryKey val id: String,
    /** Código interno. Irá como codigoPrincipal en la factura (máximo 25 caracteres). */
    val codigo: String,
    val nombre: String,
    val descripcion: String = "",
    val categoriaId: String,
    /** Precio final al público, con IVA incluido. */
    val precioCentavos: Long,
    val dibujo: String,
    val activo: Boolean = true,
    /** Unidades vendidas en el sistema anterior. Solo sirve para ordenar «Más vendidos». */
    val vendidosPrevios: Int = 0,
    /** Solo cuenta cuando el IVA se elige por producto ([ModoIva.POR_PRODUCTO]). */
    @ColumnInfo(defaultValue = "0") val conIva: Boolean = false,
)

data class ProductoMenu(val producto: Producto, val categoria: Categoria, val tarifa: TarifaIva)

/** Códigos de la tabla 24 de la ficha técnica del SRI. Hoy se cobra solo con efectivo y transferencia. */
enum class FormaPago(val texto: String, val codigoSri: String) {
    EFECTIVO("Efectivo", "01"),
    TRANSFERENCIA("Transferencia", "20"),
    DEBITO("Tarjeta de débito", "16"),
    CREDITO("Tarjeta de crédito", "19"),
}

/** Mismos nombres que docs/Requisitos.MD. */
enum class EstadoFactura(val texto: String) {
    SIN_FACTURA("Sin factura"),
    PENDIENTE_ENVIO("Pendiente de envío"),
    EN_PROCESAMIENTO("En el SRI"),
    AUTORIZADA("Autorizada"),
    DEVUELTA("Devuelta"),
    NO_AUTORIZADA("No autorizada"),
}

@Entity(tableName = "venta", indices = [Index("numero", unique = true), Index("creadaEn")])
data class Venta(
    @PrimaryKey val id: String,
    val numero: Long,
    val creadaEn: Long,
    val formaPago: FormaPago,
    val recibidoCentavos: Long?,
    val subtotalCentavos: Long,
    val ivaCentavos: Long,
    val totalCentavos: Long,
    val estadoFactura: EstadoFactura = EstadoFactura.SIN_FACTURA,
    val anuladaEn: Long? = null,
    val motivoAnulacion: String? = null,
) {
    val anulada: Boolean get() = anuladaEn != null
    val cambioCentavos: Long get() = ((recibidoCentavos ?: totalCentavos) - totalCentavos).coerceAtLeast(0)
}

/** Copia del producto al momento de vender: editar el menú no altera ventas pasadas. */
@Entity(
    tableName = "venta_linea",
    primaryKeys = ["ventaId", "orden"],
    foreignKeys = [ForeignKey(Venta::class, ["id"], ["ventaId"])],
    indices = [Index("productoId")],
)
data class VentaLinea(
    val ventaId: String,
    val orden: Int,
    val productoId: String,
    val codigo: String,
    val nombre: String,
    val precioCentavos: Long,
    val cantidad: Int,
    val puntosBaseIva: Int,
    val codigoSriIva: String,
    val nota: String,
) {
    val totalCentavos: Long get() = precioCentavos * cantidad
}

data class VentaConLineas(
    @Embedded val venta: Venta,
    @Relation(parentColumn = "id", entityColumn = "ventaId") val lineasSinOrden: List<VentaLinea>,
) {
    val lineas: List<VentaLinea> get() = lineasSinOrden.sortedBy { it.orden }
}
