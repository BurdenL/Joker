package com.jerryteam.lanscan.engine

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import java.net.Inet4Address
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executor

data class MdnsServiceItem(
    val serviceName: String,
    val serviceType: String,
    val hostAddress: String?,
    val port: Int?,
    val attributes: Map<String, String> = emptyMap(),
    val resolved: Boolean = false
) {
    val key: String
        get() = "$serviceName|$serviceType"
}

class MdnsDiscoveryController(
    context: Context,
    private val onServicesChanged: (List<MdnsServiceItem>) -> Unit,
    private val onStateChanged: (Boolean) -> Unit,
    private val onError: (Int) -> Unit
) {

    companion object {
        val PRESET_SERVICE_TYPES: List<String> = listOf(
            "_http._tcp.",
            "_adb-tls-connect._tcp.",
            "_adb-tls-pairing._tcp.",
            "_ipp._tcp.",
            "_googlecast._tcp.",
            "_ssh._tcp."
        )
    }

    private val nsdManager: NsdManager? =
        context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val mainExecutor = Executor { runnable -> mainHandler.post(runnable) }

    private val lock = Any()
    private val discoveredMap = LinkedHashMap<String, MdnsServiceItem>()
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var isActive = false
    private var sessionId = 0L

    // API 34+ active ServiceInfoCallback registry for cleanup
    private val activeInfoCallbacks = mutableMapOf<String, Any>()

    // API < 34 serial resolve queue (NsdManager rejects concurrent resolveService calls)
    private val legacyResolveQueue = ArrayDeque<NsdServiceInfo>()
    private var legacyResolveInFlight = false

    fun start(serviceType: String) {
        stop()
        val manager = nsdManager
        if (manager == null) {
            postError(-1)
            return
        }

        val mySession = synchronized(lock) { ++sessionId }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onStartDiscoveryFailed(type: String, errorCode: Int) {
                val isCurrent = synchronized(lock) {
                    if (discoveryListener !== this || sessionId != mySession) {
                        false
                    } else {
                        isActive = false
                        discoveryListener = null
                        true
                    }
                }
                runCatching { manager.stopServiceDiscovery(this) }
                if (isCurrent) {
                    postState(false)
                    postError(errorCode)
                }
            }

            override fun onStopDiscoveryFailed(type: String, errorCode: Int) {
                val isCurrent = synchronized(lock) {
                    if (discoveryListener !== this || sessionId != mySession) {
                        false
                    } else {
                        isActive = false
                        discoveryListener = null
                        true
                    }
                }
                if (isCurrent) {
                    postState(false)
                }
            }

            override fun onDiscoveryStarted(type: String) {
                val isCurrent = synchronized(lock) {
                    if (discoveryListener !== this || sessionId != mySession) {
                        false
                    } else {
                        isActive = true
                        true
                    }
                }
                if (isCurrent) {
                    postState(true)
                }
            }

            override fun onDiscoveryStopped(type: String) {
                val isCurrent = synchronized(lock) {
                    if (discoveryListener !== this || sessionId != mySession) {
                        false
                    } else {
                        isActive = false
                        discoveryListener = null
                        true
                    }
                }
                if (isCurrent) {
                    postState(false)
                }
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                val item = MdnsServiceItem(
                    serviceName = serviceInfo.serviceName.orEmpty(),
                    serviceType = normalizeServiceType(serviceInfo.serviceType, serviceType),
                    hostAddress = null,
                    port = null,
                    resolved = false
                )
                synchronized(lock) {
                    if (!isActive || discoveryListener !== this || sessionId != mySession) return
                    if (!discoveredMap.containsKey(item.key)) {
                        discoveredMap[item.key] = item
                    }
                }
                publishSnapshot()
                resolveServiceInfo(manager, serviceInfo, serviceType, mySession)
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                val key = "${serviceInfo.serviceName.orEmpty()}|${
                    normalizeServiceType(serviceInfo.serviceType, serviceType)
                }"
                val callbackToUnregister: Any? = synchronized(lock) {
                    if (discoveryListener !== this || sessionId != mySession) return
                    discoveredMap.remove(key)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        activeInfoCallbacks.remove(key)
                    } else {
                        null
                    }
                }
                if (callbackToUnregister != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    unregisterCallbackApi34(manager, callbackToUnregister)
                }
                publishSnapshot()
            }
        }

        synchronized(lock) {
            if (sessionId != mySession) return
            discoveredMap.clear()
            legacyResolveQueue.clear()
            legacyResolveInFlight = false
            discoveryListener = listener
            isActive = true
        }
        publishSnapshot()

        val started = runCatching {
            manager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
        }.isSuccess
        if (!started) {
            val isCurrent = synchronized(lock) {
                if (discoveryListener !== listener || sessionId != mySession) {
                    false
                } else {
                    isActive = false
                    discoveryListener = null
                    true
                }
            }
            if (isCurrent) {
                postState(false)
                postError(-2)
            }
        }
    }

    fun stop() {
        val manager = nsdManager
        val listenerToStop: NsdManager.DiscoveryListener?
        val callbacksToUnregister: List<Any>
        synchronized(lock) {
            sessionId++
            isActive = false
            listenerToStop = discoveryListener
            discoveryListener = null
            legacyResolveQueue.clear()
            legacyResolveInFlight = false
            callbacksToUnregister = activeInfoCallbacks.values.toList()
            activeInfoCallbacks.clear()
        }

        if (manager != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                callbacksToUnregister.forEach { callback ->
                    unregisterCallbackApi34(manager, callback)
                }
            }
            if (listenerToStop != null) {
                runCatching { manager.stopServiceDiscovery(listenerToStop) }
            }
        }
        postState(false)
    }

    private fun resolveServiceInfo(
        manager: NsdManager,
        serviceInfo: NsdServiceInfo,
        fallbackType: String,
        mySession: Long
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            resolveServiceApi34(manager, serviceInfo, fallbackType, mySession)
        } else {
            enqueueLegacyResolve(manager, serviceInfo, fallbackType, mySession)
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun resolveServiceApi34(
        manager: NsdManager,
        serviceInfo: NsdServiceInfo,
        fallbackType: String,
        mySession: Long
    ) {
        val key = "${serviceInfo.serviceName.orEmpty()}|${
            normalizeServiceType(serviceInfo.serviceType, fallbackType)
        }"
        val callback = object : NsdManager.ServiceInfoCallback {
            override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
                synchronized(lock) {
                    if (activeInfoCallbacks[key] === this) {
                        activeInfoCallbacks.remove(key)
                    }
                }
            }

            override fun onServiceUpdated(updated: NsdServiceInfo) {
                val addresses = updated.hostAddresses
                val preferredHost = addresses
                    .firstOrNull { it is Inet4Address }?.hostAddress
                    ?: addresses.firstOrNull()?.hostAddress
                val attrs = extractAttributes(updated)
                val item = MdnsServiceItem(
                    serviceName = updated.serviceName.orEmpty(),
                    serviceType = normalizeServiceType(updated.serviceType, fallbackType),
                    hostAddress = preferredHost,
                    port = updated.port.takeIf { it > 0 },
                    attributes = attrs,
                    resolved = preferredHost != null
                )
                synchronized(lock) {
                    if (!isActive || sessionId != mySession || activeInfoCallbacks[key] !== this) return
                    discoveredMap[item.key] = item
                }
                publishSnapshot()
            }

            override fun onServiceLost() {
                val wasCurrent = synchronized(lock) {
                    val current = activeInfoCallbacks[key] === this
                    if (current) {
                        activeInfoCallbacks.remove(key)
                    }
                    if (sessionId == mySession) {
                        discoveredMap.remove(key)
                    }
                    current
                }
                unregisterCallbackApi34(manager, this)
                if (wasCurrent) {
                    publishSnapshot()
                }
            }

            override fun onServiceInfoCallbackUnregistered() {
                synchronized(lock) {
                    if (activeInfoCallbacks[key] === this) {
                        activeInfoCallbacks.remove(key)
                    }
                }
            }
        }

        val previous = synchronized(lock) {
            if (!isActive || sessionId != mySession) return
            activeInfoCallbacks.put(key, callback)
        }
        if (previous != null) {
            unregisterCallbackApi34(manager, previous)
        }
        runCatching {
            manager.registerServiceInfoCallback(serviceInfo, mainExecutor, callback)
        }.onFailure {
            synchronized(lock) {
                if (activeInfoCallbacks[key] === callback) {
                    activeInfoCallbacks.remove(key)
                }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun unregisterCallbackApi34(manager: NsdManager, callback: Any) {
        val typed = callback as? NsdManager.ServiceInfoCallback ?: return
        runCatching { manager.unregisterServiceInfoCallback(typed) }
    }

    private fun enqueueLegacyResolve(
        manager: NsdManager,
        serviceInfo: NsdServiceInfo,
        fallbackType: String,
        mySession: Long
    ) {
        val nextToResolve: NsdServiceInfo? = synchronized(lock) {
            if (!isActive || sessionId != mySession) return
            legacyResolveQueue.addLast(serviceInfo)
            if (legacyResolveInFlight) {
                null
            } else {
                legacyResolveInFlight = true
                legacyResolveQueue.removeFirstOrNull()
            }
        }
        if (nextToResolve != null) {
            runLegacyResolve(manager, nextToResolve, fallbackType, mySession)
        }
    }

    @Suppress("DEPRECATION")
    private fun runLegacyResolve(
        manager: NsdManager,
        target: NsdServiceInfo,
        fallbackType: String,
        mySession: Long
    ) {
        val listener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                advanceLegacyQueue(manager, fallbackType, mySession)
            }

            override fun onServiceResolved(resolved: NsdServiceInfo) {
                val hostIp = resolved.host?.hostAddress
                val attrs = extractAttributes(resolved)
                val item = MdnsServiceItem(
                    serviceName = resolved.serviceName.orEmpty(),
                    serviceType = normalizeServiceType(resolved.serviceType, fallbackType),
                    hostAddress = hostIp,
                    port = resolved.port.takeIf { it > 0 },
                    attributes = attrs,
                    resolved = hostIp != null
                )
                val updated = synchronized(lock) {
                    if (isActive && sessionId == mySession) {
                        discoveredMap[item.key] = item
                        true
                    } else {
                        false
                    }
                }
                if (updated) {
                    publishSnapshot()
                }
                advanceLegacyQueue(manager, fallbackType, mySession)
            }
        }
        val started = runCatching {
            manager.resolveService(target, listener)
        }.isSuccess
        if (!started) {
            advanceLegacyQueue(manager, fallbackType, mySession)
        }
    }

    private fun advanceLegacyQueue(manager: NsdManager, fallbackType: String, mySession: Long) {
        val next: NsdServiceInfo? = synchronized(lock) {
            if (!isActive || sessionId != mySession) {
                if (sessionId == mySession) {
                    legacyResolveInFlight = false
                    legacyResolveQueue.clear()
                }
                null
            } else {
                val polled = legacyResolveQueue.removeFirstOrNull()
                if (polled == null) {
                    legacyResolveInFlight = false
                }
                polled
            }
        }
        if (next != null) {
            runLegacyResolve(manager, next, fallbackType, mySession)
        }
    }

    private fun extractAttributes(serviceInfo: NsdServiceInfo): Map<String, String> {
        val raw = runCatching { serviceInfo.attributes }.getOrNull().orEmpty()
        if (raw.isEmpty()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for ((k, v) in raw) {
            val valueStr = if (v == null) "" else String(v, StandardCharsets.UTF_8)
            result[k] = valueStr
        }
        return result
    }

    private fun normalizeServiceType(raw: String?, fallback: String): String {
        val candidate = raw?.trim().orEmpty().ifBlank { fallback }
        return if (candidate.endsWith(".")) candidate else "$candidate."
    }

    private fun publishSnapshot() {
        val snapshot = synchronized(lock) {
            discoveredMap.values.sortedWith(
                compareBy<MdnsServiceItem> { !it.resolved }
                    .thenBy { it.serviceName.lowercase() }
            )
        }
        mainHandler.post { onServicesChanged(snapshot) }
    }

    private fun postState(active: Boolean) {
        mainHandler.post { onStateChanged(active) }
    }

    private fun postError(code: Int) {
        mainHandler.post { onError(code) }
    }
}
