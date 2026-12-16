package com.fastpos.app

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fastpos.app.datos.BaseDatos
import com.fastpos.app.datos.FilaProducto
import com.fastpos.app.datos.FiltroVentas
import com.fastpos.app.datos.FormaPago
import com.fastpos.app.datos.Repositorio
import com.fastpos.app.datos.ResumenVentas
import com.fastpos.app.dominio.Carrito
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [30])
class HistorialTest {
    @Test fun traeUnaParteYSumaTodoElPeriodo() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), BaseDatos::class.java)
            .addCallback(BaseDatos.sembrarTarifas).build()
        var hora = 0L
        val repo = Repositorio(db) { ++hora }
        repo.importar(listOf(FilaProducto(codigo = "A", nombre = "Agua", descripcion = "", categoria = "Bebidas", precioCentavos = 100, activo = true, vendidos = 0)))
        val agua = repo.menu.first().productos.single()
        val ventas = List(35) { repo.registrarVenta(Carrito().agregar(agua), FormaPago.EFECTIVO, 100) }
        repo.anular(ventas.last().venta.id, "Prueba")

        assertEquals((35L downTo 6L).toList(), repo.ventas(0, 0, 30).first().ventas.map { it.venta.numero })
        assertEquals((5L downTo 1L).toList(), repo.ventas(0, 1, 30).first().ventas.map { it.venta.numero })
        assertEquals(35, repo.ventas(0, 1, 30).first().total)
        assertEquals(ResumenVentas(totalCentavos = 3400, ventas = 34, sinFactura = 34, efectivoCentavos = 3400, anuladas = 1), repo.resumenDesde(0).first())
        assertEquals(ResumenVentas(), repo.resumenDesde(Long.MAX_VALUE).first())

        suspend fun numeros(filtro: FiltroVentas, busqueda: String = "") = repo.ventas(0, 0, 60, filtro, busqueda).first().ventas.map { it.venta.numero }
        assertEquals(listOf(35L), numeros(FiltroVentas.ANULADAS))
        assertEquals(34, numeros(FiltroVentas.EFECTIVO).size)
        assertEquals(emptyList<Long>(), numeros(FiltroVentas.TRANSFERENCIA))
        assertEquals(listOf(12L), numeros(FiltroVentas.TODAS, "0012"))
        assertEquals(34, numeros(FiltroVentas.SIN_FACTURA, "água").size)
        assertEquals(emptyList<Long>(), numeros(FiltroVentas.TODAS, "cola"))
        db.close()
    }
}
