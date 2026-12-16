package com.fastpos.app.datos

import com.fastpos.app.dominio.Carrito
import com.fastpos.app.dominio.ImporteGravado
import com.fastpos.app.dominio.desglosarIvaIncluido
import com.fastpos.app.dominio.normalizar
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

data class Menu(
    val productos: List<ProductoMenu>,
    val categorias: List<Categoria>,
    val tarifaGeneral: TarifaIva,
    val modoIva: ModoIva,
) {
    val activos: List<ProductoMenu> get() = productos.filter { it.producto.activo }
}

fun llevaIva(modo: ModoIva, conIva: Boolean): Boolean = when (modo) {
    ModoIva.CON_IVA -> true
    ModoIva.SIN_IVA -> false
    ModoIva.POR_PRODUCTO -> conIva
}

/** «Bolón» y «bolon» son la misma categoría. [excepto] es la que se está editando. */
fun List<Categoria>.nombreUsado(nombre: String, excepto: String? = null): Boolean {
    val buscado = normalizar(nombre.trim())
    return any { it.id != excepto && normalizar(it.nombre) == buscado }
}

enum class FiltroVentas(val texto: String, val pago: FormaPago? = null) {
    TODAS("Todas"),
    EFECTIVO("Efectivo", FormaPago.EFECTIVO),
    TRANSFERENCIA("Transferencia", FormaPago.TRANSFERENCIA),
    SIN_FACTURA("Sin factura"),
    ANULADAS("Anuladas"),
}

/** @param total cuántas coinciden en todas las páginas. */
data class PaginaVentas(val ventas: List<VentaConLineas>, val total: Int)

/** SQLite de Android 11 admite 999 valores por consulta; se deja margen para los demás parámetros. */
private const val MAXIMO_DE_NOMBRES = 900

class Repositorio(private val db: BaseDatos, private val ahora: () -> Long = System::currentTimeMillis) {

    val menu: Flow<Menu> =
        combine(db.menu().productos(), db.menu().categorias(), db.menu().tarifas(), db.menu().negocio()) { productos, categorias, tarifas, guardado ->
            val negocio = guardado ?: Negocio()
            val porCategoria = categorias.associateBy { it.id }
            val general = tarifas.first { it.id == negocio.tarifaId }
            val cero = tarifas.first { it.id == BaseDatos.TARIFA_0 }
            Menu(
                // Las consultas llegan por separado: se omite lo que aún no tenga su categoría.
                productos = productos.mapNotNull { p ->
                    porCategoria[p.categoriaId]?.let { ProductoMenu(p, it, if (llevaIva(negocio.iva, p.conIva)) general else cero) }
                },
                categorias = categorias,
                tarifaGeneral = general,
                modoIva = negocio.iva,
            )
        }

    suspend fun elegirIva(modo: ModoIva) = db.menu().guardar((db.menu().negocio().first() ?: Negocio()).copy(iva = modo))

    val haySinFacturar: Flow<Boolean> = db.ventas().haySinFacturar()

    /**
     * Una página de ventas desde una fecha, de la más reciente a la más antigua. Solo esa página ocupa memoria.
     * Un número busca esa venta; un texto, los productos que la componen.
     * Los nombres se comparan aquí porque SQLite no ignora las tildes.
     */
    fun ventas(desde: Long, pagina: Int, porPagina: Int, filtro: FiltroVentas = FiltroVentas.TODAS, busqueda: String = ""): Flow<PaginaVentas> = flow {
        val numero = busqueda.trim().toLongOrNull()
        val palabras = normalizar(busqueda).split(' ').filter { it.isNotBlank() }
        val buscando = palabras.isNotEmpty()
        val nombres = if (!buscando || numero != null) emptyList() else {
            db.ventas().nombresVendidos(desde).filter { n -> normalizar(n).let { t -> palabras.all { it in t } } }.take(MAXIMO_DE_NOMBRES)
        }
        val sinFactura = filtro == FiltroVentas.SIN_FACTURA
        val anuladas = filtro == FiltroVentas.ANULADAS
        emitAll(
            combine(
                db.ventas().pagina(desde, porPagina, pagina * porPagina, filtro.pago, sinFactura, anuladas, buscando, numero, nombres),
                db.ventas().contar(desde, filtro.pago, sinFactura, anuladas, buscando, numero, nombres),
            ) { ventas, total -> PaginaVentas(ventas, total) },
        )
    }.flowOn(Dispatchers.Default)

    fun resumenDesde(desde: Long): Flow<ResumenVentas> = db.ventas().resumen(desde)

    suspend fun guardar(producto: Producto) {
        require(producto.nombre.isNotBlank() && producto.precioCentavos > 0)
        db.menu().guardar(producto)
    }

    // SQLite de Android 11 admite 999 valores por consulta.
    suspend fun cambiarActivo(ids: Collection<String>, activo: Boolean) = ids.chunked(500).forEach { db.menu().cambiarActivo(it, activo) }

    suspend fun crearCategoria(nombre: String, dibujo: String = ""): Categoria {
        val categoria = Categoria(nuevoId(), nombre.trim(), db.menu().siguienteOrden(), dibujo)
        exigirNombreLibre(categoria)
        db.menu().insertar(categoria)
        return categoria
    }

    suspend fun actualizar(categoria: Categoria) {
        exigirNombreLibre(categoria)
        db.menu().actualizar(categoria)
    }

    private suspend fun exigirNombreLibre(categoria: Categoria) {
        require(categoria.nombre.isNotBlank() && !db.menu().listaCategorias().nombreUsado(categoria.nombre, categoria.id))
    }

    suspend fun registrarVenta(carrito: Carrito, pago: FormaPago, recibido: Long?): VentaConLineas {
        require(!carrito.vacio) { "No se registra una venta sin productos" }
        val desglose = desglosarIvaIncluido(carrito.lineas.map { ImporteGravado(it.total, it.item.tarifa.puntosBase) })
        val id = nuevoId()
        val venta = Venta(
            id = id,
            numero = 0, // lo asigna el DAO dentro de la transacción
            creadaEn = ahora(),
            formaPago = pago,
            recibidoCentavos = recibido,
            subtotalCentavos = desglose.subtotal,
            ivaCentavos = desglose.iva,
            totalCentavos = carrito.total,
        )
        val lineas = carrito.lineas.mapIndexed { i, l ->
            VentaLinea(
                ventaId = id,
                orden = i,
                productoId = l.item.producto.id,
                codigo = l.item.producto.codigo,
                nombre = l.item.producto.nombre,
                precioCentavos = l.item.producto.precioCentavos,
                cantidad = l.cantidad,
                puntosBaseIva = l.item.tarifa.puntosBase,
                codigoSriIva = l.item.tarifa.codigoSri,
                nota = l.nota,
            )
        }
        return db.ventas().registrar(venta, lineas)
    }

    suspend fun anular(ventaId: String, motivo: String): Boolean {
        require(motivo.isNotBlank())
        return db.ventas().anular(ventaId, motivo.trim(), ahora()) == 1
    }

    suspend fun unidadesVendidas(desde: Long, hasta: Long): Map<String, Int> =
        db.ventas().unidadesVendidas(desde, hasta).associate { it.productoId to it.unidades }

    /**
     * Carga productos de una planilla en la base local. Se usa para la puesta en marcha.
     * El IVA de la planilla no se usa: depende de lo elegido en Ajustes.
     * Un producto que ya existe se omite: importar dos veces no pisa los cambios hechos en la app.
     * Se reconoce por el código o, si la planilla no lo trae, por el nombre y la categoría.
     */
    suspend fun importar(filas: List<FilaProducto>): ResultadoImportacion {
        val guardadas = db.menu().listaCategorias()
        val categorias = guardadas.associateByTo(mutableMapOf()) { normalizar(it.nombre) }
        val nombreCategoria = guardadas.associate { it.id to it.nombre }
        val existentes = db.menu().productos().first()
        val codigosPrevios = existentes.mapTo(mutableSetOf()) { clave(it.codigo) }
        val nombresPrevios = existentes.mapTo(mutableSetOf()) { clave(it.nombre, nombreCategoria[it.categoriaId].orEmpty()) }
        val codigosNuevos = mutableSetOf<String>()
        val nombresNuevos = mutableSetOf<String>()
        // Los códigos que trae la planilla se apartan antes de generar los que faltan.
        val libres = codigosLibres(codigosPrevios + filas.map { clave(it.codigo) })
        var orden = db.menu().siguienteOrden()
        var omitidos = 0
        var repetidos = 0
        val nuevasCategorias = mutableListOf<Categoria>()
        val nuevos = mutableListOf<Producto>()

        // Las categorías más vendidas quedan primero.
        filas.groupBy { it.categoria }.entries.sortedByDescending { (_, f) -> f.sumOf { it.vendidos.toLong() } }.forEach { (nombre, grupo) ->
            grupo.forEach { f ->
                val conCodigo = f.codigo.isNotEmpty()
                val clave = if (conCodigo) clave(f.codigo) else clave(f.nombre, nombre)
                if (clave in (if (conCodigo) codigosPrevios else nombresPrevios)) { omitidos++; return@forEach }
                if (!(if (conCodigo) codigosNuevos else nombresNuevos).add(clave)) { repetidos++; return@forEach }
                // Se crea solo si trae algo nuevo: una categoría renombrada no reaparece vacía al importar otra vez.
                val categoria = categorias.getOrPut(normalizar(nombre)) { Categoria(nuevoId(), nombre, orden++).also { nuevasCategorias += it } }
                nuevos += Producto(
                    id = nuevoId(), codigo = if (conCodigo) f.codigo else libres.next(), nombre = f.nombre, descripcion = f.descripcion,
                    categoriaId = categoria.id, precioCentavos = f.precioCentavos,
                    dibujo = dibujoSugerido(nombre, f.nombre), activo = f.activo, vendidosPrevios = f.vendidos,
                )
            }
        }
        db.menu().cargarMenu(nuevasCategorias, nuevos)
        return ResultadoImportacion(nuevos.size, omitidos, repetidos)
    }

    suspend fun codigoLibre(): String = codigosLibres(db.menu().codigos().mapTo(mutableSetOf(), ::clave)).next()

    private fun codigosLibres(usados: Set<String>): Iterator<String> =
        generateSequence(1) { it + 1 }.map { "P" + it.toString().padStart(4, '0') }.filter { it !in usados }.iterator()

    /** «abc» y «ABC» son el mismo código, igual que en el formulario. */
    private fun clave(codigo: String) = codigo.trim().uppercase()
    private fun clave(nombre: String, categoria: String) = normalizar(nombre.trim()) + "|" + normalizar(categoria.trim())
}

/** @param omitidos ya estaban en la app. @param repetidos aparecen más de una vez en la planilla. */
data class ResultadoImportacion(val importados: Int, val omitidos: Int, val repetidos: Int = 0)

fun nuevoId(): String = UUID.randomUUID().toString()
