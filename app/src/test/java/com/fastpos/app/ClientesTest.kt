package com.fastpos.app

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fastpos.app.datos.BaseDatos
import com.fastpos.app.datos.Emisor
import com.fastpos.app.datos.FilaProducto
import com.fastpos.app.datos.FormaPago
import com.fastpos.app.datos.PlanillaClientes
import com.fastpos.app.datos.Regimen
import com.fastpos.app.datos.Repositorio
import com.fastpos.app.datos.ResultadoClientes
import com.fastpos.app.dominio.Carrito
import com.fastpos.app.factura.Comprador
import com.fastpos.app.factura.Entrega
import com.fastpos.app.factura.identificacionPareja
import com.fastpos.app.factura.normalizarIdentificacion
import com.fastpos.app.factura.sinDatosAjenos
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

// Números inventados que cumplen el dígito verificador. No son de nadie conocido.
private const val ANA = "1712345675"
private const val BETO = "0923456784"
private const val CARLA = "1100000007"

/** Con la cédula o el RUC, la factura se llena sola; y al facturar, los datos quedan al día. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [30])
class ClientesTest {
    private suspend fun repositorio(): Repositorio {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), BaseDatos::class.java)
            .addCallback(BaseDatos.sembrarTarifas).build()
        var hora = 0L
        val repo = Repositorio(db) { ++hora }
        repo.guardar(
            Emisor(
                ruc = "1790000000001", razonSocial = "Local", nombreComercial = "", direccion = "Quito", establecimiento = "001",
                puntoEmision = "001", siguienteFactura = 1, regimen = Regimen.GENERAL, obligadoContabilidad = false, rucProveedor = "1790000000001",
            ),
        )
        repo.importar(listOf(FilaProducto(codigo = "A", nombre = "Agua", descripcion = "", categoria = "Bebidas", precioCentavos = 100, activo = true, vendidos = 0)))
        return repo
    }

    private suspend fun Repositorio.facturar(comprador: Comprador) {
        val agua = menu.first().productos.single()
        registrarVenta(Carrito().agregar(agua), FormaPago.TRANSFERENCIA, null, comprador, Entrega.AMBAS)
    }

    @Test fun alFacturarSeGuardaYVuelveConLaCedulaOElRuc() = runBlocking {
        val repo = repositorio()
        assertNull(repo.cliente(ANA))
        repo.facturar(Comprador(ANA, "ANA PÉREZ", "ana@correo.com"))

        assertEquals(Comprador(ANA, "ANA PÉREZ", "ana@correo.com"), repo.cliente(ANA))
        // La factura sale con el número que se escribió.
        assertEquals(Comprador("${ANA}001", "ANA PÉREZ", "ana@correo.com"), repo.cliente("${ANA}001"))
        assertEquals(1, repo.cantidadClientes.first())
    }

    @Test fun corregirAlFacturarActualizaTambienSuOtroNumero() = runBlocking {
        val repo = repositorio()
        repo.importarClientes(listOf(Comprador("${ANA}001", "ANA PERES", ""), Comprador(ANA, "ANA PERES", "")))
        repo.facturar(Comprador(ANA, "ANA PÉREZ", "ana@nuevo.com"))

        assertEquals(Comprador("${ANA}001", "ANA PÉREZ", "ana@nuevo.com"), repo.cliente("${ANA}001"))
        assertEquals(Comprador(ANA, "ANA PÉREZ", "ana@nuevo.com"), repo.cliente(ANA))
    }

    @Test fun importarNoPisaLoQueVieneDeFacturasYCompletaCorreos() = runBlocking {
        val repo = repositorio()
        repo.facturar(Comprador(ANA, "ANA PÉREZ", "ana@nuevo.com"))
        assertEquals(ResultadoClientes(nuevos = 1, conCorreo = 0, yaEstaban = 0), repo.importarClientes(listOf(Comprador(BETO, "BETO", ""))))

        val r = repo.importarClientes(listOf(Comprador(ANA, "ANA VIEJA", "ana@viejo.com"), Comprador(BETO, "BETO", "beto@correo.com"), Comprador(CARLA, "CARLA", "")))

        assertEquals(ResultadoClientes(nuevos = 1, conCorreo = 1, yaEstaban = 2), r)
        assertEquals(Comprador(ANA, "ANA PÉREZ", "ana@nuevo.com"), repo.cliente(ANA))
        assertEquals(Comprador(BETO, "BETO", "beto@correo.com"), repo.cliente(BETO))
        assertEquals(3, repo.cantidadClientes.first())
    }

    @Test fun elExcelDelSistemaAnteriorSeLeeSinPerderCeros() {
        val filas = listOf(
            listOf("Tipo de documento", "Numero de documento", "Nombre/Razon Social.", "Direccion", "Correo"),
            // Excel guardó la cédula como número y le quitó el cero.
            listOf("Cedula de Identidad", 923456784, "  beto   ruiz ", "Guayaquil", "Beto@Correo.com "),
            listOf("Cedula de Identidad", "1.712345675E9", "Ana Pérez", "", ""),
            listOf("RUC", 1712345675001, "ANA PÉREZ", "", "ana@hmail"),
            listOf("Cedula de Identidad", 1712345675, "ANA REPETIDA", "", ""),
            listOf("Cedula de Identidad", 1712345670, "NÚMERO MAL", "", ""),
            listOf("Venta a consumidor final", 9999999999999, "CONSUMIDOR FINAL", "", ""),
            listOf("Cedula de Identidad", 1100000007, "", "", ""),
        )
        val p = PlanillaClientes.leer(ByteArrayInputStream(xlsx(filas)))

        assertEquals(
            listOf(Comprador(BETO, "BETO RUIZ", "beto@correo.com"), Comprador(ANA, "ANA PÉREZ", ""), Comprador("${ANA}001", "ANA PÉREZ", "")),
            p.clientes,
        )
        assertEquals(3, p.invalidas)
        assertEquals(1, p.correosQuitados)
    }

    @Test fun laCedulaYSuRucSonLaMismaPersona() {
        assertEquals("${ANA}001", identificacionPareja(ANA))
        assertEquals(ANA, identificacionPareja("${ANA}001"))
        // El RUC de una sociedad no es la cédula de nadie.
        assertNull(identificacionPareja("1790000000001"))
        assertEquals(BETO, normalizarIdentificacion("923456784"))
        assertEquals("0923456784001", normalizarIdentificacion("923456784001"))
        assertEquals(ANA, normalizarIdentificacion("171234567-5"))
    }

    @Test fun alCorregirElNumeroSeQuitaLoQueLlenoLaApp() {
        val llenado = Comprador(ANA, "ANA PÉREZ", "ana@correo.com")
        // Cambió el número y los datos son los que puso la app: eran de otra persona.
        assertEquals(Comprador(BETO, "", ""), sinDatosAjenos(llenado.copy(identificacion = BETO), ANA, llenado))
        // Lo corregido a mano se respeta.
        val corregido = llenado.copy(identificacion = BETO, nombre = "BETO RUIZ")
        assertEquals(corregido, sinDatosAjenos(corregido, ANA, llenado))
        // Mismo número, o nada llenado por la app: no se toca.
        assertEquals(llenado, sinDatosAjenos(llenado, ANA, llenado))
        assertEquals(llenado.copy(identificacion = BETO), sinDatosAjenos(llenado.copy(identificacion = BETO), ANA, null))
    }

    /** Un .xlsx mínimo como el que escribe Excel: textos compartidos y números en su propia celda. */
    private fun xlsx(filas: List<List<Any>>): ByteArray {
        val textos = mutableListOf<String>()
        fun celda(fila: Int, col: Int, valor: Any): String {
            val ref = "${'A' + col}${fila + 1}"
            return when (valor) {
                is Number -> """<c r="$ref"><v>$valor</v></c>"""
                else -> {
                    val texto = valor.toString()
                    // Las fórmulas que dan un número largo aparecen así, en notación científica y sin tipo.
                    if (texto.matches(Regex("[0-9.]+E[0-9]+"))) return """<c r="$ref"><v>$texto</v></c>"""
                    textos += texto
                    """<c r="$ref" t="s"><v>${textos.size - 1}</v></c>"""
                }
            }
        }
        val hoja = filas.mapIndexed { i, f -> "<row r=\"${i + 1}\">" + f.mapIndexed { j, v -> celda(i, j, v) }.joinToString("") + "</row>" }
        val salida = ByteArrayOutputStream()
        ZipOutputStream(salida).use { zip ->
            fun parte(nombre: String, xml: String) {
                zip.putNextEntry(ZipEntry(nombre))
                zip.write(xml.toByteArray())
                zip.closeEntry()
            }
            parte("xl/worksheets/sheet1.xml", "<worksheet><sheetData>${hoja.joinToString("")}</sheetData></worksheet>")
            parte("xl/sharedStrings.xml", "<sst>" + textos.joinToString("") { "<si><t xml:space=\"preserve\">$it</t></si>" } + "</sst>")
        }
        return salida.toByteArray()
    }
}
