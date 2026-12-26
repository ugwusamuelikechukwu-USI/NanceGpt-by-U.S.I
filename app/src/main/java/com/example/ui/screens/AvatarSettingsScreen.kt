package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AvatarCatalog
import com.example.ui.components.GlassCard
import com.example.ui.components.NancyAvatarView
import com.example.ui.components.SectionHeader
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.MutedText
import com.example.ui.theme.SilverText
import com.example.viewmodel.NanceViewModel
import com.example.viewmodel.StreamState

@Composable
fun AvatarSettingsScreen(
    viewModel: NanceViewModel,
    onSignOut: () -> Unit,
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val memoriesState by viewModel.memoriesState.collectAsStateWithLifecycle()
    val autoSpeak by viewModel.autoSpeak.collectAsStateWithLifecycle()
    val captionsEnabled by viewModel.captionsEnabled.collectAsStateWithLifecycle()
    val privateUri by viewModel.privateAvatarUri.collectAsStateWithLifecycle()
    val speaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val listening by viewModel.isListening.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()

    val profile = (profileState as? StreamState.Ready)?.data
    val memories = (memoriesState as? StreamState.Ready)?.data.orEmpty()

    var selectedAvatar by remember { mutableStateOf(AvatarCatalog.OFFICIAL_ID) }
    var rate by remember { mutableFloatStateOf(1.0f) }
    var pitch by remember { mutableFloatStateOf(1.0f) }
    var newMemory by remember { mutableStateOf("") }
    var memCategory by remember { mutableStateOf("preference") }

    LaunchedEffect(profile) {
        if (profile != null) {
            selectedAvatar = profile.selectedAvatarId
            rate = profile.voiceSpeechRate.toFloat()
            pitch = profile.voicePitch.toFloat()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            selectedAvatar = AvatarCatalog.PRIVATE_UPLOAD_ID
            viewModel.savePrivateAvatarUri(uri.toString())
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Avatar, Voice & Memory",
                subtitle = "Photorealistic human avatars only — private uploads stay on-device",
            )
        }

        // Big Screen Preview
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = MetallicGold.copy(alpha = 0.4f)) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    NancyAvatarView(
                        avatarId = selectedAvatar,
                        privateAvatarUri = privateUri,
                        speaking = speaking,
                        listening = listening,
                        audioLevel = audioLevel,
                        size = 172.dp,
                        showStatusLabel = true,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = AvatarCatalog.resolve(selectedAvatar).subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverText,
                    )
                }
            }
        }

        // Avatar selection
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Select Photorealistic Avatar", style = MaterialTheme.typography.titleSmall, color = MetallicGold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AvatarCatalog.builtInAvatars.forEach { av ->
                        val active = selectedAvatar == av.id
                        Surface(
                            onClick = { selectedAvatar = av.id },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) MetallicGold.copy(alpha = 0.16f) else MidnightBlack,
                            border = BorderStroke(1.dp, if (active) MetallicGold else GlassBorder),
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                NancyAvatarView(
                                    avatarId = av.id,
                                    privateAvatarUri = null,
                                    speaking = false,
                                    listening = false,
                                    audioLevel = 0f,
                                    size = 56.dp,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(av.name, style = MaterialTheme.typography.labelSmall, color = if (active) MetallicGold else SilverText)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = ElectricBlue)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Upload Private Personal Avatar", color = ElectricBlue)
                }
            }
        }

        // Voice Tuning
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Voice & Speech Settings", style = MaterialTheme.typography.titleSmall, color = MetallicGold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Auto-speak Nancy replies", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = autoSpeak, onCheckedChange = { viewModel.setAutoSpeak(it) })
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Show captions & status", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = captionsEnabled, onCheckedChange = { viewModel.setCaptionsEnabled(it) })
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text("Speech Rate: ${"%.2f".format(rate)}x", style = MaterialTheme.typography.labelSmall, color = SilverText)
                Slider(value = rate, onValueChange = { rate = it }, valueRange = 0.6f..1.6f)
                Text("Voice Pitch: ${"%.2f".format(pitch)}", style = MaterialTheme.typography.labelSmall, color = SilverText)
                Slider(value = pitch, onValueChange = { pitch = it }, valueRange = 0.7f..1.4f)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.speakText("Hello, I am Nancy. Your voice settings are active.") },
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Test Voice")
                    }
                    Button(
                        onClick = {
                            viewModel.updateAvatarAndVoiceSettings(
                                avatarId = selectedAvatar,
                                rate = rate.toDouble(),
                                pitch = pitch.toDouble(),
                                provider = profile?.preferredProvider ?: "gemini-4-hydrogen",
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MetallicGold, contentColor = MidnightBlack),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("avatar_save_button"),
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Private Memory Manager
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Private Long-Term Memory (${memories.size})", style = MaterialTheme.typography.titleSmall, color = ElectricBlue)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = newMemory,
                    onValueChange = { newMemory = it },
                    label = { Text("Add a memory note for Nancy") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("preference", "fact", "project").forEach { cat ->
                        FilterChip(selected = memCategory == cat, onClick = { memCategory = cat }, label = { Text(cat, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Button(
                    onClick = {
                        viewModel.addMemory(newMemory, memCategory)
                        newMemory = ""
                    },
                    enabled = newMemory.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = MidnightBlack),
                ) {
                    Text("Save Memory", fontWeight = FontWeight.Bold)
                }
            }
        }

        items(memories, key = { it.id }) { mem ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mem.content, style = MaterialTheme.typography.bodyMedium)
                        Text("${mem.category.uppercase()} · Source: ${mem.source}", style = MaterialTheme.typography.labelSmall, color = MutedText)
                    }
                    IconButton(onClick = { viewModel.deleteMemory(mem.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete memory", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out (${viewModel.userEmail ?: "Account"})", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
