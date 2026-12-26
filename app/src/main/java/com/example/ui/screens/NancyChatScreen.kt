package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AvatarCatalog
import com.example.data.ChatMessage
import com.example.ui.components.GlassCard
import com.example.ui.components.NancyAvatarView
import com.example.ui.components.StatusPill
import com.example.ui.theme.BlueContainer
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElevatedCharcoal
import com.example.ui.theme.EmeraldConnected
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.MutedText
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SilverText
import com.example.viewmodel.NanceViewModel
import com.example.viewmodel.StreamState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NancyChatScreen(
    viewModel: NanceViewModel,
    onOpenLiveVoice: () -> Unit = {},
) {
    val context = LocalContext.current
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val convState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val msgState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()
    val speaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val listening by viewModel.isListening.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val privateUri by viewModel.privateAvatarUri.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeConversationId.collectAsStateWithLifecycle()

    val profile = (profileState as? StreamState.Ready)?.data
    val avatarId = profile?.selectedAvatarId ?: AvatarCatalog.OFFICIAL_ID
    val conversations = (convState as? StreamState.Ready)?.data.orEmpty()
    val messages = (msgState as? StreamState.Ready)?.data.orEmpty()

    var input by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var attachedLabel by remember { mutableStateOf<String?>(null) }
    var avatarExpanded by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var renameTargetId by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }

    val listState = rememberLazyListState()

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()?.let { bmp ->
                val maxDim = 1024
                val scaled = if (bmp.width > maxDim || bmp.height > maxDim) {
                    val ratio = maxDim.toFloat() / maxOf(bmp.width, bmp.height).toFloat()
                    Bitmap.createScaledBitmap(bmp, (bmp.width * ratio).toInt(), (bmp.height * ratio).toInt(), true)
                } else bmp
                attachedBitmap = scaled
                attachedLabel = "Attached photo"
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.startVoiceCapture(
                onPartial = { input = it },
                onFinal = { spoken ->
                    input = ""
                    viewModel.sendNancyMessage(spoken)
                },
            )
        }
    }

    LaunchedEffect(messages.size, streamingReply) {
        val target = (messages.size + if (streamingReply != null) 1 else 0) - 1
        if (target >= 0) {
            listState.animateScrollToItem(target)
        }
    }

    val suggestions = listOf(
        "Remember I prefer concise executive summaries",
        "Draft a 30-second product advert script",
        "Teach me basics of solar energy",
        "Turn on my bedroom light",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBlack)
            .imePadding(),
    ) {
        // Nancy Header Strip + Floating Avatar
        Surface(
            color = ObsidianSurface,
            border = BorderStroke(1.dp, GlassBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NancyAvatarView(
                        avatarId = avatarId,
                        privateAvatarUri = privateUri,
                        speaking = speaking,
                        listening = listening,
                        audioLevel = audioLevel,
                        size = 48.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = AvatarCatalog.resolve(avatarId).name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = when {
                                listening -> "Listening via microphone..."
                                speaking -> "Speaking (on-device TTS)"
                                isSending -> "Thinking with Gemini..."
                                else -> "Unified AI · gemini-4-hydrogen"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (listening) EmeraldConnected else if (speaking) MetallicGold else ElectricBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onOpenLiveVoice,
                        modifier = Modifier.testTag("chat_live_voice_button"),
                    ) {
                        Icon(Icons.Default.GraphicEq, contentDescription = "Open live voice conversation", tint = EmeraldConnected)
                    }
                    IconButton(
                        onClick = { showHistorySheet = true },
                        modifier = Modifier.testTag("chat_history_button"),
                    ) {
                        Icon(Icons.Default.History, contentDescription = "Conversations", tint = SilverText)
                    }
                    IconButton(
                        onClick = { viewModel.startNewConversation() },
                        modifier = Modifier.testTag("chat_new_button"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "New conversation", tint = MetallicGold)
                    }
                    IconButton(
                        onClick = { avatarExpanded = !avatarExpanded },
                        modifier = Modifier.testTag("chat_expand_avatar_button"),
                    ) {
                        Icon(
                            if (avatarExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Expand Nancy avatar",
                            tint = ElectricBlue,
                        )
                    }
                }

                AnimatedVisibility(visible = avatarExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        NancyAvatarView(
                            avatarId = avatarId,
                            privateAvatarUri = privateUri,
                            speaking = speaking,
                            listening = listening,
                            audioLevel = audioLevel,
                            size = 164.dp,
                            showStatusLabel = true,
                        )
                        if (speaking) {
                            TextButton(onClick = { viewModel.stopSpeaking() }) {
                                Icon(Icons.Default.Stop, contentDescription = null, tint = MetallicGold, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Interrupt Nancy", color = MetallicGold)
                            }
                        }
                    }
                }
            }
        }

        // Error banners
        if (chatError != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = chatError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { viewModel.clearChatError() }) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss error", tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        if (voiceError != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = BlueContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = voiceError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = ElectricBlue,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { viewModel.clearVoiceError() }) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss voice notice", tint = ElectricBlue, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Message list
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (messages.isEmpty() && streamingReply == null) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        NancyAvatarView(
                            avatarId = avatarId,
                            privateAvatarUri = privateUri,
                            speaking = speaking,
                            listening = listening,
                            audioLevel = audioLevel,
                            size = 112.dp,
                            showStatusLabel = true,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "How can I help you right now?",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Ask anything by text, voice, or photo. Nancy routes tools, saves memory, and tells you honestly what needs credentials.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText,
                            modifier = Modifier.widthIn(max = 340.dp),
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(suggestions) { chipText ->
                                Surface(
                                    onClick = { viewModel.sendNancyMessage(chipText) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = ElevatedCharcoal,
                                    border = BorderStroke(1.dp, GlassBorder),
                                ) {
                                    Text(
                                        text = chipText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id.ifBlank { "${it.role}_${it.text.hashCode()}" } }) { msg ->
                ChatBubble(
                    message = msg,
                    onSpeak = { viewModel.speakText(msg.text) },
                )
            }

            if (streamingReply != null) {
                item {
                    ChatBubble(
                        message = ChatMessage(role = "model", text = streamingReply.orEmpty(), providerUsed = "streaming..."),
                        onSpeak = null,
                    )
                }
            } else if (isSending) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 8.dp, top = 4.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = MetallicGold, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Nancy is thinking...", style = MaterialTheme.typography.bodySmall, color = SilverText)
                    }
                }
            }
        }

        // Attachment preview
        if (attachedBitmap != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSurface)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    bitmap = attachedBitmap!!.asImageBitmap(),
                    contentDescription = "Attached image preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(attachedLabel ?: "Image ready", style = MaterialTheme.typography.bodySmall, color = SilverText, modifier = Modifier.weight(1f))
                IconButton(onClick = { attachedBitmap = null; attachedLabel = null }) {
                    Icon(Icons.Default.Close, contentDescription = "Remove attachment", tint = SilverText)
                }
            }
        }

        // Composer
        Surface(
            color = ObsidianSurface,
            border = BorderStroke(1.dp, GlassBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    modifier = Modifier.testTag("chat_attach_photo_button"),
                ) {
                    Icon(Icons.Default.Image, contentDescription = "Attach photo", tint = SilverText)
                }

                IconButton(
                    onClick = {
                        if (listening) {
                            viewModel.stopVoiceCapture()
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                viewModel.startVoiceCapture(
                                    onPartial = { input = it },
                                    onFinal = { spoken ->
                                        input = ""
                                        viewModel.sendNancyMessage(spoken)
                                    },
                                )
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    modifier = Modifier.testTag("chat_mic_button"),
                ) {
                    Icon(
                        imageVector = if (listening) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = if (listening) "Stop listening" else "Speak to Nancy",
                        tint = if (listening) EmeraldConnected else ElectricBlue,
                    )
                }

                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Ask Nancy anything...", color = MutedText) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field"),
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MetallicGold,
                        unfocusedBorderColor = GlassBorder,
                        focusedContainerColor = MidnightBlack,
                        unfocusedContainerColor = MidnightBlack,
                    ),
                )

                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    onClick = {
                        if (!isSending) {
                            val txt = input
                            val bmp = attachedBitmap
                            val lbl = attachedLabel
                            input = ""
                            attachedBitmap = null
                            attachedLabel = null
                            viewModel.sendNancyMessage(txt, bmp, lbl)
                        }
                    },
                    shape = CircleShape,
                    color = if (isSending) ElevatedCharcoal else MetallicGold,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_send_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send message",
                            tint = if (isSending) MutedText else MidnightBlack,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            containerColor = ObsidianSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text("Conversations", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                Spacer(modifier = Modifier.height(10.dp))
                if (conversations.isEmpty()) {
                    Text("No saved threads yet.", style = MaterialTheme.typography.bodySmall, color = MutedText)
                } else {
                    conversations.forEach { conv ->
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            borderColor = if (conv.id == activeConvId) MetallicGold else GlassBorder,
                            onClick = {
                                viewModel.selectConversation(conv.id)
                                showHistorySheet = false
                            },
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(conv.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(conv.lastMessagePreview, style = MaterialTheme.typography.bodySmall, color = MutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                TextButton(onClick = { renameTargetId = conv.id; renameText = conv.title }) {
                                    Text("Rename", color = ElectricBlue)
                                }
                                IconButton(onClick = { viewModel.deleteConversation(conv.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete conversation", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (renameTargetId != null) {
        AlertDialog(
            onDismissRequest = { renameTargetId = null },
            title = { Text("Rename Conversation") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Title") },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val id = renameTargetId
                    renameTargetId = null
                    if (id != null && renameText.isNotBlank()) {
                        viewModel.renameConversation(id, renameText)
                    }
                }) { Text("Save", color = MetallicGold) }
            },
            dismissButton = {
                TextButton(onClick = { renameTargetId = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    onSpeak: (() -> Unit)?,
) {
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 310.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp,
            ),
            color = if (isUser) GoldContainer else ElevatedCharcoal,
            border = BorderStroke(
                1.dp,
                if (isUser) MetallicGold.copy(alpha = 0.45f) else GlassBorder,
            ),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (!isUser) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MetallicGold, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "NANCY",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MetallicGold,
                        )
                        if (!message.providerUsed.isNullOrBlank()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "· ${message.providerUsed}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedText,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                if (message.hasAttachment) {
                    StatusPill(message.attachmentLabel ?: "IMAGE", ElectricBlue, BlueContainer, Modifier.padding(bottom = 6.dp))
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isUser) Color(0xFFFFF4D6) else MaterialTheme.colorScheme.onSurface,
                )

                if (!isUser && (!message.toolName.isNullOrBlank() || !message.memoryUsed.isNullOrBlank() || onSpeak != null)) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (!message.toolName.isNullOrBlank()) {
                            StatusPill(
                                label = "TOOL: ${message.toolName}",
                                dotColor = if (message.toolStatus == "awaiting_credentials") Color(0xFFF59E0B) else EmeraldConnected,
                                backgroundColor = if (message.toolStatus == "awaiting_credentials") Color(0xFF38270D) else EmeraldContainer,
                            )
                        }
                        if (!message.memoryUsed.isNullOrBlank()) {
                            StatusPill(
                                label = "MEMORY",
                                dotColor = ElectricBlue,
                                backgroundColor = BlueContainer,
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        if (onSpeak != null) {
                            IconButton(onClick = onSpeak) {
                                Icon(
                                    Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Read reply aloud",
                                    tint = MetallicGold,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
