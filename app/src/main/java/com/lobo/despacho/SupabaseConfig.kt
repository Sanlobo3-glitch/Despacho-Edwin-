package com.lobo.despacho

import com.lobo.despacho.BuildConfig

object SupabaseConfig {
    const val BASE_URL = "https://syimkusimtlfhrvcaflz.supabase.co"

    // Se carga desde local.properties. Nunca colocar aquí service_role ni sb_secret.
    val PUBLISHABLE_KEY: String
        get() = BuildConfig.SUPABASE_PUBLISHABLE_KEY

    fun validarConfiguracion() {
        check(PUBLISHABLE_KEY.isNotBlank()) {
            "Falta configurar supabase.publishableKey en local.properties"
        }
        check(!PUBLISHABLE_KEY.startsWith("sb_secret_") &&
              !PUBLISHABLE_KEY.contains("service_role", ignoreCase = true)) {
            "La aplicación Android no puede utilizar una clave secreta de Supabase"
        }
    }
}
