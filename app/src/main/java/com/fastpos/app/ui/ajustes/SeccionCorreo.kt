package com.fastpos.app.ui.ajustes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fastpos.app.correo.CuentaCorreo
import com.fastpos.app.correo.servidorDe
import com.fastpos.app.factura.correoBienEscrito
import com.fastpos.app.ui.EstadoCuenta
import com.fastpos.app.ui.PosViewModel
import com.fastpos.app.ui.componentes.Boton
import com.fastpos.app.ui.componentes.BotonIcono
import com.fastpos.app.ui.componentes.Campo
import com.fastpos.app.ui.componentes.Dialogo
import com.fastpos.app.ui.componentes.Iconos
import com.fastpos.app.ui.componentes.TipoBoton
import com.fastpos.app.ui.falloVisible
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Tema

private const val GMAIL = "smtp.gmail.com"

/** Microsoft ya no deja entrar con contraseña desde otras apps. */
private val SIN_ACCESO = Regex("""@(outlook|hotmail|live|msn)\.""", RegexOption.IGNORE_CASE)

@Composable
internal fun SeccionCorreo(vm: PosViewModel) {
    val c = Tema.colores
    val cuenta by vm.cuentaCorreo.collectAsStateWithLifecycle()
    var editando by remember { mutableStateOf(false) }
    var quitando by remember { mutableStateOf(false) }
    LaunchedEffect(vm) { vm.revisarCuentaCorreo() }

    Seccion(Iconos.correo, "Correo del negocio", "Desde aquí se envían las facturas a tus clientes") {
        when (val e = cuenta) {
            null -> Text("Revisando…", color = c.texto)
            EstadoCuenta.SinCuenta -> {
                Text("El SRI exige enviar cada factura al cliente. Sin un correo, los envíos quedan pendientes.", style = Letra.ayuda, color = c.texto)
                Boton("Configurar correo", { editando = true }, Modifier.fillMaxWidth(), icono = Iconos.correo)
            }
            is EstadoCuenta.Lista -> {
                Text(e.correo, style = Letra.fuerte)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Boton("Cambiar", { editando = true }, Modifier.weight(1f), TipoBoton.SECUNDARIO)
                    Boton("Quitar", { quitando = true }, Modifier.weight(1f), TipoBoton.PELIGRO)
                }
            }
        }
    }
    if (editando) DialogoCorreo(vm) { editando = false }
    if (quitando) DialogoQuitarCorreo(vm) { quitando = false }
}

@Composable
private fun DialogoCorreo(vm: PosViewModel, alCerrar: () -> Unit) {
    val guardando by vm.ocupado.collectAsStateWithLifecycle()
    // No se guardan si Android cierra la app: la contraseña no debe quedar escrita en ningún lado.
    var correo by remember { mutableStateOf("") }
    var contrasena by remember { mutableStateOf("") }
    var otroServidor by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val bloqueado = SIN_ACCESO.containsMatchIn(correo)
    val valido = correoBienEscrito(correo) && !bloqueado
    val conocido = servidorDe(correo)
    val servidor = conocido ?: otroServidor
    Dialogo(
        "Correo del negocio", { if (!guardando) alCerrar() },
        pie = {
            Boton(if (guardando) "Comprobando…" else "Comprobar y guardar", {
                // Google muestra la contraseña de aplicación en grupos de cuatro letras, pero los espacios no son parte de ella.
                val clave = if (servidor == GMAIL) contrasena.filterNot(Char::isWhitespace) else contrasena
                vm.guardarCuentaCorreo(CuentaCorreo(correo, clave, servidor), alCerrar)
            }, Modifier.fillMaxWidth(), habilitado = valido && contrasena.isNotEmpty() && servidor.isNotEmpty() && !guardando, grande = true)
        },
        fallo = vm.falloVisible(),
    ) {
        Campo(
            "Correo", correo, { correo = it.filterNot(Char::isWhitespace).take(100); vm.olvidarFallo() }, ejemplo = "minegocio@gmail.com",
            teclado = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Email),
            error = "Outlook y Hotmail no permiten enviar desde otras apps. Usa un Gmail.".takeIf { bloqueado },
        )
        Campo(
            "Contraseña de aplicación", contrasena, { contrasena = it; vm.olvidarFallo() },
            ayuda = "No es la contraseña normal del correo. En Gmail son 16 letras y se crea en myaccount.google.com/apppasswords, con la verificación en dos pasos activada.",
            teclado = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
            oculto = !visible,
            final = {
                BotonIcono(
                    if (visible) Iconos.ocultar else Iconos.ver, if (visible) "Ocultar la contraseña" else "Mostrar la contraseña",
                    { visible = !visible }, color = Tema.colores.texto, tamano = 44.dp,
                )
            },
        )
        if (valido && conocido == null) {
            Campo(
                "Servidor de salida (SMTP)", otroServidor, { otroServidor = it.filterNot(Char::isWhitespace).take(100); vm.olvidarFallo() }, ejemplo = "mail.minegocio.com",
                ayuda = "Te lo da quien administra ese correo. Debe aceptar el puerto 465.",
                teclado = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri),
            )
        }
        Text("Se guarda cifrada en este equipo. Al comprobarla no se envía ningún correo.", style = Letra.ayuda, color = Tema.colores.texto)
    }
}

@Composable
private fun DialogoQuitarCorreo(vm: PosViewModel, alCerrar: () -> Unit) {
    val quitando by vm.ocupado.collectAsStateWithLifecycle()
    Dialogo(
        "¿Quitar el correo?", { if (!quitando) alCerrar() },
        pie = { Boton("Quitar correo", { vm.quitarCuentaCorreo(alCerrar) }, Modifier.fillMaxWidth(), TipoBoton.PELIGRO, habilitado = !quitando) },
        ancho = 460.dp,
        fallo = vm.falloVisible(),
    ) {
        Text("Las facturas dejarán de enviarse por correo hasta que configures otro.", color = Tema.colores.texto)
    }
}
