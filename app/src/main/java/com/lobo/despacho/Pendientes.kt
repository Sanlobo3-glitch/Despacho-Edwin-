package com.lobo.despacho

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ViajePendiente(val localId: String, val usuarioId: String, val fecha: String,
    val vehiculoId: String, val servicioId: Int, val servicio: String, val placa: String,
    val telefono: String, val ruta: String, val descripcion: String, val tarifa: Long)

object ColaPendientes {
    private fun prefs(c: Context) = c.getSharedPreferences("despacho", Context.MODE_PRIVATE)
    fun listar(c: Context): List<ViajePendiente> {
        val a = JSONArray(prefs(c).getString("pendientes", "[]"))
        return List(a.length()) { i -> a.getJSONObject(i).run {
            ViajePendiente(optString("localId"), optString("usuarioId"), optString("fecha"),
                optString("vehiculoId"), optInt("servicioId"), optString("servicio"), optString("placa"),
                optString("telefono"), optString("ruta"), optString("descripcion"), optLong("tarifa")) } }
    }
    private fun guardarLista(c: Context, l: List<ViajePendiente>) {
        val a = JSONArray(); l.forEach { v -> a.put(JSONObject().put("localId", v.localId)
            .put("usuarioId", v.usuarioId).put("fecha", v.fecha).put("vehiculoId", v.vehiculoId)
            .put("servicioId", v.servicioId).put("servicio", v.servicio).put("placa", v.placa)
            .put("telefono", v.telefono).put("ruta", v.ruta).put("descripcion", v.descripcion)
            .put("tarifa", v.tarifa)) }
        prefs(c).edit().putString("pendientes", a.toString()).apply()
    }
    fun agregar(c: Context, v: ViajePendiente) {
        if (listar(c).none { it.localId == v.localId }) guardarLista(c, listar(c) + v)
    }
    fun quitar(c: Context, localId: String) = guardarLista(c, listar(c).filterNot { it.localId == localId })

    fun cachear(c: Context, vehiculos: List<VehiculoRemoto>, servicios: List<ServicioRemoto>) {
        val va = JSONArray(); vehiculos.forEach { va.put(JSONObject().put("id", it.id).put("placa", it.placa)
            .put("telefono", it.telefono).put("choferId", it.choferId ?: JSONObject.NULL).put("activo", it.activo)) }
        val sa = JSONArray(); servicios.forEach { sa.put(JSONObject().put("id", it.id).put("codigo", it.codigo)
            .put("nombre", it.nombre).put("orden", it.orden)) }
        prefs(c).edit().putString("cache_vehiculos", va.toString()).putString("cache_servicios", sa.toString()).apply()
    }
    fun vehiculosCache(c: Context): List<VehiculoRemoto> {
        val a = JSONArray(prefs(c).getString("cache_vehiculos", "[]"))
        return List(a.length()) { i -> a.getJSONObject(i).run { VehiculoRemoto(optString("id"), optString("placa"),
            optString("telefono"), if (isNull("choferId")) null else optString("choferId"), optBoolean("activo", true)) } }
    }
    fun serviciosCache(c: Context): List<ServicioRemoto> {
        val a = JSONArray(prefs(c).getString("cache_servicios", "[]"))
        return List(a.length()) { i -> a.getJSONObject(i).run { ServicioRemoto(optInt("id"), optString("codigo"),
            optString("nombre"), optInt("orden")) } }
    }
}

suspend fun sincronizarPendientes(c: Context, usuarioId: String): Int {
    val repo = SupabaseDatos(c); var subidos = 0
    for (v in ColaPendientes.listar(c).filter { it.usuarioId == usuarioId }) {
        try {
            repo.guardarViaje(v.fecha, v.vehiculoId, v.servicioId, v.placa, v.telefono, v.ruta, v.descripcion, v.tarifa)
            ColaPendientes.quitar(c, v.localId); subidos++
        } catch (e: Exception) { break }
    }
    return subidos
}

fun mensajeError(e: Exception): String {
    val t = (e.message ?: "").lowercase()
    return if (e is java.net.UnknownHostException || e is java.net.ConnectException ||
        e is java.net.SocketTimeoutException || "unable to resolve host" in t ||
        "no address associated" in t || "failed to connect" in t || "timeout" in t)
        "No hay conexión en este momento."
    else e.message ?: "Ocurrió un error. Inténtalo de nuevo."
}

fun nombreVisibleServicio(codigo: String) = if (codigo.equals("CEREZO", true)) "CERESO" else codigo
