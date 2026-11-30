package com.md.gallery.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    Photos("photos", "Photos", Icons.Outlined.PhotoLibrary),
    Albums("albums", "Albums", Icons.Outlined.PhotoAlbum),
    Search("search", "Search", Icons.Outlined.Search),
    Vault("vault", "Vault", Icons.Outlined.Lock),
    Discover("discover", "Discover", Icons.Outlined.Explore),
    Settings("settings", "Settings", Icons.Outlined.Settings),
}

const val MIN_VISIBLE_TABS = 3

/** Tabs in saved order minus hidden ones. Settings can't be hidden; Discover only exists when enabled. */
fun resolveTabs(order: List<String>, hidden: Set<String>, showDiscover: Boolean): List<Tab> {
    val ordered = order.mapNotNull { n -> Tab.entries.firstOrNull { it.name == n } }.distinct()
    val all = (ordered + Tab.entries.filterNot { it in ordered }).filter { showDiscover || it != Tab.Discover }
    val visible = all.filter { it.name !in hidden || it == Tab.Settings }
    return if (visible.size >= MIN_VISIBLE_TABS) visible else all
}
