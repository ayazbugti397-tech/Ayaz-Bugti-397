package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log

/**
 * Android implementation of localStorage specified by user:
 * localStorage.getItem(userQuery)
 * localStorage.setItem(userQuery, response)
 */
class LocalStorage(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("nomi_local_storage", Context.MODE_PRIVATE)

    fun getItem(key: String): String? {
        val normalized = key.trim().lowercase()
        val value = prefs.getString(normalized, null)
        if (value != null) {
            Log.d("NomiAsk", "इंटरनेट नहीं है, पर डेटा हमारे पास सेव है!")
        }
        return value
    }

    fun setItem(key: String, value: String) {
        val normalized = key.trim().lowercase()
        prefs.edit().putString(normalized, value).apply()
    }

    fun contains(key: String): Boolean {
        val normalized = key.trim().lowercase()
        return prefs.contains(normalized)
    }

    fun removeItem(key: String) {
        val normalized = key.trim().lowercase()
        prefs.edit().remove(normalized).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }
}
