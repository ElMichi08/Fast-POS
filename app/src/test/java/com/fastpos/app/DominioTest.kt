package com.fastpos.app

import com.fastpos.app.datos.Categoria
import com.fastpos.app.datos.Producto
import com.fastpos.app.datos.ProductoMenu
import com.fastpos.app.datos.TarifaIva
import com.fastpos.app.dominio.Carrito
import com.fastpos.app.dominio.Desglose
import com.fastpos.app.dominio.ImporteGravado
import com.fastpos.app.dominio.aCentavos
import com.fastpos.app.dominio.comoDinero
import com.fastpos.app.dominio.comoPorcentaje
import com.fastpos.app.dominio.desglosarIvaIncluido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DominioTest {
    private val tarifa = TarifaIva("t", 1500, "4")
    private val categoria = Categoria("c", "Platos", 1)
    private fun item(id: String, precio: Long) =
        ProductoMenu(Producto(id, id, id, "", "c", precio, "plato"), categoria, tarifa)

    @Test fun `ejemplo de los requisitos - cinco dolares con IVA incluido`() {
        assertEquals(Desglose(435, 65), desglosarIvaIncluido(listOf(ImporteGravado(500, 1500))))
    }

    @Test fun `base mas IVA siempre suma lo cobrado`() {
        for (total in 1L..3000L) for (pb in listOf(0, 500, 1500))
            assertEquals(total, desglosarIvaIncluido(listOf(ImporteGravado(total, pb))).total)
    }

    @Test fun `tarifas distintas se desglosan por separado`() {
        assertEquals(Desglose(535, 65), desglosarIvaIncluido(listOf(ImporteGravado(500, 1500), ImporteGravado(100, 0))))
    }

    @Test fun `importes escritos con coma o punto`() {
        assertEquals(350L, "3,50".aCentavos())
        assertEquals(350L, "3.5".aCentavos())
        assertEquals(300L, "3,".aCentavos())
        assertEquals(50L, ",5".aCentavos())
        listOf("", "abc", "-1", "1,234", "1.2.3", ".").forEach { assertNull(it, it.aCentavos()) }
    }

    @Test fun `formato de dinero y porcentaje`() {
        assertEquals("$0,05", 5L.comoDinero())
        assertEquals("$1.234,50", 123450L.comoDinero())
        assertEquals("15 %", 1500.comoPorcentaje())
        assertEquals("12,5 %", 1250.comoPorcentaje())
    }

    @Test fun `agregar dos veces suma en la misma linea`() {
        val c = Carrito().agregar(item("a", 250)).agregar(item("a", 250)).agregar(item("b", 100))
        assertEquals(2, c.lineas.size)
        assertEquals(600L, c.total)
        assertEquals(2, c.porProducto()["a"])
    }

    @Test fun `una linea con nota no se mezcla con la siguiente`() {
        val c = Carrito().agregar(item("a", 250)).let { it.ponerNota(it.lineas[0].id, " sin cebolla ") }.agregar(item("a", 250))
        assertEquals(listOf("sin cebolla", ""), c.lineas.map { it.nota })
        assertEquals(2, c.lineas.map { it.id }.distinct().size)
    }

    @Test fun `el carrito toma el precio vigente y conserva lo que ya no esta a la venta`() {
        val c = Carrito().agregar(item("a", 300)).agregar(item("b", 100)).actualizar(listOf(item("a", 350))).agregar(item("a", 350))
        assertEquals(listOf(2, 1), c.lineas.map { it.cantidad })
        assertEquals(800L, c.total)
    }

    @Test fun `la cantidad escrita reemplaza a la anterior y no pasa del maximo`() {
        val c = Carrito().agregar(item("a", 250)).agregar(item("b", 100))
        assertEquals(listOf(20, 1), c.ponerCantidad(c.lineas[0].id, 20).lineas.map { it.cantidad })
        assertEquals(999, c.ponerCantidad(c.lineas[0].id, 5000).lineas[0].cantidad)
    }

    @Test fun `restar la ultima unidad quita la linea`() {
        val c = Carrito().agregar(item("a", 250))
        assertTrue(c.cambiarCantidad(c.lineas[0].id, -1).vacio)
    }
}
