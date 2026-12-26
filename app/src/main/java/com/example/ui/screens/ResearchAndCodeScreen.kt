package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.IntegrationState
import com.example.ui.components.GlassCard
import com.example.ui.components.IntegrationBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SilverText
import com.example.viewmodel.NanceViewModel

@Composable
fun ResearchScreen(viewModel: NanceViewModel) {
    val output by viewModel.researchOutput.collectAsStateWithLifecycle()
    val loading by viewModel.researchLoading.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Research & Analysis",
                subtitle = "Structured synthesis with honest source caveats (no fabricated URLs)",
                trailing = { IntegrationBadge(IntegrationState.ACTIVE) },
            )
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Note: Live OpenAlex/Crossref/arXiv/PubMed web fetching requires backend API integration. Nancy produces structured research briefs and verification checklists without inventing citations.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText,
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Research question or topic") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("research_query_input"),
                    minLines = 3,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { viewModel.runResearchBrief(query) },
                    enabled = !loading && query.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = MidnightBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("research_run_button"),
                ) {
                    if (loading) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MidnightBlack, strokeWidth = 2.dp)
                    else {
                        Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Generate Research Brief", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (output.isNotBlank()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ElectricBlue.copy(alpha = 0.4f)) {
                    Text("Research Synthesis", style = MaterialTheme.typography.titleSmall, color = ElectricBlue)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(output, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
fun CodeBuilderScreen(viewModel: NanceViewModel) {
    val output by viewModel.codeOutput.collectAsStateWithLifecycle()
    val loading by viewModel.codeLoading.collectAsStateWithLifecycle()
    var spec by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Code & Website Builder",
                subtitle = "Generate & review clean code with Nancy",
            )
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = MetallicGold.copy(alpha = 0.3f)) {
                Icon(Icons.Default.CloudOff, contentDescription = null, tint = MetallicGold, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.height(6.dp))
                Text("Cloudflare Pages Publishing", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Requires server-side CLOUDFLARE_API_TOKEN and CLOUDFLARE_ACCOUNT_ID before /s/{site-slug} deployments can go live.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText,
                )
                Spacer(modifier = Modifier.height(6.dp))
                IntegrationBadge(IntegrationState.AWAITING_CREDENTIALS)
            }
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = spec,
                    onValueChange = { spec = it },
                    label = { Text("Describe the website, component, or script") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("code_spec_input"),
                    minLines = 3,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { viewModel.runCodeAssist(spec) },
                    enabled = !loading && spec.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MetallicGold, contentColor = MidnightBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("code_generate_button"),
                ) {
                    if (loading) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MidnightBlack, strokeWidth = 2.dp)
                    else {
                        Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Generate Code Draft", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (output.isNotBlank()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = MetallicGold.copy(alpha = 0.4f)) {
                    Text("Generated Code", style = MaterialTheme.typography.titleSmall, color = MetallicGold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        output,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
