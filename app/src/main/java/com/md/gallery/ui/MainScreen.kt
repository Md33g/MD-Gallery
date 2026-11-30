package com.md.gallery.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.md.gallery.data.settings.DoubleTapAction
import com.md.gallery.ui.components.MDGalleryBottomBar
import com.md.gallery.ui.navigation.Routes
import com.md.gallery.ui.navigation.Tab
import com.md.gallery.ui.navigation.resolveTabs
import com.md.gallery.ui.screens.albums.AlbumsScreen
import com.md.gallery.ui.screens.discover.DiscoverScreen
import com.md.gallery.ui.screens.editor.CollageScreen
import com.md.gallery.ui.screens.editor.EditorScreen
import com.md.gallery.ui.screens.editor.TrimScreen
import com.md.gallery.ui.screens.list.ListScreen
import com.md.gallery.ui.screens.photos.PhotosScreen
import com.md.gallery.ui.screens.search.SearchScreen
import com.md.gallery.ui.screens.settings.SettingsScreen
import com.md.gallery.ui.screens.settings.SettingsViewModel
import com.md.gallery.ui.screens.tools.DuplicatesScreen
import com.md.gallery.ui.screens.tools.MapScreen
import com.md.gallery.ui.screens.tools.StorageScreen
import com.md.gallery.ui.screens.vault.VaultScreen
import com.md.gallery.ui.screens.viewer.ViewerRequest
import com.md.gallery.ui.screens.viewer.ViewerScreen
import com.md.gallery.util.Launch
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject

/** Holds the open viewer so it survives rotation. */
@HiltViewModel
class MainViewModel @Inject constructor() : ViewModel() {
    val viewer = MutableStateFlow<ViewerRequest?>(null)
}

@Composable
fun MainScreen(settingsVm: SettingsViewModel = hiltViewModel(), mainVm: MainViewModel = hiltViewModel()) {
    val s by settingsVm.settings.collectAsStateWithLifecycle()
    val viewer by mainVm.viewer.collectAsStateWithLifecycle()
    val pending by Launch.route.collectAsStateWithLifecycle()
    val tabs = remember(s.tabOrder, s.hiddenTabs, s.showDiscover) { resolveTabs(s.tabOrder, s.hiddenTabs, s.showDiscover) }
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route

    fun go(tab: Tab) = nav.navigate(tab.route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
    val push: (String) -> Unit = { r -> nav.navigate(r) { launchSingleTop = true } }
    val openViewer: (ViewerRequest) -> Unit = { mainVm.viewer.value = it }

    LaunchedEffect(pending) {
        pending?.let { r -> push(r); Launch.route.value = null }
    }

    var scrolledDown by remember { mutableStateOf(false) }
    val autoHide = s.barAutoHide
    val connection = remember(autoHide) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (autoHide) {
                    if (available.y < -8f) scrolledDown = true else if (available.y > 8f) scrolledDown = false
                }
                return Offset.Zero
            }
        }
    }
    val fullScreenRoute = Routes.fullScreen.any { route?.startsWith(it) == true }
    val barVisible = viewer == null && !fullScreenRoute && (!autoHide || !scrolledDown)

    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = s.barHeightDp.dp + (if (s.barFloating) 32.dp else 8.dp) + navInset

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).nestedScroll(connection)) {
        val start = remember { tabs.first().route }
        NavHost(nav, startDestination = start, modifier = Modifier.fillMaxSize()) {
            composable(Tab.Photos.route) { PhotosScreen(s, bottomPadding, openViewer, push) }
            composable(Tab.Albums.route) { AlbumsScreen(bottomPadding, push) }
            composable(Tab.Search.route) { SearchScreen(s, bottomPadding, openViewer, push) }
            composable(Tab.Vault.route) { VaultScreen(bottomPadding, openViewer) }
            composable(Tab.Discover.route) { DiscoverScreen(bottomPadding) }
            composable(Tab.Settings.route) { SettingsScreen(bottomPadding, push) }

            composable(
                Routes.LIST,
                arguments = listOf(
                    navArgument("kind") { type = NavType.StringType },
                    navArgument("pick") { type = NavType.BoolType; defaultValue = false },
                ),
            ) { e ->
                ListScreen(
                    kind = e.arguments?.getString("kind").orEmpty(), pick = e.arguments?.getBoolean("pick") ?: false,
                    settings = s, bottomPadding = bottomPadding, onBack = { nav.popBackStack() }, onOpen = openViewer, onNavigate = push,
                )
            }
            composable(Routes.MAP) { MapScreen({ nav.popBackStack() }, openViewer) }
            composable(Routes.STORAGE) { StorageScreen(bottomPadding, { nav.popBackStack() }, push) }
            composable(Routes.DUPLICATES) { DuplicatesScreen(bottomPadding, { nav.popBackStack() }) }
            composable(Routes.EDITOR, listOf(navArgument("id") { type = NavType.LongType })) { e ->
                EditorScreen(e.arguments?.getLong("id") ?: 0L, { nav.popBackStack() })
            }
            composable(Routes.TRIM, listOf(navArgument("id") { type = NavType.LongType })) { e ->
                TrimScreen(e.arguments?.getLong("id") ?: 0L, { nav.popBackStack() })
            }
            composable(Routes.COLLAGE, listOf(navArgument("ids") { type = NavType.StringType })) { e ->
                CollageScreen(e.arguments?.getString("ids").orEmpty().split(",").mapNotNull { it.toLongOrNull() }, { nav.popBackStack() })
            }
        }

        AnimatedVisibility(
            visible = barVisible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            MDGalleryBottomBar(
                tabs = tabs,
                selected = tabs.firstOrNull { tab -> entry?.destination?.hierarchy?.any { it.route == tab.route } == true },
                onSelect = { tab -> scrolledDown = false; go(tab) },
                onDoubleTap = { _ ->
                    scrolledDown = false
                    when (s.doubleTap) {
                        DoubleTapAction.RECENTS -> go(Tab.Photos)
                        DoubleTapAction.FAVORITES -> push(Routes.list("favorites"))
                        DoubleTapAction.SEARCH -> go(Tab.Search)
                    }
                },
                floating = s.barFloating, showLabels = s.barLabels, haptics = s.barHaptics, hapticLevel = s.hapticLevel,
                heightDp = s.barHeightDp, cornerDp = s.barCornerDp, translucent = s.barTranslucent,
            )
        }

        viewer?.let { req ->
            Box(Modifier.fillMaxSize().pointerInput(Unit) {
                awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
            }) {
                ViewerScreen(
                    request = req, settings = s,
                    onClose = { mainVm.viewer.value = null },
                    onEdit = { id -> mainVm.viewer.value = null; push(Routes.editor(id)) },
                    onTrim = { id -> mainVm.viewer.value = null; push(Routes.trim(id)) },
                )
            }
        }
    }
}
