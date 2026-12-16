package com.fastpos.app

import com.fastpos.app.datos.Categoria
import com.fastpos.app.datos.Menu
import com.fastpos.app.datos.ModoIva
import com.fastpos.app.datos.Producto
import com.fastpos.app.datos.ProductoMenu
import com.fastpos.app.datos.TarifaIva
import com.fastpos.app.dominio.MontoTecleado
import com.fastpos.app.dominio.sugerirBilletes
import com.fastpos.app.ui.Catalogo
import com.fastpos.app.ui.Filtro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CatalogoTest {
    private val iva = TarifaIva("t", 0, "0")
    private val bebidas = Categoria("b", "Bebidas", 1)
    private val platos = Categoria("p", "Platos", 2)
    private fun item(id: String, nombre: String, cat: Categoria, vendidos: Int = 0, activo: Boolean = true) =
        ProductoMenu(Producto(id, "COD$id", nombre, "", cat.id, 100, "plato", activo, vendidos), cat, iva)

    private val catalogo = Catalogo(
        Menu(
            listOf(item("1", "Café pasado", bebidas, 5), item("2", "Encebollado mixto", platos, 9), item("3", "Agua", bebidas), item("4", "Guata", platos, 0, false)),
            listOf(bebidas, platos), iva, ModoIva.SIN_IVA,
        ),
    )
    private fun ids(filtro: Filtro, busqueda: String = "", activos: Boolean = true, vendidas: Map<String, Int> = emptyMap()) =
        catalogo.filtrar(activos, filtro, busqueda, vendidas).items.map { it.producto.id }

    @Test fun masVendidosOrdenaYDejaFueraLoQueNoSeVende() {
        assertEquals(listOf("2", "1"), ids(Filtro.MasVendidos))
        assertEquals(listOf("3", "2", "1"), ids(Filtro.MasVendidos, vendidas = mapOf("3" to 20)))
    }

    @Test fun buscarIgnoraTildesOrdenDePalabrasYCategoria() {
        assertEquals(listOf("1"), ids(Filtro.DeCategoria("p"), "cafe"))
        assertEquals(listOf("2"), ids(Filtro.Todos, "MIXTO enceb"))
        assertEquals(listOf("3"), ids(Filtro.Todos, "cod3"))
        assertNull(catalogo.filtrar(true, Filtro.Todos, "cafe", emptyMap()).filtro)
    }

    @Test fun filtroSinProductosVuelveATodos() {
        val r = catalogo.filtrar(false, Filtro.MasVendidos, "", emptyMap())
        assertEquals(Filtro.Todos, r.filtro)
        assertEquals(listOf("4"), r.items.map { it.producto.id })
        assertEquals(listOf(platos), r.categorias)
    }

    @Test fun tecladoEscribeDesdeLosCentavos() {
        var m = MontoTecleado(1350)
        listOf("2", "0", "00").forEach { m = m.digitar(it) }
        assertEquals(2000L, m.centavos)
        assertEquals(200L, m.borrar().centavos)
        assertEquals(0L, MontoTecleado(1350).borrar().centavos)
        assertEquals(9_999_999L, MontoTecleado(9_999_999, sugerido = false).digitar("9").centavos)
    }

    @Test fun billetesCubrenElTotal() {
        assertEquals(listOf(1400L, 1500L, 2000L), sugerirBilletes(1350))
        assertEquals(listOf(1000L, 2000L, 5000L), sugerirBilletes(500))
    }
}
