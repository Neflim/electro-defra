package io.github.neflim.electrodefra

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import io.github.neflim.electrodefra.ui.App
import io.github.neflim.electrodefra.ui.ModoTema
import io.github.neflim.electrodefra.ui.Tema

class MainActivity : ComponentActivity() {
    private val vm: ElectroViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val oscuro = when (vm.modoTema) {
                ModoTema.Oscuro -> true
                ModoTema.Claro -> false
                ModoTema.Sistema -> isSystemInDarkTheme()
            }
            LaunchedEffect(oscuro) {
                val barra = if (oscuro) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barra, navigationBarStyle = barra)
            }
            Tema(oscuro = oscuro) { App(vm) }
        }
    }
}
