package com.rxplay.app.feature.online

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.designsystem.IconTile
import com.rxplay.app.core.designsystem.InfoBanner
import com.rxplay.app.core.designsystem.ScreenGutter
import com.rxplay.app.core.designsystem.ScreenHeader
import com.rxplay.app.core.designsystem.SectionHeader
import com.rxplay.app.feature.player.PlayerViewModel
import kotlinx.coroutines.flow.collect

@Composable
fun OnlineScreen(
    padding: PaddingValues,
    vm: OnlineViewModel = hiltViewModel(),
    playerVm: PlayerViewModel = hiltViewModel(),
) {
    val input by vm.input.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val player by playerVm.state.collectAsStateWithLifecycle()
    val streaming = player.mediaId?.startsWith("stream:") == true
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    // Open one dedicated video activity per accepted URL. Do not display a
    // second iframe inside OnlineScreen (which created competing video states).
    LaunchedEffect(vm, context) {
        vm.videoLaunches.collect { url ->
            runCatching { YouTubeVideoActivity.open(context, url, autoPip = true) }
                .onFailure { vm.onVideoLaunchFailed(url) }
        }
    }

    val submit: () -> Unit = {
        keyboard?.hide()
        focusManager.clearFocus()
        vm.playTyped()
    }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 16.dp),
    ) {
        item {
            ScreenHeader("Online", subtitle = "Watch YouTube or stream authorized audio")
            if (!online) InfoBanner(Icons.Rounded.WifiOff, "You’re offline. Local music still works.", warning = true)

            // Input card
            Surface(
                Modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = 8.dp),
                shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp,
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { vm.input.value = it; vm.message.value = null },
                        singleLine = true,
                        placeholder = { Text("Paste a YouTube or audio link") },
                        leadingIcon = { Icon(Icons.Rounded.Link, null) },
                        isError = message != null,
                        supportingText = { message?.let { Text(it) } },
                        trailingIcon = {
                            IconButton(onClick = { clipboard.getText()?.text?.let { vm.input.value = it; vm.message.value = null } }) {
                                Icon(Icons.Rounded.ContentPaste, "Paste from clipboard")
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { submit() }),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(onClick = submit, enabled = online && input.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(18.dp)) {
                        Icon(Icons.Rounded.PlayArrow, null, Modifier.size(22.dp))
                        Text("  Play", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }

            // What each kind of link does
            Row(Modifier.padding(horizontal = ScreenGutter, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InfoTile(Icons.Rounded.PictureInPictureAlt, "YouTube", "Plays in a floating video window while you use other apps.", Modifier.weight(1f))
                InfoTile(Icons.Rounded.GraphicEq, "Direct audio", "MP3, AAC or HLS streams keep playing in the background.", Modifier.weight(1f))
            }
            Text(
                "YouTube video is only supported while visible; it can't play with the screen off.",
                Modifier.padding(horizontal = ScreenGutter + 4.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (streaming) {
                Surface(
                    Modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = 12.dp),
                    shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Rounded.GraphicEq, size = 44.dp, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text("STREAMING NOW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f))
                            Text(player.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            when {
                                player.error != null -> {
                                    Text(player.error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                                    TextButton(onClick = vm::retry, contentPadding = PaddingValues(0.dp)) { Text("Retry") }
                                }
                                player.isBuffering -> Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                                    Text("  Buffering…", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
            if (history.isNotEmpty()) SectionHeader("Recent links")
        }
        items(history, key = { it.url }) { item ->
            val isVideo = item.title.startsWith("YouTube") || item.url.contains("youtu")
            Row(
                Modifier.fillMaxWidth().clickable {
                    keyboard?.hide()
                    focusManager.clearFocus()
                    vm.play(item.url) // same validated launch flow; field stays clear
                }.padding(start = ScreenGutter, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(if (isVideo) Icons.Rounded.SmartDisplay else Icons.Rounded.GraphicEq, size = 48.dp)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(item.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { vm.remove(item.url) }) { Icon(Icons.Rounded.Close, "Remove from history", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun InfoTile(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.secondary)
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
