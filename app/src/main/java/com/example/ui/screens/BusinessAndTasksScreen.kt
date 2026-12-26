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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.IntegrationState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GlassCard
import com.example.ui.components.IntegrationBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberAwaiting
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.BlueContainer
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
fun TasksScreen(viewModel: NanceViewModel) {
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val tasks = (tasksState as? StreamState.Ready)?.data.orEmpty()

    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var schedule by remember { mutableStateOf("Weekly Monday 09:00") }
    var requiresApproval by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Tasks & Automation",
                subtitle = "Background execution requires a configured server scheduler",
            )
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Task name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("task_name_input"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Instructions for Nancy") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = schedule,
                    onValueChange = { schedule = it },
                    label = { Text("Schedule") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = requiresApproval, onCheckedChange = { requiresApproval = it })
                    Text("Require explicit approval before execution", style = MaterialTheme.typography.bodySmall, color = SilverText)
                }
                Button(
                    onClick = {
                        viewModel.createTask(name, description, schedule, requiresApproval)
                        name = ""
                        description = ""
                    },
                    enabled = name.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MetallicGold, contentColor = MidnightBlack),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("task_create_button"),
                ) {
                    Icon(Icons.Default.AddTask, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Automation Task", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (tasks.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.AddTask,
                    title = "No automation tasks yet",
                    message = "Create approval-gated tasks here or directly through Nancy Chat.",
                )
            }
        } else {
            items(tasks, key = { it.id }) { task ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(task.name, style = MaterialTheme.typography.titleSmall)
                            Text(task.schedule, style = MaterialTheme.typography.labelSmall, color = MutedText)
                        }
                        val (dot, bg) = when (task.status) {
                            "completed" -> EmeraldConnected to EmeraldContainer
                            "awaiting_approval" -> AmberAwaiting to AmberContainer
                            "paused" -> ElectricBlue to BlueContainer
                            else -> MetallicGold to AmberContainer
                        }
                        StatusPill(task.status.replace("_", " ").uppercase(), dot, bg)
                    }
                    if (task.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(task.description, style = MaterialTheme.typography.bodySmall, color = SilverText)
                    }
                    if (task.status != "completed") {
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            IconButton(
                                onClick = {
                                    viewModel.updateTaskStatus(task.id, if (task.status == "paused") "active" else "paused")
                                },
                            ) {
                                Icon(
                                    if (task.status == "paused") Icons.Default.PlayArrow else Icons.Default.Pause,
                                    contentDescription = "Toggle pause",
                                    tint = ElectricBlue,
                                )
                            }
                            IconButton(onClick = { viewModel.updateTaskStatus(task.id, "completed") }) {
                                Icon(Icons.Default.Check, contentDescription = "Complete task", tint = EmeraldConnected)
                            }
                            IconButton(onClick = { viewModel.deleteTask(task.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete task", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BusinessScreen() {
    val modules = listOf(
        Triple("Unified Inbox (WhatsApp / IG / FB)", "Routine replies & Day 1/3/7 follow-ups with Chase Now.", IntegrationState.AWAITING_CREDENTIALS),
        Triple("Public Pages (/b/{business-name})", "Services, real pricing, stock & booking slots.", IntegrationState.AWAITING_CREDENTIALS),
        Triple("Ads Boost Assistant", "3 copy options, budget math & explicit approval before spend.", IntegrationState.AWAITING_CREDENTIALS),
        Triple("Books & Fraud Signal Review", "Duplicate payments, invoice checks & changed bank details — requires live financial feed.", IntegrationState.AWAITING_CREDENTIALS),
        Triple("Jobs Tools (Contract / CV / Notes)", "Available immediately via Nancy Chat using Gemini.", IntegrationState.ACTIVE),
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            SectionHeader(
                title = "Business Automation",
                subtitle = "Zero fabricated metrics — external channels require OAuth credentials",
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
        items(modules) { (title, detail, state) ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(4.dp))
                Text(detail, style = MaterialTheme.typography.bodySmall, color = SilverText)
                Spacer(modifier = Modifier.height(8.dp))
                IntegrationBadge(state)
            }
        }
    }
}
