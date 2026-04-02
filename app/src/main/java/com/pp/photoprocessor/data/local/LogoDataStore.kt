package com.pp.photoprocessor.data.local

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pp.photoprocessor.domain.model.LogoItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.logoDataStore: DataStore<Preferences> by preferencesDataStore(name = "logo_store")

class LogoDataStore(private val context: Context) {

    private val logosKey = stringPreferencesKey("logos")

    val logos: Flow<List<LogoItem>> = context.logoDataStore.data.map { preferences ->
        val json = preferences[logosKey] ?: "[]"
        parseLogos(json)
    }

    suspend fun addLogo(name: String, uri: Uri) {
        context.logoDataStore.edit { preferences ->
            val currentJson = preferences[logosKey] ?: "[]"
            val logos = parseLogos(currentJson).toMutableList()
            val newLogo = LogoItem(
                id = System.currentTimeMillis().toString(),
                name = name,
                uri = uri
            )
            logos.add(newLogo)
            preferences[logosKey] = serializeLogos(logos)
        }
    }

    suspend fun removeLogo(id: String) {
        context.logoDataStore.edit { preferences ->
            val currentJson = preferences[logosKey] ?: "[]"
            val logos = parseLogos(currentJson).toMutableList()
            logos.removeAll { it.id == id }
            preferences[logosKey] = serializeLogos(logos)
        }
    }

    private fun parseLogos(json: String): List<LogoItem> {
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { i ->
                val obj = array.getJSONObject(i)
                LogoItem(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    uri = Uri.parse(obj.getString("uri"))
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun serializeLogos(logos: List<LogoItem>): String {
        val array = JSONArray()
        logos.forEach { logo ->
            val obj = JSONObject().apply {
                put("id", logo.id)
                put("name", logo.name)
                put("uri", logo.uri.toString())
            }
            array.put(obj)
        }
        return array.toString()
    }
}
