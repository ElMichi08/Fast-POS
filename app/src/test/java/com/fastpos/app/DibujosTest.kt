package com.fastpos.app

import com.fastpos.app.datos.PlanillaProductos
import com.fastpos.app.datos.dibujoSugerido
import com.fastpos.app.ui.componentes.dibujo
import com.fastpos.app.ui.componentes.gruposDeDibujos
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class DibujosTest {
    @Test fun sugierePorNombreYLuegoPorCategoria() {
        mapOf(
            ("Desayunos" to "Guata con pollo + jugo") to "pollo",
            ("Desayunos" to "Seco de carne") to "carne",
            ("Especiales de camaron" to "Camaron al ajillo") to "camaron",
            ("Bebidas" to "Jugo de naranja") to "naranja",
            ("Bebidas" to "Jugo de naranjilla") to "jugo",
            ("Bebidas" to "Café") to "cafe",
            ("Encebollados" to "Encebollado mixto") to "sopa",
            ("Pescados" to "Pescado frito con papas") to "pescado",
            ("Bebidas" to "Imperial") to "bebida",
            ("Ferretería" to "Martillo") to "plato",
        ).forEach { (p, esperado) -> assertEquals(p.second, esperado, dibujoSugerido(p.first, p.second)) }
    }

    @Test fun todaSugerenciaExisteEnLaApp() {
        val archivo = File("src/rapida/assets/menu-ejemplo.xlsx")
        val claves = gruposDeDibujos.flatMap { it.second }.map { it.clave }
        assertEquals(claves.size, claves.toSet().size)
        val porDibujo = PlanillaProductos.leer(archivo.inputStream()).filas.groupBy { dibujoSugerido(it.categoria, it.nombre) }
        assertEquals(emptySet<String>(), porDibujo.keys - claves.toSet())
        assertEquals("generico", dibujo("no existe").clave)
    }
}
