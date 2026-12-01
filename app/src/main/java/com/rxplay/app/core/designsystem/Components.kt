package com.rxplay.app.core.designsystem

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.BlurredEdgeTreatment
import coil.request.ImageRequest
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.rxplay.app.R

/** Artwork with a warm gradient + note fallback shown until (or if) the image loads. */

@Composable
fun Artwork(uri: Uri?, modifier: Modifier = Modifier, corner: Dp = 14.dp) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(listOf(WarmBeige, WarmAmber.copy(alpha = 0.7f)))),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.music_note),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            alpha = 0.85f,
            modifier = Modifier.fillMaxSize(0.7f),
        )
        if (uri != null) AsyncImage(
            model = uri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
fun PlayShuffleRow(enabled: Boolean, onPlay: () -> Unit, onShuffle: () -> Unit) {
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
    ) {
        androidx.compose.material3.Button(onClick = onPlay, enabled = enabled, modifier = Modifier.weight(1f)) { androidx.compose.material3.Text("Play") }
        androidx.compose.material3.OutlinedButton(onClick = onShuffle, enabled = enabled, modifier = Modifier.weight(1f)) { androidx.compose.material3.Text("Shuffle") }
    }
}

/**
 * Soft, blurred version of the artwork for backgrounds. Works on every API level:
 * the image is decoded at a tiny size (cheap + inherently soft when scaled up) and, on Android 12+,
 * additionally blurred by the GPU. Draws nothing when there is no artwork.
 */
@Composable
fun BlurredArtwork(uri: Uri?, modifier: Modifier = Modifier, blurRadius: androidx.compose.ui.unit.Dp = 28.dp) {
    if (uri == null) return
    val context = LocalContext.current
    val request = androidx.compose.runtime.remember(uri) {
        ImageRequest.Builder(context).data(uri).size(96).crossfade(450).build()
    }
    AsyncImage(
        model = request, contentDescription = null, contentScale = ContentScale.Crop, filterQuality = FilterQuality.Medium,
        modifier = modifier
            .graphicsLayer { scaleX = 1.3f; scaleY = 1.3f } // hides the soft edges the blur produces
            .then(if (android.os.Build.VERSION.SDK_INT >= 31) Modifier.blur(blurRadius, BlurredEdgeTreatment.Unbounded) else Modifier),
    )
}
