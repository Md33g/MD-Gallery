package com.md.gallery.data.settings

import com.md.gallery.data.media.SortOrder

data class UiSettings(
    // Appearance
    val viewMode: ViewMode = ViewMode.GRID,
    val gridColumns: Int = 3,
    val gridSpacingDp: Int = 2,
    val thumbCornerDp: Int = 4,
    val aspect: AspectMode = AspectMode.SQUARE,
    val showFilenames: Boolean = false,
    val showFileSize: Boolean = false,
    val dateStyle: DateStyle = DateStyle.US,
    val sort: SortOrder = SortOrder.NEWEST,
    // Bottom bar
    val barFloating: Boolean = true,
    val barAutoHide: Boolean = true,
    val barLabels: Boolean = true,
    val barHaptics: Boolean = true,
    val hapticLevel: HapticLevel = HapticLevel.MEDIUM,
    val barTranslucent: Boolean = true,
    val barHeightDp: Int = 64,
    val barCornerDp: Int = 32,
    val doubleTap: DoubleTapAction = DoubleTapAction.RECENTS,
    val tabOrder: List<String> = listOf("Photos", "Albums", "Search", "Vault", "Discover", "Settings"),
    val hiddenTabs: Set<String> = emptySet(),
    // Viewer
    val zoomTarget: Int = 2,
    val swipeDismiss: Boolean = true,
    val gestureRotation: Boolean = false,
    val volumeNav: Boolean = false,
    val keepScreenOn: Boolean = true,
    val autoplayVideo: Boolean = true,
    val loopVideo: Boolean = false,
    val playbackSpeed: Float = 1f,
    val slideshowSec: Int = 3,
    val slideshowTransition: SlideTransition = SlideTransition.FADE,
    val hiddenActions: Set<String> = emptySet(),
    // Privacy
    val biometric: Boolean = false,
    val panicHide: Boolean = true,
    val hiddenFolderPatterns: String = "",
    val excludedExtensions: String = "",
    // Search
    val mlTagging: Boolean = false,
    val ocr: Boolean = false,
    val faces: Boolean = false,
    // Storage
    val trashRetentionDays: Int = 30,
    // Discover
    val showDiscover: Boolean = false,
    val unsplashKey: String = "",
) {
    val hiddenPatternList: List<String> get() = hiddenFolderPatterns.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val excludedExtList: List<String>
        get() = excludedExtensions.split(',', ' ', '\n').map { it.trim().removePrefix(".") }.filter { it.isNotEmpty() }
}
