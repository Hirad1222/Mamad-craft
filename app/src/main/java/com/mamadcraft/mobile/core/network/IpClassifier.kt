package com.mamadcraft.mobile.core.network

/** Classification of a single address literal. */
enum class IpClass {
    IPV4_PUBLIC,
    PRIVATE_RFC1918,
    CGNAT_RFC6598,
    LOOPBACK,
    LINK_LOCAL,
    IPV6,
    INVALID,
}

/** Overall verdict about whether friends could connect directly. */
enum class NatVerdict {
    CGNAT_LIKELY,
    DOUBLE_NAT,
    PORT_FORWARDING_POSSIBLE,
    DIRECT_POSSIBLE,
    UNKNOWN,
}

data class NatAssessment(
    val publicIpClass: IpClass,
    val localIpv4s: List<String>,
    val verdict: NatVerdict,
    val publicIp: String?,
)

/**
 * Pure IPv4 classification used by diagnostics. Operates on address literals
 * only — no DNS lookups — so it is deterministic and unit-testable.
 */
object IpClassifier {

    fun classify(address: String): IpClass {
        if (address.contains(':')) return IpClass.IPV6
        val octets = octets(address) ?: return IpClass.INVALID
        return when {
            octets[0] == 127 -> IpClass.LOOPBACK
            octets[0] == 10 -> IpClass.PRIVATE_RFC1918
            octets[0] == 172 && octets[1] in 16..31 -> IpClass.PRIVATE_RFC1918
            octets[0] == 192 && octets[1] == 168 -> IpClass.PRIVATE_RFC1918
            octets[0] == 169 && octets[1] == 254 -> IpClass.LINK_LOCAL
            octets[0] == 100 && octets[1] in 64..127 -> IpClass.CGNAT_RFC6598
            else -> IpClass.IPV4_PUBLIC
        }
    }

    /** Parses a strict IPv4 literal; rejects out-of-range octets and leading zeros. */
    fun octets(address: String): IntArray? {
        val parts = address.split('.')
        if (parts.size != 4) return null
        val result = IntArray(4)
        for (i in 0 until 4) {
            val part = parts[i]
            val value = part.toIntOrNull() ?: return null
            if (value < 0 || value > 255) return null
            if (part.length > 3) return null
            if (part.length > 1 && part[0] == '0') return null
            result[i] = value
        }
        return result
    }

    fun isPublic(address: String): Boolean = classify(address) == IpClass.IPV4_PUBLIC

    /**
     * Assesses whether inbound connections are realistically possible.
     * Public IP null means the fetch failed and the verdict is UNKNOWN.
     */
    fun assess(publicIp: String?, localIpv4s: List<String>): NatAssessment {
        val publicClass = publicIp?.let { classify(it) } ?: IpClass.INVALID
        val hasPrivateLocal = localIpv4s.any { classify(it) == IpClass.PRIVATE_RFC1918 }
        val verdict = when {
            publicIp == null -> NatVerdict.UNKNOWN
            publicClass == IpClass.CGNAT_RFC6598 -> NatVerdict.CGNAT_LIKELY
            publicClass == IpClass.PRIVATE_RFC1918 -> NatVerdict.DOUBLE_NAT
            publicClass == IpClass.IPV4_PUBLIC && hasPrivateLocal -> NatVerdict.PORT_FORWARDING_POSSIBLE
            publicClass == IpClass.IPV4_PUBLIC -> NatVerdict.DIRECT_POSSIBLE
            else -> NatVerdict.UNKNOWN
        }
        return NatAssessment(publicClass, localIpv4s, verdict, publicIp)
    }
}
