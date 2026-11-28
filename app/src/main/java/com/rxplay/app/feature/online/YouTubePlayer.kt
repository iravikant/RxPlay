package com.rxplay.app.feature.online

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceError
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rxplay.app.domain.YouTubeRef

/**
 * Official embedded YouTube player in a WebView.
 *  - visible video only; no audio extraction, no hidden/background playback
 *  - paused and the WebView paused whenever the app leaves the foreground
 *  - navigation away from YouTube hosts is blocked
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubePlayer(
    ref: YouTubeRef,
    onTitle: (String) -> Unit,
    onFailure: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val title by rememberUpdatedState(onTitle)
    val fail by rememberUpdatedState(onFailure)
    var ready by remember(ref) { mutableStateOf(false) }
    val main = remember { Handler(Looper.getMainLooper()) }
    val origin = "https://${context.packageName}"

    val webView = remember(ref) {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false // the user just tapped "Play"
                allowFileAccess = false
                allowContentAccess = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                setSupportMultipleWindows(false)
            }
            // Bridge only forwards harmless events; it is reachable from any frame, so it must never expose anything sensitive.
            addJavascriptInterface(object {
                @JavascriptInterface fun onReady() { main.post { ready = true } }
                @JavascriptInterface fun onTitle(t: String) { main.post { title(t.take(200)) } }
                @JavascriptInterface fun onError(code: Int) { main.post { fail(YouTubeEmbedHtml.errorMessage(code)) } }
            }, "Rx")
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val host = request.url.host?.lowercase().orEmpty()
                    val allowed = request.url.scheme == "https" &&
                        (host == "youtube.com" || host.endsWith(".youtube.com") || host.endsWith(".youtube-nocookie.com") || host == "youtube-nocookie.com")
                    return !allowed // returning true blocks the navigation
                }
                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) fail("Couldn't load the YouTube player. Check your connection.")
                }
            }
            loadDataWithBaseURL(origin, YouTubeEmbedHtml.build(ref, origin), "text/html", "utf-8", null)
        }
    }

    DisposableEffect(lifecycle, webView) {
        val observer = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_STOP -> { webView.evaluateJavascript("rxPause()", null); webView.onPause() }
                Lifecycle.Event.ON_START -> webView.onResume()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.stopLoading(); webView.loadUrl("about:blank"); webView.destroy()
        }
    }

    Box(modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(20.dp)).background(Color.Black)) {
        AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())
        if (!ready) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
    }
}

