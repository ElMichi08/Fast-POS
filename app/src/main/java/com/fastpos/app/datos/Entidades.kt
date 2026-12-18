package com.fastpos.app.datos

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.fastpos.app.factura.Ambiente
import com.fastpos.app.factura.Entrega
import com.fastpos.app.factura.comoSecuencial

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

/** [leyenda] es el texto exacto que exige la ficha técnica del SRI. El régimen general no lleva ninguna. */
enum class Regimen(val texto: String, val leyenda: String?) {
    GENERAL("General", null),
    RIMPE_EMPRENDEDOR("RIMPE Emprendedor", "CONTRIBUYENTE RÉGIMEN RIMPE"),
    RIMPE_POPULAR("RIMPE Negocio Popular", "CONTRIBUYENTE NEGOCIO POPULAR - RÉGIMEN RIMPE"),
}

/** Quién emite las facturas, como consta en su certificado de RUC. Hay una sola fila, y no existe hasta que el dueño la llena. */
@Entity(tableName = "emisor")
data class Emisor(
    @PrimaryKey val id: Int = 1,
    val ruc: String,
    val razonSocial: String,
    val nombreComercial: String,
    val direccion: String,
    val establecimiento: String,
    val puntoEmision: String,
    /** Para continuar la numeración de otro sistema. Si ya hay una factura con un número mayor, vale ese. */
    val siguienteFactura: Long,
    val regimen: Regimen,
    val obligadoContabilidad: Boolean,
    /** Quien desarrolla el sistema. El SRI exige que conste en cada factura. */
    val rucProveedor: String,
    /** A dónde van las facturas nuevas. Las que ya existen siguen en el ambiente con que se crearon. */
    @ColumnInfo(defaultValue = "PRUEBAS") val ambiente: Ambiente = Ambiente.PRUEBAS,
    /** Vacía si el local está en la misma dirección que la matriz. */
    @ColumnInfo(defaultValue = "") val direccionLocal: String = "",
    /** El número que da la Junta Nacional de Defensa del Artesano. Vacío si no es artesano calificado. */
    @ColumnInfo(defaultValue = "") val calificacionArtesanal: String = "",
) {
    val nombreVisible: String get() = nombreComercial.ifBlank { razonSocial }
}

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
enum class FormaPago(val texto: String, val codigoSri: String, val nombreSri: String) {
    EFECTIVO("Efectivo", "01", "SIN UTILIZACIÓN DEL SISTEMA FINANCIERO"),
    TRANSFERENCIA("Transferencia", "20", "OTROS CON UTILIZACIÓN DEL SISTEMA FINANCIERO"),
    DEBITO("Tarjeta de débito", "16", "TARJETA DE DÉBITO"),
    CREDITO("Tarjeta de crédito", "19", "TARJETA DE CRÉDITO"),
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
    /** Null si todavía no se imprime. Desde la segunda vez, la comanda sale como copia. */
    val comandaImpresaEn: Long? = null,
    /** En qué ambiente se hizo, aunque no tenga factura. Las anteriores a este dato cuentan como reales, para no borrarlas. */
    @ColumnInfo(defaultValue = "PRODUCCION") val ambiente: Ambiente = Ambiente.PRODUCCION,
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

/** Se guarda junto con la venta, antes de hablar con el SRI. Cada venta tiene como máximo una. */
@Entity(
    tableName = "factura",
    foreignKeys = [ForeignKey(Venta::class, ["id"], ["ventaId"])],
    indices = [Index("ambiente", "establecimiento", "puntoEmision", "secuencial", unique = true), Index("identificacion")],
)
data class Factura(
    @PrimaryKey val ventaId: String,
    val ambiente: Ambiente,
    val establecimiento: String,
    val puntoEmision: String,
    val secuencial: Long,
    val codigoNumerico: String,
    val creadaEn: Long,
    val identificacion: String,
    val nombre: String,
    val correo: String,
    val claveAcceso: String = "",
    /** El documento firmado, tal como se envió. Vacío mientras no se pueda firmar. */
    val xml: String = "",
    /** Por qué no la aceptó el SRI, un motivo por renglón. */
    val respuesta: String = "",
    val autorizadaEn: String = "",
    @ColumnInfo(defaultValue = "IMPRESA") val entrega: Entrega = Entrega.IMPRESA,
    /** Null si todavía no se imprime. */
    val impresaEn: Long? = null,
    /** Null si todavía no se envía al comprador. */
    val correoEnviadoEn: Long? = null,
)

/**
 * A nombre de quién se facturó, para no escribir sus datos otra vez.
 * La cédula o el RUC es la clave: SQLite la ordena en un índice y la encuentra sin recorrer la tabla.
 * Las facturas guardan su propia copia: corregir aquí un nombre no cambia las ya emitidas.
 */
@Entity(tableName = "cliente")
data class Cliente(
    @PrimaryKey val identificacion: String,
    val nombre: String,
    val correo: String,
    /** Cuándo se facturó o se importó por última vez. */
    val actualizadoEn: Long,
)

/** Lo que se muestra de una factura. No incluye el documento, que pesa demasiado para una lista. */
data class DatosFactura(
    val ventaId: String,
    val ambiente: Ambiente,
    val establecimiento: String,
    val puntoEmision: String,
    val secuencial: Long,
    val identificacion: String,
    val nombre: String,
    val correo: String,
    val claveAcceso: String,
    val respuesta: String,
    val entrega: Entrega,
    val impresaEn: Long?,
    val correoEnviadoEn: Long?,
) {
    val numero: String get() = "$establecimiento-$puntoEmision-${secuencial.comoSecuencial()}"
}

data class VentaConLineas(
    @Embedded val venta: Venta,
    @Relation(parentColumn = "id", entityColumn = "ventaId") val lineasSinOrden: List<VentaLinea>,
    @Relation(entity = Factura::class, parentColumn = "id", entityColumn = "ventaId") val factura: DatosFactura? = null,
) {
    val lineas: List<VentaLinea> get() = lineasSinOrden.sortedBy { it.orden }
}
