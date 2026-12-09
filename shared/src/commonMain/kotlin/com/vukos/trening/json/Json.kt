package com.vukos.trening.json

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray as KArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject as KObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/*
 * Mala zamena za org.json (radi i na iOS-u): isti nazivi metoda i ponasanje kao Android org.json
 * (getString/optString pretvaraju vrednost u tekst, put(key, null) brise kljuc...).
 */

class JSONException(message: String) : RuntimeException(message)

private fun toKotlinx(v: Any?): JsonElement = when (v) {
    null, JSONObject.NULL -> JsonNull
    is JSONObject -> KObject(v.map.mapValues { toKotlinx(it.value) })
    is JSONArray -> KArray(v.list.map { toKotlinx(it) })
    is String -> JsonPrimitive(v)
    is Boolean -> JsonPrimitive(v)
    is Int -> JsonPrimitive(v)
    is Long -> JsonPrimitive(v)
    is Double -> if (v == kotlin.math.floor(v) && !v.isInfinite() && kotlin.math.abs(v) < 1e15) JsonPrimitive(v.toLong()) else JsonPrimitive(v)
    is Float -> toKotlinx(v.toDouble())
    is Number -> JsonPrimitive(v)
    else -> JsonPrimitive(v.toString())
}

private fun fromKotlinx(e: JsonElement): Any? = when (e) {
    is JsonNull -> JSONObject.NULL
    is KObject -> JSONObject().also { o -> e.forEach { (k, v) -> o.map[k] = fromKotlinx(v) } }
    is KArray -> JSONArray().also { a -> e.forEach { a.list += fromKotlinx(it) } }
    is JsonPrimitive -> when {
        e.isString -> e.content
        e.booleanOrNull != null -> e.booleanOrNull
        e.longOrNull != null -> e.longOrNull!!.let { if (it in Int.MIN_VALUE..Int.MAX_VALUE) it.toInt() else it }
        else -> e.doubleOrNull ?: e.content
    }
}

private fun asString(v: Any?): String? = when (v) {
    null -> null
    JSONObject.NULL -> "null"
    is String -> v
    is Double -> if (v == kotlin.math.floor(v) && !v.isInfinite()) v.toLong().toString() else v.toString()
    else -> v.toString()
}

private fun asDouble(v: Any?): Double? = when (v) {
    is Number -> v.toDouble()
    is String -> v.toDoubleOrNull()
    else -> null
}

private fun asBoolean(v: Any?): Boolean? = when (v) {
    is Boolean -> v
    is String -> when (v.lowercase()) { "true" -> true; "false" -> false; else -> null }
    else -> null
}

class JSONObject() {
    internal val map: LinkedHashMap<String, Any?> = LinkedHashMap()

    constructor(json: String) : this() {
        val e = runCatching { Json.parseToJsonElement(json) }.getOrElse { throw JSONException(it.message ?: "Invalid JSON") }
        if (e !is KObject) throw JSONException("Not a JSON object")
        e.forEach { (k, v) -> map[k] = fromKotlinx(v) }
    }

    fun put(key: String, value: Any?): JSONObject {
        if (value == null) map.remove(key) else map[key] = value
        return this
    }
    fun putOpt(key: String, value: Any?): JSONObject = if (value == null) this else put(key, value)

    fun has(key: String) = map.containsKey(key)
    fun isNull(key: String) = map[key].let { it == null || it == NULL }
    fun opt(key: String): Any? = map[key]
    fun get(key: String): Any = map[key] ?: throw JSONException("JSONObject[\"$key\"] not found.")
    fun remove(key: String): Any? = map.remove(key)
    fun keys(): Iterator<String> = map.keys.toList().iterator()
    fun keySet(): Set<String> = map.keys
    fun length() = map.size
    fun names(): JSONArray? = if (map.isEmpty()) null else JSONArray().also { a -> map.keys.forEach { a.put(it) } }

    fun getString(key: String): String = asString(get(key))!!
    fun getInt(key: String): Int = asDouble(get(key))?.toInt() ?: throw JSONException("JSONObject[\"$key\"] is not a number.")
    fun getLong(key: String): Long = (get(key).let { if (it is Long || it is Int) (it as Number).toLong() else asDouble(it)?.toLong() })
        ?: throw JSONException("JSONObject[\"$key\"] is not a number.")
    fun getDouble(key: String): Double = asDouble(get(key)) ?: throw JSONException("JSONObject[\"$key\"] is not a number.")
    fun getBoolean(key: String): Boolean = asBoolean(get(key)) ?: throw JSONException("JSONObject[\"$key\"] is not a boolean.")
    fun getJSONObject(key: String): JSONObject = get(key) as? JSONObject ?: throw JSONException("JSONObject[\"$key\"] is not a JSONObject.")
    fun getJSONArray(key: String): JSONArray = get(key) as? JSONArray ?: throw JSONException("JSONObject[\"$key\"] is not a JSONArray.")

    fun optString(key: String, fallback: String = ""): String = asString(map[key]) ?: fallback
    fun optInt(key: String, fallback: Int = 0): Int = asDouble(map[key])?.toInt() ?: fallback
    fun optLong(key: String, fallback: Long = 0L): Long = map[key].let { if (it is Long || it is Int) (it as Number).toLong() else asDouble(it)?.toLong() } ?: fallback
    fun optDouble(key: String, fallback: Double = Double.NaN): Double = asDouble(map[key]) ?: fallback
    fun optBoolean(key: String, fallback: Boolean = false): Boolean = asBoolean(map[key]) ?: fallback
    fun optJSONObject(key: String): JSONObject? = map[key] as? JSONObject
    fun optJSONArray(key: String): JSONArray? = map[key] as? JSONArray

    override fun toString(): String = toKotlinx(this).toString()
    fun toString(@Suppress("UNUSED_PARAMETER") indent: Int): String = toString()

    companion object {
        /** Kao org.json JSONObject.NULL. (Skriveno od Swift-a: NULL je C makro u iOS zaglavlju.) */
        @OptIn(kotlin.experimental.ExperimentalObjCRefinement::class)
        @kotlin.native.HiddenFromObjC
        val NULL: Any = object { override fun toString() = "null"; override fun equals(other: Any?) = other == null || other === this; override fun hashCode() = 0 }
    }
}

class JSONArray() {
    internal val list: MutableList<Any?> = mutableListOf()

    constructor(json: String) : this() {
        val e = runCatching { Json.parseToJsonElement(json) }.getOrElse { throw JSONException(it.message ?: "Invalid JSON") }
        if (e !is KArray) throw JSONException("Not a JSON array")
        e.forEach { list += fromKotlinx(it) }
    }

    constructor(items: Collection<*>) : this() { items.forEach { list += it } }

    fun put(value: Any?): JSONArray { list += value ?: JSONObject.NULL; return this }
    fun put(index: Int, value: Any?): JSONArray {
        while (list.size <= index) list += JSONObject.NULL
        list[index] = value ?: JSONObject.NULL
        return this
    }
    fun length() = list.size
    fun opt(i: Int): Any? = list.getOrNull(i)
    fun get(i: Int): Any = list.getOrNull(i) ?: throw JSONException("JSONArray[$i] not found.")
    fun isNull(i: Int) = opt(i).let { it == null || it == JSONObject.NULL }
    fun remove(i: Int): Any? = if (i in list.indices) list.removeAt(i) else null

    fun getString(i: Int): String = asString(get(i))!!
    fun getInt(i: Int): Int = asDouble(get(i))?.toInt() ?: throw JSONException("JSONArray[$i] is not a number.")
    fun getLong(i: Int): Long = asDouble(get(i))?.toLong() ?: throw JSONException("JSONArray[$i] is not a number.")
    fun getDouble(i: Int): Double = asDouble(get(i)) ?: throw JSONException("JSONArray[$i] is not a number.")
    fun getBoolean(i: Int): Boolean = asBoolean(get(i)) ?: throw JSONException("JSONArray[$i] is not a boolean.")
    fun getJSONObject(i: Int): JSONObject = get(i) as? JSONObject ?: throw JSONException("JSONArray[$i] is not a JSONObject.")
    fun getJSONArray(i: Int): JSONArray = get(i) as? JSONArray ?: throw JSONException("JSONArray[$i] is not a JSONArray.")
    fun optString(i: Int, fallback: String = ""): String = asString(opt(i)) ?: fallback
    fun optInt(i: Int, fallback: Int = 0): Int = asDouble(opt(i))?.toInt() ?: fallback
    fun optDouble(i: Int, fallback: Double = Double.NaN): Double = asDouble(opt(i)) ?: fallback
    fun optJSONObject(i: Int): JSONObject? = opt(i) as? JSONObject
    fun optJSONArray(i: Int): JSONArray? = opt(i) as? JSONArray

    override fun toString(): String = toKotlinx(this).toString()
    fun toString(@Suppress("UNUSED_PARAMETER") indent: Int): String = toString()
}
