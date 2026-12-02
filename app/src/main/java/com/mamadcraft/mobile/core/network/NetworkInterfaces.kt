package com.mamadcraft.mobile.core.network

import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Collections

data class InterfaceInfo(val name: String, val ipv4: String)

/** Enumerates live local IPv4 interfaces. Best effort, never throws. */
object NetworkInterfaces {

    fun list(): List<InterfaceInfo> = runCatching {
        Collections.list(NetworkInterface.getNetworkInterfaces())
            .filter { it.isUp && !it.isLoopback }
            .mapNotNull { nif ->
                val ipv4 = Collections.list(nif.inetAddresses)
                    .filterIsInstance<Inet4Address>()
                    .firstOrNull()
                    ?.hostAddress
                    ?.removePrefix("/")
                if (ipv4.isNullOrBlank()) null else InterfaceInfo(nif.name, ipv4)
            }
    }.getOrDefault(emptyList())

    /** The most likely LAN address (prefers 192.168.x.x, then any private). */
    fun guessLanAddress(): String? {
        val all = list()
        return all.firstOrNull { it.ipv4.startsWith("192.168.") }?.ipv4
            ?: all.firstOrNull { IpClassifier.classify(it.ipv4) == IpClass.PRIVATE_RFC1918 }?.ipv4
            ?: all.firstOrNull()?.ipv4
    }

    fun localIpv4s(): List<String> = list().map { it.ipv4 }
}
