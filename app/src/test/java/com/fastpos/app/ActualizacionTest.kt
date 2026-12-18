package com.fastpos.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fastpos.app.datos.BaseDatos
import com.fastpos.app.datos.Repositorio
import com.fastpos.app.datos.ModoIva
import com.fastpos.app.factura.Comprador
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** Quien ya usa la app no pierde nada al instalar una versión nueva. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [30])
class ActualizacionTest {
    private val contexto = ApplicationProvider.getApplicationContext<Context>()

    private fun crear(version: Int, llenar: (SQLiteDatabase) -> Unit) {
        val esquema = JSONObject(File("schemas/com.fastpos.app.datos.BaseDatos/$version.json").readText()).getJSONObject("database")
        val archivo = contexto.getDatabasePath("fastpos.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(archivo, null).use { db ->
            val tablas = esquema.getJSONArray("entities")
            for (i in 0 until tablas.length()) {
                val t = tablas.getJSONObject(i)
                fun sql(o: JSONObject) = o.getString("createSql").replace("\${TABLE_NAME}", t.getString("tableName"))
                db.execSQL(sql(t))
                t.optJSONArray("indices")?.let { for (j in 0 until it.length()) db.execSQL(sql(it.getJSONObject(j))) }
            }
            val inicio = esquema.getJSONArray("setupQueries")
            for (i in 0 until inicio.length()) db.execSQL(inicio.getString(i))
            db.execSQL("INSERT INTO tarifa_iva VALUES ('iva-15', 1500, '4'), ('iva-5', 500, '5'), ('iva-0', 0, '0')")
            llenar(db)
            db.version = version
        }
    }

    /** Devuelve el modo de IVA y la tarifa de cada producto después de actualizar desde la versión 2. */
    private fun desdeVersion2(tipo: String, sinIva: List<Int>): Pair<ModoIva, List<Int>> = runBlocking {
        contexto.deleteDatabase("fastpos.db")
        crear(2) { db ->
            db.execSQL("INSERT INTO negocio (id, tipo, tarifaId) VALUES (1, '$tipo', 'iva-15')")
            db.execSQL("INSERT INTO categoria (id, nombre, orden) VALUES ('c', 'Platos', 1)")
            sinIva.forEachIndexed { i, s ->
                db.execSQL(
                    "INSERT INTO producto (id, codigo, nombre, descripcion, categoriaId, precioCentavos, dibujo, activo, vendidosPrevios, sinIva) " +
                        "VALUES ('$i', '$i', '$i', '', 'c', 100, 'sopa', 1, 0, $s)",
                )
            }
        }
        val db = BaseDatos.crear(contexto)
        val menu = Repositorio(db).menu.first()
        db.close()
        menu.modoIva to menu.productos.map { it.tarifa.puntosBase }
    }

    @Test fun elTipoDeNegocioPasaASuModoDeIva() {
        assertEquals(ModoIva.SIN_IVA to listOf(0, 0), desdeVersion2("NEGOCIO_POPULAR", listOf(0, 1)))
        assertEquals(ModoIva.CON_IVA to listOf(1500, 1500), desdeVersion2("GENERAL", listOf(0, 0)))
        assertEquals(ModoIva.POR_PRODUCTO to listOf(1500, 0), desdeVersion2("EMPRENDEDOR", listOf(0, 1)))
    }

    @Test fun losDibujosNuevosRespetanLosQueEligioElDueno() = runBlocking {
        crear(3) { db ->
            db.execSQL("INSERT INTO categoria (id, nombre, orden) VALUES ('c', 'Desayunos', 1)")
            listOf("a" to "desayuno", "b" to "papas").forEach { (id, dibujo) ->
                db.execSQL(
                    "INSERT INTO producto (id, codigo, nombre, descripcion, categoriaId, precioCentavos, dibujo, activo, vendidosPrevios) " +
                        "VALUES ('$id', '$id', 'Seco de carne', '', 'c', 100, '$dibujo', 1, 0)",
                )
            }
        }
        val db = BaseDatos.crear(contexto)
        assertEquals(mapOf("a" to "carne", "b" to "papas"), Repositorio(db).menu.first().productos.associate { it.producto.id to it.producto.dibujo })
        db.close()
    }

    @Test fun quienesYaFacturaronPasanALaTablaDeClientes() = runBlocking {
        contexto.deleteDatabase("fastpos.db")
        crear(10) { db ->
            // La misma persona facturó dos veces y cambió su correo; otra facturó una vez.
            listOf(
                Triple("v1", 100L, listOf("1712345675", "ANA PERES", "ana@viejo.com")),
                Triple("v2", 200L, listOf("1712345675", "ANA PÉREZ", "ana@nuevo.com")),
                Triple("v3", 150L, listOf("0923456784001", "BETO RUIZ", "beto@correo.com")),
            ).forEachIndexed { i, (id, cuando, c) ->
                db.execSQL(
                    "INSERT INTO venta (id, numero, creadaEn, formaPago, recibidoCentavos, subtotalCentavos, ivaCentavos, totalCentavos, estadoFactura) " +
                        "VALUES ('$id', ${i + 1}, $cuando, 'TRANSFERENCIA', NULL, 100, 0, 100, 'AUTORIZADA')",
                )
                db.execSQL(
                    "INSERT INTO factura (ventaId, ambiente, establecimiento, puntoEmision, secuencial, codigoNumerico, creadaEn, identificacion, nombre, correo, " +
                        "claveAcceso, xml, respuesta, autorizadaEn, entrega) VALUES ('$id', 'PRODUCCION', '001', '001', ${i + 1}, '12345678', $cuando, " +
                        "'${c[0]}', '${c[1]}', '${c[2]}', '', '', '', '', 'AMBAS')",
                )
            }
        }
        val db = BaseDatos.crear(contexto)
        val repo = Repositorio(db)

        assertEquals(2, repo.cantidadClientes.first())
        assertEquals(Comprador("1712345675", "ANA PÉREZ", "ana@nuevo.com"), repo.cliente("1712345675"))
        // Facturó con su RUC y vuelve con su cédula.
        assertEquals(Comprador("0923456784", "BETO RUIZ", "beto@correo.com"), repo.cliente("0923456784"))
        // Las facturas no cambian.
        assertEquals(3, repo.ventas(0, 0, 30).first().ventas.count { it.factura != null })
        db.close()
    }

    private fun crearVersion1() = crear(1) { db ->
            db.execSQL("INSERT INTO categoria (id, nombre, tarifaId, orden) VALUES ('c', 'Platos', 'iva-0', 1)")
            db.execSQL(
                "INSERT INTO producto (id, codigo, nombre, descripcion, categoriaId, precioCentavos, tarifaId, dibujo, activo, vendidosPrevios) " +
                    "VALUES ('p', 'ENC', 'Encebollado', '', 'c', 250, NULL, 'sopa', 0, 9)",
            )
            db.execSQL(
                "INSERT INTO venta (id, numero, creadaEn, formaPago, recibidoCentavos, subtotalCentavos, ivaCentavos, totalCentavos, estadoFactura) " +
                    "VALUES ('v', 1, 5, 'CREDITO', NULL, 250, 0, 250, 'SIN_FACTURA')",
            )
            db.execSQL(
                "INSERT INTO venta_linea (ventaId, orden, productoId, codigo, nombre, precioCentavos, cantidad, puntosBaseIva, codigoSriIva, nota) " +
                    "VALUES ('v', 0, 'p', 'ENC', 'Encebollado', 250, 1, 0, '0', '')",
            )
    }

    @Test fun conservaProductosYVentas() = runBlocking {
        crearVersion1()
        val db = BaseDatos.crear(contexto)
        val repo = Repositorio(db)

        val antes = repo.menu.first()
        assertEquals(ModoIva.SIN_IVA, antes.modoIva)
        val producto = antes.productos.single()
        assertEquals(listOf("ENC", 250L, 9, false), producto.producto.run { listOf(codigo, precioCentavos, vendidosPrevios, activo) })
        val venta = repo.ventas(0, 0, 30).first().ventas.single()
        assertEquals(0L, venta.venta.ivaCentavos)
        assertEquals("Encebollado", venta.lineas.single().nombre)

        suspend fun tarifa() = repo.menu.first().productos.single().tarifa.puntosBase
        assertEquals(0, tarifa())
        repo.elegirIva(ModoIva.CON_IVA)
        assertEquals(1500, tarifa())
        repo.elegirIva(ModoIva.POR_PRODUCTO)
        assertEquals(0, tarifa())
        repo.guardar(producto.producto.copy(conIva = true))
        assertEquals(1500, tarifa())
        db.close()
    }
}
