package com.fastpos.app

import com.fastpos.app.datos.PlanillaInvalida
import com.fastpos.app.datos.PlanillaProductos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File

class PlanillaTest {
    @Test fun `la planilla de ejemplo se lee completa`() {
        val archivo = File("src/rapida/assets/menu-ejemplo.xlsx")
        val (filas, invalidas) = PlanillaProductos.leer(archivo.inputStream())
        assertEquals(0, invalidas)
        assertEquals(40, filas.size)
        assertEquals(40, filas.map { it.codigo }.distinct().size)
        val enc = filas.single { it.codigo == "EJ002" }
        assertEquals("Encebollado normal", enc.nombre)
        assertEquals(310L, enc.precioCentavos)
        assertEquals(800, enc.vendidos)
        assertEquals(3, filas.count { !it.activo })
    }

    @Test fun `un archivo que no es Excel se rechaza con un mensaje claro`() {
        assertThrows(PlanillaInvalida::class.java) { PlanillaProductos.leer(ByteArrayInputStream("hola".toByteArray())) }
    }

    @Test fun `los precios escritos como texto se entienden`() {
        mapOf("$2,50" to "2.50", "1.234,50" to "1234.50", "1,234.50" to "1234.50", "1.234" to "1234", "0.125" to "0.125", "USD 3" to "3", "3,5" to "3.5", "1.234.567" to "1234567")
            .forEach { (texto, esperado) -> assertEquals(texto, esperado, PlanillaProductos.sinFormato(texto)) }
        listOf("gratis", "-2", "", "1.2,3.4", "1.2.3", "1.2,34").forEach { assertEquals(it, null, PlanillaProductos.sinFormato(it)) }
    }

    @Test fun `los nombres en mayusculas se vuelven legibles`() {
        assertEquals("Lomo a la BBQ", PlanillaProductos.legible("LOMO A LA BBQ"))
        assertEquals("Coca cola vidrio", PlanillaProductos.legible("Coca cola vidrio"))
    }
}
