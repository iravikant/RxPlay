package com.rxplay.app.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.rxplay.app.core.designsystem.RxPlayTheme
import com.rxplay.app.core.util.SharedLinkBus
import com.rxplay.app.feature.library.FilesViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val filesVm: FilesViewModel by viewModels()
    @Inject lateinit var sharedLinks: SharedLinkBus

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { RxPlayTheme { RxPlayApp() } }
        if (savedInstanceState == null) handleViewIntent(intent) // don't replay after rotation
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleViewIntent(intent)
    }

    /** "Open with RxPlay" from a file manager or another app. */
    private fun handleViewIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data?.let(filesVm::open)
            // Link shared from YouTube / a browser: the Online screen validates it before use.
            Intent.ACTION_SEND -> if (intent.type == "text/plain") intent.getStringExtra(Intent.EXTRA_TEXT)?.let(sharedLinks::offer)
        }
    }
}
