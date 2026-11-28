package com.rxplay.app.feature.online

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
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
            Text("Online", style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(start = 20.dp, top = 20.dp))
            Text(
                "Paste a YouTube link and tap Play to open the floating video, or paste an authorized direct audio stream for background listening.",
                Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!online) {
                Surface(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WifiOff, null, tint = MaterialTheme.colorScheme.tertiary)
                        Text("You’re offline. Local music still works.",
                            Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            OutlinedTextField(
                value = input,
                onValueChange = { vm.input.value = it; vm.message.value = null },
                singleLine = true,
                label = { Text("YouTube or audio URL (https://…)") },
                isError = message != null,
                supportingText = { message?.let { Text(it) } },
                trailingIcon = {
                    IconButton(onClick = {
                        clipboard.getText()?.text?.let { vm.input.value = it; vm.message.value = null }
                    }) { Icon(Icons.Rounded.ContentPaste, "Paste") }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { submit() }),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            )
            Button(
                onClick = submit,
                enabled = online,
                modifier = Modifier.padding(horizontal = 20.dp),
            ) {
                Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = null,
                    modifier = Modifier.size(18.dp))
                Text("  Play")
            }
            Text(
                "YouTube: opens directly into a visible floating player where supported. " +
                    "The video may require a tap to start if autoplay is blocked. " +
                    "YouTube does not support screen-off background audio here.",
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (streaming) {
                Spacer(Modifier.height(16.dp))
                Surface(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Streaming", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary)
                        Text(player.title, style = MaterialTheme.typography.titleMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        when {
                            player.error != null -> {
                                Text(player.error!!, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.tertiary)
                                TextButton(onClick = vm::retry) { Text("Retry") }
                            }
                            player.isBuffering -> Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text("  Buffering…", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            if (history.isNotEmpty()) {
                Text("Recently Played URLs", style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 4.dp))
            }
        }
        items(history, key = { it.url }) { item ->
            Row(
                Modifier.fillMaxWidth().clickable {
                    keyboard?.hide()
                    focusManager.clearFocus()
                    vm.play(item.url) // same validated launch flow; field stays clear
                }.padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.url, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { vm.remove(item.url) }) {
                    Icon(Icons.Rounded.Close, "Remove")
                }
            }
        }
    }
}
