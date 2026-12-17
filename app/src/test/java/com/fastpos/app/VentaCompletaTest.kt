package com.fastpos.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasAnyChild
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Recorre el día de un cajero en la app y la base reales, sobre Android 11 simulado. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30])
abstract class RecorridoDeVenta {
    @get:Rule val app = createAndroidComposeRule<MainActivity>()

    private fun esperar(texto: String) = app.waitUntilAtLeastOneExists(hasText(texto, substring = true) or hasContentDescription(texto, substring = true), 15_000)
    private fun tocar(texto: String) = app.onNodeWithText(texto).performClick()
    private fun buscar(texto: String) = app.onNode(hasSetTextAction() and hasContentDescription("Buscar producto")).performTextReplacement(texto)
    /** Las listas solo crean lo que se ve: en pantallas chicas hay que deslizar hasta el elemento. */
    private fun deslizarHasta(contenido: SemanticsMatcher, elemento: SemanticsMatcher) = app.waitUntil(15_000) {
        runCatching { app.onNode(hasScrollToNodeAction() and hasAnyChild(contenido)).performScrollToNode(elemento) }.isSuccess
    }
    private val filtroDeVentas = hasText("Todas") or hasContentDescription("Sin factura", substring = true) or hasContentDescription("Anuladas", substring = true)
    private fun verFiltro(texto: String) = deslizarHasta(filtroDeVentas, hasContentDescription(texto))
    private fun hayBarraDeVenta() = app.onAllNodesWithContentDescription("Ver la venta", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun cargaElMenuVendeCobraYAnula() {
        esperar("Todavía no hay productos")
        tocar("Ajustes")
        app.onNodeWithText("Con IVA").performClick()
        app.waitForIdle()
        tocar("Vender")

        // Menú: de la planilla a SQLite.
        esperar("Todavía no hay productos")
        tocar("Ir a Productos")
        esperar("Carga tu menú")
        tocar("Cargar menú de ejemplo")
        esperar("A la venta (37)")

        // Venta con dos unidades y nota.
        tocar("Vender")
        esperar("Más vendidos")
        buscar("banana batido")
        val batido = hasContentDescription("Batido de banana, \$1,80", substring = true)
        app.waitUntilAtLeastOneExists(batido, 5_000)
        app.onNode(batido).performClick()
        app.onNode(batido).performClick()
        app.waitForIdle()
        if (hayBarraDeVenta()) app.onNodeWithText("2 productos").performClick()
        esperar("Venta actual")
        app.onNodeWithText("2 unidades").assertIsDisplayed()
        tocar("Agregar nota")
        esperar("Nota para cocina")
        tocar("Para llevar")
        tocar("Guardar nota")
        esperar("Para llevar")

        // Cobro en efectivo: 3,60 de 5,00.
        app.onNodeWithText("Cobrar").performClick()
        esperar("Exacto")
        app.onNodeWithText("Tarjeta", substring = true).assertDoesNotExist()
        tocar("Transferencia")
        esperar("Revisa que llegaron")
        tocar("Efectivo")
        esperar("Exacto")
        app.onNodeWithContentDescription("Tecla 2").performScrollTo().performClick()
        app.onNodeWithContentDescription("Tecla 00").performScrollTo().performClick()
        esperar("Faltan")
        esperar("$1,60")
        app.onNodeWithText("Confirmar cobro").assertIsNotEnabled()
        app.onNodeWithText("$5").performScrollTo().performClick()
        esperar("$1,40")
        tocar("Confirmar cobro")
        esperar("Venta registrada")
        esperar("Entrega de cambio")
        esperar("$0,47") // IVA 15 % incluido en 3,60
        // Sin impresora la venta queda guardada y la comanda se puede reintentar.
        esperar("No se imprimió la comanda")
        tocar("Reintentar comanda")
        esperar("No se imprimió la comanda")
        tocar("Empezar otra venta")

        // Historial: no se puede anular sin motivo; al anular deja de sumar.
        tocar("Ventas")
        verFiltro("Sin factura (1)")
        val venta = hasText("N.º 0001") and hasClickAction()
        deslizarHasta(venta or hasSetTextAction() or hasText("Vendido", substring = true), venta)
        app.onNode(venta).performClick()
        esperar("Detalle de la venta")
        app.onNodeWithText("Anular venta").performClick()
        esperar("Esto no se puede deshacer")
        app.onNodeWithText("Sí, anular").assertIsNotEnabled()
        app.onNode(hasSetTextAction() and hasContentDescription("¿Por qué la anulas?")).performTextInput("Prueba")
        tocar("Sí, anular")
        esperar("0 ventas")
        verFiltro("Anuladas (1)")

        // Con el IVA por producto, se activa en el formulario.
        tocar("Ajustes")
        app.onNodeWithText("Por producto").performClick()
        esperar("Lo llevan 0 de 37")

        // Producto nuevo con su categoría: aparece al vender.
        tocar("Productos")
        esperar("A la venta (37)")
        app.onNode(hasText("Nuevo") or hasText("Nuevo producto")).performClick()
        app.waitUntilAtLeastOneExists(hasSetTextAction() and hasContentDescription("Precio al cliente"), 5_000)
        app.onNode(hasSetTextAction() and hasContentDescription("Nombre")).performTextInput("Plato de prueba")
        app.onNode(hasSetTextAction() and hasContentDescription("Precio al cliente")).performTextInput("4,50")
        app.onNodeWithText("Elegir categoría").performScrollTo().performClick()
        val nombreCategoria = hasSetTextAction() and hasContentDescription("Buscar o crear categoría")
        app.waitUntilAtLeastOneExists(nombreCategoria, 5_000)
        app.onNode(nombreCategoria).performScrollTo().performTextInput("Pruebas")
        tocar("Crear «Pruebas»")
        app.waitUntilDoesNotExist(nombreCategoria, 5_000)
        app.onNodeWithText("Agregar IVA").performScrollTo().performClick()
        app.onNodeWithText("Cambiar dibujo").performScrollTo().performClick()
        esperar("Elige un dibujo")
        app.onNode(hasText("Mariscos") and hasClickAction()).performClick()
        app.waitUntilDoesNotExist(hasText("Tazón"), 5_000)
        app.onNode(hasSetTextAction() and hasContentDescription("Buscar dibujo")).performTextInput("langos")
        app.waitUntilDoesNotExist(hasText("Cangrejo"), 5_000)
        app.onNodeWithText("Langosta").performScrollTo().performClick()
        app.waitUntilDoesNotExist(hasText("Elige un dibujo"), 5_000)
        app.onNodeWithText("Guardar producto").performClick()
        esperar("A la venta (38)")

        // Categorías: renombrar no mueve sus productos, y no se repiten nombres.
        app.onNodeWithContentDescription("Categorías (", substring = true).performClick()
        app.onNodeWithText("Envases").performClick()
        esperar("Editar categoría")
        val nombre = hasSetTextAction() and hasContentDescription("Nombre")
        app.onNode(nombre).performTextReplacement("bebidas")
        esperar("Ya existe una categoría con este nombre")
        app.onNode(nombre).performTextReplacement("Empaques")
        tocar("Guardar categoría")
        app.waitUntilDoesNotExist(hasText("Editar categoría"), 5_000)
        esperar("Empaques")
        app.onNode(hasText("Nueva") or hasText("Nueva categoría")).performClick()
        esperar("Guardar categoría")
        app.onNode(nombre).performTextInput("Postres")
        tocar("Guardar categoría")
        esperar("«Postres» guardada")
        app.onNodeWithContentDescription("A la venta (38)").performClick()

        // Varios cambios seguidos: un solo aviso, y se deshacen juntos.
        listOf("Envase para llevar", "Encebollado normal").forEach { n ->
            app.waitUntilAtLeastOneExists(hasContentDescription("Desactivar $n"), 5_000)
            app.onNodeWithContentDescription("Desactivar $n").performClick()
            app.waitUntilDoesNotExist(hasContentDescription("Desactivar $n"), 5_000)
        }
        esperar("2 productos ya no aparecen al vender")
        tocar("Deshacer")
        esperar("A la venta (38)")

        // Desactivado: ya no se puede vender.
        buscar("Plato de prueba")
        val desactivar = hasContentDescription("Desactivar Plato de prueba")
        app.waitUntilAtLeastOneExists(desactivar, 5_000)
        app.onNode(desactivar).performClick()
        esperar("Desactivados (4)")
        tocar("Deshacer")
        esperar("Desactivados (3)")
        app.waitUntilAtLeastOneExists(desactivar, 5_000)
        app.onNode(desactivar).performClick()
        esperar("A la venta (37)")
        tocar("Vender")
        esperar("Más vendidos")
        buscar("Plato de prueba")
        esperar("No encontramos")

        // Sin IVA, la misma venta ya no lo desglosa.
        tocar("Ajustes")
        esperar("Lo llevan 0 de 37")
        app.onNodeWithText("Sin IVA").performClick()
        app.waitForIdle()
        tocar("Vender")
        esperar("Más vendidos")
        buscar("batido banana")
        app.waitUntilAtLeastOneExists(batido, 5_000)
        app.onNode(batido).performClick()
        app.waitForIdle()
        if (hayBarraDeVenta()) app.onNodeWithText("1 producto").performClick()
        esperar("Venta actual")
        tocar("Cobrar")
        tocar("Confirmar cobro")
        esperar("Venta registrada")
        app.onNodeWithText("Subtotal sin IVA").assertDoesNotExist()
    }
}

// Cada una corre en su propio proceso (forkEvery), con su base vacía.
@Config(qualifiers = "w1280dp-h800dp-land-mdpi")
class VentaEnTabletaTest : RecorridoDeVenta()

@Config(qualifiers = "w360dp-h720dp-port-xhdpi")
class VentaEnEquipoDeManoTest : RecorridoDeVenta()
