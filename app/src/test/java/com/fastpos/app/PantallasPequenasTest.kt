package com.fastpos.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** En cualquier equipo, quien cobra ve el teclado completo y el botón de confirmar sin deslizar. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class CobroALaVista {
    @get:Rule val app = createAndroidComposeRule<MainActivity>()

    private fun esperar(texto: String) = app.waitUntilAtLeastOneExists(hasText(texto, true) or hasContentDescription(texto, true), 15_000)
    private fun SemanticsNodeInteraction.tocar() = performSemanticsAction(SemanticsActions.OnClick)

    private fun seVeCompleto(nombre: String, nodo: SemanticsNodeInteraction) {
        val visible = nodo.getBoundsInRoot()
        val real = nodo.getUnclippedBoundsInRoot()
        val oculto = (real.bottom - real.top) - (visible.bottom - visible.top)
        assertTrue("«$nombre» tiene $oculto fuera de la vista", oculto < 1.dp)
    }

    @Test fun `el cobro cabe sin deslizar`() {
        esperar("Todavía no hay productos")
        app.onNodeWithText("Ir a Productos").tocar()
        esperar("Cargar menú de ejemplo")
        app.onNodeWithText("Cargar menú de ejemplo").tocar()
        esperar("A la venta (37)")
        app.onAllNodesWithText("Vender").onFirst().tocar()
        esperar("Encebollado normal, ")
        app.onNodeWithContentDescription("Encebollado normal, ", substring = true).tocar()
        esperar("Ver la venta")
        app.onNodeWithText("1 producto").tocar()
        esperar("Venta actual")
        app.onNodeWithText("Cobrar").tocar()
        esperar("Exacto")
        app.waitForIdle()
        (listOf("00") + (0..9).map { "$it" }).forEach { seVeCompleto(it, app.onNodeWithContentDescription("Tecla $it")) }
        seVeCompleto("Borrar", app.onNodeWithContentDescription("Borrar una cifra"))
        seVeCompleto("¿Con factura?", app.onNodeWithText("¿Con factura?"))
        seVeCompleto("Confirmar cobro", app.onNodeWithText("Confirmar cobro"))
    }
}

@Config(qualifiers = "w320dp-h480dp-port-hdpi")
class CobroEnEquipoMinimoTest : CobroALaVista()

@Config(qualifiers = "w360dp-h592dp-port-hdpi")
class CobroEnEquipoDeManoTest : CobroALaVista()

@Config(qualifiers = "w360dp-h640dp-port-hdpi")
class CobroEnEquipoDeManoAltoTest : CobroALaVista()

@Config(qualifiers = "w640dp-h336dp-land-hdpi")
class CobroEnTelefonoAcostadoTest : CobroALaVista()
