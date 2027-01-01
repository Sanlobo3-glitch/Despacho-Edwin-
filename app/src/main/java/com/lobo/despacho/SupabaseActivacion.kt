package com.lobo.despacho

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

object SupabaseActivacion {

    private const val FUNCION = "/functions/v1/despacho-activacion"

    suspend fun activarCuenta(
        placa: String,
        telefono: String,
        codigo: String,
        nombre: String,
        email: String,
        password: String
    ): String = withContext(Dispatchers.IO) {

        val cuerpo = JSONObject().apply {
            put("action", "activate")
            put("plate", placa.trim().uppercase())
            put("phone", telefono.filter(Char::isDigit))
            put("code", codigo.trim().uppercase())
            put("name", nombre.trim())
            put("email", email.trim().lowercase())
            put("password", password)
        }

        val respuesta = SupabaseHttp.request(
            method = "POST",
            path = FUNCION,
            body = cuerpo
        )

        JSONObject(respuesta).optString(
            "message",
            "Cuenta activada correctamente."
        )
    }

    suspend fun crearCodigo(
        context: Context,
        vehiculoId: String
    ): String = withContext(Dispatchers.IO) {

        val perfil = SupabaseAuth.restaurarSesion(context)
            ?: throw IOException("Inicia sesión como administrador.")

        if (perfil.rol != "admin") {
            throw IOException("Solo un administrador puede generar códigos.")
        }

        val sesion = SupabaseSession.cargar(context)
            ?: throw IOException("No se encontró la sesión.")

        val cuerpo = JSONObject().apply {
            put("action", "create_code")
            put("vehicle_id", vehiculoId)
        }

        val respuesta = SupabaseHttp.request(
            method = "POST",
            path = FUNCION,
            accessToken = sesion.accessToken,
            body = cuerpo
        )

        val codigo = JSONObject(respuesta).optString("code")

        if (codigo.isBlank()) {
            throw IOException("Supabase no devolvió el código.")
        }

        codigo
    }

    suspend fun cambiarAccesoChofer(
        context: Context,
        choferId: String,
        activo: Boolean
    ) = withContext(Dispatchers.IO) {

        val perfil = SupabaseAuth.restaurarSesion(context)
            ?: throw IOException("Inicia sesión como administrador.")

        if (perfil.rol != "admin") {
            throw IOException("Solo un administrador puede cambiar el acceso.")
        }

        val sesion = SupabaseSession.cargar(context)
            ?: throw IOException("No se encontró la sesión.")

        val cuerpo = JSONObject().apply {
            put("action", "set_driver_active")
            put("user_id", choferId)
            put("active", activo)
        }

        SupabaseHttp.request(
            method = "POST",
            path = FUNCION,
            accessToken = sesion.accessToken,
            body = cuerpo
        )
    }
}
