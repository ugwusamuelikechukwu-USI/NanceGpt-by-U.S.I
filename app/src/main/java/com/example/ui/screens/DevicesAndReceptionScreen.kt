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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.MutedText
import com.example.ui.theme.SilverText
import com.example.viewmodel.NanceViewModel
import com.example.viewmodel.StreamState

@Composable
fun DevicesScreen(viewModel: NanceViewModel) {
    val devicesState by viewModel.devicesState.collectAsStateWithLifecycle()
    val devices = (devicesState as? StreamState.Ready)?.data.orEmpty()

    var name by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("Bedroom") }
    var protocol by remember { mutableStateOf("home_assistant") }
    var notes by remember { mutableStateOf("") }
    val protocols = listOf("home_assistant", "esp32_s3", "mqtt", "bluetooth", "camera")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Smart Home & Physical World",
                subtitle = "Devices stay honestly marked until paired with real hardware/credentials",
            )
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Register Hardware / Hub Endpoint", style = MaterialTheme.typography.titleSmall, color = MetallicGold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Existing ESP32-S3 + INMP441 relay hardware is supported via Home Assistant/MQTT. No device state is ever simulated.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText,
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Device name") },
                    placeholder = { Text("e.g., Bedroom Relay Light") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("device_name_input"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Room / Zone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(protocols) { p ->
                        FilterChip(
                            selected = protocol == p,
                            onClick = { protocol = p },
                            label = { Text(p.replace("_", " ").uppercase(), style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Hardware notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        viewModel.registerDevice(name, room, protocol, notes)
                        name = ""
                        notes = ""
                    },
                    enabled = name.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MetallicGold, contentColor = MidnightBlack),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("device_register_button"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Register Device", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (devices.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.Devices,
                    title = "No physical devices registered",
                    message = "Add your Home Assistant hub, ESP32-S3 relay, or old-phone camera route to track pairing readiness.",
                )
            }
        } else {
            items(devices, key = { it.id }) { device ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(device.name, style = MaterialTheme.typography.titleSmall)
                            Text("${device.room} · ${device.protocol.replace("_", " ").uppercase()}", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                            if (!device.notes.isNullOrBlank()) {
                                Text(device.notes, style = MaterialTheme.typography.bodySmall, color = MutedText)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            val isHw = device.endpointStatus == "awaiting_hardware"
                            StatusPill(
                                label = device.endpointStatus.replace("_", " ").uppercase(),
                                dotColor = if (isHw) CoralError else AmberAwaiting,
                                backgroundColor = if (isHw) CoralContainer else AmberContainer,
                            )
                        }
                        IconButton(onClick = { viewModel.removeDevice(device.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove device", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReceptionScreen(onOpenChat: () -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Reception & Travel Assistant",
                subtitle = "Multilingual guest greetings, enquiry scripts & itinerary planning",
            )
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ElectricBlue.copy(alpha = 0.4f)) {
                Icon(Icons.Default.Hotel, contentDescription = null, tint = ElectricBlue)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Hotel Reception Mode", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Use Nancy Chat for live multilingual greetings, guest FAQs, and travel planning drafts. Live phone/WhatsApp call routing and flight/hotel bookings require connected external providers and explicit purchase approval.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText,
                )
                Spacer(modifier = Modifier.height(8.dp))
                IntegrationBadge(IntegrationState.AWAITING_CREDENTIALS)
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onOpenChat,
                    colors = ButtonDefaults.buttonColors(containerColor = MetallicGold, contentColor = MidnightBlack),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Launch Nancy Concierge Chat", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
