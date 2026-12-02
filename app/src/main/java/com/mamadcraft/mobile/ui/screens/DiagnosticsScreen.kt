package com.mamadcraft.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mamadcraft.mobile.AppContainer
import com.mamadcraft.mobile.R
import com.mamadcraft.mobile.core.model.ServerRuntime
import com.mamadcraft.mobile.core.network.DiagnosticState
import com.mamadcraft.mobile.core.network.DiagnosticStep
import com.mamadcraft.mobile.core.network.DiagnosticStepIds
import com.mamadcraft.mobile.core.network.NatVerdict
import com.mamadcraft.mobile.ui.components.InfoCard
import com.mamadcraft.mobile.ui.components.SectionHeader
import com.mamadcraft.mobile.util.VmFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class DiagnosticsViewModel(private val container: AppContainer) : ViewModel() {

    val steps = MutableStateFlow<List<DiagnosticStep>>(emptyList())
    val verdict = MutableStateFlow<NatVerdict?>(null)
    val publicIp = MutableStateFlow<String?>(null)
    val running = MutableStateFlow(false)
    val prefilled = MutableStateFlow(false)

    val host = MutableStateFlow("")
    val port = MutableStateFlow("")
    val rconPort = MutableStateFlow("")

    fun prefill() {
        if (prefilled.value) return
        prefilled.value = true
        val server = container.servers.servers.value.firstOrNull() ?: return
        host.value = server.hostAddress ?: ""
        port.value = server.port.toString()
        rconPort.value = server.rconPort.toString()
    }

    fun run() {
        if (running.value) return
        running.value = true
        steps.value = listOf(
            DiagnosticStep(DiagnosticStepIds.INTERFACES, DiagnosticState.RUNNING),
            DiagnosticStep(DiagnosticStepIds.PUBLIC_IP),
            DiagnosticStep(DiagnosticStepIds.NAT),
            DiagnosticStep(DiagnosticStepIds.PORT_BIND),
            DiagnosticStep(DiagnosticStepIds.REACH_GAME),
            DiagnosticStep(DiagnosticStepIds.REACH_RCON),
        )
        viewModelScope.launch {
            val hasLocal = container.servers.servers.value.any { it.runtime == ServerRuntime.LOCAL }
            val report = container.diagnostics.run(
                hostToTest = host.value.ifBlank { null },
                gamePort = port.value.toIntOrNull(),
                rconPort = rconPort.value.toIntOrNull(),
                hasLocalServerDir = hasLocal,
            )
            steps.value = report.steps
            verdict.value = report.assessment?.verdict
            publicIp.value = report.publicIp
            running.value = false
        }
    }
}

@Composable
fun DiagnosticsScreen(container: AppContainer) {
    val viewModel: DiagnosticsViewModel = viewModel(factory = VmFactory { DiagnosticsViewModel(container) })
    val steps by viewModel.steps.collectAsState()
    val verdict by viewModel.verdict.collectAsState()
    val publicIp by viewModel.publicIp.collectAsState()
    val running by viewModel.running.collectAsState()

    viewModel.prefill()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.diag_title), style = MaterialTheme.typography.headlineSmall)

        OutlinedTextField(
            value = viewModel.host.value,
            onValueChange = { viewModel.host.value = it },
            label = { Text(stringResource(R.string.diag_field_host)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = viewModel.port.value,
                onValueChange = { viewModel.port.value = it },
                label = { Text(stringResource(R.string.diag_field_port)) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = viewModel.rconPort.value,
                onValueChange = { viewModel.rconPort.value = it },
                label = { Text(stringResource(R.string.diag_field_rcon_port)) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            stringResource(R.string.diag_need_server),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Button(onClick = { viewModel.run() }, enabled = !running, modifier = Modifier.fillMaxWidth()) {
            Text(if (running) stringResource(R.string.diag_running) else stringResource(R.string.diag_run))
        }

        if (steps.isNotEmpty()) {
            SectionHeader(stringResource(R.string.diag_public_ip))
            Text(publicIp ?: "—", style = MaterialTheme.typography.bodyLarge)

            steps.forEach { step ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = when (step.state) {
                                DiagnosticState.DONE -> Icons.Filled.Check
                                DiagnosticState.WARN, DiagnosticState.SKIPPED -> Icons.Filled.Warning
                                DiagnosticState.FAILED -> Icons.Filled.Close
                                else -> Icons.Filled.Warning
                            },
                            contentDescription = null,
                            tint = when (step.state) {
                                DiagnosticState.DONE -> MaterialTheme.colorScheme.primary
                                DiagnosticState.WARN -> MaterialTheme.colorScheme.tertiary
                                DiagnosticState.FAILED -> MaterialTheme.colorScheme.error
                                DiagnosticState.SKIPPED -> MaterialTheme.colorScheme.outline
                                else -> MaterialTheme.colorScheme.outline
                            },
                        )
                        Column(modifier = Modifier.padding(start = 10.dp)) {
                            Text(stringResource(stepLabel(step.id)), style = MaterialTheme.typography.bodyLarge)
                            step.detail?.let { detail ->
                                Text(
                                    detail,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        verdict?.let { v ->
            SectionHeader(stringResource(R.string.diag_verdict_title))
            InfoCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(stringResource(verdictTitle(v)), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    when (v) {
                        NatVerdict.CGNAT_LIKELY -> Text(stringResource(R.string.diag_verdict_cgnat_body), style = MaterialTheme.typography.bodyMedium)
                        NatVerdict.DOUBLE_NAT -> Text(stringResource(R.string.diag_verdict_double_nat_body), style = MaterialTheme.typography.bodyMedium)
                        NatVerdict.PORT_FORWARDING_POSSIBLE -> {
                            val port = viewModel.port.value.toIntOrNull() ?: 25565
                            val rcon = viewModel.rconPort.value.toIntOrNull() ?: 25575
                            Text(
                                stringResource(R.string.diag_verdict_forward_body, port),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                stringResource(R.string.diag_reco_forwarding, port, rcon),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        NatVerdict.DIRECT_POSSIBLE -> Text(stringResource(R.string.diag_verdict_direct_body), style = MaterialTheme.typography.bodyMedium)
                        NatVerdict.UNKNOWN -> Text(stringResource(R.string.diag_verdict_unknown_body), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        SectionHeader(stringResource(R.string.diag_guide_title))
        InfoCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.diag_guide_portforward_body), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.diag_guide_cgnat_body), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.diag_guide_tunnel_body), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.diag_guide_security_body), style = MaterialTheme.typography.bodyMedium)
            }
        }

        SectionHeader(stringResource(R.string.diag_reco_title))
        InfoCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val port = viewModel.port.value.toIntOrNull() ?: 25565
                val rcon = viewModel.rconPort.value.toIntOrNull() ?: 25575
                Text(stringResource(R.string.diag_reco_forwarding, port, rcon), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.diag_reco_tunnel), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.diag_reco_vpn), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.diag_reco_vps), style = MaterialTheme.typography.bodyMedium)
            }
        }

        Text(
            stringResource(R.string.diag_caveat_same_lan),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun stepLabel(id: String): Int = when (id) {
    DiagnosticStepIds.INTERFACES -> R.string.diag_step_interfaces
    DiagnosticStepIds.PUBLIC_IP -> R.string.diag_step_public_ip
    DiagnosticStepIds.NAT -> R.string.diag_step_nat
    DiagnosticStepIds.PORT_BIND -> R.string.diag_step_port_bind
    DiagnosticStepIds.REACH_GAME -> R.string.diag_step_reach_game
    DiagnosticStepIds.REACH_RCON -> R.string.diag_step_reach_rcon
    else -> R.string.error
}

private fun verdictTitle(verdict: NatVerdict): Int = when (verdict) {
    NatVerdict.CGNAT_LIKELY,
    NatVerdict.DOUBLE_NAT,
    NatVerdict.PORT_FORWARDING_POSSIBLE,
    NatVerdict.DIRECT_POSSIBLE,
    NatVerdict.UNKNOWN,
    -> R.string.diag_verdict_title
}
