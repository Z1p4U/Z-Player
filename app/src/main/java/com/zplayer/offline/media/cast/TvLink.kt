package com.zplayer.offline.media.cast

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.net.Inet4Address
import java.net.InetAddress

internal data class TvLink(val network: Network, val address: Inet4Address, val prefix: Int) {
    fun contains(peer: InetAddress): Boolean {
        if (peer !is Inet4Address || !peer.isSiteLocalAddress) return false
        val a = address.address
        val b = peer.address
        return (0 until prefix).all { bit ->
            (a[bit / 8].toInt() xor b[bit / 8].toInt()) and (128 shr (bit % 8)) == 0
        }
    }
}

// A router can connect the TV and phone even when cellular is the default internet route.
internal fun tvLinks(context: Context) = callbackFlow<TvLink?> {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    val request = NetworkRequest.Builder()
        .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
        .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
        .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
        .build()
    val links = linkedMapOf<Network, TvLink>()
    val listener = object : ConnectivityManager.NetworkCallback() {
        override fun onLinkPropertiesChanged(network: Network, properties: LinkProperties) {
            val local = properties.linkAddresses.firstOrNull {
                it.address is Inet4Address && it.address.isSiteLocalAddress && it.prefixLength in 1..31
            }
            if (local == null) links.remove(network)
            else links[network] = TvLink(network, local.address as Inet4Address, local.prefixLength)
            trySend(links.values.firstOrNull())
        }
        override fun onLost(network: Network) {
            links.remove(network)
            trySend(links.values.firstOrNull())
        }
    }
    manager.registerNetworkCallback(request, listener)
    awaitClose { manager.unregisterNetworkCallback(listener) }
}.distinctUntilChanged()
