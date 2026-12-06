package com.example.data.remote

import org.json.JSONArray
import org.json.JSONObject

internal fun JSONObject.colStr(key: String, default: String = ""): String {
    if (!has(key) || isNull(key)) return default
    val v = opt(key) ?: return default
    return if (v == JSONObject.NULL) default else v.toString()
}

internal fun JSONObject.colLong(key: String, default: Long = 0L): Long {
    if (!has(key) || isNull(key)) return default
    return when (val v = opt(key)) {
        is Number -> v.toLong()
        is String -> v.toLongOrNull() ?: v.toDoubleOrNull()?.toLong() ?: default
        else -> default
    }
}

internal fun JSONObject.colDouble(key: String, default: Double = 0.0): Double {
    if (!has(key) || isNull(key)) return default
    return when (val v = opt(key)) {
        is Number -> v.toDouble()
        is String -> v.toDoubleOrNull() ?: default
        else -> default
    }
}

internal fun JSONObject.colBool(key: String, default: Boolean = false): Boolean {
    if (!has(key) || isNull(key)) return default
    return when (val v = opt(key)) {
        is Boolean -> v
        is Number -> v.toInt() != 0
        is String -> when (v.lowercase()) {
            "true", "t", "1", "yes" -> true
            "false", "f", "0", "no" -> false
            else -> default
        }
        else -> default
    }
}

internal fun JSONObject.colJsonArray(key: String): JSONArray {
    if (!has(key) || isNull(key)) return JSONArray()
    val direct = optJSONArray(key)
    if (direct != null) return direct
    val raw = optString(key, "").trim()
    if (raw.startsWith("[")) {
        return try {
            JSONArray(raw)
        } catch (_: Exception) {
            JSONArray()
        }
    }
    return JSONArray()
}

internal fun JSONObject.colStringList(key: String): List<String> {
    val arr = colJsonArray(key)
    return buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val item = arr.opt(i)
            if (item != null && item != JSONObject.NULL) {
                add(item.toString())
            }
        }
    }
}

internal fun JSONObject.colLongList(key: String): List<Long> {
    val arr = colJsonArray(key)
    return buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            when (val item = arr.opt(i)) {
                is Number -> add(item.toLong())
                is String -> item.toLongOrNull()?.let(::add)
            }
        }
    }
}

internal fun JSONObject.colDoubleList(key: String): List<Double> {
    val arr = colJsonArray(key)
    return buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            when (val item = arr.opt(i)) {
                is Number -> add(item.toDouble())
                is String -> item.toDoubleOrNull()?.let(::add)
            }
        }
    }
}
