package com.fastpos.app.ui.ajustes

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fastpos.app.ui.PosViewModel
import com.fastpos.app.ui.componentes.Boton
import com.fastpos.app.ui.componentes.Dato
import com.fastpos.app.ui.componentes.Iconos
import com.fastpos.app.ui.componentes.TipoBoton
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Tema
import java.util.Locale

private const val XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

/** Se usa una vez, para traer los clientes del sistema anterior. Al cobrar no agrega ningún paso. */
@Composable
internal fun SeccionClientes(vm: PosViewModel) {
    val c = Tema.colores
    val cantidad by vm.cantidadClientes.collectAsStateWithLifecycle()
    val importando by vm.importandoClientes.collectAsStateWithLifecycle()
    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::importarClientes) }

    Seccion(Iconos.facturas, "Clientes", "Con su cédula o RUC, la factura se llena sola") {
        Dato("Clientes guardados", "%,d".format(Locale.forLanguageTag("es-EC"), cantidad))
        Text(
            "Cada factura guarda o corrige los datos de su cliente. Al importar, los que ya están no cambian.",
            style = Letra.ayuda, color = c.texto,
        )
        Boton(
            if (importando) "Importando…" else "Importar clientes de Excel",
            { elegir.launch(arrayOf(XLSX)) }, Modifier.fillMaxWidth(), TipoBoton.SECUNDARIO,
            habilitado = !importando, icono = Iconos.importar,
        )
    }
}
