package com.fastpos.app.ui

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.fastpos.app.FastPosApp
import com.fastpos.app.correo.AlmacenCorreo
import com.fastpos.app.correo.CorreoRechazado
import com.fastpos.app.correo.CuentaCorreo
import com.fastpos.app.correo.ServidorCorreo
import com.fastpos.app.correo.correoDeFactura
import com.fastpos.app.datos.Categoria
import com.fastpos.app.datos.Emisor
import com.fastpos.app.datos.EstadoFactura
import com.fastpos.app.datos.FiltroFacturas
import com.fastpos.app.datos.FiltroVentas
import com.fastpos.app.datos.FormaPago
import com.fastpos.app.datos.Menu
import com.fastpos.app.datos.ModoIva
import com.fastpos.app.datos.PlanillaClientes
import com.fastpos.app.datos.PlanillaDeClientes
import com.fastpos.app.datos.PlanillaInvalida
import com.fastpos.app.datos.PlanillaProductos
import com.fastpos.app.datos.Producto
import com.fastpos.app.datos.ProductoMenu
import com.fastpos.app.datos.ResultadoClientes
import com.fastpos.app.datos.ResultadoImportacion
import com.fastpos.app.datos.ResumenPruebas
import com.fastpos.app.datos.ResumenVentas
import com.fastpos.app.datos.VentaConLineas
import com.fastpos.app.dominio.Carrito
import com.fastpos.app.dominio.MontoTecleado
import com.fastpos.app.factura.Ambiente
import com.fastpos.app.factura.Comprador
import com.fastpos.app.factura.Entrega
import com.fastpos.app.factura.Facturador
import com.fastpos.app.factura.identificacionValida
import com.fastpos.app.factura.sinDatosAjenos
import com.fastpos.app.firma.AlmacenFirma
import com.fastpos.app.firma.ClaveDeAmbiente
import com.fastpos.app.firma.DatosFirma
import com.fastpos.app.firma.FirmaElectronica
import com.fastpos.app.firma.FirmaInvalida
import com.fastpos.app.impresion.Impresora
import com.fastpos.app.impresion.ImpresoraNoDisponible
import com.fastpos.app.impresion.comanda
import com.fastpos.app.impresion.ticketDeFactura
import com.fastpos.app.impresion.ticketDePrueba
import com.fastpos.app.ui.componentes.comoNumeroVenta
import com.fastpos.app.ui.componentes.prepararDibujos
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class Periodo(val texto: String) { HOY("Hoy"), SEMANA("7 días"), TODO("Todas") }

/** @param deshacer si existe, el aviso ofrece revertir lo que se acaba de hacer. */
data class Aviso(val texto: String, val error: Boolean = false, val deshacer: (() -> Unit)? = null) {
    companion object {
        const val DURACION = 2_800L
        const val DURACION_LARGA = 6_000L
    }
}

/** Cómo va la comanda de una venta desde que se abrió la app. */
sealed interface EstadoComanda {
    data object Imprimiendo : EstadoComanda
    data object Impresa : EstadoComanda
    data class Fallida(val motivo: String) : EstadoComanda
}

/** La firma electrónica guardada en este equipo. */
sealed interface EstadoFirma {
    data object SinFirma : EstadoFirma
    data class Lista(val datos: DatosFirma) : EstadoFirma
    /** El archivo existe, pero este equipo no puede abrirlo. */
    data object Ilegible : EstadoFirma
}

/** Cómo va el envío de una factura desde que se abrió la app. El resultado del SRI se guarda con la venta. */
sealed interface EstadoEnvio {
    data object Enviando : EstadoEnvio
    /** No llegó a enviarse o no hubo respuesta. Se puede reintentar sin duplicarla. */
    data class Fallido(val motivo: String) : EstadoEnvio
}

/** Cómo va la entrega de una factura autorizada. Lo que ya se entregó queda guardado con ella. */
data class EstadoEntrega(
    val imprimiendo: Boolean = false, val falloPapel: String? = null,
    val enviando: Boolean = false, val falloCorreo: String? = null,
)

/** Desde dónde se envían las facturas. La contraseña nunca llega a la pantalla. */
sealed interface EstadoCuenta {
    data object SinCuenta : EstadoCuenta
    data class Lista(val correo: String) : EstadoCuenta
}

data class HistorialVentas(val periodo: Periodo, val filtro: FiltroVentas, val busqueda: String, val pagina: Int, val porPagina: Int, val total: Int, val ventas: List<VentaConLineas>, val resumen: ResumenVentas) {
    val paginas: Int get() = paginasDe(total, porPagina)

    companion object { val TAMANOS = listOf(10, 20, 50, 100) }
}

/** @param porEstado cuántas hay en el período, sin contar el filtro ni la búsqueda. */
data class HistorialFacturas(
    val periodo: Periodo, val filtro: FiltroFacturas, val busqueda: String, val pagina: Int, val porPagina: Int,
    val total: Int, val facturas: List<VentaConLineas>, val porEstado: Map<EstadoFactura, Int>,
) {
    val paginas: Int get() = paginasDe(total, porPagina)
    fun cantidad(filtro: FiltroFacturas): Int = filtro.estados.sumOf { porEstado[it] ?: 0 }
}

fun paginasDe(total: Int, porPagina: Int): Int = ((total + porPagina - 1) / porPagina).coerceAtLeast(1)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class PosViewModel(private val app: Application, estado: SavedStateHandle) : AndroidViewModel(app) {
    private val repo = (app as FastPosApp).repositorio
    private val preferencias = app.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    /** Null mientras carga, para no mostrar «sin productos» por un instante. */
    val menu: StateFlow<Menu?> = repo.menu.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val haySinFacturar: StateFlow<Boolean> = repo.haySinFacturar.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Se calcula al abrir: los productos no cambian de lugar mientras el cajero trabaja. */
    private val _vendidas = MutableStateFlow<Map<String, Int>>(emptyMap())
    val vendidas = _vendidas.asStateFlow()

    private val _carrito = MutableStateFlow(Carrito())
    val carrito = _carrito.asStateFlow()

    /** Null cuando el cobro está cerrado. */
    private val _cobro = MutableStateFlow<Cobro?>(null)
    val cobro = _cobro.asStateFlow()

    /** Lo que Android guardó antes de cerrar la app. Espera al menú para recuperarse. */
    private var pendiente: Bundle? = estado.get<Bundle>(VENTA)

    private val _ultimaVenta = MutableStateFlow<VentaConLineas?>(null)
    val ultimaVenta = _ultimaVenta.asStateFlow()

    private val _ocupado = MutableStateFlow(false)
    val ocupado = _ocupado.asStateFlow()

    private val _importando = MutableStateFlow(false)
    val importando = _importando.asStateFlow()

    private val impresora = Impresora(app)
    private val _imprimiendo = MutableStateFlow(false)
    val imprimiendo = _imprimiendo.asStateFlow()

    /** Por id de venta: se puede estar cobrando la siguiente mientras sale la anterior. */
    private val _comandas = MutableStateFlow<Map<String, EstadoComanda>>(emptyMap())
    val comandas = _comandas.asStateFlow()

    /** La impresora atiende un ticket a la vez. */
    private val turnoImpresora = Mutex()

    /** Null mientras carga o si el dueño todavía no los llena. */
    val emisor: StateFlow<Emisor?> = repo.emisor.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val almacenFirma = AlmacenFirma(app)
    private val facturador = Facturador(repo, almacenFirma)

    /** Por id de venta. */
    private val _envios = MutableStateFlow<Map<String, EstadoEnvio>>(emptyMap())
    val envios = _envios.asStateFlow()

    /** Por id de venta. */
    private val _entregas = MutableStateFlow<Map<String, EstadoEntrega>>(emptyMap())
    val entregas = _entregas.asStateFlow()

    private val almacenCorreo = AlmacenCorreo(app)

    /** Null hasta que haga falta, igual que la firma. */
    private val _cuentaCorreo = MutableStateFlow<EstadoCuenta?>(null)
    val cuentaCorreo = _cuentaCorreo.asStateFlow()

    /** Null hasta abrir Ajustes: descifrarla al arrancar haría más lento el inicio. */
    private val _firma = MutableStateFlow<EstadoFirma?>(null)
    val firma = _firma.asStateFlow()

    /** Lo último que falló en un diálogo. Se muestra ahí mismo, porque el diálogo tapa los avisos. */
    private val _fallo = MutableStateFlow<String?>(null)
    val fallo = _fallo.asStateFlow()

    /** Los cambios en la base van de uno en uno y en orden. */
    private val turno = Mutex()

    private val _oscuro = MutableStateFlow(preferencias.getBoolean("oscuro", false))
    val oscuro = _oscuro.asStateFlow()

    /** Viene activado en equipos de hasta 2 GB. El dueño puede cambiarlo en Ajustes. */
    private val _ligero = MutableStateFlow(preferencias.getBoolean("ligero", esEquipoModesto()))
    val ligero = _ligero.asStateFlow()

    /** El menú en memoria: las dos pantallas buscan y filtran aquí, no en la base. */
    private val catalogo = menu.map { m -> m?.let(::Catalogo) }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val buscadorVenta = Buscador(catalogo, vendidas, viewModelScope)
    val buscadorProductos = Buscador(catalogo, vendidas, viewModelScope)

    private data class Consulta<F>(
        val periodo: Periodo,
        val filtro: F,
        val busqueda: String = "",
        val pagina: Int = 0,
        val porPagina: Int,
    ) {
        /** Se queda en la página que contiene lo primero que se estaba viendo. */
        fun conTamano(cantidad: Int) = copy(porPagina = cantidad, pagina = pagina * porPagina / cantidad)
    }

    private val tamanoInicial = preferencias.getInt("porPagina", 50).takeIf { it in HistorialVentas.TAMANOS } ?: 50

    private val consulta = MutableStateFlow(Consulta(Periodo.HOY, FiltroVentas.TODAS, porPagina = tamanoInicial))

    /** Empieza con todas: una factura pendiente de otro día no debe quedar escondida. */
    private val consultaFacturas = MutableStateFlow(Consulta(Periodo.TODO, FiltroFacturas.TODAS, porPagina = tamanoInicial))

    /** Cambia a medianoche, aunque la pantalla siga abierta. Solo corre mientras se ve el historial. */
    private val hoy = flow {
        while (true) {
            emit(LocalDate.now())
            delay(REVISAR_FECHA)
        }
    }.distinctUntilChanged()

    val ventas: StateFlow<HistorialVentas?> = combine(consulta, hoy, ::Pair)
        .flatMapLatest { (c, dia) ->
            combine(
                repo.ventas(inicioDe(c.periodo, dia), c.pagina, c.porPagina, c.filtro, c.busqueda),
                repo.resumenDesde(inicioDe(c.periodo, dia)),
            ) { p, resumen -> HistorialVentas(c.periodo, c.filtro, c.busqueda, c.pagina, c.porPagina, p.total, p.ventas, resumen) }
        }
        // Al anular con un filtro puesto, la última página puede quedarse sin ventas.
        .onEach { h -> if (h.pagina >= h.paginas) irAPagina(h.paginas - 1) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var textoVentas by mutableStateOf("")

    fun verPeriodo(periodo: Periodo) = consulta.update { it.copy(periodo = periodo, pagina = 0) }
    fun filtrarVentas(filtro: FiltroVentas) = consulta.update { it.copy(filtro = filtro, pagina = 0) }

    fun irAPagina(pagina: Int) = consulta.update { it.copy(pagina = pagina.coerceAtLeast(0)) }

    /** Vale para ventas y facturas. */
    fun mostrarPorPagina(cantidad: Int) {
        consulta.update { it.conTamano(cantidad) }
        consultaFacturas.update { it.conTamano(cantidad) }
        preferencias.edit().putInt("porPagina", cantidad).apply()
    }

    val facturas: StateFlow<HistorialFacturas?> = combine(consultaFacturas, hoy, ::Pair)
        .flatMapLatest { (c, dia) ->
            combine(
                repo.facturas(inicioDe(c.periodo, dia), c.pagina, c.porPagina, c.filtro, c.busqueda),
                repo.facturasPorEstado(inicioDe(c.periodo, dia)),
            ) { p, porEstado -> HistorialFacturas(c.periodo, c.filtro, c.busqueda, c.pagina, c.porPagina, p.total, p.ventas, porEstado) }
        }
        // Una factura pendiente sale de su filtro cuando el SRI la autoriza.
        .onEach { h -> if (h.pagina >= h.paginas) irAPaginaFacturas(h.paginas - 1) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var textoFacturas by mutableStateOf("")

    fun verPeriodoFacturas(periodo: Periodo) = consultaFacturas.update { it.copy(periodo = periodo, pagina = 0) }
    fun filtrarFacturas(filtro: FiltroFacturas) = consultaFacturas.update { it.copy(filtro = filtro, pagina = 0) }
    fun irAPaginaFacturas(pagina: Int) = consultaFacturas.update { it.copy(pagina = pagina.coerceAtLeast(0)) }

    private val canalAvisos = Channel<Aviso>(Channel.BUFFERED)
    val avisos = canalAvisos.receiveAsFlow()

    init {
        estado.setSavedStateProvider(VENTA) { pendiente ?: guardarVenta(_carrito.value, _cobro.value) }
        viewModelScope.launch {
            menu.filterNotNull().collect { m ->
                val guardada = pendiente
                if (guardada == null) {
                    _carrito.update { it.actualizar(m.productos) }
                } else {
                    val (carrito, cobro) = recuperarVenta(guardada, m.productos)
                    _carrito.value = carrito
                    _cobro.value = cobro
                    pendiente = null
                }
            }
        }
        viewModelScope.launch(Dispatchers.Default) { prepararDibujos(app) }
        // La venta recién cobrada sigue en pantalla mientras el SRI responde.
        viewModelScope.launch {
            _ultimaVenta.map { it?.venta?.id }.distinctUntilChanged()
                .flatMapLatest { id -> if (id == null) emptyFlow() else repo.venta(id) }
                .collect { v -> _ultimaVenta.update { if (v != null && it?.venta?.id == v.venta.id) v else it } }
        }
        viewModelScope.launch {
            repo.facturasSinTerminar().forEach(::enviarFactura)
            enviarCorreosPendientes()
        }
        viewModelScope.launch {
            snapshotFlow { textoVentas.trim() }.debounce { if (it.isEmpty()) 0 else ESPERA_AL_ESCRIBIR }.collect { texto ->
                consulta.update { if (it.busqueda == texto) it else it.copy(busqueda = texto, pagina = 0) }
            }
        }
        viewModelScope.launch {
            snapshotFlow { textoFacturas.trim() }.debounce { if (it.isEmpty()) 0 else ESPERA_AL_ESCRIBIR }.collect { texto ->
                consultaFacturas.update { if (it.busqueda == texto) it else it.copy(busqueda = texto, pagina = 0) }
            }
        }
        viewModelScope.launch { _vendidas.value = repo.unidadesVendidas(inicioDelDia(LocalDate.now().minusDays(DIAS_MAS_VENDIDOS)), inicioDelDia(LocalDate.now())) }
    }

    fun agregar(item: ProductoMenu) {
        _ultimaVenta.value = null
        _carrito.update { it.agregar(item) }
    }

    fun cambiarCantidad(lineaId: Long, delta: Int) = _carrito.update { it.cambiarCantidad(lineaId, delta) }
    fun ponerCantidad(lineaId: Long, cantidad: Int) = _carrito.update { it.ponerCantidad(lineaId, cantidad) }
    fun ponerNota(lineaId: Long, nota: String) = _carrito.update { it.ponerNota(lineaId, nota) }

    fun vaciar() {
        _carrito.value = Carrito()
    }

    fun nuevaVenta() {
        _ultimaVenta.value = null
    }

    fun abrirCobro() {
        revisarFirma()
        revisarCuentaCorreo()
        llenadoSolo = null
        _cobro.value = Cobro()
    }

    fun elegirFactura(si: Boolean) = _cobro.update { it?.copy(facturar = si) }

    fun elegirEntrega(entrega: Entrega) = _cobro.update { it?.copy(entrega = entrega) }

    /** Lo que la app completó por su cuenta en este cobro. Lo escrito a mano nunca se borra. */
    private var llenadoSolo: Comprador? = null

    /**
     * Con la cédula o el RUC de alguien guardado, su nombre y su correo se completan solos.
     * Si se corrige el número, lo que la app había completado se quita: era de otra persona.
     */
    fun ponerComprador(comprador: Comprador) {
        val antes = _cobro.value?.comprador?.identificacion
        val numero = comprador.identificacion
        val actual = sinDatosAjenos(comprador, antes, llenadoSolo)
        if (actual != comprador) llenadoSolo = null
        _cobro.update { it?.copy(comprador = actual) }
        if (numero == antes || actual.nombre.isNotBlank() || !identificacionValida(numero)) return
        viewModelScope.launch {
            val guardado = repo.cliente(numero) ?: return@launch
            _cobro.update {
                if (it?.comprador?.identificacion != numero || it.comprador.nombre.isNotBlank()) return@update it
                llenadoSolo = guardado
                it.copy(comprador = guardado)
            }
        }
    }

    fun elegirPago(pago: FormaPago) = _cobro.update { it?.copy(pago = pago) }
    fun ponerRecibido(monto: MontoTecleado) = _cobro.update { it?.copy(monto = monto) }

    /** Mientras la venta se guarda, el cobro no se cierra: la orden no puede cambiar a la mitad. */
    fun cerrarCobro() {
        if (!_ocupado.value) _cobro.value = null
    }

    fun cobrar() = trabajar("No se pudo guardar la venta. Intenta otra vez.") {
        val actual = _carrito.value
        val cobro = _cobro.value
        if (!actual.vacio && cobro != null) {
            val recibido = (cobro.monto?.centavos ?: actual.total).takeIf { cobro.pago == FormaPago.EFECTIVO }
            val venta = repo.registrarVenta(actual, cobro.pago, recibido, cobro.comprador.takeIf { cobro.facturar }, cobro.entrega)
            _ultimaVenta.value = venta
            _carrito.value = Carrito()
            _cobro.value = null
            imprimirComanda(venta, alCobrar = true)
            if (cobro.facturar) enviarFactura(venta.venta.id)
        }
    }

    fun anular(ventaId: String, motivo: String, alTerminar: () -> Unit) = trabajar("No se pudo anular la venta. Intenta otra vez.") {
        val ok = repo.anular(ventaId, motivo)
        avisar(if (ok) "Venta anulada" else "Esta venta ya no se puede anular", error = !ok)
        alTerminar()
    }

    fun guardar(producto: Producto, alTerminar: () -> Unit) = trabajar("No se pudo guardar el producto.") {
        repo.guardar(producto)
        avisar("«${producto.nombre}» guardado")
        alTerminar()
    }

    /** Cambios seguidos del mismo tipo comparten un aviso, y «Deshacer» los revierte todos juntos. */
    private class Grupo(val activo: Boolean, val ids: Set<String>, val vence: Long)

    private var grupo: Grupo? = null

    fun cambiarActivo(producto: Producto, activo: Boolean) = encolar("No se pudo cambiar el producto.") {
        repo.cambiarActivo(listOf(producto.id), activo)
        val ahora = SystemClock.elapsedRealtime()
        val previos = grupo?.takeIf { it.activo == activo && ahora < it.vence }?.ids.orEmpty()
        val ids = previos + producto.id
        grupo = Grupo(activo, ids, ahora + Aviso.DURACION_LARGA)
        val quien = if (ids.size == 1) "«${producto.nombre}»" else "${ids.size} productos"
        val que = when {
            activo -> if (ids.size == 1) "vuelve a la venta" else "vuelven a la venta"
            else -> if (ids.size == 1) "ya no aparece al vender" else "ya no aparecen al vender"
        }
        avisar("$quien $que", deshacer = {
            encolar("No se pudo deshacer el cambio.") {
                repo.cambiarActivo(ids, !activo)
                grupo = null
            }
        })
    }

    fun elegirIva(modo: ModoIva) = encolar("No se pudo guardar el ajuste del IVA.") { repo.elegirIva(modo) }

    fun crearCategoria(nombre: String, alCrear: (Categoria) -> Unit) =
        trabajar("No se pudo crear la categoría.") { alCrear(repo.crearCategoria(nombre)) }

    /** Sin [previa] crea una categoría nueva. */
    fun guardarCategoria(previa: Categoria?, nombre: String, dibujo: String, alTerminar: () -> Unit) =
        trabajar("No se pudo guardar la categoría.") {
            if (previa == null) repo.crearCategoria(nombre, dibujo) else repo.actualizar(previa.copy(nombre = nombre.trim(), dibujo = dibujo))
            avisar("«${nombre.trim()}» guardada")
            alTerminar()
        }

    suspend fun codigoLibre(): String = repo.codigoLibre()

    fun importar(uri: Uri) = importarDesde { app.contentResolver.openInputStream(uri) }

    /** Solo existe en compilaciones de prueba que incluyan la planilla. */
    val hayPlanillaDePrueba: Boolean by lazy { app.assets.list("")?.contains(PLANILLA_PRUEBA) == true }

    fun importarPlanillaDePrueba() = importarDesde { app.assets.open(PLANILLA_PRUEBA) }

    /** Leer el archivo no detiene las ventas: solo la carga en la base espera su turno. */
    private fun importarDesde(abrir: () -> InputStream?) {
        if (!_importando.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            intentar("No se pudo leer el archivo.") {
                try {
                    val planilla = withContext(Dispatchers.IO) { abrir()?.use(PlanillaProductos::leer) }
                        ?: throw PlanillaInvalida("No se pudo abrir el archivo.")
                    val r = turno.withLock { withContext(Dispatchers.Default) { repo.importar(planilla.filas) } }
                    avisar(r.resumen(planilla.filasInvalidas), error = r.importados == 0)
                } catch (e: PlanillaInvalida) {
                    avisar(e.message.orEmpty(), error = true)
                } catch (_: OutOfMemoryError) {
                    avisar("La planilla es demasiado grande para este equipo.", error = true)
                }
            }
            _importando.value = false
        }
    }

    val cantidadClientes: StateFlow<Int> = repo.cantidadClientes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _importandoClientes = MutableStateFlow(false)
    val importandoClientes = _importandoClientes.asStateFlow()

    /** Carga de una sola vez los clientes del sistema anterior. Lo que ya está en la app no se pisa. */
    fun importarClientes(uri: Uri) {
        if (!_importandoClientes.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            intentar("No se pudo leer el archivo.") {
                try {
                    val planilla = withContext(Dispatchers.IO) { app.contentResolver.openInputStream(uri)?.use(PlanillaClientes::leer) }
                        ?: throw PlanillaInvalida("No se pudo abrir el archivo.")
                    val r = turno.withLock { withContext(Dispatchers.Default) { repo.importarClientes(planilla.clientes) } }
                    avisar(r.resumen(planilla), error = r.nuevos == 0 && r.conCorreo == 0)
                } catch (e: PlanillaInvalida) {
                    avisar(e.message.orEmpty(), error = true)
                } catch (_: OutOfMemoryError) {
                    avisar("La planilla es demasiado grande para este equipo.", error = true)
                }
            }
            _importandoClientes.value = false
        }
    }

    private fun ResultadoClientes.resumen(p: PlanillaDeClientes): String = listOfNotNull(
        when (nuevos) {
            0 -> "No se agregaron clientes nuevos."
            1 -> "1 cliente agregado."
            else -> "${nuevos.conMiles()} clientes agregados."
        },
        "Ya estaban: ${yaEstaban.conMiles()}, con sus datos de factura.".takeIf { yaEstaban > 0 },
        "Se completó el correo de $conCorreo.".takeIf { conCorreo > 0 },
        "Filas sin nombre o con una cédula o RUC no válido: ${p.invalidas}.".takeIf { p.invalidas > 0 },
        "Correos que no se entienden, no cargados: ${p.correosQuitados}.".takeIf { p.correosQuitados > 0 },
    ).joinToString(" ")

    private fun Int.conMiles(): String = "%,d".format(Locale.forLanguageTag("es-EC"), this)

    private fun ResultadoImportacion.resumen(invalidas: Int): String = listOfNotNull(
        when (importados) {
            0 -> "No se cargaron productos nuevos."
            1 -> "1 producto cargado."
            else -> "$importados productos cargados."
        },
        "Ya existían: $omitidos.".takeIf { omitidos > 0 },
        "Repetidos en la planilla: $repetidos.".takeIf { repetidos > 0 },
        "Filas sin nombre o con un precio que no se entiende: $invalidas.".takeIf { invalidas > 0 },
    ).joinToString(" ")

    /** La venta ya está guardada: si la impresora falla, solo queda pendiente la comanda. */
    fun imprimirComanda(venta: VentaConLineas, alCobrar: Boolean = false) {
        val id = venta.venta.id
        if (_comandas.value[id] == EstadoComanda.Imprimiendo) return
        _comandas.update { it + (id to EstadoComanda.Imprimiendo) }
        viewModelScope.launch {
            val motivo = turnoImpresora.withLock { enviarComanda(venta) }
            _comandas.update { it + (id to if (motivo == null) EstadoComanda.Impresa else EstadoComanda.Fallida(motivo)) }
            // Si el cajero ya empezó otra venta, no ve el motivo junto al botón.
            if (motivo != null && alCobrar && _ultimaVenta.value?.venta?.id != id) {
                avisar("No se imprimió la comanda ${venta.venta.numero.comoNumeroVenta()}. $motivo", error = true)
            }
        }
    }

    /** @return por qué falló, o null si se imprimió. */
    private suspend fun enviarComanda(venta: VentaConLineas): String? = try {
        val copia = repo.comandaImpresa(venta.venta.id)
        val negocio = repo.emisor.first()
        impresora.imprimir(withContext(Dispatchers.Default) { comanda(venta, copia, negocio) })
        turno.withLock { repo.marcarComanda(venta.venta.id) }
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: ImpresoraNoDisponible) {
        e.message
    } catch (e: Exception) {
        Log.e("FastPos", "Falló la comanda", e)
        "Intenta otra vez."
    }

    /** No detiene las ventas: solo espera a la impresora. */
    fun imprimirPrueba() {
        if (!_imprimiendo.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            intentar("No se pudo imprimir la prueba.") {
                try {
                    val ticket = withContext(Dispatchers.Default) { ticketDePrueba() }
                    val conEstado = turnoImpresora.withLock { impresora.imprimir(ticket) }
                    avisar(if (conEstado) "Ticket de prueba enviado" else "Ticket enviado, pero la impresora no informó si tiene papel")
                } catch (e: ImpresoraNoDisponible) {
                    avisar(e.message.orEmpty(), error = true)
                }
            }
            _imprimiendo.value = false
        }
    }

    fun revisarFirma() {
        if (_firma.value != null) return
        viewModelScope.launch {
            val estado = withContext(Dispatchers.IO) {
                try {
                    almacenFirma.leer()?.let { EstadoFirma.Lista(it.datos) } ?: EstadoFirma.SinFirma
                } catch (e: Exception) {
                    Log.e("FastPos", "No se pudo abrir la firma", e)
                    EstadoFirma.Ilegible
                }
            }
            // Si mientras tanto se cargó otra, esa es la que vale.
            _firma.compareAndSet(null, estado)
        }
    }

    /** Copia la firma dentro de la app. El archivo original no se toca. */
    fun cargarFirma(uri: Uri, contrasena: String, alTerminar: () -> Unit) {
        if (!_ocupado.compareAndSet(expect = false, update = true)) return
        _fallo.value = null
        viewModelScope.launch {
            try {
                val datos = withContext(Dispatchers.IO) {
                    val p12 = app.contentResolver.openInputStream(uri)?.use { it.leerHasta(FirmaElectronica.TAMANO_MAXIMO) }
                        ?: throw FirmaInvalida("Ese archivo no es una firma electrónica (.p12).")
                    almacenFirma.guardar(p12, contrasena).datos
                }
                _firma.value = EstadoFirma.Lista(datos)
                avisar("Firma guardada en este equipo")
                alTerminar()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirmaInvalida) {
                _fallo.value = e.message
            } catch (e: Exception) {
                Log.e("FastPos", "No se pudo guardar la firma", e)
                _fallo.value = "No se pudo guardar la firma. Intenta otra vez."
            } finally {
                _ocupado.value = false
            }
        }
    }

    fun quitarFirma(alTerminar: () -> Unit) = trabajar("No se pudo quitar la firma.") {
        withContext(Dispatchers.IO) { almacenFirma.borrar() }
        _firma.value = EstadoFirma.SinFirma
        avisar("Firma quitada de este equipo")
        alTerminar()
    }

    fun guardarEmisor(emisor: Emisor, alTerminar: () -> Unit) = trabajar("No se pudieron guardar los datos.") {
        repo.guardar(emisor)
        avisar("Datos del negocio guardados")
        alTerminar()
    }

    val pruebas: StateFlow<ResumenPruebas> = repo.pruebas.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ResumenPruebas())

    fun borrarPruebas(alTerminar: () -> Unit) = trabajar("No se pudieron borrar. Intenta otra vez.") {
        repo.borrarPruebas()
        _ultimaVenta.value = null
        avisar("Ventas de prueba borradas")
        alTerminar()
    }

    private val claveDeAmbiente = ClaveDeAmbiente(preferencias)
    val hayClaveDeAmbiente: Boolean get() = claveDeAmbiente.existe

    suspend fun ultimaEnProduccion(): Long? = repo.emisor.first()?.let { repo.ultimaEnProduccion(it) }

    /**
     * La primera vez, [clave] queda como la contraseña; después tiene que ser la misma.
     * @param siguiente el número de la próxima factura, o null para no tocarlo.
     */
    fun cambiarAmbiente(ambiente: Ambiente, siguiente: Long?, clave: String, alTerminar: () -> Unit) {
        if (!_ocupado.compareAndSet(expect = false, update = true)) return
        _fallo.value = null
        viewModelScope.launch {
            try {
                val aceptada = withContext(Dispatchers.Default) {
                    if (claveDeAmbiente.existe) claveDeAmbiente.esCorrecta(clave) else { claveDeAmbiente.crear(clave); true }
                }
                if (!aceptada) {
                    _fallo.value = "La contraseña no es correcta."
                } else {
                    turno.withLock {
                        val emisor = checkNotNull(repo.emisor.first())
                        repo.guardar(emisor.copy(ambiente = ambiente, siguienteFactura = siguiente ?: emisor.siguienteFactura))
                    }
                    avisar(if (ambiente == Ambiente.PRODUCCION) "Las próximas facturas serán reales" else "Las próximas facturas serán de prueba")
                    alTerminar()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("FastPos", "No se pudo cambiar el ambiente", e)
                _fallo.value = "No se pudo cambiar el ambiente. Intenta otra vez."
            } finally {
                _ocupado.value = false
            }
        }
    }

    /** La venta ya está guardada: si algo falla aquí, solo queda pendiente la factura. */
    fun enviarFactura(ventaId: String) {
        if (_envios.value[ventaId] == EstadoEnvio.Enviando) return
        _envios.update { it + (ventaId to EstadoEnvio.Enviando) }
        viewModelScope.launch {
            val motivo = try {
                facturador.emitir(ventaId)
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirmaInvalida) {
                e.message.orEmpty()
            } catch (e: IOException) {
                Log.w("FastPos", "Sin respuesta del SRI", e)
                "No se pudo hablar con el SRI. Revisa el internet."
            } catch (e: Exception) {
                Log.e("FastPos", "Falló la factura", e)
                "No se pudo preparar la factura."
            }
            _envios.update { if (motivo == null) it - ventaId else it + (ventaId to EstadoEnvio.Fallido(motivo)) }
            if (motivo == null) entregarFactura(ventaId)
        }
    }

    /** Apenas la autoriza el SRI, la factura sale como se eligió al cobrar. */
    private suspend fun entregarFactura(ventaId: String) {
        val venta = repo.venta(ventaId).first() ?: return
        val factura = venta.factura ?: return
        if (venta.venta.estadoFactura != EstadoFactura.AUTORIZADA) return
        if (factura.entrega.enPapel && factura.impresaEn == null) imprimirFactura(ventaId)
        if (factura.entrega.porCorreo && factura.correoEnviadoEn == null) enviarPorCorreo(ventaId)
    }

    private fun cambiarEntrega(ventaId: String, cambio: (EstadoEntrega) -> EstadoEntrega) =
        _entregas.update { it + (ventaId to cambio(it[ventaId] ?: EstadoEntrega())) }

    fun imprimirFactura(ventaId: String) {
        if (_entregas.value[ventaId]?.imprimiendo == true) return
        cambiarEntrega(ventaId) { it.copy(imprimiendo = true, falloPapel = null) }
        viewModelScope.launch {
            val motivo = try {
                val factura = checkNotNull(repo.factura(ventaId))
                val ticket = withContext(Dispatchers.Default) { ticketDeFactura(factura) }
                turnoImpresora.withLock { impresora.imprimir(ticket) }
                repo.marcarFacturaImpresa(ventaId)
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: ImpresoraNoDisponible) {
                e.message
            } catch (e: Exception) {
                Log.e("FastPos", "Falló la impresión de la factura", e)
                "Intenta otra vez."
            }
            cambiarEntrega(ventaId) { it.copy(imprimiendo = false, falloPapel = motivo) }
            avisarEntrega(ventaId, "No se imprimió la factura.", motivo)
        }
    }

    fun enviarPorCorreo(ventaId: String) {
        if (_entregas.value[ventaId]?.enviando == true) return
        cambiarEntrega(ventaId) { it.copy(enviando = true, falloCorreo = null) }
        viewModelScope.launch {
            val motivo = try {
                withContext(Dispatchers.IO) {
                    val cuenta = almacenCorreo.leer() ?: throw CorreoRechazado("Configura el correo del negocio en Ajustes.")
                    val negocio = checkNotNull(repo.emisor.first())
                    val factura = checkNotNull(repo.factura(ventaId))
                    ServidorCorreo(cuenta).enviar(correoDeFactura(factura, negocio))
                }
                repo.marcarCorreoEnviado(ventaId)
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: CorreoRechazado) {
                e.message
            } catch (e: IOException) {
                Log.w("FastPos", "No se envió el correo", e)
                SIN_CORREO
            } catch (e: Exception) {
                Log.e("FastPos", "Falló el correo de la factura", e)
                "Intenta otra vez."
            }
            cambiarEntrega(ventaId) { it.copy(enviando = false, falloCorreo = motivo) }
            avisarEntrega(ventaId, "No se envió la factura por correo.", motivo)
        }
    }

    /** Si el cajero ya empezó otra venta, no ve el motivo en la factura. */
    private fun avisarEntrega(ventaId: String, que: String, motivo: String?) {
        if (motivo != null && _ultimaVenta.value?.venta?.id != ventaId) avisar("$que $motivo", error = true)
    }

    private suspend fun enviarCorreosPendientes() {
        val pendientes = repo.correosPendientes()
        if (pendientes.isEmpty()) return
        // Sin cuenta, cada una fallaría con el mismo aviso.
        if (leerCuentaCorreo() is EstadoCuenta.Lista) pendientes.forEach(::enviarPorCorreo)
    }

    fun revisarCuentaCorreo() {
        if (_cuentaCorreo.value == null) viewModelScope.launch { leerCuentaCorreo() }
    }

    private suspend fun leerCuentaCorreo(): EstadoCuenta {
        val estado = withContext(Dispatchers.IO) {
            try {
                almacenCorreo.leer()?.let { EstadoCuenta.Lista(it.correo) } ?: EstadoCuenta.SinCuenta
            } catch (e: Exception) {
                Log.e("FastPos", "No se pudo abrir la cuenta de correo", e)
                EstadoCuenta.SinCuenta
            }
        }
        _cuentaCorreo.compareAndSet(null, estado)
        return estado
    }

    /** Solo se guarda si el servidor la acepta: así el error aparece aquí y no al cobrar. */
    fun guardarCuentaCorreo(cuenta: CuentaCorreo, alTerminar: () -> Unit) {
        if (!_ocupado.compareAndSet(expect = false, update = true)) return
        _fallo.value = null
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    ServidorCorreo(cuenta).comprobar()
                    almacenCorreo.guardar(cuenta)
                }
                _cuentaCorreo.value = EstadoCuenta.Lista(cuenta.correo)
                avisar("Correo del negocio guardado")
                alTerminar()
                enviarCorreosPendientes()
            } catch (e: CancellationException) {
                throw e
            } catch (e: CorreoRechazado) {
                _fallo.value = e.message
            } catch (e: IOException) {
                Log.w("FastPos", "No se pudo comprobar el correo", e)
                _fallo.value = SIN_CORREO
            } catch (e: Exception) {
                Log.e("FastPos", "No se pudo guardar el correo", e)
                _fallo.value = "No se pudo guardar el correo. Intenta otra vez."
            } finally {
                _ocupado.value = false
            }
        }
    }

    fun quitarCuentaCorreo(alTerminar: () -> Unit) = trabajar("No se pudo quitar el correo.") {
        withContext(Dispatchers.IO) { almacenCorreo.borrar() }
        _cuentaCorreo.value = EstadoCuenta.SinCuenta
        avisar("Correo quitado de este equipo")
        alTerminar()
    }

    /** Null si el archivo es más grande. */
    private fun InputStream.leerHasta(maximo: Int): ByteArray? {
        val salida = ByteArrayOutputStream()
        val bloque = ByteArray(16 * 1024)
        while (true) {
            val n = read(bloque)
            if (n < 0) return salida.toByteArray()
            if (salida.size() + n > maximo) return null
            salida.write(bloque, 0, n)
        }
    }

    fun usarLigero(activo: Boolean) {
        _ligero.value = activo
        preferencias.edit().putBoolean("ligero", activo).apply()
    }

    private fun esEquipoModesto(): Boolean {
        val actividad = app.getSystemService(ActivityManager::class.java)
        val memoria = ActivityManager.MemoryInfo().also(actividad::getMemoryInfo)
        return actividad.isLowRamDevice || memoria.totalMem <= MEMORIA_MODESTA
    }

    fun alternarTema() {
        _oscuro.update { !it }
        preferencias.edit().putBoolean("oscuro", _oscuro.value).apply()
    }

    private fun avisar(texto: String, error: Boolean = false, deshacer: (() -> Unit)? = null) {
        canalAvisos.trySend(Aviso(texto, error, deshacer))
    }

    fun olvidarFallo() {
        _fallo.value = null
    }

    /** Para los botones de un diálogo. Una tarea a la vez: un doble toque no puede registrar dos ventas. */
    private fun trabajar(mensajeError: String, tarea: suspend () -> Unit) {
        if (!_ocupado.compareAndSet(expect = false, update = true)) return
        _fallo.value = null
        viewModelScope.launch {
            if (!intentar(mensajeError) { turno.withLock { tarea() } }) _fallo.value = mensajeError
            _ocupado.value = false
        }
    }

    /** Para toques seguidos en una lista: cada uno espera su turno y ninguno se pierde. */
    private fun encolar(mensajeError: String, tarea: suspend () -> Unit) {
        viewModelScope.launch { intentar(mensajeError) { turno.withLock { tarea() } } }
    }

    private suspend fun intentar(mensajeError: String, tarea: suspend () -> Unit): Boolean = try {
        tarea()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("FastPos", mensajeError, e)
        avisar(mensajeError, error = true)
        false
    }

    private fun inicioDe(p: Periodo, hoy: LocalDate): Long {
        val dia = when (p) {
            Periodo.HOY -> hoy
            Periodo.SEMANA -> hoy.minusDays(6)
            Periodo.TODO -> return 0L
        }
        return inicioDelDia(dia)
    }

    private fun inicioDelDia(dia: LocalDate): Long = dia.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private companion object {
        const val VENTA = "venta"
        const val SIN_CORREO = "No se pudo hablar con el servidor de correo. Revisa el internet."
        const val REVISAR_FECHA = 30_000L
        const val DIAS_MAS_VENDIDOS = 90L

        /** Un equipo de 2 GB informa algo menos, porque el sistema reserva una parte. */
        const val MEMORIA_MODESTA = 2_200_000_000L
        const val PLANILLA_PRUEBA = "menu-ejemplo.xlsx"
    }
}

/** El fallo que debe mostrar el diálogo abierto. Al cerrarlo se olvida, para que no aparezca en el siguiente. */
@Composable
fun PosViewModel.falloVisible(): String? {
    DisposableEffect(this) { onDispose { olvidarFallo() } }
    return fallo.collectAsStateWithLifecycle().value
}
