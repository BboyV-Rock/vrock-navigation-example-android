package com.vrock.navigationexample

import android.content.Context
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal data class OsrmDemoSettings(
    val endpoint: String,
    val query: String,
) {
    val isValid: Boolean
        get() = endpoint.trim().toHttpUrlOrNull() != null

    val customQuery: Map<String, String>
        get() {
            val url = HttpUrl.Builder()
                .scheme("https")
                .host("example.test")
                .encodedQuery(query.trim().ifBlank { null })
                .build()
            return url.queryParameterNames.filter(String::isNotBlank).associateWith { name ->
                url.queryParameterValues(name).last().orEmpty()
            }
        }

    fun save(context: Context) {
        context.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE).edit()
            .putString(EndpointKey, endpoint.trim())
            .putString(QueryKey, query.trim())
            .apply()
    }

    companion object {
        private const val PreferencesName = "osrm_demo"
        private const val EndpointKey = "endpoint"
        private const val QueryKey = "query"
        private const val PublicEndpoint = "https://routing.openstreetmap.de/routed-car/"

        fun load(context: Context): OsrmDemoSettings {
            val preferences = context.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
            return OsrmDemoSettings(
                endpoint = preferences.getString(EndpointKey, PublicEndpoint) ?: PublicEndpoint,
                query = preferences.getString(QueryKey, "").orEmpty(),
            )
        }
    }
}
