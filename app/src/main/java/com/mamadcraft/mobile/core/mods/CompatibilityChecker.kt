package com.mamadcraft.mobile.core.mods

import com.mamadcraft.mobile.core.model.ModManifest

enum class CompatibilityLevel { OK, REVIEW, INCOMPATIBLE, UNKNOWN }

data class CompatibilityResult(val level: CompatibilityLevel, val reason: String)

/**
 * Heuristic compatibility check between a server version and the constraint
 * declared in a mod manifest. This is metadata analysis only — real behavior
 * can only be confirmed by running the server, so ambiguous cases resolve to
 * REVIEW instead of pretending certainty.
 */
object CompatibilityChecker {

    /** Extracts the minimum version from common constraint syntaxes. */
    internal fun minimumVersion(constraint: String): String? = when {
        constraint.isBlank() || constraint == "*" -> null
        constraint.startsWith(">=") -> constraint.removePrefix(">=")
        constraint.startsWith(">") -> constraint.removePrefix(">")
        constraint.startsWith("[") -> {
            // Forge style: "[1.21,)" or "[1.20,1.21)"
            val inner = constraint.trim('[', '(', ']', ')')
            inner.split(',').firstOrNull()?.takeIf { it.isNotBlank() }
        }
        constraint.endsWith(".x") -> constraint.removeSuffix(".x")
        else -> constraint
    }?.trim()?.takeIf { it.isNotBlank() && it.any { c -> c.isDigit() } }

    internal fun compareVersions(a: String, b: String): Int {
        val partsA = a.split('.').map { it.toIntOrNull() ?: 0 }
        val partsB = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(partsA.size, partsB.size)) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    fun check(serverVersion: String, manifest: ModManifest?): CompatibilityResult {
        if (manifest == null) {
            return CompatibilityResult(CompatibilityLevel.UNKNOWN, "No readable manifest")
        }
        val constraint = manifest.mcVersionConstraint ?: return CompatibilityResult(
            CompatibilityLevel.UNKNOWN,
            "Manifest declares no Minecraft version",
        )
        val minimum = minimumVersion(constraint) ?: return CompatibilityResult(
            CompatibilityLevel.OK,
            "Wildcard constraint: any version accepted",
        )
        val server = serverVersion.trim()
        if (server.isEmpty()) {
            return CompatibilityResult(CompatibilityLevel.UNKNOWN, "Server version not set")
        }
        return if (constraint.startsWith(">") || constraint.startsWith("[") || manifest.type == com.mamadcraft.mobile.core.model.ModType.BUKKIT) {
            // Range syntax and Bukkit api-version are forward-compatible.
            if (compareVersions(server, minimum) >= 0) {
                CompatibilityResult(CompatibilityLevel.OK, "Server $server satisfies $constraint")
            } else {
                CompatibilityResult(CompatibilityLevel.INCOMPATIBLE, "Server $server is older than required $minimum")
            }
        } else if (constraint.endsWith(".x") || constraint.contains("~")) {
            // "~1.21" or "1.21.x" style: same major/minor family.
            val family = minimum.substringBeforeLast('.')
            val serverFamily = server.substringBeforeLast('.')
            if (compareVersions(serverFamily, family) == 0) {
                CompatibilityResult(CompatibilityLevel.OK, "Server $server matches family $constraint")
            } else {
                CompatibilityResult(CompatibilityLevel.REVIEW, "Server $server may not match family $constraint")
            }
        } else {
            // Exact pin like "1.21.4": equal is fine, same minor family needs
            // review, anything else is likely incompatible.
            val comparison = compareVersions(server, minimum)
            when {
                comparison == 0 -> CompatibilityResult(CompatibilityLevel.OK, "Server $server matches declared $minimum")
                sameMinorFamily(server, minimum) -> CompatibilityResult(CompatibilityLevel.REVIEW, "Server $server is in the same family as $minimum — verify on a test server")
                else -> CompatibilityResult(CompatibilityLevel.INCOMPATIBLE, "Server $server does not match declared $minimum")
            }
        }
    }

    private fun sameMinorFamily(a: String, b: String): Boolean =
        a.substringBeforeLast('.') == b.substringBeforeLast('.')
}
