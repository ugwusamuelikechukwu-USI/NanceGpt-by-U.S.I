package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.IntegrationRegistry
import com.example.ui.components.GlassCard
import com.example.ui.components.IntegrationBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberAwaiting
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldConnected
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.MutedText
import com.example.ui.theme.SilverText
import com.example.viewmodel.NanceViewModel
import com.example.viewmodel.StreamState

@Composable
fun AdminRoutesScreen(viewModel: NanceViewModel) {
    val health by viewModel.providerHealth.collectAsStateWithLifecycle()
    val auditState by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val logs = (auditState as? StreamState.Ready)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Admin Routes & Provider Health",
                subtitle = "Authorized admin console — secrets are never displayed",
            )
        }

        items(health, key = { it.providerId }) { entry ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.providerId, style = MaterialTheme.typography.titleSmall, color = MetallicGold)
                        Text(entry.service, style = MaterialTheme.typography.bodySmall, color = SilverText)
                    }
                    val (dot, bg) = when (entry.status) {
                        "working" -> EmeraldConnected to EmeraldContainer
                        "failed" -> CoralError to CoralContainer
                        "resting" -> ElectricBlue to com.example.ui.theme.BlueContainer
                        else -> AmberAwaiting to AmberContainer
                    }
                    StatusPill(entry.status.replace("_", " ").uppercase(), dot, bg)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Requests: ${entry.totalRequests} · Fallback: ${entry.fallbackName ?: "None"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedText,
                )
                if (!entry.lastError.isNullOrBlank()) {
                    Text("Last error: ${entry.lastError}", style = MaterialTheme.typography.bodySmall, color = CoralError)
                }
            }
        }

        item {
            SectionHeader(
                title = "Integration Registry",
                subtitle = "Honest status across Firebase, Voice, GPU, Business & Hardware",
            )
        }

        items(IntegrationRegistry.items, key = { it.id }) { item ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    IntegrationBadge(item.state)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(item.detail, style = MaterialTheme.typography.bodySmall, color = SilverText)
                Text("Setup: ${item.requiredSetup}", style = MaterialTheme.typography.labelSmall, color = MutedText)
            }
        }

        item {
            SectionHeader(
                title = "Execution Audit History",
                subtitle = "${logs.size} recent append-only event(s)",
            )
        }

        items(logs.take(15), key = { it.id }) { log ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(log.toolName, style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                    StatusPill(log.outcome.uppercase(), MetallicGold, AmberContainer)
                }
                Text(log.action, style = MaterialTheme.typography.bodyMedium)
                Text(log.details, style = MaterialTheme.typography.bodySmall, color = MutedText)
            }
        }
    }
}
