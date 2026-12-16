package com.fastpos.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fastpos.app.ui.AppPos
import com.fastpos.app.ui.PosViewModel
import com.fastpos.app.ui.tema.TemaFastPos

class MainActivity : ComponentActivity() {
    private val vm: PosViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val oscuro by vm.oscuro.collectAsStateWithLifecycle()
            val ligero by vm.ligero.collectAsStateWithLifecycle()
            LaunchedEffect(oscuro) {
                val barra = if (oscuro) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(barra, barra)
            }
            TemaFastPos(oscuro, ligero) { AppPos(vm) }
        }
    }
}
