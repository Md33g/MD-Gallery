package com.md.gallery.ui.screens.viewer

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.md.gallery.data.media.MediaItem
import com.md.gallery.data.media.MediaQuery
import com.md.gallery.data.media.MediaRepository
import com.md.gallery.util.Bitmaps
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class ViewerViewModel @Inject constructor(
    private val repo: MediaRepository,
    @ApplicationContext private val ctx: Context,
) : ViewModel() {
    fun flow(q: MediaQuery, start: Int): Flow<PagingData<MediaItem>> = repo.paged(q, start).cachedIn(viewModelScope)

    /** Saves a recompressed JPEG copy. The caller then offers to trash the original. */
    suspend fun compress(item: MediaItem, quality: Int): Uri? = withContext(Dispatchers.IO) {
        val bmp = Bitmaps.decode(ctx, item.uri, 4096) ?: return@withContext null
        repo.saveBitmap(bmp, item.name.substringBeforeLast('.') + "_q$quality", quality)
    }
}
