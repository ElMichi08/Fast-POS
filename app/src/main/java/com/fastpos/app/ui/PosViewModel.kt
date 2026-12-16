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
import com.fastpos.app.datos.Categoria
import com.fastpos.app.datos.FiltroVentas
import com.fastpos.app.datos.FormaPago
import com.fastpos.app.datos.Menu
import com.fastpos.app.datos.ModoIva
import com.fastpos.app.datos.PlanillaInvalida
import com.fastpos.app.datos.PlanillaProductos
import com.fastpos.app.datos.Producto
import com.fastpos.app.datos.ProductoMenu
import com.fastpos.app.datos.ResultadoImportacion
import com.fastpos.app.datos.ResumenVentas
import com.fastpos.app.datos.VentaConLineas
import com.fastpos.app.dominio.Carrito
import com.fastpos.app.dominio.MontoTecleado
import com.fastpos.app.ui.componentes.prepararDibujos
import java.io.InputStream
import java.time.LocalDate
import java.time.ZoneId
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
import kotlinx.coroutines.flow.filterNotNull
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

data class HistorialVentas(val periodo: Periodo, val filtro: FiltroVentas, val busqueda: String, val pagina: Int, val porPagina: Int, val total: Int, val ventas: List<VentaConLineas>, val resumen: ResumenVentas) {
    val paginas: Int get() = ((total + porPagina - 1) / porPagina).coerceAtLeast(1)

    companion object { val TAMANOS = listOf(10, 20, 50, 100) }
}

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

    private data class Consulta(
        val periodo: Periodo,
        val filtro: FiltroVentas = FiltroVentas.TODAS,
        val busqueda: String = "",
        val pagina: Int = 0,
        val porPagina: Int = 50,
    )

    private val consulta = MutableStateFlow(
        Consulta(Periodo.HOY).let { c -> c.copy(porPagina = preferencias.getInt("porPagina", c.porPagina).takeIf { it in HistorialVentas.TAMANOS } ?: c.porPagina) },
    )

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

    /** Se queda en la página que contiene la primera venta que se estaba viendo. */
    fun mostrarPorPagina(cantidad: Int) {
        consulta.update { it.copy(porPagina = cantidad, pagina = it.pagina * it.porPagina / cantidad) }
        preferencias.edit().putInt("porPagina", cantidad).apply()
    }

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
        viewModelScope.launch {
            snapshotFlow { textoVentas.trim() }.debounce { if (it.isEmpty()) 0 else ESPERA_AL_ESCRIBIR }.collect { texto ->
                consulta.update { if (it.busqueda == texto) it else it.copy(busqueda = texto, pagina = 0) }
            }
        }
        viewModelScope.launch { _vendidas.value = repo.unidadesVendidas(inicioDelDia(LocalDate.now().minusDays(DIAS_MAS_VENDIDOS)), inicioDelDia(LocalDate.now())) }
    }

    fun agregar(item: ProductoMenu) {
        _ultimaVenta.value = null
        _carrito.update { it.agregar(item) }
    }

    fun cambiarCantidad(lineaId: Long, delta: Int) = _carrito.update { it.cambiarCantidad(lineaId, delta) }
    fun ponerNota(lineaId: Long, nota: String) = _carrito.update { it.ponerNota(lineaId, nota) }

    fun vaciar() {
        _carrito.value = Carrito()
    }

    fun nuevaVenta() {
        _ultimaVenta.value = null
    }

    fun abrirCobro() {
        _cobro.value = Cobro()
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
            _ultimaVenta.value = repo.registrarVenta(actual, cobro.pago, recibido)
            _carrito.value = Carrito()
            _cobro.value = null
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
