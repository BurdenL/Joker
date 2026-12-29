package com.jerryteam.lanbridge.engine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object LanBridgeRuntime {

    @Volatile
    private var instance: LanBridgeServer? = null

    private val _status = MutableStateFlow<ServerStatus>(ServerStatus.Stopped)
    val status: StateFlow<ServerStatus> = _status.asStateFlow()

    fun get(context: Context): LanBridgeServer {
        return instance ?: synchronized(this) {
            instance ?: LanBridgeServer(context.applicationContext).also { instance = it }
        }
    }

    internal fun publishStatus(newStatus: ServerStatus) {
        _status.value = newStatus
    }

    fun stopIfRunning() {
        instance?.stop()
    }
}
