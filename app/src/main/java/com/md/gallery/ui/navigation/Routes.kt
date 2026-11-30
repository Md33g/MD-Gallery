package com.md.gallery.ui.navigation

object Routes {
    const val LIST = "list/{kind}?pick={pick}"
    fun list(kind: String, pick: Boolean = false) = "list/$kind?pick=$pick"
    const val MAP = "map"
    const val STORAGE = "storage"
    const val DUPLICATES = "duplicates"
    const val EDITOR = "editor/{id}"
    fun editor(id: Long) = "editor/$id"
    const val TRIM = "trim/{id}"
    fun trim(id: Long) = "trim/$id"
    const val COLLAGE = "collage/{ids}"
    fun collage(ids: List<Long>) = "collage/${ids.joinToString(",")}"
    val fullScreen = listOf("editor", "trim", "collage")
}
