package com.edro08.crossrelay.ui.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.edro08.crossrelay.core.CoreBridge
import com.edro08.crossrelay.core.LocalCoreClient
import com.edro08.crossrelay.ui.navigation.RelayTab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Holds [CrossRelayStateHolder], navigation tab state, and the single SSE core event loop
 * across configuration changes and Activity recreations.
 */
class RelayViewModel : ViewModel() {
    private val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val state = CrossRelayStateHolder(vmScope, LocalCoreClient { CoreBridge.controlPort })

    var currentTab by mutableStateOf(RelayTab.Send)
    var previousTab by mutableStateOf(RelayTab.Send)

    private var loopStarted = false

    fun ensureEventLoopStarted() {
        if (loopStarted) return
        loopStarted = true
        vmScope.launch {
            state.startEventLoop()
        }
    }

    override fun onCleared() {
        vmScope.cancel()
        super.onCleared()
    }
}
