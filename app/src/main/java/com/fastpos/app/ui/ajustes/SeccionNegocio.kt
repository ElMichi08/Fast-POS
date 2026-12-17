package com.fastpos.app.ui.ajustes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fastpos.app.datos.Emisor
import com.fastpos.app.datos.Regimen
import com.fastpos.app.factura.Ambiente
import com.fastpos.app.factura.LARGO_CEDULA
import com.fastpos.app.factura.LARGO_RUC
import com.fastpos.app.factura.rucValido
import com.fastpos.app.ui.EstadoFirma
import com.fastpos.app.ui.PosViewModel
import com.fastpos.app.ui.componentes.Boton
import com.fastpos.app.ui.componentes.Campo
import com.fastpos.app.ui.componentes.Dato
import com.fastpos.app.ui.componentes.Dialogo
import com.fastpos.app.ui.componentes.Ficha
import com.fastpos.app.ui.componentes.FilaInterruptor
import com.fastpos.app.ui.componentes.Iconos
import com.fastpos.app.ui.componentes.TipoBoton
import com.fastpos.app.ui.falloVisible
import com.fastpos.app.ui.tema.Letra
import com.fastpos.app.ui.tema.Tema

private val MAYUSCULAS = KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
private val NUMEROS = KeyboardOptions(keyboardType = KeyboardType.Number)

@Composable
internal fun SeccionNegocio(vm: PosViewModel) {
    val c = Tema.colores
    val emisor by vm.emisor.collectAsStateWithLifecycle()
    val firma by vm.firma.collectAsStateWithLifecycle()
    var editando by rememberSaveable { mutableStateOf(false) }

    Seccion(Iconos.ventas, "Datos del negocio", "Salen en tus facturas y recibos") {
        val e = emisor
        if (e == null) {
            Text("Cópialos del certificado de RUC. Sin ellos puedes vender, pero no facturar.", style = Letra.ayuda, color = c.texto)
            Boton("Completar datos", { editando = true }, Modifier.fillMaxWidth(), icono = Iconos.editar)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(e.nombreVisible, style = Letra.fuerte)
                Dato("RUC", e.ruc)
                HorizontalDivider(color = c.borde)
                Dato("Local y caja", "${e.establecimiento}-${e.puntoEmision}")
                HorizontalDivider(color = c.borde)
                Dato("RUC del proveedor", e.rucProveedor.ifEmpty { "Falta" })
            }
            val dueno = (firma as? EstadoFirma.Lista)?.datos?.identificacion
            if (dueno != null && dueno.take(LARGO_CEDULA) != e.ruc.take(LARGO_CEDULA)) {
                Text("La firma cargada es de otra persona. Revisa que el RUC esté bien.", style = Letra.ayuda, color = c.error)
            }
            Boton("Editar datos", { editando = true }, Modifier.fillMaxWidth(), TipoBoton.SECUNDARIO)
        }
    }
    if (editando) DialogoNegocio(vm, emisor) { editando = false }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogoNegocio(vm: PosViewModel, previo: Emisor?, alCerrar: () -> Unit) {
    val guardando by vm.ocupado.collectAsStateWithLifecycle()
    var ruc by rememberSaveable { mutableStateOf(previo?.ruc.orEmpty()) }
    var razonSocial by rememberSaveable { mutableStateOf(previo?.razonSocial.orEmpty()) }
    var nombreComercial by rememberSaveable { mutableStateOf(previo?.nombreComercial.orEmpty()) }
    var direccion by rememberSaveable { mutableStateOf(previo?.direccion.orEmpty()) }
    var establecimiento by rememberSaveable { mutableStateOf(previo?.establecimiento.orEmpty()) }
    var puntoEmision by rememberSaveable { mutableStateOf(previo?.puntoEmision.orEmpty()) }
    var direccionLocal by rememberSaveable { mutableStateOf(previo?.direccionLocal.orEmpty()) }
    var artesano by rememberSaveable { mutableStateOf(previo?.calificacionArtesanal.orEmpty()) }
    var siguiente by rememberSaveable { mutableStateOf((previo?.siguienteFactura ?: 1L).toString()) }
    var regimen by rememberSaveable { mutableStateOf(previo?.regimen ?: Regimen.GENERAL) }
    var contabilidad by rememberSaveable { mutableStateOf(previo?.obligadoContabilidad ?: false) }
    var rucProveedor by rememberSaveable { mutableStateOf(previo?.rucProveedor.orEmpty()) }
    // Los errores aparecen al intentar guardar, no mientras se escribe.
    var revisado by rememberSaveable { mutableStateOf(false) }

    fun String.numeros(maximo: Int) = filter { it in '0'..'9' }.take(maximo)
    fun String.esSerie() = length == 3 && this != "000"
    val numero = siguiente.toLongOrNull()?.takeIf { it > 0 }
    val proveedorValido = rucProveedor.isEmpty() || rucValido(rucProveedor)
    val completo = rucValido(ruc) && razonSocial.isNotBlank() && direccion.isNotBlank() &&
        establecimiento.esSerie() && puntoEmision.esSerie() && numero != null && proveedorValido

    Dialogo(
        "Datos del negocio", { if (!guardando) alCerrar() },
        pie = {
            Boton(if (guardando) "Guardando…" else "Guardar", {
                revisado = true
                if (completo && numero != null) {
                    vm.guardarEmisor(
                        Emisor(
                            ruc = ruc, razonSocial = razonSocial.trim(), nombreComercial = nombreComercial.trim(), direccion = direccion.trim(),
                            establecimiento = establecimiento, puntoEmision = puntoEmision, siguienteFactura = numero,
                            regimen = regimen, obligadoContabilidad = contabilidad, rucProveedor = rucProveedor,
                            ambiente = previo?.ambiente ?: Ambiente.PRUEBAS,
                            direccionLocal = direccionLocal.trim(), calificacionArtesanal = artesano.trim(),
                        ),
                        alCerrar,
                    )
                }
            }, Modifier.fillMaxWidth(), habilitado = !guardando, grande = true)
        },
        fallo = vm.falloVisible() ?: "Revisa los campos marcados en rojo.".takeIf { revisado && !completo },
    ) {
        Campo(
            "RUC", ruc, { ruc = it.numeros(LARGO_RUC) }, ejemplo = "13 números", teclado = NUMEROS,
            error = "Ese RUC no es válido. Revisa los números.".takeIf { revisado && !rucValido(ruc) },
        )
        Campo(
            "Apellidos y nombres, o razón social", razonSocial, { razonSocial = it.take(300) }, ejemplo = "Igual que en el RUC", teclado = MAYUSCULAS,
            error = "Escribe el nombre que consta en el RUC.".takeIf { revisado && razonSocial.isBlank() },
        )
        Campo("Nombre del local (opcional)", nombreComercial, { nombreComercial = it.take(300) }, ejemplo = "El que conocen tus clientes", teclado = MAYUSCULAS)
        Campo(
            "Dirección de la matriz", direccion, { direccion = it.take(300) }, ejemplo = "Calle principal y secundaria", teclado = MAYUSCULAS,
            error = "Escribe la dirección.".takeIf { revisado && direccion.isBlank() },
        )
        Campo(
            "Dirección de este local (opcional)", direccionLocal, { direccionLocal = it.take(300) }, teclado = MAYUSCULAS,
            ayuda = "Solo si es distinta de la matriz",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Campo(
                "Establecimiento", establecimiento, { establecimiento = it.numeros(3) }, Modifier.weight(1f), ejemplo = "001", teclado = NUMEROS,
                ayuda = "El del local abierto en el RUC", error = "Son 3 números.".takeIf { revisado && !establecimiento.esSerie() },
            )
            Campo(
                "Punto de emisión", puntoEmision, { puntoEmision = it.numeros(3) }, Modifier.weight(1f), ejemplo = "001", teclado = NUMEROS,
                ayuda = "El número de esta caja", error = "Son 3 números.".takeIf { revisado && !puntoEmision.esSerie() },
            )
        }
        Campo(
            "Próximo número de factura", siguiente, { siguiente = it.numeros(9) }, teclado = NUMEROS,
            ayuda = "Si ya facturabas con esta caja, el que sigue al último", error = "Escribe un número desde 1.".takeIf { revisado && numero == null },
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Régimen", style = Letra.fuerte)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Regimen.entries.forEach { r -> Ficha(r.texto, regimen == r, { regimen = r }) }
            }
        }
        Campo(
            "Calificación artesanal (opcional)", artesano, { artesano = it.take(60) }, ejemplo = "El número que da la JNDA", teclado = MAYUSCULAS,
            ayuda = "Solo si está vigente. Sale en cada factura.",
        )
        FilaInterruptor("Obligado a llevar contabilidad", "Como dice el certificado de RUC", contabilidad) { contabilidad = it }
        Campo(
            "RUC del proveedor de facturación", rucProveedor, { rucProveedor = it.numeros(LARGO_RUC) }, ejemplo = "13 números", teclado = NUMEROS,
            ayuda = "El de quien desarrolla Fast Post, no el del negocio", error = "Ese RUC no es válido. Revisa los números.".takeIf { revisado && !proveedorValido },
        )
    }
}
