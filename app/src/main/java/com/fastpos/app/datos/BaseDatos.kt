package com.fastpos.app.datos

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Dao
import androidx.room.Database
import androidx.room.DeleteColumn
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RenameColumn
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase
import com.fastpos.app.factura.Ambiente
import kotlinx.coroutines.flow.Flow

@Dao
interface MenuDao {
    @Query("SELECT * FROM tarifa_iva ORDER BY puntosBase DESC")
    fun tarifas(): Flow<List<TarifaIva>>

    @Query("SELECT * FROM negocio WHERE id = 1")
    fun negocio(): Flow<Negocio?>

    @Upsert suspend fun guardar(negocio: Negocio)

    @Query("SELECT * FROM emisor WHERE id = 1")
    fun emisor(): Flow<Emisor?>

    @Upsert suspend fun guardar(emisor: Emisor)

    @Query("SELECT * FROM categoria ORDER BY orden, nombre")
    fun categorias(): Flow<List<Categoria>>

    @Query("SELECT * FROM producto ORDER BY nombre COLLATE NOCASE")
    fun productos(): Flow<List<Producto>>

    @Query("SELECT COALESCE(MAX(orden), 0) + 1 FROM categoria")
    suspend fun siguienteOrden(): Int

    @Insert suspend fun insertar(categoria: Categoria)
    @Update suspend fun actualizar(categoria: Categoria)

    @Query("SELECT codigo FROM producto")
    suspend fun codigos(): List<String>

    @Query("SELECT * FROM categoria")
    suspend fun listaCategorias(): List<Categoria>

    @Insert suspend fun insertarCategorias(categorias: List<Categoria>)
    @Insert suspend fun insertarProductos(productos: List<Producto>)
    @Upsert suspend fun guardar(producto: Producto)

    @Query("UPDATE producto SET activo = :activo WHERE id IN (:ids)")
    suspend fun cambiarActivo(ids: List<String>, activo: Boolean)

    @Transaction
    suspend fun cargarMenu(categorias: List<Categoria>, productos: List<Producto>) {
        insertarCategorias(categorias)
        insertarProductos(productos)
    }
}

/** Totales de un período. Los calcula SQLite, sin traer las ventas. No cuentan las anuladas. */
data class ResumenVentas(
    val totalCentavos: Long = 0,
    val ventas: Int = 0,
    val sinFactura: Int = 0,
    val efectivoCentavos: Long = 0,
    val transferenciaCentavos: Long = 0,
    val anuladas: Int = 0,
) {
    val promedioCentavos: Long get() = if (ventas == 0) 0 else totalCentavos / ventas
}

data class UnidadesVendidas(val productoId: String, val unidades: Int)

/** Filtrar por forma de pago deja fuera lo anulado, para que coincida con los totales. */
private const val COINCIDE =
    "creadaEn >= :desde " +
        "AND (:pago IS NULL OR (formaPago = :pago AND anuladaEn IS NULL)) " +
        "AND (NOT :sinFactura OR (estadoFactura = 'SIN_FACTURA' AND anuladaEn IS NULL)) " +
        "AND (NOT :anuladas OR anuladaEn IS NOT NULL) " +
        "AND (NOT :buscando OR numero = :numero " +
        "OR EXISTS (SELECT 1 FROM venta_linea l WHERE l.ventaId = venta.id AND l.nombre IN (:nombres)))"

data class ResumenPruebas(val ventas: Int = 0, val totalCentavos: Long = 0)

/** Si tiene factura, manda el ambiente de la factura; si no, el que había al cobrar. */
private const val DE_PRUEBA =
    "(id IN (SELECT ventaId FROM factura WHERE ambiente = 'PRUEBAS') " +
        "OR (ambiente = 'PRUEBAS' AND id NOT IN (SELECT ventaId FROM factura)))"

data class CuentaPorEstado(val estadoFactura: EstadoFactura, val cantidad: Int)

private const val COINCIDE_FACTURA =
    "FROM venta v JOIN factura f ON f.ventaId = v.id WHERE v.creadaEn >= :desde AND v.estadoFactura IN (:estados) " +
        "AND (NOT :buscando OR f.secuencial = :numero OR f.identificacion LIKE :texto || '%' OR f.nombre IN (:nombres))"

@Dao
interface VentaDao {
    @Query("SELECT COALESCE(MAX(numero), 0) + 1 FROM venta")
    suspend fun siguienteNumero(): Long

    @Insert suspend fun insertar(venta: Venta)
    @Insert suspend fun insertarLineas(lineas: List<VentaLinea>)

    /** Los números se asignan dentro de la transacción para que nunca se repitan. [factura] es null si no la piden. */
    @Transaction
    suspend fun registrar(venta: Venta, lineas: List<VentaLinea>, factura: Factura?): VentaConLineas {
        insertar(venta.copy(numero = siguienteNumero()))
        insertarLineas(lineas)
        if (factura != null) {
            val siguiente = ultimoSecuencial(factura.ambiente, factura.establecimiento, factura.puntoEmision) + 1
            insertar(factura.copy(secuencial = maxOf(siguiente, factura.secuencial)))
        }
        return leer(venta.id)
    }

    @Transaction
    @Query("SELECT * FROM venta WHERE id = :id")
    suspend fun leer(id: String): VentaConLineas

    @Insert suspend fun insertar(factura: Factura)
    @Update suspend fun actualizar(factura: Factura): Int

    @Query("SELECT COALESCE(MAX(secuencial), 0) FROM factura WHERE ambiente = :ambiente AND establecimiento = :establecimiento AND puntoEmision = :puntoEmision")
    suspend fun ultimoSecuencial(ambiente: Ambiente, establecimiento: String, puntoEmision: String): Long

    @Query("SELECT * FROM factura WHERE ventaId = :ventaId")
    suspend fun factura(ventaId: String): Factura?

    /** Las que se quedaron a medias, por falta de internet o porque se cerró la app. */
    @Query("SELECT id FROM venta WHERE estadoFactura IN ('PENDIENTE_ENVIO', 'EN_PROCESAMIENTO') AND anuladaEn IS NULL ORDER BY numero")
    suspend fun facturasSinTerminar(): List<String>

    /** Ya autorizadas, pero el comprador todavía no las recibe en su correo. */
    @Query(
        "SELECT f.ventaId FROM factura f JOIN venta v ON v.id = f.ventaId " +
            "WHERE v.estadoFactura = 'AUTORIZADA' AND f.entrega IN ('CORREO', 'AMBAS') AND f.correoEnviadoEn IS NULL ORDER BY v.numero",
    )
    suspend fun correosPendientes(): List<String>

    @Query("UPDATE factura SET impresaEn = :cuando WHERE ventaId = :ventaId")
    suspend fun marcarFacturaImpresa(ventaId: String, cuando: Long)

    @Query("UPDATE factura SET correoEnviadoEn = :cuando WHERE ventaId = :ventaId")
    suspend fun marcarCorreoEnviado(ventaId: String, cuando: Long)

    @Query("UPDATE venta SET estadoFactura = :estado WHERE id = :ventaId")
    suspend fun cambiarEstado(ventaId: String, estado: EstadoFactura)

    @Transaction
    suspend fun guardar(factura: Factura, estado: EstadoFactura) {
        // Si la borraron mientras respondía el SRI, ya no hay nada que guardar.
        if (actualizar(factura) == 1) cambiarEstado(factura.ventaId, estado)
    }

    @Query("SELECT COUNT(*) AS ventas, COALESCE(SUM(totalCentavos), 0) AS totalCentavos FROM venta WHERE $DE_PRUEBA")
    fun resumenDePrueba(): Flow<ResumenPruebas>

    @Query("SELECT id FROM venta WHERE $DE_PRUEBA")
    suspend fun idsDePrueba(): List<String>

    @Query("DELETE FROM factura WHERE ventaId IN (:ventas) AND ambiente = 'PRUEBAS'") suspend fun quitarFacturas(ventas: List<String>)
    @Query("DELETE FROM venta_linea WHERE ventaId IN (:ventas)") suspend fun quitarLineas(ventas: List<String>)
    @Query("DELETE FROM venta WHERE id IN (:ventas)") suspend fun quitarVentas(ventas: List<String>)

    /** Solo lo hecho en el ambiente de pruebas. De una venta con factura real no se toca nada. */
    @Transaction
    suspend fun borrarPruebas() {
        // Por partes: SQLite no acepta más de 999 valores en una consulta.
        idsDePrueba().chunked(500).forEach { ventas ->
            quitarFacturas(ventas)
            quitarLineas(ventas)
            quitarVentas(ventas)
        }
    }

    @Transaction
    @Query("SELECT * FROM venta WHERE id = :id")
    fun venta(id: String): Flow<VentaConLineas?>

    /** Ordenar por fecha usa su índice: abrir una página no recorre las demás ventas. */
    @Transaction
    @Query("SELECT * FROM venta WHERE $COINCIDE ORDER BY creadaEn DESC, numero DESC LIMIT :limite OFFSET :salto")
    fun pagina(
        desde: Long, limite: Int, salto: Int, pago: FormaPago?, sinFactura: Boolean, anuladas: Boolean,
        buscando: Boolean, numero: Long?, nombres: List<String>,
    ): Flow<List<VentaConLineas>>

    @Query("SELECT COUNT(*) FROM venta WHERE $COINCIDE")
    fun contar(
        desde: Long, pago: FormaPago?, sinFactura: Boolean, anuladas: Boolean,
        buscando: Boolean, numero: Long?, nombres: List<String>,
    ): Flow<Int>

    @Transaction
    @Query("SELECT v.* $COINCIDE_FACTURA ORDER BY v.creadaEn DESC, v.numero DESC LIMIT :limite OFFSET :salto")
    fun paginaFacturas(
        desde: Long, limite: Int, salto: Int, estados: List<EstadoFactura>, buscando: Boolean, texto: String, numero: Long?, nombres: List<String>,
    ): Flow<List<VentaConLineas>>

    @Query("SELECT COUNT(*) $COINCIDE_FACTURA")
    fun contarFacturas(desde: Long, estados: List<EstadoFactura>, buscando: Boolean, texto: String, numero: Long?, nombres: List<String>): Flow<Int>

    @Query("SELECT estadoFactura, COUNT(*) AS cantidad FROM venta WHERE creadaEn >= :desde AND estadoFactura != 'SIN_FACTURA' GROUP BY estadoFactura")
    fun facturasPorEstado(desde: Long): Flow<List<CuentaPorEstado>>

    @Query("SELECT DISTINCT nombre FROM factura WHERE creadaEn >= :desde")
    suspend fun compradores(desde: Long): List<String>

    // CROSS JOIN fija el orden: primero las ventas del período. Si SQLite elige, recorre todas las líneas.
    @Query("SELECT DISTINCT l.nombre FROM venta v CROSS JOIN venta_linea l ON l.ventaId = v.id WHERE v.creadaEn >= :desde")
    suspend fun nombresVendidos(desde: Long): List<String>

    @Query(
        "SELECT COALESCE(SUM(CASE WHEN anuladaEn IS NULL THEN totalCentavos END), 0) AS totalCentavos, " +
            "COALESCE(SUM(anuladaEn IS NULL), 0) AS ventas, " +
            "COALESCE(SUM(anuladaEn IS NULL AND estadoFactura = 'SIN_FACTURA'), 0) AS sinFactura, " +
            "COALESCE(SUM(CASE WHEN anuladaEn IS NULL AND formaPago = 'EFECTIVO' THEN totalCentavos END), 0) AS efectivoCentavos, " +
            "COALESCE(SUM(CASE WHEN anuladaEn IS NULL AND formaPago = 'TRANSFERENCIA' THEN totalCentavos END), 0) AS transferenciaCentavos, " +
            "COALESCE(SUM(anuladaEn IS NOT NULL), 0) AS anuladas FROM venta WHERE creadaEn >= :desde",
    )
    fun resumen(desde: Long): Flow<ResumenVentas>

    /** Unidades vendidas entre dos fechas, sin contar lo anulado. */
    @Query(
        "SELECT l.productoId, SUM(l.cantidad) AS unidades FROM venta_linea l JOIN venta v ON v.id = l.ventaId " +
            "WHERE v.anuladaEn IS NULL AND v.creadaEn >= :desde AND v.creadaEn < :hasta GROUP BY l.productoId",
    )
    suspend fun unidadesVendidas(desde: Long, hasta: Long): List<UnidadesVendidas>

    /** Se detiene en la primera que encuentra. */
    @Query("SELECT EXISTS(SELECT 1 FROM venta WHERE estadoFactura = 'SIN_FACTURA' AND anuladaEn IS NULL)")
    fun haySinFacturar(): Flow<Boolean>

    /** Solo se anula lo que todavía no tiene factura. Devuelve 1 si se anuló. */
    @Query(
        "UPDATE venta SET anuladaEn = :cuando, motivoAnulacion = :motivo " +
            "WHERE id = :id AND anuladaEn IS NULL AND estadoFactura = 'SIN_FACTURA'",
    )
    suspend fun anular(id: String, motivo: String, cuando: Long): Int

    @Query("SELECT comandaImpresaEn IS NOT NULL FROM venta WHERE id = :id")
    suspend fun comandaImpresa(id: String): Boolean

    /** Conserva la hora de la primera impresión. */
    @Query("UPDATE venta SET comandaImpresaEn = :cuando WHERE id = :id AND comandaImpresaEn IS NULL")
    suspend fun marcarComanda(id: String, cuando: Long)
}

/**
 * @param nuevos no estaban en la app.
 * @param conCorreo ya estaban sin correo y el archivo lo trajo.
 * @param yaEstaban ya estaban en la app: sus datos no se tocan, porque vienen de una factura más reciente.
 */
data class ResultadoClientes(val nuevos: Int, val conCorreo: Int, val yaEstaban: Int)

@Dao
interface ClienteDao {
    /** Cada número se busca por el índice de la clave, sin recorrer la tabla. */
    @Query("SELECT * FROM cliente WHERE identificacion IN (:numeros)")
    suspend fun buscar(numeros: List<String>): List<Cliente>

    @Query("SELECT COUNT(*) FROM cliente")
    fun cantidad(): Flow<Int>

    @Upsert suspend fun guardar(cliente: Cliente)

    @Query("UPDATE cliente SET nombre = :nombre, correo = :correo, actualizadoEn = :cuando WHERE identificacion = :identificacion")
    suspend fun corregir(identificacion: String, nombre: String, correo: String, cuando: Long)

    /** Lo que ya está guardado no se pisa: devuelve -1 por cada uno que ya existía. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertarNuevos(clientes: List<Cliente>): List<Long>

    @Query("UPDATE cliente SET correo = :correo WHERE identificacion = :identificacion AND correo = ''")
    suspend fun completarCorreo(identificacion: String, correo: String): Int

    /** Al facturar quedan los datos que se usaron. Si la misma persona está con su cédula y su RUC, se corrigen los dos. */
    @Transaction
    suspend fun facturado(cliente: Cliente, pareja: String?) {
        guardar(cliente)
        if (pareja != null) corregir(pareja, cliente.nombre, cliente.correo, cliente.actualizadoEn)
    }

    /** Agrega los que faltan y completa el correo de quien no lo tenía. Todo o nada. */
    @Transaction
    suspend fun importar(clientes: List<Cliente>): ResultadoClientes {
        val nuevos = insertarNuevos(clientes).count { it != -1L }
        // Los recién agregados ya traen su correo: la condición correo = '' solo alcanza a los que ya estaban.
        val conCorreo = clientes.filter { it.correo.isNotEmpty() }.sumOf { completarCorreo(it.identificacion, it.correo) }
        return ResultadoClientes(nuevos, conCorreo, clientes.size - nuevos)
    }
}

@Database(
    entities = [
        TarifaIva::class, Negocio::class, Categoria::class, Producto::class, Venta::class, VentaLinea::class, Emisor::class, Factura::class,
        Cliente::class,
    ],
    version = 11,
    autoMigrations = [
        AutoMigration(from = 1, to = 2, spec = BaseDatos.IvaPorNegocio::class),
        AutoMigration(from = 2, to = 3, spec = BaseDatos.ModosDeIva::class),
        // De la 3 a la 4 se pasa con masDibujos.
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 7, to = 8),
        AutoMigration(from = 8, to = 9),
        AutoMigration(from = 9, to = 10),
        AutoMigration(from = 10, to = 11, spec = BaseDatos.ClientesDesdeFacturas::class),
    ],
)
abstract class BaseDatos : RoomDatabase() {
    abstract fun menu(): MenuDao
    abstract fun ventas(): VentaDao
    abstract fun clientes(): ClienteDao

    /**
     * v11: nace la tabla de clientes con quienes ya pidieron factura, para que nadie deje de aparecer.
     * De cada cédula o RUC se toman los datos de su factura más reciente: SQLite toma las demás columnas
     * de la fila que tiene el MAX(creadaEn).
     */
    class ClientesDesdeFacturas : AutoMigrationSpec {
        override fun onPostMigrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "INSERT OR IGNORE INTO cliente (identificacion, nombre, correo, actualizadoEn) " +
                    "SELECT identificacion, nombre, correo, MAX(creadaEn) FROM factura " +
                    "WHERE identificacion != '' AND nombre != '' GROUP BY identificacion",
            )
        }
    }

    /** v2: el IVA pasa del producto y la categoría al tipo de negocio. Las ventas guardan su propia tarifa y no cambian. */
    @DeleteColumn(tableName = "categoria", columnName = "tarifaId")
    @DeleteColumn(tableName = "producto", columnName = "tarifaId")
    class IvaPorNegocio : AutoMigrationSpec

    /** v3: el tipo de negocio se reemplaza por con IVA, sin IVA o por producto, y la marca del producto se invierte. */
    @RenameColumn(tableName = "negocio", fromColumnName = "tipo", toColumnName = "iva")
    @RenameColumn(tableName = "producto", fromColumnName = "sinIva", toColumnName = "conIva")
    class ModosDeIva : AutoMigrationSpec {
        override fun onPostMigrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "UPDATE negocio SET iva = CASE WHEN iva = 'NEGOCIO_POPULAR' THEN 'SIN_IVA' " +
                    "WHEN EXISTS (SELECT 1 FROM producto WHERE conIva = 1) THEN 'POR_PRODUCTO' ELSE 'CON_IVA' END",
            )
            db.execSQL("UPDATE producto SET conIva = CASE WHEN EXISTS (SELECT 1 FROM negocio WHERE iva = 'POR_PRODUCTO') THEN 1 - conIva ELSE 0 END")
        }
    }

    companion object {
        const val TARIFA_15 = "iva-15"
        const val TARIFA_0 = "iva-0"

        /** Tarifas iniciales. Viven en la base, no en el código de cálculo. */
        val sembrarTarifas = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "INSERT INTO tarifa_iva (id, puntosBase, codigoSri) VALUES " +
                        "('$TARIFA_15', 1500, '4'), ('iva-5', 500, '5'), ('$TARIFA_0', 0, '0')",
                )
            }
        }

        fun crear(contexto: Context): BaseDatos =
            Room.databaseBuilder(contexto, BaseDatos::class.java, "fastpos.db")
                .addCallback(sembrarTarifas)
                .addMigrations(masDibujos)
                .build()
    }
}
