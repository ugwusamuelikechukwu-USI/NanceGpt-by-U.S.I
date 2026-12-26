package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.data.IntegrationState
import com.example.ui.components.GlassCard
import com.example.ui.components.IntegrationBadge
import com.example.ui.components.SectionHeader
import com.example.ui.navigation.NanceRoutes
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldConnected
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.MutedText

private data class HubDestination(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val state: IntegrationState,
)

@Composable
fun HubScreen(
    isAdmin: Boolean,
    onNavigate: (String) -> Unit,
) {
    val destinations = buildList {
        add(HubDestination(NanceRoutes.VOICE_LIVE, "Live Voice Conversation", "Hands-free on-device STT/TTS + streaming Gemini with barge-in", Icons.Default.GraphicEq, EmeraldConnected, IntegrationState.LOCAL_ONLY))
        add(HubDestination(NanceRoutes.CREATE, "Create Studio & Content Planner", "Flyers, resumes, content plans & Gemini images (Blaze)", Icons.Default.Palette, MetallicGold, IntegrationState.ACTIVE))
        add(HubDestination(NanceRoutes.CLASSROOM, "Classroom & My Learning", "AI lessons, visual teaching board, 4-Q quizzes & saved progress", Icons.Default.School, EmeraldConnected, IntegrationState.ACTIVE))
        add(HubDestination(NanceRoutes.RESEARCH, "Research & Analysis", "Structured research briefs & citation-check workflows", Icons.Default.Science, ElectricBlue, IntegrationState.ACTIVE))
        add(HubDestination(NanceRoutes.CODE, "Code & Website Builder", "Generate & validate HTML/CSS/JS; Cloudflare Pages deploy status", Icons.Default.Code, ElectricBlue, IntegrationState.ACTIVE))
        add(HubDestination(NanceRoutes.TASKS, "Tasks & Automation", "Natural-language tasks with approval gating & Firestore logs", Icons.Default.TaskAlt, MetallicGold, IntegrationState.ACTIVE))
        add(HubDestination(NanceRoutes.BUSINESS, "Business Automation", "Inbox, bookings, Ads Boost & public pages readiness", Icons.Default.BusinessCenter, Color(0xFFF59E0B), IntegrationState.AWAITING_CREDENTIALS))
        add(HubDestination(NanceRoutes.DEVICES, "Smart Home & Devices", "Home Assistant, ESP32-S3, INMP441, MQTT & CCTV registry", Icons.Default.Devices, Color(0xFFF59E0B), IntegrationState.AWAITING_HARDWARE))
        add(HubDestination(NanceRoutes.RECEPTION, "Reception & Travel Assistant", "Guest greeting, multilingual scripts & travel planning drafts", Icons.Default.Hotel, ElectricBlue, IntegrationState.LOCAL_ONLY))
        add(HubDestination(NanceRoutes.AVATAR, "Avatar, Voice & Memory", "Photorealistic avatars, private upload, TTS tuning & memory", Icons.Default.Face, MetallicGold, IntegrationState.LOCAL_ONLY))
        if (isAdmin) {
            add(HubDestination(NanceRoutes.ADMIN, "Admin Routes & Telemetry", "Provider health, failover state, audit logs & quotas", Icons.Default.AdminPanelSettings, EmeraldConnected, IntegrationState.ACTIVE))
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            SectionHeader(
                title = "Platform Workspaces",
                subtitle = "Every module shows its honest live or credential status",
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        items(destinations, key = { it.route }) { item ->
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onNavigate(item.route) },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(item.accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(item.icon, contentDescription = null, tint = item.accent, modifier = Modifier.size(22.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MutedText)
                        Spacer(modifier = Modifier.height(6.dp))
                        IntegrationBadge(item.state)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MutedText)
                }
            }
        }
    }
}
