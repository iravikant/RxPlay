package com.rxplay.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.designsystem.Artwork
import com.rxplay.app.core.designsystem.RxGradients
import com.rxplay.app.core.permissions.AudioPermissionGate
import com.rxplay.app.core.util.greetingFor
import com.rxplay.app.feature.library.LibraryUiState
import com.rxplay.app.feature.library.LibraryViewModel

@Composable
fun HomeScreen(padding: PaddingValues, vm: LibraryViewModel = hiltViewModel()) {
    AudioPermissionGate {
        LaunchedEffect(Unit) { vm.ensureLoaded() }
        val state by vm.uiState.collectAsStateWithLifecycle()
        val recent by vm.recentlyAdded.collectAsStateWithLifecycle()
        val greeting = remember { greetingFor() }

        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                .padding(bottom = padding.calculateBottomPadding() + 16.dp),
        ) {
            Text(greeting, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(start = 20.dp, top = 20.dp))
            val count = (state as? LibraryUiState.Ready)?.totalCount
            Text(
                if (count != null) "$count songs in your library" else "Your music, offline",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, top = 2.dp),
            )

            TilePromptCard()

            val ready = state as? LibraryUiState.Ready
            if (ready != null) {
                Row(Modifier.padding(horizontal = 20.dp, vertical = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HeroButton("Play all", Icons.Rounded.PlayArrow, Modifier.weight(1f)) { vm.play(ready.tracks, 0) }
                    HeroButton("Shuffle", Icons.Rounded.Shuffle, Modifier.weight(1f)) { vm.play(ready.tracks.shuffled(), 0) }
                }
            }

            if (recent.isNotEmpty()) {
                Text("Recently added", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 20.dp, bottom = 12.dp))
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    itemsIndexed(recent, key = { _, t -> t.id }) { i, t ->
                        Column(Modifier.width(140.dp).clip(RoundedCornerShape(16.dp)).clickable { vm.play(recent, i) }) {
                            Artwork(t.artworkUri, Modifier.size(140.dp), corner = 18.dp)
                            Spacer(Modifier.height(8.dp))
                            Text(t.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(t.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(22.dp)).background(RxGradients.accent).clickable(onClick = onClick).padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = androidx.compose.ui.graphics.Color.White)
        Spacer(Modifier.width(8.dp))
        Text(label, color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.titleSmall)
    }
}
