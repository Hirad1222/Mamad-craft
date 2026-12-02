package com.mamadcraft.mobile.core.network

import com.mamadcraft.mobile.core.model.ReachResult

/** Identifiers for diagnostic steps; UI maps them to localized labels. */
object DiagnosticStepIds {
    const val INTERFACES = "interfaces"
    const val PUBLIC_IP = "public_ip"
    const val NAT = "nat"
    const val PORT_BIND = "port_bind"
    const val REACH_GAME = "reach_game"
    const val REACH_RCON = "reach_rcon"
}

enum class DiagnosticState { PENDING, RUNNING, DONE, WARN, FAILED, SKIPPED }

data class DiagnosticStep(
    val id: String,
    val state: DiagnosticState = DiagnosticState.PENDING,
    val detail: String? = null,
)

data class DiagnosticReport(
    val steps: List<DiagnosticStep>,
    val assessment: NatAssessment?,
    val publicIp: String?,
    val gamePortReachable: Boolean?,
    val rconPortReachable: Boolean?,
)

/**
 * Orchestrates network diagnostics. Every check degrades gracefully: a failed
 * step becomes WARN/FAILED and the report still completes.
 */
class DiagnosticsRunner(
    private val publicIpService: PublicIpService,
) {

    suspend fun run(
        hostToTest: String?,
        gamePort: Int?,
        rconPort: Int?,
        hasLocalServerDir: Boolean,
    ): DiagnosticReport {
        val steps = mutableListOf<DiagnosticStep>()

        val interfaces = NetworkInterfaces.list()
        steps += DiagnosticStep(
            id = DiagnosticStepIds.INTERFACES,
            state = if (interfaces.isEmpty()) DiagnosticState.WARN else DiagnosticState.DONE,
            detail = interfaces.joinToString(" · ") { "${it.name}: ${it.ipv4}" }
                .ifEmpty { "No active IPv4 interface" },
        )
        val localIps = interfaces.map { it.ipv4 }

        val publicIp = publicIpService.fetchPublicIp().getOrNull()
        steps += DiagnosticStep(
            id = DiagnosticStepIds.PUBLIC_IP,
            state = if (publicIp == null) DiagnosticState.FAILED else DiagnosticState.DONE,
            detail = publicIp ?: "Could not reach any public IP echo service",
        )

        val assessment = IpClassifier.assess(publicIp, localIps)
        steps += DiagnosticStep(
            id = DiagnosticStepIds.NAT,
            state = when (assessment.verdict) {
                NatVerdict.CGNAT_LIKELY, NatVerdict.DOUBLE_NAT -> DiagnosticState.WARN
                NatVerdict.PORT_FORWARDING_POSSIBLE, NatVerdict.DIRECT_POSSIBLE -> DiagnosticState.DONE
                NatVerdict.UNKNOWN -> DiagnosticState.WARN
            },
            detail = publicIp?.let { "public=$it" },
        )

        val localPort = if (hasLocalServerDir && gamePort != null && gamePort in 1..65535) {
            val canBind = PortChecker.canBind(gamePort)
            steps += DiagnosticStep(
                id = DiagnosticStepIds.PORT_BIND,
                state = DiagnosticState.DONE,
                detail = if (canBind) "free" else "busy",
            )
            canBind
        } else {
            steps += DiagnosticStep(
                id = DiagnosticStepIds.PORT_BIND,
                state = DiagnosticState.SKIPPED,
                detail = null,
            )
            null
        }

        val gameReach: ReachResult? = if (!hostToTest.isNullOrBlank() && gamePort != null && gamePort in 1..65535) {
            val result = PortChecker.isOpen(hostToTest, gamePort)
            steps += DiagnosticStep(
                id = DiagnosticStepIds.REACH_GAME,
                state = if (result.reachable) DiagnosticState.DONE else DiagnosticState.WARN,
                detail = if (result.reachable) "${result.latencyMs ?: -1} ms" else "closed/filtered",
            )
            result
        } else {
            steps += DiagnosticStep(
                id = DiagnosticStepIds.REACH_GAME,
                state = DiagnosticState.SKIPPED,
                detail = null,
            )
            null
        }

        val rconReach: ReachResult? = if (!hostToTest.isNullOrBlank() && rconPort != null && rconPort in 1..65535) {
            val result = PortChecker.isOpen(hostToTest, rconPort)
            steps += DiagnosticStep(
                id = DiagnosticStepIds.REACH_RCON,
                state = if (result.reachable) DiagnosticState.WARN else DiagnosticState.DONE,
                // RCON open to the internet is itself a security risk — flagged as WARN.
                detail = if (result.reachable) "open" else "closed/filtered",
            )
            result
        } else {
            steps += DiagnosticStep(
                id = DiagnosticStepIds.REACH_RCON,
                state = DiagnosticState.SKIPPED,
                detail = null,
            )
            null
        }

        return DiagnosticReport(
            steps = steps,
            assessment = assessment,
            publicIp = publicIp,
            gamePortReachable = gameReach?.reachable,
            rconPortReachable = rconReach?.reachable,
        )
    }
}
