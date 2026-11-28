package com.example.template.core.network

import android.content.Context
import android.net.ConnectivityManager
import java.net.Inet4Address

/**
 * NetworkUtils: small helpers about the device's own network.
 *
 * Requires `ACCESS_NETWORK_STATE` in the manifest.
 */
object NetworkUtils {

    /**
     * Returns the device's IPv4 addresses on the active network (e.g. "192.168.1.42").
     * Use it to show "POST to http://<ip>:8080/webhook" in the UI.
     *
     * Legacy mapping: replaces the deprecated `WifiManager.getConnectionInfo().ipAddress` int-juggling.
     */
    fun localIpv4Addresses(context: Context): List<String> {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return emptyList()
        val network = cm.activeNetwork ?: return emptyList()
        val linkProperties = cm.getLinkProperties(network) ?: return emptyList()
        return linkProperties.linkAddresses
            .map { it.address }
            .filterIsInstance<Inet4Address>()
            .filterNot { it.isLoopbackAddress }
            .mapNotNull { it.hostAddress }
    }

    /** True if the device currently has a network that claims internet capability. */
    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
