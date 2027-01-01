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
import kotlinx.coroutines.launch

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
        val colores = lightColorScheme(
            primary = Verde,
            background = Fondo,
            surface = Tarjeta,
            onSurface = Tinta,
            onBackground = Tinta,
            onSurfaceVariant = Gris,
            outline = Borde
        )

        setContent {
            MaterialTheme(colorScheme = colores) {
                var perfil by remember { mutableStateOf<PerfilAutenticado?>(null) }
                var cargando by remember { mutableStateOf(true) }
                var procesando by remember { mutableStateOf(false) }
                var error by remember { mutableStateOf<String?>(null) }
                var tab by rememberSaveable { mutableIntStateOf(0) }
                val scope = rememberCoroutineScope()

                LaunchedEffect(Unit) {
                    try {
                        perfil = SupabaseAuth.restaurarSesion(this@MainActivity)
                    } catch (e: Exception) {
                        error = e.message ?: "No se pudo restaurar la sesión."
                    } finally {
                        cargando = false
                    }
                }

                when {
                    cargando -> {
                        Box(
                            Modifier.fillMaxSize().background(Fondo),
                            contentAlignment = androidx.compose.ui.Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Verde)
                        }
                    }

                    perfil == null -> {
                        PantallaLogin(
                            procesando = procesando,
                            error = error,
                            alEntrar = { email, password ->
                                scope.launch {
                                    procesando = true
                                    error = null
                                    try {
                                        perfil = SupabaseAuth.iniciarSesion(
                                            this@MainActivity, email, password
                                        )
                                        tab = 0
                                    } catch (e: Exception) {
                                        error = e.message ?: "No se pudo iniciar sesión."
                                    } finally {
                                        procesando = false
                                    }
                                }
                            }
                        )
                    }

                    else -> {
                        val usuario = perfil!!
                        val esAdmin = usuario.rol == "admin"
                        val destinos = if (esAdmin) {
                            listOf(
                                Triple("Registrar", Icons.Outlined.GridView, 0),
                                Triple("Matriz", Icons.Outlined.TableChart, 1),
                                Triple("Flota", Icons.Outlined.LocalShipping, 2)
                            )
                        } else {
                            listOf(
                                Triple("Registrar", Icons.Outlined.GridView, 0),
                                Triple("Matriz", Icons.Outlined.TableChart, 1)
                            )
                        }

                        Scaffold(
                            bottomBar = {
                                NavigationBar(containerColor = Tarjeta) {
                                    destinos.forEach { (titulo, icono, indice) ->
                                        NavigationBarItem(
                                            selected = tab == indice,
                                            onClick = { tab = indice },
                                            icon = { Icon(icono, null) },
                                            label = { Text(titulo) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = Verde,
                                                selectedTextColor = Verde,
                                                indicatorColor = Tarjeta,
                                                unselectedIconColor = Gris,
                                                unselectedTextColor = Gris
                                            )
                                        )
                                    }
                                }
                            }
                        ) { pad ->
                            Column(
                                Modifier.fillMaxSize().padding(pad)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth()
                                        .background(Tarjeta)
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            usuario.nombre.ifBlank { "Usuario Despacho" },
                                            color = Tinta,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            if (esAdmin) "Administrador" else "Chofer",
                                            color = Gris,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    TextButton(
                                        enabled = !procesando,
                                        onClick = {
                                            scope.launch {
                                                procesando = true
                                                error = null
                                                try {
                                                    SupabaseAuth.cerrarSesion(this@MainActivity)
                                                    perfil = null
                                                    tab = 0
                                                } catch (e: Exception) {
                                                    // La sesión local se elimina en finally dentro de cerrarSesion.
                                                    perfil = null
                                                    tab = 0
                                                } finally {
                                                    procesando = false
                                                }
                                            }
                                        }
                                    ) {
                                        Text("Salir", color = Verde)
                                    }
                                }

                                Box(Modifier.fillMaxWidth().height(4.dp).background(Verde))

                                when (tab) {
                                    0 -> Registrar(almacen, usuario)
                                    1 -> Matriz(almacen)
                                    2 -> if (esAdmin) Flota(almacen, usuario) else Registrar(almacen, usuario)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
