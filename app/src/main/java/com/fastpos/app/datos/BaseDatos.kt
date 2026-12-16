package com.fastpos.app.datos

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Dao
import androidx.room.Database
import androidx.room.DeleteColumn
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RenameColumn
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface MenuDao {
    @Query("SELECT * FROM tarifa_iva ORDER BY puntosBase DESC")
    fun tarifas(): Flow<List<TarifaIva>>

    @Query("SELECT * FROM negocio WHERE id = 1")
    fun negocio(): Flow<Negocio?>

    @Upsert suspend fun guardar(negocio: Negocio)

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

@Dao
interface VentaDao {
    @Query("SELECT COALESCE(MAX(numero), 0) + 1 FROM venta")
    suspend fun siguienteNumero(): Long

    @Insert suspend fun insertar(venta: Venta)
    @Insert suspend fun insertarLineas(lineas: List<VentaLinea>)

    /** El número se asigna dentro de la transacción para que nunca se repita. */
    @Transaction
    suspend fun registrar(venta: Venta, lineas: List<VentaLinea>): VentaConLineas {
        val numerada = venta.copy(numero = siguienteNumero())
        insertar(numerada)
        insertarLineas(lineas)
        return VentaConLineas(numerada, lineas)
    }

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
}

@Database(
    entities = [TarifaIva::class, Negocio::class, Categoria::class, Producto::class, Venta::class, VentaLinea::class],
    version = 5,
    autoMigrations = [
        AutoMigration(from = 1, to = 2, spec = BaseDatos.IvaPorNegocio::class),
        AutoMigration(from = 2, to = 3, spec = BaseDatos.ModosDeIva::class),
        // De la 3 a la 4 se pasa con masDibujos.
        AutoMigration(from = 4, to = 5),
    ],
)
abstract class BaseDatos : RoomDatabase() {
    abstract fun menu(): MenuDao
    abstract fun ventas(): VentaDao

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
