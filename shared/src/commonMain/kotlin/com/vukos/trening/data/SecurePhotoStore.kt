package com.vukos.trening.data

import com.vukos.trening.i18n.tr

/** Tri poze za slike tela. */
enum class Pose(val key: String, private val sr: String, private val en: String) {
    FRONT("front", "Spreda", "Front"),
    SIDE("side", "Bok", "Side"),
    BACK("back", "Leđa", "Back");

    val label: String get() = tr(sr, en)
}
