package com.example.droply

import android.content.Context
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Strategy

internal data class NearbyPeer(val endpointId: String, val name: String, val avatar: String)

internal enum class NearbyDiscoveryStatus {
    Off,
    Starting,
    Active,
    Error,
}

internal data class NearbyDiscoveryState(
    val status: NearbyDiscoveryStatus = NearbyDiscoveryStatus.Off,
    val peers: List<NearbyPeer> = emptyList(),
    val message: String? = null,
)

/** Advertises this Droply profile and discovers peers while the Nearby screen is open. */
internal class NearbyDiscovery(
    context: Context,
    private val onStateChanged: (NearbyDiscoveryState) -> Unit,
) {
    private val client = Nearby.getConnectionsClient(context.applicationContext)
    private val peers = linkedMapOf<String, NearbyPeer>()
    private var running = false
    private var advertisingStarted = false
    private var discoveryStarted = false
    private var advertisingReady = false
    private var discoveryReady = false
    private var state = NearbyDiscoveryState()

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            // Discovery is currently receive-only. Do not silently establish an unauthenticated connection.
            runCatching { client.rejectConnection(endpointId) }
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) = Unit
        override fun onDisconnected(endpointId: String) = Unit
    }

    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            if (!running || info.serviceId != SERVICE_ID) return
            val advertisedIdentity = info.endpointName.trim().ifBlank { "👤 Droply user" }
            val avatar = advertisedIdentity.takeWhile { !it.isWhitespace() }.take(4).ifBlank { "👤" }
            val name = advertisedIdentity.dropWhile { !it.isWhitespace() }.drop(avatar.length)
                .filterNot(Char::isISOControl).trim().take(24).ifBlank { "Droply user" }
            peers[endpointId] = NearbyPeer(endpointId, name, avatar)
            publish(NearbyDiscoveryState(NearbyDiscoveryStatus.Active, peerList()))
        }

        override fun onEndpointLost(endpointId: String) {
            peers.remove(endpointId)
            if (running) publish(NearbyDiscoveryState(NearbyDiscoveryStatus.Active, peerList()))
        }
    }

    fun start(displayName: String, avatar: String) {
        if (running) return
        running = true
        advertisingStarted = false
        discoveryStarted = false
        advertisingReady = false
        discoveryReady = false
        peers.clear()
        publish(NearbyDiscoveryState(NearbyDiscoveryStatus.Starting))

        val endpointName = "$avatar ${displayName.trim()}".take(32).ifBlank { "👤 Droply user" }
        val advertisingOptions = AdvertisingOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .build()
        val discoveryOptions = DiscoveryOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .build()

        try {
            advertisingStarted = true
            client.startAdvertising(endpointName, SERVICE_ID, connectionLifecycleCallback, advertisingOptions)
                .addOnSuccessListener {
                    if (!running) {
                        runCatching { client.stopAdvertising() }
                        return@addOnSuccessListener
                    }
                    advertisingReady = true
                    publishStatusIfReady()
                }
                .addOnFailureListener { fail() }

            discoveryStarted = true
            client.startDiscovery(SERVICE_ID, endpointDiscoveryCallback, discoveryOptions)
                .addOnSuccessListener {
                    if (!running) {
                        runCatching { client.stopDiscovery() }
                        return@addOnSuccessListener
                    }
                    discoveryReady = true
                    publishStatusIfReady()
                }
                .addOnFailureListener { fail() }
        } catch (_: Exception) {
            fail()
        }
    }

    fun stop() {
        if (!running && state.status == NearbyDiscoveryStatus.Off) return
        running = false
        if (advertisingStarted) runCatching { client.stopAdvertising() }
        if (discoveryStarted) runCatching { client.stopDiscovery() }
        advertisingStarted = false
        discoveryStarted = false
        advertisingReady = false
        discoveryReady = false
        peers.clear()
        publish(NearbyDiscoveryState())
    }

    fun permissionDenied() {
        stop()
        publish(NearbyDiscoveryState(
            status = NearbyDiscoveryStatus.Error,
            message = "Allow nearby access to find other Droply users.",
        ))
    }

    private fun fail() {
        if (!running) return
        running = false
        if (advertisingStarted) runCatching { client.stopAdvertising() }
        if (discoveryStarted) runCatching { client.stopDiscovery() }
        advertisingStarted = false
        discoveryStarted = false
        advertisingReady = false
        discoveryReady = false
        peers.clear()
        publish(NearbyDiscoveryState(
            status = NearbyDiscoveryStatus.Error,
            message = "Couldn't start nearby discovery. Check your wireless settings and try again.",
        ))
    }

    private fun publishStatusIfReady() {
        if (running && advertisingReady && discoveryReady) {
            publish(NearbyDiscoveryState(NearbyDiscoveryStatus.Active, peerList()))
        }
    }

    private fun peerList() = peers.values.toList()

    private fun publish(newState: NearbyDiscoveryState) {
        state = newState
        onStateChanged(newState)
    }

    private companion object {
        const val SERVICE_ID = "com.example.droply"
    }
}
