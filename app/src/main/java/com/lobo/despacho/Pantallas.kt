@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.lobo.despacho
import androidx.compose.foundation.background

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

val Verde = Color(0xFF1E4536)
val Fondo = Color(0xFFF2F1EB)
val Tarjeta = Color(0xFFFBFAF6)
val Borde = Color(0xFFD9D8D0)
val Tinta = Color(0xFF16201B)
val Gris = Color(0xFF5A665F)

private val ES = Locale("es", "CO")
private fun hoy() = LocalDate.now(ZoneId.of("America/Bogota"))
private fun pesos(v: Long) = "$ " + NumberFormat.getIntegerInstance(ES).format(v)
private fun aviso(c: Context, m: String) = Toast.makeText(c, m, Toast.LENGTH_SHORT).show()

private val AYUDAS = listOf("Carga aérea", "Fruta", "Código interno", "Fruta", "Retorno", "Materiales", "Entre fincas",
    "Puerto", "Carga general", "Flor de corte", "Sin clasificar", "Material vegetal", "Tiempo de espera", "Plantas")
private val ICONOS = mapOf(
    "AEROPUERTO" to Icons.Outlined.Flight, "ARANDANOS" to Icons.Outlined.Spa,
    "BM" to Icons.Outlined.Warehouse, "CEREZO" to Icons.Outlined.Business, "CERESO" to Icons.Outlined.Business,
    "DEVOLUCION" to Icons.Outlined.Undo, "INSUMOS" to Icons.Outlined.Inventory2,
    "INTERFINCAS" to Icons.Outlined.Route, "MARITIMO" to Icons.Outlined.DirectionsBoat,
    "MERCANCIA" to Icons.Outlined.LocalShipping, "ORQUIDEAS" to Icons.Outlined.LocalFlorist,
    "OTROS" to Icons.Outlined.MoreHoriz, "PROPAGACION" to Icons.Outlined.Grass,
    "STAND BYE" to Icons.Outlined.PauseCircle, "UNIPLANTAS" to Icons.Outlined.Yard)
private fun iconoServicio(codigo: String) = ICONOS[codigo.uppercase()] ?: Icons.Outlined.LocalShipping

@Composable
private fun Caja(modifier: Modifier = Modifier.fillMaxWidth(), contenido: @Composable ColumnScope.() -> Unit) =
    Surface(modifier, RoundedCornerShape(28.dp), Tarjeta, border = BorderStroke(1.dp, Borde)) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp), content = contenido)
    }

@Composable
private fun Titulo(t: String, sub: String) = Column {
    Text(t, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    Text(sub, color = Gris, fontSize = 14.sp)
}

@Composable
private fun Cabecera() = Column {
    val f = hoy().format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMM", ES)).replaceFirstChar { it.uppercase() }
    Text(f, color = Gris, fontSize = 14.sp)
    Text("Despacho", fontSize = 32.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun Boton(t: String, activo: Boolean = true, alPulsar: () -> Unit) =
    Button(alPulsar, Modifier.fillMaxWidth().height(48.dp), activo, RoundedCornerShape(12.dp)) { Text(t) }

@Composable
private fun Campo(valor: String, etiqueta: String, tipo: KeyboardType = KeyboardType.Text, cambia: (String) -> Unit) =
    OutlinedTextField(valor, cambia, Modifier.fillMaxWidth(), label = { Text(etiqueta) },
        keyboardOptions = KeyboardOptions(keyboardType = tipo), shape = RoundedCornerShape(12.dp))

@Composable
private fun Pastilla(t: String, activa: Boolean, alPulsar: () -> Unit) =
    Surface(alPulsar, shape = RoundedCornerShape(50), color = if (activa) Verde else Tarjeta,
        border = BorderStroke(1.dp, if (activa) Verde else Borde)) {
        Text(t, Modifier.padding(horizontal = 16.dp, vertical = 9.dp), color = if (activa) Color.White else Tinta)
    }

@Composable
private fun Vinculo(a: Almacen, listo: () -> Unit) {
    val ctx = LocalContext.current
    var placa by remember { mutableStateOf("") }
    var tel by remember { mutableStateOf("") }
    Campo(placa, "Placa") { placa = it.uppercase().filter(Char::isLetterOrDigit) }
    Campo(tel, "Teléfono", KeyboardType.Phone) { tel = it.filter(Char::isDigit) }
    Boton("Guardar placa") {
        if (PLACA.matches(placa) && TELEFONO.matches(tel)) {
            a.vincular(placa, tel); placa = ""; tel = ""; listo()
        } else aviso(ctx, "Revisa placa o teléfono")
    }
}

@Composable
private fun Confirmar(titulo: String, texto: String, si: () -> Unit, no: () -> Unit) =
    AlertDialog(onDismissRequest = no, title = { Text(titulo) }, text = { Text(texto) },
        confirmButton = { TextButton(si) { Text("Confirmar") } },
        dismissButton = { TextButton(no) { Text("Volver") } })

@Composable
fun Registrar(a: Almacen, usuario: PerfilAutenticado) {
    val ctx = LocalContext.current
    val repo = remember { SupabaseDatos(ctx) }
    val scope = rememberCoroutineScope()

    var vehiculos by remember { mutableStateOf<List<VehiculoRemoto>>(emptyList()) }
    var servicios by remember { mutableStateOf<List<ServicioRemoto>>(emptyList()) }
    var vehiculoId by remember { mutableStateOf<String?>(null) }
    var elegirVehiculo by remember { mutableStateOf(false) }
    var cargando by remember { mutableStateOf(true) }
    var guardando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var servicio by remember { mutableStateOf<ServicioRemoto?>(null) }
    var ruta by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var tarifa by remember { mutableStateOf("") }
    var ayer by remember { mutableStateOf(false) }
    var revisar by remember { mutableStateOf(false) }

    val vehiculo = vehiculos.firstOrNull { it.id == vehiculoId }

    LaunchedEffect(usuario.id) {
        cargando = true
        error = null
        try {
            sincronizarPendientes(ctx, usuario.id)
            vehiculos = repo.obtenerVehiculos()
            servicios = repo.obtenerServicios()
            ColaPendientes.cachear(ctx, vehiculos, servicios)
            vehiculoId = vehiculos.firstOrNull()?.id
        } catch (e: Exception) {
            vehiculos = ColaPendientes.vehiculosCache(ctx)
            servicios = ColaPendientes.serviciosCache(ctx)
            vehiculoId = vehiculos.firstOrNull()?.id
            error = if (vehiculos.isEmpty()) (mensajeError(e))
                else "Sin conexión: puedes registrar y se subirá después."
        } finally {
            cargando = false
        }
    }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        Arrangement.spacedBy(14.dp)
    ) {
        Cabecera()

        Caja {
            Titulo(
                "Vehículo",
                "Selecciona el vehículo con el que realizarás el servicio."
            )

            if (usuario.rol == "admin") {
                Box {
                    TextButton(onClick = { elegirVehiculo = true }) {
                        Text(
                            vehiculo?.let { "${it.placa} · ${it.telefono}" }
                                ?: "Seleccionar vehículo"
                        )
                    }

                    DropdownMenu(
                        expanded = elegirVehiculo,
                        onDismissRequest = { elegirVehiculo = false }
                    ) {
                        vehiculos.forEach { v ->
                            DropdownMenuItem(
                                text = { Text("${v.placa} · ${v.telefono}") },
                                onClick = {
                                    vehiculoId = v.id
                                    elegirVehiculo = false
                                    servicio = null
                                }
                            )
                        }
                    }
                }
            } else {
                Text(
                    vehiculo?.let { "${it.placa} · ${it.telefono}" }
                        ?: "Vehículo no asignado",
                    color = if (vehiculo == null) Gris else Verde,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (cargando) {
                CircularProgressIndicator(color = Verde)
            }

            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = {
                    scope.launch {
                        cargando = true
                        error = null
                        try {
                            sincronizarPendientes(ctx, usuario.id)
                            vehiculos = repo.obtenerVehiculos()
                            servicios = repo.obtenerServicios()
                            ColaPendientes.cachear(ctx, vehiculos, servicios)
                            vehiculoId = vehiculos.firstOrNull()?.id
                        } catch (e: Exception) {
                            error = mensajeError(e)
                        } finally {
                            cargando = false
                        }
                    }
                }) {
                    Text("Reintentar")
                }
            }

            if (!cargando && vehiculos.isEmpty() && error == null) {
                Text(
                    if (usuario.rol == "admin")
                        "Todavía no hay vehículos activos. Registra uno desde Flota."
                    else
                        "No tienes un vehículo activo asignado. Solicita al administrador que te asigne uno.",
                    color = Gris
                )
            }
        }

        val s = servicio

        if (s == null) {
            Titulo(
                "Nuevo servicio",
                "Elige la baldosa. Luego ruta, descripción y tarifa."
            )

            servicios.chunked(2).forEachIndexed { filaIndex, fila ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    fila.forEachIndexed { columna, item ->
                        val indice = filaIndex * 2 + columna
                        Surface(
                            onClick = {
                                if (vehiculo == null) {
                                    aviso(ctx, "Primero selecciona un vehículo")
                                } else {
                                    servicio = item
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(28.dp),
                            color = Tarjeta,
                            border = BorderStroke(1.dp, Borde)
                        ) {
                            Column(
                                Modifier.padding(14.dp),
                                Arrangement.spacedBy(4.dp)
                            ) {
Icon(iconoServicio(item.codigo), null, tint = Verde)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    nombreVisibleServicio(item.nombre),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    maxLines = 1
                                )
                                Text(
                                    AYUDAS.getOrNull(indice) ?: item.codigo,
                                    color = Gris,
                                    fontSize = 14.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (fila.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else {
            Caja {
                Text(s.nombre, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "${vehiculo?.placa.orEmpty()} · ${vehiculo?.telefono.orEmpty()}",
                    color = Gris
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pastilla("Hoy", !ayer) { ayer = false }
                    Pastilla("Ayer", ayer) { ayer = true }
                }

                Campo(ruta, "Ruta") { ruta = it }

                val frecuentes = remember(s.codigo) {
                    a.viajes()
                        .filter { it.servicio == s.codigo && !it.anulado }
                        .map { it.ruta }
                        .reversed()
                        .distinct()
                        .take(5)
                }

                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    Arrangement.spacedBy(8.dp)
                ) {
                    frecuentes.forEach {
                        Pastilla(it, ruta == it) { ruta = it }
                    }
                }

                Campo(desc, "Descripción") { desc = it }
                Campo(tarifa, "Tarifa (pesos)", KeyboardType.Number) {
                    tarifa = it.filter(Char::isDigit).take(8)
                }

                val fecha = (if (ayer) hoy().minusDays(1) else hoy()).toString()

                Boton("Guardar servicio") {
                    if (vehiculo == null) {
                        aviso(ctx, "Selecciona un vehículo")
                    } else if (ruta.trim().length < 2 || tarifa.toLongOrNull() == null) {
                        aviso(ctx, "Falta ruta o tarifa")
                    } else {
                        revisar = true
                    }
                }

                if (revisar) {
                    Confirmar(
                        "Revisa el viaje",
                        "${nombreVisibleServicio(s.nombre)}\n$fecha · ${vehiculo?.placa}\n${ruta.trim()}\n${pesos(tarifa.toLong())}",
                        si = {
                            val v = vehiculo
                            if (v != null && !guardando) {
                                scope.launch {
                                    guardando = true
                                    try {
                                        repo.guardarViaje(
                                            fecha = fecha,
                                            vehiculoId = v.id,
                                            servicioId = s.id,
                                            placa = v.placa,
                                            telefono = v.telefono,
                                            ruta = ruta.trim(),
                                            descripcion = desc.trim(),
                                            tarifa = tarifa.toLong()
                                        )

                                        a.guardar(
                                            Viaje(
                                                fecha,
                                                v.placa,
                                                v.telefono,
                                                s.codigo,
                                                ruta.trim(),
                                                desc.trim(),
                                                tarifa.toLong()
                                            )
                                        )

                                        revisar = false
                                        ruta = ""
                                        desc = ""
                                        tarifa = ""
                                        ayer = false
                                        servicio = null
                                        aviso(ctx, "Viaje guardado en Supabase")
                                    } catch (e: Exception) {
                                        val local = Viaje(fecha, v.placa, v.telefono, s.codigo,
                                            ruta.trim(), desc.trim(), tarifa.toLong(), pendiente = true)
                                        a.guardar(local)
                                        ColaPendientes.agregar(ctx, ViajePendiente(local.id, usuario.id,
                                            fecha, v.id, s.id, s.codigo, v.placa, v.telefono,
                                            ruta.trim(), desc.trim(), tarifa.toLong()))
                                        revisar = false; ruta = ""; desc = ""; tarifa = ""
                                        ayer = false; servicio = null
                                        aviso(ctx, "Sin conexión: viaje guardado en el teléfono, se subirá solo")
                                    } finally {
                                        guardando = false
                                    }
                                }
                            }
                        },
                        no = { revisar = false }
                    )
                }

                TextButton({ servicio = null }) {
                    Text("Cancelar")
                }
            }
        }
    }
}

@Composable
fun Matriz(a: Almacen, usuario: PerfilAutenticado) {
    val ctx = LocalContext.current
    val repo = remember { SupabaseDatos(ctx) }
    val scope = rememberCoroutineScope()
    var rango by remember { mutableStateOf("Hoy") }
    var filtro by remember { mutableStateOf("Todos") }
    var busca by remember { mutableStateOf("") }
    var viajes by remember { mutableStateOf<List<Viaje>>(emptyList()) }
    var cargando by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var porAnular by remember { mutableStateOf<Viaje?>(null) }
    var porBorrar by remember { mutableStateOf<Viaje?>(null) }

    suspend fun cargar() {
        sincronizarPendientes(ctx, usuario.id)
        val servicios = repo.obtenerServicios().associateBy { it.id }
        val pendientes = ColaPendientes.listar(ctx).filter { it.usuarioId == usuario.id }.map { v ->
            Viaje(v.fecha, v.placa, v.telefono, nombreVisibleServicio(v.servicio), v.ruta, v.descripcion, v.tarifa,
                false, v.localId, pendiente = true) }
        viajes = pendientes + repo.obtenerViajes().map { v ->
            Viaje(v.fecha, v.placa, v.telefono,
                nombreVisibleServicio(servicios[v.servicioId]?.codigo ?: "OTROS"),
                v.ruta, v.descripcion, v.tarifa, v.anulado, v.id)
        }
    }
    LaunchedEffect(usuario.id) {
        cargando = true; error = null
        try { cargar() } catch (e: Exception) {
            // Sin red se muestra lo guardado en este telefono, sin perder la pantalla
            viajes = ColaPendientes.listar(ctx).filter { it.usuarioId == usuario.id }.map { v -> Viaje(v.fecha, v.placa, v.telefono, nombreVisibleServicio(v.servicio), v.ruta, v.descripcion, v.tarifa, false, v.localId, pendiente = true) } + a.viajes().filter { local -> ColaPendientes.listar(ctx).none { it.localId == local.id } }; error = mensajeError(e)
        } finally { cargando = false }
    }
    porAnular?.let { v ->
        Confirmar("¿Anular este viaje?", "${v.servicio} · ${v.ruta} · ${pesos(v.tarifa)}",
            si = {
                porAnular = null
                scope.launch {
                    try { repo.anularViaje(v.id); a.anular(v.id); cargar(); aviso(ctx, "Viaje anulado") }
                    catch (e: Exception) { aviso(ctx, mensajeError(e)) }
                }
            }, no = { porAnular = null })
    }
    porBorrar?.let { v ->
        Confirmar("¿Borrar este pendiente?", "${v.servicio} · ${v.ruta} · ${pesos(v.tarifa)}\nTodavía no se ha subido, se perderá.",
            si = {
                porBorrar = null
                ColaPendientes.quitar(ctx, v.id)
                viajes = viajes.filter { it.id != v.id }
                aviso(ctx, "Pendiente borrado")
            }, no = { porBorrar = null })
    }
    val desde = hoy().minusDays(when (rango) { "Ayer" -> 1L; "7 días" -> 6L; "30 días" -> 29L; "Anulados" -> 399L; else -> 0L }).toString()
    val hasta = (if (rango == "Ayer") hoy().minusDays(1) else hoy()).toString()
    val lista = viajes.filter { v ->
        v.fecha in desde..hasta && v.anulado == (rango == "Anulados") &&
            (filtro == "Todos" || v.servicio == filtro) &&
            "${v.placa} ${v.ruta} ${v.telefono} ${v.descripcion}".contains(busca.trim(), true)
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Cabecera() }
        item { Titulo("Matriz de la operación", if (usuario.rol == "admin") "Todos los viajes registrados en Supabase." else "Tus viajes registrados en Supabase.") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                listOf("Hoy", "Ayer", "7 días", "30 días", "Anulados").forEach { Pastilla(it, rango == it) { rango = it } }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                (listOf("Todos") + SERVICIOS).forEach { Pastilla(it, filtro == it) { filtro = it } }
            }
        }
        item {
            OutlinedTextField(busca, { busca = it }, Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Buscar placa, ruta, teléfono o descripción") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) }, shape = RoundedCornerShape(14.dp))
        }
        if (cargando) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Verde) }
        error?.let { e -> item { Text(e, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Servicios" to "${lista.size}", "Placas" to "${lista.map { it.placa }.distinct().size}",
                    "Tarifas" to pesos(lista.sumOf { it.tarifa })).forEach { (t, v) ->
                    Caja(Modifier.weight(1f)) { Text(t, color = Gris, fontSize = 13.sp); Text(v, fontWeight = FontWeight.Bold) }
                }
            }
        }
        item { BotonesExportar(lista) }
        if (!cargando && lista.isEmpty()) item {
            Caja { Text("No hay servicios en este rango. Cuando guardas un viaje, aparece aquí.", color = Gris) }
        }
        items(lista.size, key = { lista[it].id }) { n ->
            val v = lista[n]
            Caja {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text(v.servicio, fontWeight = FontWeight.SemiBold)
                    Text(pesos(v.tarifa), fontWeight = FontWeight.Bold, color = Verde)
                }
                Text("${v.fecha} · ${v.placa} · ${v.telefono}", color = Gris, fontSize = 13.sp)
                Text(v.ruta, fontWeight = FontWeight.Medium)
                if (v.descripcion.isNotBlank()) Text(v.descripcion, color = Gris, fontSize = 13.sp)
                if (v.pendiente) Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Pendiente de subir", color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                    TextButton({ porBorrar = v }) { Text("Borrar", color = MaterialTheme.colorScheme.error) }
                } else if (!v.anulado) TextButton({ porAnular = v }) { Text("Anular", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun Flota(a: Almacen, usuario: PerfilAutenticado) {
    val ctx = LocalContext.current
    val repo = remember { SupabaseDatos(ctx) }
    val scope = rememberCoroutineScope()

    var vehiculos by remember { mutableStateOf<List<VehiculoRemoto>>(emptyList()) }
    var choferes by remember { mutableStateOf<List<ChoferRemoto>>(emptyList()) }

    var placa by remember { mutableStateOf("") }
    var telefono by remember { mutableStateOf("") }

    var cargando by remember { mutableStateOf(true) }
    var guardando by remember { mutableStateOf(false) }
    var procesandoId by remember { mutableStateOf<String?>(null) }
    var menuVehiculo by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var codigoGenerado by remember { mutableStateOf<String?>(null) }
    var choferPorCambiar by remember { mutableStateOf<ChoferRemoto?>(null) }

    suspend fun cargarDatos() {
        vehiculos = repo.obtenerVehiculos()
        choferes = repo.obtenerChoferes()
    }

    LaunchedEffect(usuario.id) {
        cargando = true
        error = null
        try {
            cargarDatos()
        } catch (e: Exception) {
            error = mensajeError(e)
        } finally {
            cargando = false
        }
    }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        Arrangement.spacedBy(12.dp)
    ) {
        Cabecera()
        Titulo(
            "Flota",
            "Registra vehículos y administra las asignaciones a los choferes."
        )

        Caja {
            Text("Registrar vehículo", fontWeight = FontWeight.SemiBold)

            Campo(placa, "Placa") {
                placa = it.uppercase().filter(Char::isLetterOrDigit)
            }

            Campo(telefono, "Teléfono", KeyboardType.Phone) {
                telefono = it.filter(Char::isDigit)
            }

            Boton("Registrar vehículo") {
                if (!PLACA.matches(placa) || !TELEFONO.matches(telefono)) {
                    aviso(ctx, "Revisa la placa o el teléfono")
                } else if (!guardando) {
                    scope.launch {
                        guardando = true
                        error = null
                        try {
                            repo.guardarVehiculo(placa, telefono, null)
                            placa = ""
                            telefono = ""
                            cargarDatos()
                            aviso(ctx, "Vehículo registrado en Supabase")
                        } catch (e: Exception) {
                            error = mensajeError(e)
                        } finally {
                            guardando = false
                        }
                    }
                }
            }
        }

        if (cargando) {
            CircularProgressIndicator(color = Verde)
        }

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = {
                scope.launch {
                    cargando = true
                    error = null
                    try {
                        cargarDatos()
                    } catch (e: Exception) {
                        error = mensajeError(e)
                    } finally {
                        cargando = false
                    }
                }
            }) {
                Text("Reintentar")
            }
        }

        if (!cargando && vehiculos.isEmpty() && error == null) {
            Text("Todavía no hay vehículos activos.", color = Gris)
        }

        vehiculos.forEach { v ->
            val choferActual = choferes.firstOrNull { it.id == v.choferId }

            val disponibles = choferes.filter { chofer ->
                chofer.activo && (
                    chofer.id == v.choferId ||
                    vehiculos.none { otro ->
                        otro.id != v.id && otro.choferId == chofer.id
                    }
                )
            }

            Caja {
                Text(v.placa, fontWeight = FontWeight.Bold)
                Text(v.telefono, color = Gris)

                if (v.choferId == null) {
                    Boton(
                        "Generar clave de activación",
                        activo = procesandoId == null
                    ) {
                        scope.launch {
                            procesandoId = "codigo-${v.id}"
                            error = null
                            try {
                                codigoGenerado =
                                    SupabaseActivacion.crearCodigo(ctx, v.id)
                            } catch (e: Exception) {
                                error = mensajeError(e)
                                    ?: "No se pudo generar la clave."
                            } finally {
                                procesandoId = null
                            }
                        }
                    }
                }

                Text(
                    choferActual?.nombre ?: "Sin chofer asignado",
                    color = if (choferActual == null) Gris else Verde
                )

                if (choferActual != null) {
                    Text(
                        if (choferActual.activo)
                            "Acceso activo"
                        else
                            "Acceso desactivado",
                        color = if (choferActual.activo)
                            Verde
                        else
                            MaterialTheme.colorScheme.error
                    )

                    TextButton(
                        enabled = procesandoId == null,
                        onClick = { choferPorCambiar = choferActual }
                    ) {
                        Text(
                            if (choferActual.activo)
                                "Desactivar acceso"
                            else
                                "Activar acceso"
                        )
                    }
                }

                Box {
                    TextButton(
                        enabled = procesandoId == null,
                        onClick = { menuVehiculo = v.id }
                    ) {
                        Text(
                            if (choferActual == null)
                                "Asignar chofer"
                            else
                                "Cambiar chofer"
                        )
                    }

                    DropdownMenu(
                        expanded = menuVehiculo == v.id,
                        onDismissRequest = { menuVehiculo = null }
                    ) {
                        if (disponibles.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("No hay choferes disponibles") },
                                enabled = false,
                                onClick = {}
                            )
                        }

                        disponibles.forEach { chofer ->
                            DropdownMenuItem(
                                text = { Text(chofer.nombre) },
                                onClick = {
                                    menuVehiculo = null
                                    scope.launch {
                                        procesandoId = v.id
                                        error = null
                                        try {
                                            repo.actualizarAsignacionVehiculo(
                                                v.id,
                                                chofer.id
                                            )
                                            cargarDatos()
                                            aviso(ctx, "Vehículo asignado correctamente")
                                        } catch (e: Exception) {
                                            error = mensajeError(e)
                                                ?: "No se pudo asignar el vehículo."
                                        } finally {
                                            procesandoId = null
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                if (choferActual != null) {
                    TextButton(
                        enabled = procesandoId == null,
                        onClick = {
                            scope.launch {
                                procesandoId = v.id
                                error = null
                                try {
                                    repo.actualizarAsignacionVehiculo(v.id, null)
                                    cargarDatos()
                                    aviso(ctx, "Asignación revocada")
                                } catch (e: Exception) {
                                    error = mensajeError(e)
                                        ?: "No se pudo revocar la asignación."
                                } finally {
                                    procesandoId = null
                                }
                            }
                        }
                    ) {
                        Text("Revocar asignación", color = MaterialTheme.colorScheme.error)
                    }
                }

                if (
                    procesandoId == v.id ||
                    procesandoId == "codigo-${v.id}" ||
                    procesandoId == "chofer-${choferActual?.id}"
                ) {
                    CircularProgressIndicator(color = Verde)
                }
            }
        }
    }

    codigoGenerado?.let { codigo ->
        AlertDialog(
            onDismissRequest = { codigoGenerado = null },
            title = { Text("Clave de activación") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Comparte esta clave con el chofer. Tiene una vigencia de 7 días y solo puede utilizarse una vez."
                    )
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(
                            codigo,
                            fontWeight = FontWeight.Bold,
                            color = Verde
                        )
                    }
                    Text(
                        "Si generas otra clave, la anterior sin usar quedará revocada.",
                        color = Gris
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { codigoGenerado = null }) {
                    Text("Cerrar")
                }
            }
        )
    }

    choferPorCambiar?.let { chofer ->
        Confirmar(
            titulo = if (chofer.activo)
                "¿Desactivar acceso?"
            else
                "¿Activar acceso?",
            texto = if (chofer.activo)
                "El chofer no podrá ingresar. Su asignación e historial se conservarán."
            else
                "El chofer podrá volver a ingresar. Su asignación e historial se conservarán.",
            si = {
                choferPorCambiar = null
                scope.launch {
                    procesandoId = "chofer-${chofer.id}"
                    error = null
                    try {
                        SupabaseActivacion.cambiarAccesoChofer(
                            ctx,
                            chofer.id,
                            !chofer.activo
                        )
                        cargarDatos()
                        aviso(
                            ctx,
                            if (chofer.activo)
                                "Acceso desactivado"
                            else
                                "Acceso activado"
                        )
                    } catch (e: Exception) {
                        error = mensajeError(e)
                            ?: "No se pudo cambiar el acceso."
                    } finally {
                        procesandoId = null
                    }
                }
            },
            no = { choferPorCambiar = null }
        )
    }
}


@Composable
fun PantallaLogin(
    procesando: Boolean,
    error: String?,
    alEntrar: (String, String) -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var modoActivacion by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    var placa by remember { mutableStateOf("") }
    var telefono by remember { mutableStateOf("") }
    var codigo by remember { mutableStateOf("") }
    var nombre by remember { mutableStateOf("") }
    var correoActivacion by remember { mutableStateOf("") }
    var claveActivacion by remember { mutableStateOf("") }

    var activando by remember { mutableStateOf(false) }
    var errorActivacion by remember { mutableStateOf<String?>(null) }

    Box(
        Modifier.fillMaxSize().background(Fondo),
        contentAlignment = androidx.compose.ui.Alignment.Center
    ) {
        Column(
            Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "DESPACHO",
                color = Verde,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                if (modoActivacion) "Activar cuenta" else "Bienvenido",
                color = Tinta,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                if (modoActivacion)
                    "Registra tus datos para vincular tu cuenta al vehículo autorizado."
                else
                    "Ingresa con tu cuenta autorizada de la empresa.",
                color = Gris
            )

            Caja {
                if (!modoActivacion) {
                    Campo(email, "Correo electrónico", KeyboardType.Email) {
                        email = it
                    }

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Contraseña") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    if (!error.isNullOrBlank()) {
                        Text(
                            error,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp
                        )
                    }

                    Boton(
                        if (procesando) "Ingresando..." else "Iniciar sesión",
                        activo = !procesando &&
                            email.isNotBlank() &&
                            password.isNotBlank()
                    ) {
                        alEntrar(email.trim(), password)
                    }

                    TextButton(
                        enabled = !procesando,
                        onClick = {
                            errorActivacion = null
                            modoActivacion = true
                        }
                    ) {
                        Text("¿Primera vez? Activar cuenta")
                    }

                    if (procesando) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = Verde
                        )
                    }
                } else {
                    Campo(placa, "Placa") {
                        placa = it.uppercase().filter(Char::isLetterOrDigit)
                    }

                    Campo(telefono, "Teléfono", KeyboardType.Phone) {
                        telefono = it.filter(Char::isDigit)
                    }

                    Campo(codigo, "Clave de activación") {
                        codigo = it.uppercase().filter { c ->
                            c.isLetterOrDigit() || c == '-'
                        }
                    }

                    Campo(nombre, "Nombre completo") {
                        nombre = it
                    }

                    Campo(
                        correoActivacion,
                        "Correo electrónico",
                        KeyboardType.Email
                    ) {
                        correoActivacion = it
                    }

                    OutlinedTextField(
                        value = claveActivacion,
                        onValueChange = { claveActivacion = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Crear contraseña") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    errorActivacion?.let {
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp
                        )
                    }

                    Boton(
                        if (activando) "Activando cuenta..." else "Activar cuenta",
                        activo = !activando &&
                            placa.isNotBlank() &&
                            telefono.isNotBlank() &&
                            codigo.isNotBlank() &&
                            nombre.isNotBlank() &&
                            correoActivacion.isNotBlank() &&
                            claveActivacion.length >= 8
                    ) {
                        if (!PLACA.matches(placa)) {
                            errorActivacion = "Revisa la placa."
                        } else if (!TELEFONO.matches(telefono)) {
                            errorActivacion = "Revisa el teléfono."
                        } else if (!android.util.Patterns.EMAIL_ADDRESS
                                .matcher(correoActivacion.trim()).matches()) {
                            errorActivacion = "Revisa el correo electrónico."
                        } else if (claveActivacion.length < 8) {
                            errorActivacion = "La contraseña debe tener al menos 8 caracteres."
                        } else {
                            scope.launch {
                                activando = true
                                errorActivacion = null
                                try {
                                    val mensaje = SupabaseActivacion.activarCuenta(
                                        placa,
                                        telefono,
                                        codigo,
                                        nombre,
                                        correoActivacion,
                                        claveActivacion
                                    )

                                    email = correoActivacion.trim()
                                    password = ""
                                    placa = ""
                                    telefono = ""
                                    codigo = ""
                                    nombre = ""
                                    correoActivacion = ""
                                    claveActivacion = ""
                                    modoActivacion = false

                                    aviso(ctx, mensaje)
                                } catch (e: Exception) {
                                    errorActivacion = e.message
                                        ?: "No se pudo activar la cuenta."
                                } finally {
                                    activando = false
                                }
                            }
                        }
                    }

                    if (activando) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = Verde
                        )
                    }

                    TextButton(
                        enabled = !activando,
                        onClick = {
                            errorActivacion = null
                            modoActivacion = false
                        }
                    ) {
                        Text("Volver al inicio de sesión")
                    }
                }
            }

            Text(
                "El acceso depende de tu cuenta y permisos asignados en Supabase.",
                color = Gris,
                fontSize = 12.sp
            )
        }
    }
}
