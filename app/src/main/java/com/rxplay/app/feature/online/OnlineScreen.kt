package com.rxplay.app.feature.online

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.feature.player.PlayerViewModel

@Composable
fun OnlineScreen(padding: PaddingValues, vm: OnlineViewModel = hiltViewModel(), playerVm: PlayerViewModel = hiltViewModel()) {
    val input by vm.input.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val player by playerVm.state.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val streaming = player.mediaId?.startsWith("stream:") == true
    val yt by vm.youtube.collectAsStateWithLifecycle()
    val ytTitle by vm.youtubeTitle.collectAsStateWithLifecycle()
    val ytError by vm.youtubeError.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // If local/stream audio starts, the video yields (never two audio sources at once).
    LaunchedEffect(player.isPlaying) { if (player.isPlaying && yt != null) vm.closeYouTube() }

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 16.dp)) {
        item {
            Text("Online", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 20.dp, top = 20.dp))
            Text("Paste a YouTube link to watch it in the official embedded player, or a direct HTTPS audio stream (MP3, AAC, HLS…) that plays in the background.",
                Modifier.padding(horizontal = 20.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!online) Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.WifiOff, null, tint = MaterialTheme.colorScheme.tertiary)
                    Text("You’re offline. Local music still works.", Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
            OutlinedTextField(
                value = input, onValueChange = { vm.input.value = it; vm.message.value = null }, singleLine = true,
                label = { Text("YouTube or stream URL (https://…)") }, isError = message != null,
                supportingText = { message?.let { Text(it) } },
                trailingIcon = { IconButton(onClick = { clipboard.getText()?.text?.let { vm.input.value = it } }) { Icon(Icons.Rounded.ContentPaste, "Paste") } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { vm.playTyped() }),
                shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            )
            Button(onClick = vm::playTyped, enabled = online, modifier = Modifier.padding(horizontal = 20.dp)) { Text("Play") }

            yt?.let { ref ->
                Spacer(Modifier.height(16.dp))
                Column(Modifier.padding(horizontal = 16.dp)) {
                    YouTubePlayer(ref, onTitle = vm::onYouTubeTitle, onFailure = vm::onYouTubeFailure)
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SmartDisplay, null, tint = MaterialTheme.colorScheme.secondary)
                        Text(ytTitle ?: "YouTube", Modifier.weight(1f).padding(horizontal = 10.dp), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = vm::closeYouTube) { Icon(Icons.Rounded.Close, "Close video") }
                    }
                    ytError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { openInYouTube(context, ref.canonicalUrl) }) {
                            Icon(Icons.Rounded.OpenInNew, null, Modifier.size(18.dp)); Text("  Open in YouTube")
                        }
                    }
                    Text(
                        "The embedded player only plays while RxPlay is open on screen. For background listening, open the video in the official YouTube app (availability depends on your YouTube account).",
                        Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (streaming) {
                Spacer(Modifier.height(16.dp))
                Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Streaming", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        Text(player.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        when {
                            player.error != null -> {
                                Text(player.error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                                TextButton(onClick = vm::retry) { Text("Retry") }
                            }
                            player.isBuffering -> Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp); Text("  Buffering…", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            if (history.isNotEmpty()) Text("Recent streams", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 4.dp))
        }
        items(history, key = { it.url }) { h ->
            Row(Modifier.fillMaxWidth().clickable { vm.input.value = h.url; vm.play(h.url) }.padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(h.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(h.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { vm.remove(h.url) }) { Icon(Icons.Rounded.Close, "Remove") }
            }
        }
    }
}

private fun openInYouTube(context: android.content.Context, url: String) {
    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
