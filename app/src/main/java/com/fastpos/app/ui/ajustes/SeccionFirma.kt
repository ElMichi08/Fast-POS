package com.fastpos.app.ui.ajustes

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fastpos.app.firma.DatosFirma
import com.fastpos.app.ui.EstadoFirma
import com.fastpos.app.ui.PosViewModel
import com.fastpos.app.ui.componentes.Boton
import com.fastpos.app.ui.componentes.BotonIcono
import com.fastpos.app.ui.componentes.Campo
import com.fastpos.app.ui.componentes.Dato
import com.fastpos.app.ui.componentes.Dialogo
import com.fastpos.app.ui.componentes.Iconos
import com.fastpos.app.ui.componentes.TipoBoton
import com.fastpos.app.ui.componentes.comoFecha
import com.fastpos.app.ui.falloVisible
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Tema
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** Con cuántos días de anticipación se avisa que la firma está por vencer. */
private const val AVISAR_ANTES = 30L
private val formatoVence = DateTimeFormatter.ofPattern("dd/MM/yyyy")

@Composable
internal fun SeccionFirma(vm: PosViewModel) {
    val c = Tema.colores
    val firma by vm.firma.collectAsStateWithLifecycle()
    // No se guardan si Android cierra la app: la contraseña no debe quedar escrita en ningún lado.
    var elegido by remember { mutableStateOf<Uri?>(null) }
    var quitando by remember { mutableStateOf(false) }
    // Sin filtrar por tipo: según de dónde venga, Android no siempre reconoce un .p12.
    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> elegido = uri }
    val buscar = { elegir.launch(arrayOf("*/*")) }
    LaunchedEffect(vm) { vm.revisarFirma() }

    Seccion(Iconos.firma, "Firma electrónica", "Se usará para firmar tus facturas") {
        when (val f = firma) {
            null -> Text("Revisando…", color = c.texto)
            EstadoFirma.SinFirma -> {
                Text("Elige tu archivo .p12. Se guardará una copia protegida dentro de la app.", style = Letra.ayuda, color = c.texto)
                Boton("Cargar firma", buscar, Modifier.fillMaxWidth(), icono = Iconos.importar)
            }
            EstadoFirma.Ilegible -> {
                Text("Este equipo ya no puede abrir la firma guardada. Cárgala otra vez.", style = Letra.ayuda, color = c.error)
                Boton("Cargar firma", buscar, Modifier.fillMaxWidth(), icono = Iconos.importar)
            }
            is EstadoFirma.Lista -> {
                FirmaGuardada(f.datos)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Boton("Cambiar", buscar, Modifier.weight(1f), TipoBoton.SECUNDARIO)
                    Boton("Quitar", { quitando = true }, Modifier.weight(1f), TipoBoton.PELIGRO)
                }
            }
        }
    }

    elegido?.let { uri -> DialogoContrasena(vm, uri) { elegido = null } }
    if (quitando) DialogoQuitar(vm) { quitando = false }
}

@Composable
private fun FirmaGuardada(datos: DatosFirma) {
    val c = Tema.colores
    val vence = datos.venceEn.comoFecha()
    val dias = ChronoUnit.DAYS.between(LocalDate.now(), vence)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(datos.titular, style = Letra.fuerte)
        if (datos.identificacion != null) Dato("Cédula o RUC", datos.identificacion)
        HorizontalDivider(color = c.borde)
        Dato("Vence", vence.format(formatoVence))
        HorizontalDivider(color = c.borde)
        Text("Emitida por ${datos.entidad}", style = Letra.ayuda, color = c.texto)
        when {
            System.currentTimeMillis() > datos.venceEn -> Text("Esta firma ya venció. Carga una nueva para facturar.", style = Letra.ayuda, color = c.error)
            dias <= AVISAR_ANTES -> Text("Vence pronto. Renuévala para no dejar de facturar.", style = Letra.ayuda, color = c.error)
        }
    }
}

@Composable
private fun DialogoContrasena(vm: PosViewModel, uri: Uri, alCerrar: () -> Unit) {
    val contexto = LocalContext.current
    val guardando by vm.ocupado.collectAsStateWithLifecycle()
    var contrasena by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val nombre = remember(uri) {
        runCatching {
            contexto.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull()
    }
    Dialogo(
        "Cargar firma", { if (!guardando) alCerrar() },
        pie = {
            Boton(
                if (guardando) "Guardando…" else "Guardar firma",
                { vm.cargarFirma(uri, contrasena, alCerrar) },
                Modifier.fillMaxWidth(), habilitado = contrasena.isNotEmpty() && !guardando, grande = true,
            )
        },
        fallo = vm.falloVisible(),
    ) {
        if (nombre != null) Text(nombre, style = Letra.ayuda, color = Tema.colores.texto)
        Campo(
            "Contraseña de la firma", contrasena, { contrasena = it; vm.olvidarFallo() },
            ayuda = "La que elegiste al sacar la firma. Se guarda cifrada y no sale de este equipo.",
            teclado = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
            oculto = !visible,
            final = {
                BotonIcono(
                    if (visible) Iconos.ocultar else Iconos.ver, if (visible) "Ocultar la contraseña" else "Mostrar la contraseña",
                    { visible = !visible }, color = Tema.colores.texto, tamano = 44.dp,
                )
            },
        )
    }
}

@Composable
private fun DialogoQuitar(vm: PosViewModel, alCerrar: () -> Unit) {
    val quitando by vm.ocupado.collectAsStateWithLifecycle()
    Dialogo(
        "¿Quitar la firma?", { if (!quitando) alCerrar() },
        pie = { Boton("Quitar firma", { vm.quitarFirma(alCerrar) }, Modifier.fillMaxWidth(), TipoBoton.PELIGRO, habilitado = !quitando) },
        ancho = 460.dp,
        fallo = vm.falloVisible(),
    ) {
        Text("Se borra la copia de este equipo. Para usarla de nuevo necesitarás el archivo .p12 y su contraseña.", color = Tema.colores.texto)
    }
}
