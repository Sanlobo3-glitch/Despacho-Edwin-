package com.lobo.despacho

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

val SERVICIOS = listOf("AEROPUERTO", "ARANDANOS", "BM", "CERESO", "DEVOLUCION", "INSUMOS", "INTERFINCAS",
    "MARITIMO", "MERCANCIA", "ORQUIDEAS", "OTROS", "PROPAGACION", "STAND BYE", "UNIPLANTAS")
val PLACA = Regex("^[A-Z]{3}\\d{2,3}[A-Z]?$")
val TELEFONO = Regex("^[36]\\d{9}$")

data class Viaje(val fecha: String, val placa: String, val telefono: String, val servicio: String,
    val ruta: String, val descripcion: String, val tarifa: Long, val anulado: Boolean = false,
    val id: String = java.util.UUID.randomUUID().toString(), val creado: Long = System.currentTimeMillis(), val pendiente: Boolean = false)

class Almacen(context: Context) {
    private val p = context.getSharedPreferences("despacho", Context.MODE_PRIVATE)
    // Los viajes guardados antes no tenían identificador: se les asigna una sola vez
    init {
        val a = JSONArray(p.getString("viajes", "[]"))
        var cambio = false
        for (i in 0 until a.length()) a.getJSONObject(i).let {
            if (!it.has("id")) { it.put("id", java.util.UUID.randomUUID().toString()); cambio = true }
        }
        if (cambio) p.edit().putString("viajes", a.toString()).apply()
    }

    var placa: String
        get() = p.getString("placa", "")!!
        set(v) { p.edit().putString("placa", v).apply() }
    var telefono: String
        get() = p.getString("telefono", "")!!
        set(v) { p.edit().putString("telefono", v).apply() }

    fun viajes(): List<Viaje> {
        val a = JSONArray(p.getString("viajes", "[]"))
        return List(a.length()) { i ->
            a.getJSONObject(i).run {
                Viaje(optString("f"), optString("p"), optString("t"), optString("s"),
                    optString("r"), optString("d"), optLong("v"), optBoolean("x"),
                    optString("id").ifBlank { java.util.UUID.randomUUID().toString() }, optLong("c"))
            }
        }
    }

    fun guardar(x: Viaje) {
        val a = JSONArray(p.getString("viajes", "[]"))
        a.put(JSONObject().put("f", x.fecha).put("p", x.placa).put("t", x.telefono)
            .put("s", x.servicio).put("r", x.ruta).put("d", x.descripcion).put("v", x.tarifa)
            .put("id", x.id).put("c", x.creado))
        p.edit().putString("viajes", a.toString()).apply()
    }

    fun anular(id: String) {
        val a = JSONArray(p.getString("viajes", "[]"))
        for (i in 0 until a.length()) a.getJSONObject(i).let { if (it.optString("id") == id) it.put("x", true) }
        p.edit().putString("viajes", a.toString()).apply()
    }

    fun flota(): Map<String, String> {
        val o = JSONObject(p.getString("flota", "{}") ?: "{}")
        val actual = if (placa.isEmpty()) emptyMap() else mapOf(placa to telefono)
        return actual + o.keys().asSequence().associateWith { o.getString(it) }
    }

    fun vincular(nueva: String, tel: String) {
        val o = JSONObject(p.getString("flota", "{}") ?: "{}").put(nueva, tel)
        p.edit().putString("flota", o.toString()).apply()
        placa = nueva
        telefono = tel
    }
}
