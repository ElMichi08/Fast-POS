package com.fastpos.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fastpos.app.datos.BaseDatos
import com.fastpos.app.datos.FilaProducto
import com.fastpos.app.datos.Repositorio
import com.fastpos.app.datos.dibujoVisible
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [30])
class CategoriasTest {
    @Test fun importarSinCodigosNoPierdeProductos() = runBlocking {
        val db = BaseDatos.crear(ApplicationProvider.getApplicationContext<Context>())
        val repo = Repositorio(db)
        fun fila(codigo: String, nombre: String) = FilaProducto(codigo, nombre, "", "Bebidas", 100, activo = true, vendidos = 0)
        repo.importar(listOf(fila("", "Cola"), fila("P0001", "Agua")))
        val r = repo.importar(listOf(fila("", "Té"), fila("", "COLA"), fila("p0001", "Agua"), fila("X", "Jugo"), fila("x", "Batido")))
        assertEquals(listOf(2, 2, 1), listOf(r.importados, r.omitidos, r.repetidos))
        assertEquals(setOf("Cola", "Agua", "Té", "Jugo"), repo.menu.first().productos.map { it.producto.nombre }.toSet())
        db.close()
    }

    @Test fun renombrarConservaLosProductosYNoDuplicaAlImportar() = runBlocking {
        val db = BaseDatos.crear(ApplicationProvider.getApplicationContext<Context>())
        val repo = Repositorio(db)
        val planilla = listOf(FilaProducto("A1", "Cola", "", "Bebidas", 100, activo = true, vendidos = 0))
        repo.importar(planilla)
        val bebidas = repo.menu.first().categorias.single()
        assertEquals("bebida", bebidas.dibujoVisible())

        repo.actualizar(bebidas.copy(nombre = "Refrescos", dibujo = "jugo"))
        assertEquals(1, repo.importar(planilla).omitidos)
        val menu = repo.menu.first()
        assertEquals(listOf("Refrescos"), menu.categorias.map { it.nombre })
        assertEquals("Refrescos", menu.productos.single().categoria.nombre)
        assertEquals("jugo", menu.categorias.single().dibujoVisible())

        val postres = repo.crearCategoria("Postres")
        assertTrue(runCatching { repo.crearCategoria(" póstres ") }.isFailure)
        assertTrue(runCatching { repo.actualizar(postres.copy(nombre = "REFRESCOS")) }.isFailure)
        assertEquals(listOf("Refrescos", "Postres"), repo.menu.first().categorias.map { it.nombre })
        db.close()
    }
}
