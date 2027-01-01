package com.lobo.despacho

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.time.Instant

data class VehiculoRemoto(
    val id: String,
    val placa: String,
    val telefono: String,
    val choferId: String?,
    val activo: Boolean
)

data class ServicioRemoto(
    val id: Int,
    val codigo: String,
    val nombre: String,
    val orden: Int
)

data class ChoferRemoto(
    val id: String,
    val nombre: String,
    val activo: Boolean
)

data class ViajeRemoto(
    val id: String,
    val fecha: String,
    val vehiculoId: String,
    val creadoPor: String,
    val servicioId: Int,
    val placa: String,
    val telefono: String,
    val ruta: String,
    val descripcion: String,
    val tarifa: Long,
    val anulado: Boolean,
    val creadoEn: String
)

class SupabaseDatos(context: Context) {

    private val appContext = context.applicationContext

    private suspend fun tokenActual(): SesionSupabase {
        val perfil = SupabaseAuth.restaurarSesion(appContext)
            ?: throw IOException("La sesión ha caducado. Inicia sesión nuevamente.")

        val sesion = SupabaseSession.cargar(appContext)
            ?: throw IOException("No se encontró una sesión activa.")

        if (sesion.userId != perfil.id) {
            throw IOException("La sesión no corresponde al usuario autenticado.")
        }

        return sesion
    }

    private fun codificar(valor: String): String =
        URLEncoder.encode(valor, "UTF-8")

    suspend fun obtenerServicios(): List<ServicioRemoto> =
        withContext(Dispatchers.IO) {
            val sesion = tokenActual()

            val respuesta = SupabaseHttp.request(
                method = "GET",
                path = "/rest/v1/servicios?select=id,codigo,nombre,orden&order=orden.asc",
                accessToken = sesion.accessToken
            )

            val datos = JSONArray(respuesta)
            (0 until datos.length()).map { i ->
                val item = datos.getJSONObject(i)
                ServicioRemoto(
                    id = item.getInt("id"),
                    codigo = item.getString("codigo"),
                    nombre = item.getString("nombre"),
                    orden = item.getInt("orden")
                )
            }
        }

    suspend fun obtenerVehiculos(): List<VehiculoRemoto> =
        withContext(Dispatchers.IO) {
            val sesion = tokenActual()

            val respuesta = SupabaseHttp.request(
                method = "GET",
                path = "/rest/v1/vehiculos?select=id,placa,telefono,chofer_id,activo&activo=eq.true&order=placa.asc",
                accessToken = sesion.accessToken
            )

            val datos = JSONArray(respuesta)
            (0 until datos.length()).map { i ->
                val item = datos.getJSONObject(i)
                VehiculoRemoto(
                    id = item.getString("id"),
                    placa = item.getString("placa"),
                    telefono = item.getString("telefono"),
                    choferId = if (item.isNull("chofer_id")) null
                               else item.getString("chofer_id"),
                    activo = item.getBoolean("activo")
                )
            }
        }

    suspend fun obtenerChoferes(): List<ChoferRemoto> =
        withContext(Dispatchers.IO) {
            val sesion = tokenActual()

            val respuesta = SupabaseHttp.request(
                method = "GET",
                path = "/rest/v1/perfiles?select=id,nombre,activo&rol=eq.chofer&order=nombre.asc",
                accessToken = sesion.accessToken
            )

            val datos = JSONArray(respuesta)
            (0 until datos.length()).map { i ->
                val item = datos.getJSONObject(i)
                ChoferRemoto(
                    id = item.getString("id"),
                    nombre = item.optString("nombre").ifBlank {
                        "Chofer sin nombre"
                    },
                    activo = item.getBoolean("activo")
                )
            }
        }

    suspend fun obtenerViajes(): List<ViajeRemoto> =
        withContext(Dispatchers.IO) {
            val sesion = tokenActual()

            val respuesta = SupabaseHttp.request(
                method = "GET",
                path = "/rest/v1/viajes?select=id,fecha,vehiculo_id,creado_por,servicio_id,placa,telefono,ruta,descripcion,tarifa,anulado,creado_en&order=fecha.desc,creado_en.desc",
                accessToken = sesion.accessToken
            )

            val datos = JSONArray(respuesta)
            (0 until datos.length()).map { i ->
                val item = datos.getJSONObject(i)
                ViajeRemoto(
                    id = item.getString("id"),
                    fecha = item.getString("fecha"),
                    vehiculoId = item.getString("vehiculo_id"),
                    creadoPor = item.getString("creado_por"),
                    servicioId = item.getInt("servicio_id"),
                    placa = item.getString("placa"),
                    telefono = item.getString("telefono"),
                    ruta = item.getString("ruta"),
                    descripcion = item.optString("descripcion"),
                    tarifa = item.getLong("tarifa"),
                    anulado = item.getBoolean("anulado"),
                    creadoEn = item.getString("creado_en")
                )
            }
        }

    suspend fun guardarVehiculo(
        placa: String,
        telefono: String,
        choferId: String?
    ): VehiculoRemoto = withContext(Dispatchers.IO) {
        val sesion = tokenActual()

        val cuerpo = JSONObject().apply {
            put("placa", placa.trim().uppercase())
            put("telefono", telefono.trim())
            if (choferId == null) put("chofer_id", JSONObject.NULL)
            else put("chofer_id", choferId)
            put("activo", true)
        }

        val respuesta = SupabaseHttp.request(
            method = "POST",
            path = "/rest/v1/vehiculos",
            accessToken = sesion.accessToken,
            body = cuerpo,
            prefer = "return=representation"
        )

        val item = JSONArray(respuesta).getJSONObject(0)

        VehiculoRemoto(
            id = item.getString("id"),
            placa = item.getString("placa"),
            telefono = item.getString("telefono"),
            choferId = if (item.isNull("chofer_id")) null
                       else item.getString("chofer_id"),
            activo = item.getBoolean("activo")
        )
    }


    suspend fun actualizarAsignacionVehiculo(
        vehiculoId: String,
        choferId: String?
    ) = withContext(Dispatchers.IO) {
        val sesion = tokenActual()

        val cuerpo = JSONObject().apply {
            if (choferId == null) put("chofer_id", JSONObject.NULL)
            else put("chofer_id", choferId)
        }

        val respuesta = SupabaseHttp.request(
            method = "PATCH",
            path = "/rest/v1/vehiculos?id=eq.${codificar(vehiculoId)}",
            accessToken = sesion.accessToken,
            body = cuerpo,
            prefer = "return=representation"
        )

        if (JSONArray(respuesta).length() == 0) {
            throw IOException(
                "No se pudo actualizar la asignación. Comprueba los permisos."
            )
        }
    }

    suspend fun guardarViaje(
        fecha: String,
        vehiculoId: String,
        servicioId: Int,
        placa: String,
        telefono: String,
        ruta: String,
        descripcion: String,
        tarifa: Long
    ): ViajeRemoto = withContext(Dispatchers.IO) {
        val sesion = tokenActual()

        val cuerpo = JSONObject().apply {
            put("fecha", fecha)
            put("vehiculo_id", vehiculoId)
            put("creado_por", sesion.userId)
            put("servicio_id", servicioId)
            put("placa", placa)
            put("telefono", telefono)
            put("ruta", ruta)
            put("descripcion", descripcion)
            put("tarifa", tarifa)
        }

        val respuesta = SupabaseHttp.request(
            method = "POST",
            path = "/rest/v1/viajes",
            accessToken = sesion.accessToken,
            body = cuerpo,
            prefer = "return=representation"
        )

        val item = JSONArray(respuesta).getJSONObject(0)

        ViajeRemoto(
            id = item.getString("id"),
            fecha = item.getString("fecha"),
            vehiculoId = item.getString("vehiculo_id"),
            creadoPor = item.getString("creado_por"),
            servicioId = item.getInt("servicio_id"),
            placa = item.getString("placa"),
            telefono = item.getString("telefono"),
            ruta = item.getString("ruta"),
            descripcion = item.optString("descripcion"),
            tarifa = item.getLong("tarifa"),
            anulado = item.getBoolean("anulado"),
            creadoEn = item.getString("creado_en")
        )
    }

    suspend fun anularViaje(id: String): ViajeRemoto =
        withContext(Dispatchers.IO) {
            val sesion = tokenActual()

            val cuerpo = JSONObject().apply {
                put("anulado", true)
                put("anulado_por", sesion.userId)
                put("anulado_en", Instant.now().toString())
            }

            val respuesta = SupabaseHttp.request(
                method = "PATCH",
                path = "/rest/v1/viajes?id=eq.${codificar(id)}",
                accessToken = sesion.accessToken,
                body = cuerpo,
                prefer = "return=representation"
            )

            val datos = JSONArray(respuesta)
            if (datos.length() == 0) {
                throw IOException(
                    "No se pudo anular el viaje. Verifica los permisos o si ya fue anulado."
                )
            }

            val item = datos.getJSONObject(0)

            ViajeRemoto(
                id = item.getString("id"),
                fecha = item.getString("fecha"),
                vehiculoId = item.getString("vehiculo_id"),
                creadoPor = item.getString("creado_por"),
                servicioId = item.getInt("servicio_id"),
                placa = item.getString("placa"),
                telefono = item.getString("telefono"),
                ruta = item.getString("ruta"),
                descripcion = item.optString("descripcion"),
                tarifa = item.getLong("tarifa"),
                anulado = item.getBoolean("anulado"),
                creadoEn = item.getString("creado_en")
            )
        }
}
