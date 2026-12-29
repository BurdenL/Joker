package com.jerryteam.lanbridge.engine

import android.content.Context

object LanBridgeRuntime {

    @Volatile
    private var instance: LanBridgeServer? = null

    fun get(context: Context): LanBridgeServer {
        return instance ?: synchronized(this) {
            instance ?: LanBridgeServer(context.applicationContext).also { instance = it }
        }
    }

    fun stopIfRunning() {
        instance?.stop()
    }
}
