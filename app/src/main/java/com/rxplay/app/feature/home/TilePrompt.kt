package com.rxplay.app.feature.home

import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rxplay.app.R
import com.rxplay.app.core.util.SettingsStore
import com.rxplay.app.playback.RxQuickSettingsTile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TilePromptViewModel @Inject constructor(private val store: SettingsStore) : ViewModel() {
    /** Defaults to "dismissed" so the card never flashes before DataStore loads. */
    val dismissed: StateFlow<Boolean> = store.tilePromptDismissedFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    fun dismiss() { viewModelScope.launch { store.dismissTilePrompt() } }
}

@Composable
fun TilePromptCard(vm: TilePromptViewModel = hiltViewModel()) {
    val dismissed by vm.dismissed.collectAsStateWithLifecycle()
    if (dismissed) return
    val context = LocalContext.current
    Surface(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        Column(Modifier.padding(16.dp)) {
            Text("Quick Settings tile", style = MaterialTheme.typography.titleSmall)
            Text(
                if (Build.VERSION.SDK_INT >= 33) "Play or pause RxPlay from your notification shade."
                else "Swipe down twice, tap the edit (pencil) icon, and drag RxPlay into your tiles.",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (Build.VERSION.SDK_INT >= 33) TextButton(onClick = {
                    val sbm = context.getSystemService(StatusBarManager::class.java)
                    sbm.requestAddTileService(
                        ComponentName(context, RxQuickSettingsTile::class.java), "RxPlay",
                        Icon.createWithResource(context, R.drawable.ic_tile), context.mainExecutor,
                    ) { vm.dismiss() }
                }) { Text("Add tile") }
                TextButton(onClick = vm::dismiss) { Text(if (Build.VERSION.SDK_INT >= 33) "Not now" else "Got it") }
            }
        }
    }
}
