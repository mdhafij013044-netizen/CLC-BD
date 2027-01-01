package com.example.clcbd

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class HistoryItem(val expression: String, val result: String)

class HistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("clc_bd_history_prefs", Context.MODE_PRIVATE)
    private val key = "items_json"

    fun add(expression: String, result: String) {
        val current = getAll().toMutableList()
        current.add(0, HistoryItem(expression, result))
        val trimmed = current.take(100)
        val arr = JSONArray()
        trimmed.forEach {
            arr.put(JSONObject().apply {
                put("expr", it.expression)
                put("res", it.result)
            })
        }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    fun getAll(): List<HistoryItem> {
        val raw = prefs.getString(key, "[]") ?: "[]"
        val arr = JSONArray(raw)
        return List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            HistoryItem(obj.optString("expr"), obj.optString("res"))
        }
    }

    fun clear() {
        prefs.edit().remove(key).apply()
    }
}
