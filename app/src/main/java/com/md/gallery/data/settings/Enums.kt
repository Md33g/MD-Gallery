package com.md.gallery.data.settings

enum class ViewMode(val label: String) { GRID("Grid"), TIMELINE("Timeline"), LIST("List") }
enum class AspectMode(val label: String, val ratio: Float?) {
    SQUARE("Square", 1f), ORIGINAL("Original", null), R4_3("4:3", 4f / 3f), R16_9("16:9", 16f / 9f)
}
enum class DateStyle(val label: String) { ISO("ISO"), US("US"), EU("EU"), RELATIVE("Relative") }
enum class DoubleTapAction(val label: String) { RECENTS("Recents"), FAVORITES("Favorites"), SEARCH("Search") }
enum class HapticLevel(val label: String) { LIGHT("Light"), MEDIUM("Medium"), HEAVY("Heavy") }
enum class SlideTransition(val label: String) { FADE("Fade"), ZOOM("Zoom"), SLIDE("Slide") }
