package com.md.gallery.ui.screens.viewer

import com.md.gallery.data.media.MediaItem
import com.md.gallery.data.media.MediaQuery

sealed interface ViewerRequest {
    val index: Int
    /** Pages straight from MediaStore using the same query as the grid the user tapped in. */
    data class Query(val query: MediaQuery, override val index: Int) : ViewerRequest
    /** A fixed list (e.g. vault files). Read-only chrome. */
    data class Static(val items: List<MediaItem>, override val index: Int) : ViewerRequest
}
