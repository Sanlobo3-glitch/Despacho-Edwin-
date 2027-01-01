package com.lobo.despacho

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

data class PerfilAutenticado(
    val id: String,
    val nombre: String,
    val rol: String,
    val activo: Boolean
)

object SupabaseAuth {
    suspend fun iniciarSesion(
        context: Context,
        email: String,
        password: String
    ): PerfilAutenticado = withContext(Dispatchers.IO) {
        require(email.isNotBlank()) { "Escribe el correo electrónico." }
        require(password.isNotBlank()) { "Escribe la contraseña." }

        val body = JSONObject()
            .put("email", email.trim())
            .put("password", password)

        val response = JSONObject(
            SupabaseHttp.request(
                method = "POST",
                path = "/auth/v1/token?grant_type=password",
                body = body
            )
        )

        val session = parseSession(response)
        val perfil = cargarPerfil(session)

        if (!perfil.activo) {
            throw IllegalStateException("La cuenta está desactivada. Contacta al administrador.")
        }

        SupabaseSession.guardar(context, session)
        perfil
    }

    suspend fun restaurarSesion(context: Context): PerfilAutenticado? =
        withContext(Dispatchers.IO) {
            var session = SupabaseSession.cargar(context) ?: return@withContext null

            if (session.expiresAt <= System.currentTimeMillis() + 60000L) {
                session = try {
                    renovar(session)
                } catch (e: Exception) {
                    SupabaseSession.borrar(context)
                    throw e
                }
            }

            val perfil = try {
                cargarPerfil(session)
            } catch (e: SupabaseHttpException) {
                if (e.statusCode == 401) SupabaseSession.borrar(context)
                throw e
            }

            if (!perfil.activo) {
                SupabaseSession.borrar(context)
                throw IllegalStateException("La cuenta está desactivada.")
            }

            SupabaseSession.guardar(context, session)
            perfil
        }

    suspend fun cerrarSesion(context: Context) = withContext(Dispatchers.IO) {
        val session = SupabaseSession.cargar(context)
        try {
            if (session != null) {
                SupabaseHttp.request(
                    method = "POST",
                    path = "/auth/v1/logout",
                    accessToken = session.accessToken
                )
            }
        } finally {
            SupabaseSession.borrar(context)
        }
    }

    private fun renovar(old: SesionSupabase): SesionSupabase {
        val body = JSONObject().put("refresh_token", old.refreshToken)
        val response = JSONObject(
            SupabaseHttp.request(
                method = "POST",
                path = "/auth/v1/token?grant_type=refresh_token",
                body = body
            )
        )
        return parseSession(response, old.userId)
    }

    private fun parseSession(
        json: JSONObject,
        fallbackUserId: String? = null
    ): SesionSupabase {
        val userId = json.optJSONObject("user")?.optString("id")
            ?.takeIf { !it.isNullOrBlank() }
            ?: fallbackUserId
            ?: throw IllegalStateException("Supabase no devolvió el identificador del usuario.")

        val access = json.optString("access_token")
        val refresh = json.optString("refresh_token")
        val expiresIn = json.optLong("expires_in", 3600L)

        check(access.isNotBlank() && refresh.isNotBlank()) {
            "Supabase no devolvió los tokens de sesión."
        }

        return SesionSupabase(
            userId = userId,
            accessToken = access,
            refreshToken = refresh,
            expiresAt = System.currentTimeMillis() + expiresIn * 1000L
        )
    }

    private fun cargarPerfil(session: SesionSupabase): PerfilAutenticado {
        val userId = URLEncoder.encode(session.userId, "UTF-8")
        val path = "/rest/v1/perfiles" +
            "?select=id,nombre,rol,activo&id=eq.$userId&limit=1"

        val rows = JSONArray(
            SupabaseHttp.request(
                method = "GET",
                path = path,
                accessToken = session.accessToken
            )
        )

        if (rows.length() == 0) {
            throw IllegalStateException("La cuenta no tiene un perfil registrado en Despacho.")
        }

        val row = rows.getJSONObject(0)
        val rol = row.optString("rol")

        if (rol != "admin" && rol != "chofer") {
            throw IllegalStateException("El perfil tiene un rol no reconocido.")
        }

        return PerfilAutenticado(
            id = row.getString("id"),
            nombre = row.optString("nombre"),
            rol = rol,
            activo = row.optBoolean("activo", false)
        )
    }
}
