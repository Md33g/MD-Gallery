package com.md.gallery.ui.screens.photos

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.md.gallery.data.media.MediaQuery
import com.md.gallery.data.settings.UiSettings
import com.md.gallery.ui.screens.browser.MediaBrowser
import com.md.gallery.ui.screens.viewer.ViewerRequest
import com.md.gallery.util.MediaAccess
import com.md.gallery.util.MediaPermissions
import com.md.gallery.worker.Workers

@Composable
fun PhotosScreen(
    settings: UiSettings,
    bottomPadding: Dp,
    onOpen: (ViewerRequest) -> Unit,
    onNavigate: (String) -> Unit,
) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(MediaPermissions.current(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        access = MediaPermissions.current(context)
    }
    LifecycleResumeEffect(Unit) {
        access = MediaPermissions.current(context)
        onPauseOrDispose { }
    }
    LaunchedEffect(access) { if (access != MediaAccess.None) Workers.startScan(context) }

    if (access == MediaAccess.None) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().padding(32.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("MD Gallery needs access to your photos and videos.", style = MaterialTheme.typography.bodyLarge)
            Button(onClick = { launcher.launch(MediaPermissions.requestList) }, modifier = Modifier.padding(top = 16.dp)) { Text("Grant access") }
        }
        return
    }

    androidx.compose.runtime.key(access) {
        MediaBrowser(
            title = "Photos", query = MediaQuery(), settings = settings, bottomPadding = bottomPadding,
            onOpen = onOpen, onNavigate = onNavigate,
            header = if (access == MediaAccess.Partial) {
                {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Showing only the photos you selected.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            TextButton(onClick = { launcher.launch(MediaPermissions.requestList) }) { Text("Manage") }
                        }
                    }
                }
            } else null,
        )
    }
}
