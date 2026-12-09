package com.vukos.trening.data

import com.vukos.trening.json.JSONArray
import com.vukos.trening.platform.Prefs
import com.vukos.trening.resources.Res

/**
 * Uvozi free-exercise-db (composeResources/files/exercises.json, Unlicense) u Room pri prvom pokretanju.
 * Kad se JSON azurira, poveca se SEED_VERSION i nove vezbe se dodaju (postojece ostaju).
 */
object ExerciseSeed {
    private const val SEED_VERSION = 1
    private const val PREFS = "seed"

    @OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
    suspend fun ensureSeeded(dao: ExerciseDao) {
        val prefs = Prefs(PREFS)
        if (prefs.getInt("version", 0) >= SEED_VERSION && dao.builtInCount() > 0) return
        val json = Res.readBytes("files/exercises.json").decodeToString()
        dao.insertIgnore(parse(json))
        prefs.putInt("version", SEED_VERSION)
    }

    fun parse(json: String): List<Exercise> {
        val arr = JSONArray(json)
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            fun list(key: String): List<String> =
                o.optJSONArray(key)?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList()
            Exercise(
                id = o.getString("id"),
                name = o.getString("name"),
                primaryMuscle = list("primaryMuscles").firstOrNull() ?: "",
                secondaryMuscles = (list("primaryMuscles").drop(1) + list("secondaryMuscles")).joinToString(","),
                equipment = o.optString("equipment").takeUnless { it == "null" } ?: "",
                category = o.optString("category", "strength"),
                level = o.optString("level"),
                instructions = list("instructions").joinToString("\n"),
                imagePaths = list("images").joinToString(","),
                dirty = false,
            )
        }
    }
}
