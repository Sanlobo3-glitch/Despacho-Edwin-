package com.lobo.despacho

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class SupabaseHttpException(
    val statusCode: Int,
    message: String
) : IOException(message)

object SupabaseHttp {
    fun request(
        method: String,
        path: String,
        accessToken: String? = null,
        body: JSONObject? = null,
        prefer: String? = null
    ): String {
        SupabaseConfig.validarConfiguracion()

        val connection = (URL(SupabaseConfig.BASE_URL + path)
            .openConnection() as HttpURLConnection)

        try {
            connection.requestMethod = method
            connection.connectTimeout = 20000
            connection.readTimeout = 30000

            connection.setRequestProperty(
                "apikey",
                SupabaseConfig.PUBLISHABLE_KEY
            )
            connection.setRequestProperty("Accept", "application/json")

            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty(
                    "Content-Type",
                    "application/json; charset=utf-8"
                )
            }

            if (!accessToken.isNullOrBlank()) {
                connection.setRequestProperty(
                    "Authorization",
                    "Bearer $accessToken"
                )
            }

            if (!prefer.isNullOrBlank()) {
                connection.setRequestProperty("Prefer", prefer)
            }

            if (body != null) {
                connection.outputStream.use {
                    it.write(body.toString().toByteArray(Charsets.UTF_8))
                }
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val response = stream
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()

            if (code !in 200..299) {
                val detail = try {
                    val json = JSONObject(response)
                    json.optString("msg")
                        .ifBlank { json.optString("message") }
                        .ifBlank { json.optString("error_description") }
                        .ifBlank { json.optString("error") }
                } catch (_: Exception) {
                    ""
                }

                throw SupabaseHttpException(
                    code,
                    detail.ifBlank {
                        "Error de Supabase. Código HTTP $code."
                    }
                )
            }

            return response
        } finally {
            connection.disconnect()
        }
    }
}
