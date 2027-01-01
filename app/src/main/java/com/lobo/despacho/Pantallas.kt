@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.lobo.despacho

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
private val ICONOS = listOf(Icons.Outlined.Flight, Icons.Outlined.Spa, Icons.Outlined.Warehouse, Icons.Outlined.Eco, Icons.Outlined.Undo,
    Icons.Outlined.Inventory2, Icons.Outlined.Route, Icons.Outlined.DirectionsBoat, Icons.Outlined.LocalShipping,
    Icons.Outlined.LocalFlorist, Icons.Outlined.MoreHoriz, Icons.Outlined.Grass, Icons.Outlined.PauseCircle, Icons.Outlined.Yard)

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
fun Registrar(a: Almacen) {
    val ctx = LocalContext.current
    var placa by remember { mutableStateOf(a.placa) }
    var abrir by remember { mutableStateOf(false) }
    var servicio by remember { mutableStateOf<String?>(null) }
    var ruta by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var tarifa by remember { mutableStateOf("") }
    var ayer by remember { mutableStateOf(false) }
    var revisar by remember { mutableStateOf(false) }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(14.dp)) {
        Cabecera()
        Caja {
            if (placa.isEmpty()) {
                Titulo("Vincula el turno", "La placa queda atada al teléfono. Este equipo recuerda el vehículo y cada servicio entra a la matriz de la operación.")
                if (abrir) Vinculo(a) { placa = a.placa } else Boton("Vincular placa") { abrir = true }
            } else {
                Titulo(placa, a.telefono)
                TextButton({ placa = ""; abrir = true }) { Text("Cambiar placa") }
            }
        }
        val s = servicio
        if (s == null) {
            Titulo("Nuevo servicio", "Elige la baldosa. Luego ruta, descripción y tarifa.")
            SERVICIOS.indices.chunked(2).forEach { fila ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    fila.forEach { i ->
                        Surface({
                            if (placa.isEmpty()) aviso(ctx, "Primero vincula la placa") else servicio = SERVICIOS[i]
                        }, Modifier.weight(1f), shape = RoundedCornerShape(28.dp), color = Tarjeta,
                            border = BorderStroke(1.dp, Borde)) {
                            Column(Modifier.padding(14.dp), Arrangement.spacedBy(4.dp)) {
                                Icon(ICONOS[i], null, tint = Verde)
                                Spacer(Modifier.height(6.dp))
                                Text(SERVICIOS[i], fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                                Text(AYUDAS[i], color = Gris, fontSize = 14.sp, maxLines = 1)
                            }
                        }
                    }
                    if (fila.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else {
            Caja {
                Text(s, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pastilla("Hoy", !ayer) { ayer = false }
                    Pastilla("Ayer", ayer) { ayer = true }
                }
                Campo(ruta, "Ruta") { ruta = it }
                val frecuentes = remember(s) {
                    a.viajes().filter { it.servicio == s && !it.anulado }.map { it.ruta }.reversed().distinct().take(5)
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                    frecuentes.forEach { Pastilla(it, ruta == it) { ruta = it } }
                }
                Campo(desc, "Descripción") { desc = it }
                Campo(tarifa, "Tarifa (pesos)", KeyboardType.Number) { t -> tarifa = t.filter(Char::isDigit).take(8) }
                val fecha = (if (ayer) hoy().minusDays(1) else hoy()).toString()
                Boton("Guardar servicio") {
                    if (ruta.trim().length < 2 || tarifa.toLongOrNull() == null) aviso(ctx, "Falta ruta o tarifa")
                    else revisar = true
                }
                if (revisar) Confirmar("Revisa el viaje",
                    "$s\n$fecha · $placa\n${ruta.trim()}\n${pesos(tarifa.toLong())}",
                    si = {
                        a.guardar(Viaje(fecha, placa, a.telefono, s, ruta.trim(), desc.trim(), tarifa.toLong()))
                        revisar = false; ruta = ""; desc = ""; tarifa = ""; ayer = false; servicio = null
                        aviso(ctx, "Guardado")
                    }, no = { revisar = false })
                TextButton({ servicio = null }) { Text("Cancelar") }
            }
        }
    }
}

@Composable
fun Matriz(a: Almacen) {
    val ctx = LocalContext.current
    var rango by remember { mutableStateOf("Hoy") }
    var filtro by remember { mutableStateOf("Todos") }
    var busca by remember { mutableStateOf("") }
    var viajes by remember { mutableStateOf(a.viajes()) }
    var porAnular by remember { mutableStateOf<Viaje?>(null) }
    porAnular?.let { v ->
        Confirmar("¿Anular este viaje?", "${v.servicio} · ${v.ruta} · ${pesos(v.tarifa)}",
            si = { a.anular(v.id); viajes = a.viajes(); porAnular = null }, no = { porAnular = null })
    }
    val desde = hoy().minusDays(when (rango) { "Ayer" -> 1L; "7 días" -> 6L; "30 días" -> 29L; "Anulados" -> 399L; else -> 0L }).toString()
    val hasta = (if (rango == "Ayer") hoy().minusDays(1) else hoy()).toString()
    val lista = viajes.filter { v ->
        v.fecha in desde..hasta && v.anulado == (rango == "Anulados") &&
            (filtro == "Todos" || v.servicio == filtro) &&
            "${v.placa} ${v.ruta} ${v.telefono}".contains(busca.trim(), true)
    }.reversed()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Cabecera() }
        item { Titulo("Matriz de la operación", "Fecha, placa, teléfono, servicio, ruta, descripción y tarifa. Por ahora, solo los viajes de este teléfono.") }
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
                placeholder = { Text("Buscar placa, ruta o teléfono") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) }, shape = RoundedCornerShape(14.dp))
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Servicios" to "${lista.size}", "Placas" to "${lista.map { it.placa }.distinct().size}",
                    "Tarifas" to pesos(lista.sumOf { it.tarifa })).forEach { (t, v) ->
                    Caja(Modifier.weight(1f)) { Text(t, color = Gris, fontSize = 13.sp); Text(v, fontWeight = FontWeight.Bold) }
                }
            }
        }
        item { BotonesExportar(lista) }
        if (lista.isEmpty()) item {
            Caja { Text("No hay servicios en este rango. Cuando guardas un viaje, aparece aquí.", color = Gris) }
        }
        items(lista.size) { n ->
            val v = lista[n]
            Caja {
                Text("${v.servicio} · ${pesos(v.tarifa)}", fontWeight = FontWeight.SemiBold)
                Text("${v.fecha} · ${v.placa} · ${v.telefono}", color = Gris, fontSize = 13.sp)
                Text("${v.ruta} ${v.descripcion}")
                if (!v.anulado) TextButton({ porAnular = v }) { Text("Anular") }
            }
        }
    }
}

@Composable
fun Flota(a: Almacen) {
    var flota by remember { mutableStateOf(a.flota()) }
    var actual by remember { mutableStateOf(a.placa) }
    val desde = hoy().minusDays(29).toString()
    val viajes = remember { a.viajes().filter { !it.anulado && it.fecha >= desde } }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp)) {
        Cabecera()
        Titulo("Flota", "Cada placa vive con un teléfono. Si la placa ya existe, el número se actualiza.")
        Caja { Vinculo(a) { flota = a.flota(); actual = a.placa } }
        flota.forEach { (p, t) ->
            val suyos = viajes.filter { it.placa == p }
            Caja {
                Text(p, fontWeight = FontWeight.Bold)
                Text(t, color = Gris)
                Text("${suyos.size} servicios en 30 días · ${pesos(suyos.sumOf { it.tarifa })}", color = Gris, fontSize = 13.sp)
                if (p == actual) Text("En este equipo", color = Verde)
                else TextButton({ a.vincular(p, t); actual = p }) { Text("Usar aquí") }
            }
        }
    }
}
