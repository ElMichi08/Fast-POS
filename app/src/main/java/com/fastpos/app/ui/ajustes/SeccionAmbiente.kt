package com.fastpos.app.ui.ajustes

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
import com.fastpos.app.datos.Emisor
import com.fastpos.app.datos.ResumenPruebas
import com.fastpos.app.dominio.comoDinero
import com.fastpos.app.factura.Ambiente
import com.fastpos.app.firma.ClaveDeAmbiente
import com.fastpos.app.ui.EstadoCuenta
import com.fastpos.app.ui.EstadoFirma
import com.fastpos.app.ui.PosViewModel
import com.fastpos.app.ui.componentes.Boton
import com.fastpos.app.ui.componentes.BotonIcono
import com.fastpos.app.ui.componentes.Campo
import com.fastpos.app.ui.componentes.Dato
import com.fastpos.app.ui.componentes.Dialogo
import com.fastpos.app.ui.componentes.Iconos
import com.fastpos.app.ui.componentes.TipoBoton
import com.fastpos.app.ui.falloVisible
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Tema

/** Si las facturas son de prueba o reales. Cambiarlo pide una contraseña. */
@Composable
internal fun SeccionAmbiente(vm: PosViewModel) {
    val c = Tema.colores
    val emisor by vm.emisor.collectAsStateWithLifecycle()
    val firma by vm.firma.collectAsStateWithLifecycle()
    val cuenta by vm.cuentaCorreo.collectAsStateWithLifecycle()
    val pruebas by vm.pruebas.collectAsStateWithLifecycle()
    var cambiando by remember { mutableStateOf(false) }
    var borrando by remember { mutableStateOf(false) }
    val e = emisor ?: return
    val real = e.ambiente == Ambiente.PRODUCCION

    Seccion(Iconos.facturas, "Ambiente del SRI", "Decide si tus facturas son de prueba o reales") {
        Dato("Ahora", e.ambiente.texto)
        Text(
            if (real) "Cada factura es real y tiene validez tributaria." else "Las facturas de prueba no tienen validez tributaria.",
            style = Letra.ayuda, color = if (real) c.verde else c.texto,
        )
        val falta = listOfNotNull(
            "la firma electrónica".takeIf { firma !is EstadoFirma.Lista },
            "el RUC del proveedor".takeIf { e.rucProveedor.isEmpty() },
            "el correo del negocio".takeIf { cuenta !is EstadoCuenta.Lista },
        )
        val revisando = firma == null || cuenta == null
        if (!real && !revisando && falta.isNotEmpty()) Text("Para pasar a producción falta: ${falta.joinToString(", ")}.", style = Letra.ayuda, color = c.error)
        Boton(
            if (real) "Volver a pruebas" else "Pasar a producción", { cambiando = true }, Modifier.fillMaxWidth(),
            TipoBoton.SECUNDARIO, habilitado = real || !revisando && falta.isEmpty(), icono = Iconos.firma,
        )
        if (pruebas.ventas > 0) Boton("Borrar ventas de prueba (${pruebas.ventas})", { borrando = true }, Modifier.fillMaxWidth(), TipoBoton.SECUNDARIO)
    }
    if (borrando) DialogoBorrarPruebas(vm, pruebas) { borrando = false }
    if (cambiando) DialogoAmbiente(vm, e, if (real) Ambiente.PRUEBAS else Ambiente.PRODUCCION) { cambiando = false }
}

@Composable
private fun DialogoBorrarPruebas(vm: PosViewModel, pruebas: ResumenPruebas, alCerrar: () -> Unit) {
    val borrando by vm.ocupado.collectAsStateWithLifecycle()
    Dialogo(
        "Borrar ventas de prueba", { if (!borrando) alCerrar() },
        pie = {
            Boton(
                if (borrando) "Borrando…" else "Borrar para siempre", { vm.borrarPruebas(alCerrar) },
                Modifier.fillMaxWidth(), TipoBoton.PELIGRO, habilitado = !borrando, grande = true,
            )
        },
        fallo = vm.falloVisible(),
    ) {
        val cuantas = if (pruebas.ventas == 1) "Se borrará 1 venta hecha" else "Se borrarán ${pruebas.ventas} ventas hechas"
        Text("$cuantas en el ambiente de pruebas, por ${pruebas.totalCentavos.comoDinero()} en total, con sus facturas de prueba. No se puede deshacer.")
        Text("Las ventas y facturas de producción no se tocan. Tus productos y ajustes tampoco.", style = Letra.ayuda, color = Tema.colores.texto)
    }
}

@Composable
private fun DialogoAmbiente(vm: PosViewModel, emisor: Emisor, nuevo: Ambiente, alCerrar: () -> Unit) {
    val c = Tema.colores
    val guardando by vm.ocupado.collectAsStateWithLifecycle()
    val aProduccion = nuevo == Ambiente.PRODUCCION
    val primeraVez = remember { !vm.hayClaveDeAmbiente }
    // No se guardan si Android cierra la app: la contraseña no debe quedar escrita en ningún lado.
    var clave by remember { mutableStateOf("") }
    var repetida by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var siguiente by remember { mutableStateOf("") }
    var ultima by remember { mutableStateOf<Long?>(null) }
    var revisado by remember { mutableStateOf(false) }
    if (aProduccion) {
        LaunchedEffect(Unit) {
            ultima = vm.ultimaEnProduccion()
            ultima?.let { siguiente = (it + 1).toString() }
        }
    }
    val numero = siguiente.toLongOrNull()?.takeIf { it > (ultima ?: 0) }
    val claveLista = if (primeraVez) clave.length >= ClaveDeAmbiente.MINIMO && clave == repetida else clave.isNotEmpty()
    val completo = claveLista && (!aProduccion || numero != null)
    val teclado = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password)

    Dialogo(
        if (aProduccion) "Pasar a producción" else "Volver a pruebas", { if (!guardando) alCerrar() },
        pie = {
            Boton(
                if (guardando) "Cambiando…" else if (aProduccion) "Sí, emitir facturas reales" else "Volver a pruebas",
                {
                    revisado = true
                    if (completo) vm.cambiarAmbiente(nuevo, numero.takeIf { aProduccion }, clave, alCerrar)
                },
                Modifier.fillMaxWidth(), if (aProduccion) TipoBoton.PELIGRO else TipoBoton.PRIMARIO, habilitado = !guardando, grande = true,
            )
        },
        fallo = vm.falloVisible() ?: "Revisa los campos marcados en rojo.".takeIf { revisado && !completo },
    ) {
        if (aProduccion) {
            Text("Desde ahora, cada factura será real: tendrá validez tributaria y quedará registrada en el SRI a nombre de ${emisor.razonSocial}.")
            Campo(
                "Próximo número de la serie ${emisor.establecimiento}-${emisor.puntoEmision}", siguiente, { t -> siguiente = t.filter { it in '0'..'9' }.take(9) },
                teclado = KeyboardOptions(keyboardType = KeyboardType.Number),
                ayuda = "Si otro sistema ya factura con esta serie, el que sigue a su última factura. Si la serie es nueva, 1.",
                error = if (!revisado || numero != null) null else ultima?.let { "Ya se emitió hasta la $it. Escribe un número mayor." } ?: "Escribe un número desde 1.",
            )
        } else {
            Text("Las próximas facturas no tendrán validez tributaria. Las reales que ya emitiste no cambian.")
        }
        Campo(
            if (primeraVez) "Crea una contraseña para cambiar el ambiente" else "Contraseña del ambiente", clave, { clave = it.take(60); vm.olvidarFallo() },
            ayuda = if (primeraVez) "Anótala: se pedirá cada vez y no se puede recuperar." else null,
            error = if (!revisado) null else if (primeraVez && clave.length < ClaveDeAmbiente.MINIMO) {
                "Usa al menos ${ClaveDeAmbiente.MINIMO} letras o números."
            } else if (clave.isEmpty()) "Escribe la contraseña." else null,
            teclado = teclado, oculto = !visible,
            final = {
                BotonIcono(
                    if (visible) Iconos.ocultar else Iconos.ver, if (visible) "Ocultar la contraseña" else "Mostrar la contraseña",
                    { visible = !visible }, color = c.texto, tamano = 44.dp,
                )
            },
        )
        if (primeraVez) {
            Campo(
                "Repite la contraseña", repetida, { repetida = it.take(60) }, teclado = teclado, oculto = !visible,
                error = "No coincide con la de arriba.".takeIf { revisado && clave != repetida },
            )
        }
    }
}
