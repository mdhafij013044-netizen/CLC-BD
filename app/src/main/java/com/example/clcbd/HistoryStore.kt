package com.example.clcbd

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class HistoryItem(
    val expression: String,
    val result: String
)

class HistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("clc_bd_prefs", Context.MODE_PRIVATE)

    fun add(expression: String, result: String) {
        val list = getAll().toMutableList()
        list.add(0, HistoryItem(expression, result))
        val trimmed = list.take(50)
        val arr = JSONArray()
        trimmed.forEach { item ->
            arr.put(JSONObject().apply {
                put("expr", item.expression)
                put("res", item.result)
            })
        }
        prefs.edit().putString("history_json", arr.toString()).apply()
    }

    fun getAll(): List<HistoryItem> {
        val raw = prefs.getString("history_json", "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        HistoryItem(
                            expression = obj.optString("expr"),
                            result = obj.optString("res")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clear() {
        prefs.edit().remove("history_json").apply()
    }

    fun setBgPhotoUri(uri: String?) {
        prefs.edit().putString("bg_photo_uri", uri).apply()
    }

    fun getBgPhotoUri(): String? = prefs.getString("bg_photo_uri", null)

    fun setBgDim(alpha: Float) {
        prefs.edit().putFloat("bg_dim", alpha.coerceIn(0.25f, 0.92f)).apply()
    }

    fun getBgDim(): Float = prefs.getFloat("bg_dim", 0.65f)

    fun setBangla(enabled: Boolean) {
        prefs.edit().putBoolean("is_bangla", enabled).apply()
    }

    fun isBangla(): Boolean = prefs.getBoolean("is_bangla", true)
}
