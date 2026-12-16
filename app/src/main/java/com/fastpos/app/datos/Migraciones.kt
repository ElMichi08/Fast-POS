package com.fastpos.app.datos

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v4: hay más dibujos. Solo cambia los que puso el sistema; si el dueño eligió otro, se respeta. Las tablas no cambian. */
internal val masDibujos = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val cambios = mutableListOf<Pair<String, String>>()
        db.query("SELECT p.id, p.nombre, p.dibujo, c.nombre FROM producto p JOIN categoria c ON c.id = p.categoriaId").use { f ->
            while (f.moveToNext()) {
                val nombre = f.getString(1)
                val categoria = f.getString(3)
                if (f.getString(2) == sugeridoHastaV3(categoria, nombre)) cambios += f.getString(0) to dibujoSugerido(categoria, nombre)
            }
        }
        cambios.forEach { (id, dibujo) -> db.execSQL("UPDATE producto SET dibujo = ? WHERE id = ?", arrayOf(dibujo, id)) }
    }

    /** Copia de la regla anterior. No se actualiza: describe lo que ya está guardado. */
    private fun sugeridoHastaV3(categoria: String, nombre: String): String {
        val t = "$categoria $nombre".lowercase()
        fun hay(vararg p: String) = p.any { it in t }
        return when {
            hay("llevar", "domicilio") -> "llevar"
            hay("desayuno", "combo") -> "desayuno"
            hay("café", "cafe", "aromatica", "leche") -> "cafe"
            hay("batido", "jugo", "jarra", "limonada", "gaseosa", "agua", "cerveza", "bebida") -> "bebida"
            hay("bolon", "bolón", "majado", "tigrillo") -> "bolon"
            hay("encebollado", "sopa", "cazuela", "caldo") -> "sopa"
            hay("cangrejo") -> "cangrejo"
            hay("ceviche", "concha") -> "ceviche"
            hay("papi", "papas") -> "papas"
            hay("camaron", "camarón", "langosta", "langostino") -> "camaron"
            hay("pescado", "pargo", "picadita") -> "pescado"
            hay("huevo") -> "huevo"
            else -> "plato"
        }
    }
}
