package com.mamadcraft.mobile.core.network

import com.mamadcraft.mobile.core.model.ReachResult
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Plain TCP checks used across the app. Blocking; call from IO dispatchers. */
object PortChecker {

    fun isOpen(host: String, port: Int, timeoutMillis: Int = 4_000): ReachResult {
        val started = System.currentTimeMillis()
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMillis)
                ReachResult(reachable = true, latencyMs = System.currentTimeMillis() - started)
            }
        } catch (e: Exception) {
            ReachResult(reachable = false)
        }
    }

    /** True when a fresh listener can bind the port on this device. */
    fun canBind(port: Int): Boolean = try {
        ServerSocket(port).use { true }
    } catch (e: Exception) {
        false
    }
}

/** Fetches the public IPv4 address via HTTPS echo providers. */
class PublicIpService {

    suspend fun fetchPublicIp(): Result<String> = withContext(Dispatchers.IO) {
        val providers = listOf("https://api.ipify.org", "https://ipv4.icanhazip.com")
        var lastError: Exception? = null
        for (provider in providers) {
            try {
                val connection = URL(provider).openConnection() as HttpURLConnection
                connection.connectTimeout = 6_000
                connection.readTimeout = 6_000
                connection.setRequestProperty("User-Agent", "MamadCraftMobile/1.0")
                val text = connection.inputStream.bufferedReader().readText().trim()
                connection.disconnect()
                if (IpClassifier.classify(text) == IpClass.IPV4_PUBLIC ||
                    IpClassifier.classify(text) == IpClass.CGNAT_RFC6598
                ) {
                    return@withContext Result.success(text)
                }
                lastError = java.io.IOException("Unexpected response from $provider: $text")
            } catch (e: Exception) {
                lastError = e
            }
        }
        Result.failure(lastError ?: java.io.IOException("No provider reachable"))
    }
}
