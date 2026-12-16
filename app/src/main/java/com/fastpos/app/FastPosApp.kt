package com.fastpos.app

import android.app.Application
import com.fastpos.app.datos.BaseDatos
import com.fastpos.app.datos.Repositorio

class FastPosApp : Application() {
    val repositorio: Repositorio by lazy { Repositorio(BaseDatos.crear(this)) }
}
