package com.lobo.despacho

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Fondo.toArgb()
        window.navigationBarColor = Tarjeta.toArgb()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        val almacen = Almacen(this)
        val colores = lightColorScheme(primary = Verde, background = Fondo, surface = Tarjeta,
            onSurface = Tinta, onBackground = Tinta, onSurfaceVariant = Gris, outline = Borde)
        setContent {
            MaterialTheme(colorScheme = colores) {
                var tab by rememberSaveable { mutableStateOf(0) }
                Scaffold(bottomBar = {
                    NavigationBar(containerColor = Tarjeta) {
                        listOf("Registrar" to Icons.Outlined.GridView, "Matriz" to Icons.Outlined.TableChart,
                            "Flota" to Icons.Outlined.LocalShipping).forEachIndexed { i, (t, icono) ->
                            NavigationBarItem(selected = tab == i, onClick = { tab = i },
                                icon = { Icon(icono, null) }, label = { Text(t) },
                                colors = NavigationBarItemDefaults.colors(selectedIconColor = Verde,
                                    selectedTextColor = Verde, indicatorColor = Tarjeta,
                                    unselectedIconColor = Gris, unselectedTextColor = Gris))
                        }
                    }
                }) { pad ->
                    Column(Modifier.fillMaxSize().padding(pad)) {
                        Box(Modifier.fillMaxWidth().height(4.dp).background(Verde))
                        when (tab) {
                            0 -> Registrar(almacen)
                            1 -> Matriz(almacen)
                            else -> Flota(almacen)
                        }
                    }
                }
            }
        }
    }
}
