package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AvatarCatalog
import com.example.data.Conversation
import com.example.data.UserProfile
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GlassCard
import com.example.ui.components.NancyAvatarView
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.navigation.NanceRoutes
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldConnected
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.MutedText
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SilverText
import com.example.viewmodel.NanceViewModel
import com.example.viewmodel.StreamState

@Composable
fun HomeScreen(
    viewModel: NanceViewModel,
    onNavigate: (String) -> Unit,
    onOpenConversation: (String) -> Unit,
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val convState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val memState by viewModel.memoriesState.collectAsStateWithLifecycle()
    val lessonState by viewModel.lessonsState.collectAsStateWithLifecycle()
    val taskState by viewModel.tasksState.collectAsStateWithLifecycle()
    val speaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val listening by viewModel.isListening.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val privateUri by viewModel.privateAvatarUri.collectAsStateWithLifecycle()

    val profile: UserProfile? = (profileState as? StreamState.Ready)?.data
    val conversations: List<Conversation> = (convState as? StreamState.Ready)?.data.orEmpty()
    val memoryCount = (memState as? StreamState.Ready)?.data?.size ?: 0
    val lessonCount = (lessonState as? StreamState.Ready)?.data?.size ?: 0
    val taskCount = (taskState as? StreamState.Ready)?.data?.size ?: 0
    val avatarId = profile?.selectedAvatarId ?: AvatarCatalog.OFFICIAL_ID

    val heroPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_hero_ambient_1798267308776) else null

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBlack),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, MetallicGold.copy(alpha = 0.35f)),
                color = ObsidianSurface,
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = R.drawable.img_hero_ambient_1798267308776,
                        contentDescription = null,
                        placeholder = heroPreview,
                        error = heroPreview,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MidnightBlack.copy(alpha = 0.90f),
                                        MidnightBlack.copy(alpha = 0.72f),
                                        MidnightBlack.copy(alpha = 0.45f),
                                    ),
                                ),
                            ),
                    )
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                StatusPill("NANCY · ONLINE", EmeraldConnected, EmeraldContainer)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Welcome, ${profile?.displayName?.substringBefore(" ") ?: "Friend"}",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "One unified intelligence across chat, voice, creation, learning, business, and connected devices.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SilverText,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            NancyAvatarView(
                                avatarId = avatarId,
                                privateAvatarUri = privateUri,
                                speaking = speaking,
                                listening = listening,
                                audioLevel = audioLevel,
                                size = 88.dp,
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onNavigate(NanceRoutes.NANCY) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MetallicGold,
                                    contentColor = MidnightBlack,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("home_talk_nancy_button"),
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Talk to Nancy", fontWeight = FontWeight.Bold)
                            }
                            Surface(
                                onClick = { onNavigate(NanceRoutes.VOICE_LIVE) },
                                shape = RoundedCornerShape(14.dp),
                                color = EmeraldContainer,
                                border = BorderStroke(1.dp, EmeraldConnected.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("home_live_voice_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Default.GraphicEq, contentDescription = "Live voice", tint = EmeraldConnected, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Live", style = MaterialTheme.typography.labelLarge, color = EmeraldConnected)
                                }
                            }
                            Surface(
                                onClick = { onNavigate(NanceRoutes.AVATAR) },
                                shape = RoundedCornerShape(14.dp),
                                color = MidnightBlack.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("home_avatar_voice_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Mic, contentDescription = "Voice & Avatar settings", tint = ElectricBlue, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live Stats Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricTile("CHATS", "${conversations.size}", MetallicGold, Icons.Default.ChatBubbleOutline, Modifier.weight(1f)) {
                    onNavigate(NanceRoutes.NANCY)
                }
                MetricTile("MEMORIES", "$memoryCount", ElectricBlue, Icons.Default.Psychology, Modifier.weight(1f)) {
                    onNavigate(NanceRoutes.AVATAR)
                }
                MetricTile("LESSONS", "$lessonCount", EmeraldConnected, Icons.Default.School, Modifier.weight(1f)) {
                    onNavigate(NanceRoutes.CLASSROOM)
                }
                MetricTile("TASKS", "$taskCount", BrightGold, Icons.Default.TaskAlt, Modifier.weight(1f)) {
                    onNavigate(NanceRoutes.TASKS)
                }
            }
        }

        // Quick Workspaces
        item {
            SectionHeader(
                title = "Core Workspaces",
                subtitle = "Unified tools directly accessible from Nancy",
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickWorkspaceCard(
                    title = "Create Studio",
                    subtitle = "Flyers, CVs, images & plans",
                    icon = Icons.Default.Palette,
                    accent = MetallicGold,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(NanceRoutes.CREATE) },
                )
                QuickWorkspaceCard(
                    title = "Classroom",
                    subtitle = "Board lessons & 4-Q quiz",
                    icon = Icons.Default.School,
                    accent = EmeraldConnected,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(NanceRoutes.CLASSROOM) },
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickWorkspaceCard(
                    title = "Research",
                    subtitle = "Structured briefs & checks",
                    icon = Icons.Default.Science,
                    accent = ElectricBlue,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(NanceRoutes.RESEARCH) },
                )
                QuickWorkspaceCard(
                    title = "Devices",
                    subtitle = "Home Assistant & ESP32",
                    icon = Icons.Default.Devices,
                    accent = Color(0xFFF59E0B),
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(NanceRoutes.DEVICES) },
                )
            }
        }

        // Recent Conversations
        item {
            SectionHeader(
                title = "Recent Conversations",
                subtitle = "Persistent across reloads in Cloud Firestore",
                trailing = {
                    Surface(
                        onClick = { onNavigate(NanceRoutes.NANCY) },
                        shape = RoundedCornerShape(99.dp),
                        color = Color.Transparent,
                        modifier = Modifier.height(48.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        ) {
                            Text("Open", style = MaterialTheme.typography.labelLarge, color = MetallicGold)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MetallicGold, modifier = Modifier.size(16.dp))
                        }
                    }
                },
            )
        }

        if (conversations.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.ChatBubbleOutline,
                    title = "No conversations yet",
                    message = "Start talking to Nancy with text, voice, or an image to save your first thread.",
                    action = {
                        Button(
                            onClick = { onNavigate(NanceRoutes.NANCY) },
                            colors = ButtonDefaults.buttonColors(containerColor = MetallicGold, contentColor = MidnightBlack),
                        ) {
                            Text("Start First Chat")
                        }
                    },
                )
            }
        } else {
            items(conversations.take(4), key = { it.id }) { conv ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onOpenConversation(conv.id) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MetallicGold.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, tint = MetallicGold, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = conv.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = conv.lastMessagePreview.ifBlank { "No messages yet" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${conv.messageCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricBlue,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    GlassCard(
        modifier = modifier,
        padding = 10.dp,
        borderColor = accent.copy(alpha = 0.25f),
        onClick = onClick,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MutedText, maxLines = 1)
    }
}

@Composable
private fun QuickWorkspaceCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    GlassCard(
        modifier = modifier,
        borderColor = GlassBorder,
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MutedText, maxLines = 2)
    }
}
