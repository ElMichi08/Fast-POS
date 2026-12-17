package com.fastpos.app.ui.componentes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Íconos de trazo del prototipo de la feria. */
object Iconos {
    val vender: ImageVector by lazy { trazo("vender", 2f, "M2.5 3.5h2.6l2.3 11.2a1.5 1.5 0 0 0 1.5 1.2h8.6a1.5 1.5 0 0 0 1.5-1.1L21 7.5H6", "M8.1,20a1.4,1.4 0 1,0 2.8,0a1.4,1.4 0 1,0 -2.8,0z", "M16.1,20a1.4,1.4 0 1,0 2.8,0a1.4,1.4 0 1,0 -2.8,0z") }
    val productos: ImageVector by lazy { trazo("productos", 2f, "M3 3h8.2l9.3 9.3a1.8 1.8 0 0 1 0 2.5l-5.7 5.7a1.8 1.8 0 0 1-2.5 0L3 11.2z", "M6.2,7.6a1.4,1.4 0 1,0 2.8,0a1.4,1.4 0 1,0 -2.8,0z") }
    val ventas: ImageVector by lazy { trazo("ventas", 2f, "M14 2.8H6.5A1.5 1.5 0 0 0 5 4.3v15.4a1.5 1.5 0 0 0 1.5 1.5h11a1.5 1.5 0 0 0 1.5-1.5V7.8z", "M14 2.8v5h5", "M8.5 13h7M8.5 17h5") }
    val facturas: ImageVector by lazy { trazo("facturas", 2f, "M5 3h14v18l-2.300-1.600L14.400 21 12 19.400 9.600 21l-2.300-1.600L5 21z", "M9 10.500l2.200 2.200L15.500 8.300") }
    val reloj: ImageVector by lazy { trazo("reloj", 2f, "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0z", "M12 7.500V12l3 2") }
    val estrella: ImageVector by lazy { trazo("estrella", 2f, "M12 3.200l2.700 5.500 6.100 .9-4.400 4.300 1 6.100-5.400-2.900-5.400 2.900 1-6.100L3.200 9.600l6.100-.9z") }
    val cuadricula: ImageVector by lazy { trazo("cuadricula", 2f, "M4 4h6v6H4z", "M14 4h6v6h-6z", "M4 14h6v6H4z", "M14 14h6v6h-6z") }
    val check: ImageVector by lazy { trazo("check", 2.6f, "M4.5 12.5 9.5 17.5 19.5 6.5") }
    val alerta: ImageVector by lazy { trazo("alerta", 2f, "M10.3 4.2 2.6 17.5A2 2 0 0 0 4.3 20.5h15.4a2 2 0 0 0 1.7-3L13.7 4.2a2 2 0 0 0-3.4 0z", "M12 9.5v4", "M12 17h.01") }
    val mas: ImageVector by lazy { trazo("mas", 2.6f, "M12 5v14M5 12h14") }
    val menos: ImageVector by lazy { trazo("menos", 2.6f, "M5 12h14") }
    val cerrar: ImageVector by lazy { trazo("cerrar", 2.4f, "M6 6l12 12M18 6 6 18") }
    val editar: ImageVector by lazy { trazo("editar", 2f, "M4 20h4L19 9a2.1 2.1 0 0 0-3-3L5 17z", "M14 7l3 3") }
    val basura: ImageVector by lazy { trazo("basura", 2f, "M4 7h16", "M9 7V4.5h6V7", "M6.5 7l1 13h9l1-13") }
    val transferencia: ImageVector by lazy { trazo("transferencia", 2f, "M8.5,2.5h7a2,2 0 0 1 2,2v15a2,2 0 0 1 -2,2h-7a2,2 0 0 1 -2,-2v-15a2,2 0 0 1 2,-2z", "M11 18h2") }
    val efectivo: ImageVector by lazy { trazo("efectivo", 2f, "M4.5,6h15a2,2 0 0 1 2,2v8a2,2 0 0 1 -2,2h-15a2,2 0 0 1 -2,-2v-8a2,2 0 0 1 2,-2z", "M9.4,12a2.6,2.6 0 1,0 5.2,0a2.6,2.6 0 1,0 -5.2,0z", "M6 9.5v5M18 9.5v5") }
    val buscar: ImageVector by lazy { trazo("buscar", 2.2f, "M4,10.5a6.5,6.5 0 1,0 13,0a6.5,6.5 0 1,0 -13,0z", "M15.5 15.5 20.5 20.5") }
    val luna: ImageVector by lazy { trazo("luna", 2f, "M20.5 14.5A8.5 8.5 0 1 1 9.5 3.5a7 7 0 0 0 11 11z") }
    val sol: ImageVector by lazy { trazo("sol", 2f, "M7.8,12a4.2,4.2 0 1,0 8.4,0a4.2,4.2 0 1,0 -8.4,0z", "M12 2.5v2.2M12 19.3v2.2M2.5 12h2.2M19.3 12h2.2M5.3 5.3l1.6 1.6M17.1 17.1l1.6 1.6M5.3 18.7l1.6-1.6M17.1 6.9l1.6-1.6") }
    val flecha: ImageVector by lazy { trazo("flecha", 2.6f, "M9 5l7 7-7 7") }
    val tarjeta: ImageVector by lazy { trazo("tarjeta", 2f, "M4.5,5h15a2,2 0 0 1 2,2v10a2,2 0 0 1 -2,2h-15a2,2 0 0 1 -2,-2v-10a2,2 0 0 1 2,-2z", "M2.5 9.5h19", "M6 15h4") }
    val nota: ImageVector by lazy { trazo("nota", 2f, "M4 4h16v12H9l-5 4z", "M8 8.5h8M8 12h5") }
    val importar: ImageVector by lazy { trazo("importar", 2f, "M12 3v11", "M7.5 9.5 12 14l4.5-4.5", "M4 16v4h16v-4") }

    val ajustes: ImageVector by lazy { trazo("ajustes", 2f, "M3.500 7h8.500M17 7h3.500M3.500 17h3.500M12 17h8.500", "M12 7a2.500 2.500 0 1 0 5 0a2.500 2.500 0 1 0-5 0z", "M7 17a2.500 2.500 0 1 0 5 0a2.500 2.500 0 1 0-5 0z") }
    val borrar: ImageVector by lazy { trazo("borrar", 2f, "M9 5h11v14H9l-6-7z", "M12.500 9.500l5 5M17.500 9.500l-5 5") }
    val ver: ImageVector by lazy { trazo("ver", 2f, "M2.500 12s3.500-6.500 9.500-6.500S21.500 12 21.500 12s-3.500 6.500-9.500 6.500S2.500 12 2.500 12z", "M9.200 12a2.800 2.800 0 1 0 5.600 0a2.800 2.800 0 1 0-5.600 0z") }
    val ocultar: ImageVector by lazy { trazo("ocultar", 2f, "M2.500 12s3.500-6.500 9.500-6.500S21.500 12 21.500 12s-3.500 6.500-9.500 6.500S2.500 12 2.500 12z", "M9.200 12a2.800 2.800 0 1 0 5.600 0a2.800 2.800 0 1 0-5.600 0z", "M4 4l16 16") }
    val firma: ImageVector by lazy { trazo("firma", 2f, "M7 11V7.500a5 5 0 0 1 10 0V11", "M4.500 11h15v10h-15z", "M12 15v2.500") }
    val correo: ImageVector by lazy { trazo("correo", 2f, "M3 5h18v14H3z", "M3.500 6l8.500 7 8.500-7") }
    val imprimir: ImageVector by lazy { trazo("imprimir", 2f, "M7 8V3h10v5", "M7 17H3.500V8h17v9H17", "M7 13.500h10V21H7z") }

    private fun trazo(nombre: String, grosor: Float, vararg trazos: String): ImageVector =
        ImageVector.Builder(nombre, 24.dp, 24.dp, 24f, 24f).apply {
            trazos.forEach {
                addPath(
                    pathData = addPathNodes(it), stroke = SolidColor(Color.Black), strokeLineWidth = grosor,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
}
