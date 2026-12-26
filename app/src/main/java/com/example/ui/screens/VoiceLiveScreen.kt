package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ClosedCaptionOff
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AvatarCatalog
import com.example.ui.components.GlassCard
import com.example.ui.components.NancyAvatarView
import com.example.ui.components.StatusPill
import com.example.ui.theme.BlueContainer
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.DeepCharcoal
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElevatedCharcoal
import com.example.ui.theme.EmeraldConnected
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.IvoryText
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.MutedText
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SilverText
import com.example.ui.theme.SlateOffline
import com.example.viewmodel.NanceViewModel
import com.example.viewmodel.StreamState
import com.example.viewmodel.VoiceTurnPhase
import kotlin.math.PI
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceLiveScreen(
    viewModel: NanceViewModel,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val voicePhase by viewModel.voicePhase.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isMicMuted by viewModel.isMicMuted.collectAsStateWithLifecycle()
    val handsFree by viewModel.handsFreeEnabled.collectAsStateWithLifecycle()
    val captionsEnabled by viewModel.captionsEnabled.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val userTranscript by viewModel.liveUserTranscript.collectAsStateWithLifecycle()
    val nancyCaption by viewModel.liveNancyCaption.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val availableVoices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val selectedVoiceId by viewModel.selectedVoiceId.collectAsStateWithLifecycle()
    val privateUri by viewModel.privateAvatarUri.collectAsStateWithLifecycle()

    val profile = (profileState as? StreamState.Ready)?.data
    val avatarId = profile?.selectedAvatarId ?: AvatarCatalog.OFFICIAL_ID
    val avatarName = AvatarCatalog.resolve(avatarId).name

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionDenied by remember { mutableStateOf(false) }
    var showVoicePicker by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        permissionDenied = !granted
        if (granted) {
            viewModel.startLiveVoiceSession()
        }
    }

    LaunchedEffect(Unit) {
        if (hasMicPermission) {
            viewModel.startLiveVoiceSession()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.endLiveVoiceSession()
        }
    }

    val effectivePhase = when {
        isListening -> VoiceTurnPhase.LISTENING
        isSpeaking -> VoiceTurnPhase.SPEAKING
        else -> voicePhase
    }

    val phaseColor by animateColorAsState(
        targetValue = when (effectivePhase) {
            VoiceTurnPhase.LISTENING -> EmeraldConnected
            VoiceTurnPhase.THINKING -> ElectricBlue
            VoiceTurnPhase.SPEAKING -> MetallicGold
            VoiceTurnPhase.PAUSED -> SlateOffline
            VoiceTurnPhase.ERROR -> CoralError
            VoiceTurnPhase.IDLE -> ElectricBlue
        },
        animationSpec = tween(420),
        label = "voice_phase_color",
    )

    val phaseBgColor = when (effectivePhase) {
        VoiceTurnPhase.LISTENING -> EmeraldContainer
        VoiceTurnPhase.THINKING -> BlueContainer
        VoiceTurnPhase.SPEAKING -> GoldContainer
        VoiceTurnPhase.ERROR -> CoralContainer
        VoiceTurnPhase.PAUSED, VoiceTurnPhase.IDLE -> ElevatedCharcoal
    }

    val phaseLabel = when (effectivePhase) {
        VoiceTurnPhase.LISTENING -> "LISTENING"
        VoiceTurnPhase.THINKING -> "THINKING"
        VoiceTurnPhase.SPEAKING -> "SPEAKING"
        VoiceTurnPhase.PAUSED -> "MIC MUTED"
        VoiceTurnPhase.ERROR -> "ATTENTION NEEDED"
        VoiceTurnPhase.IDLE -> "READY"
    }

    val phaseHint = when (effectivePhase) {
        VoiceTurnPhase.LISTENING -> "Speak naturally — pause briefly when done"
        VoiceTurnPhase.THINKING -> "Streaming reply from Gemini..."
        VoiceTurnPhase.SPEAKING -> "Tap avatar or mic button to interrupt"
        VoiceTurnPhase.PAUSED -> "Microphone muted — tap mic to resume"
        VoiceTurnPhase.ERROR -> "Tap Talk Now to retry this turn"
        VoiceTurnPhase.IDLE -> "Tap Talk Now to start speaking"
    }

    val infinite = rememberInfiniteTransition(label = "voice_studio_wave")
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )
    val pulseFactor by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_factor",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        phaseColor.copy(alpha = 0.16f),
                        DeepCharcoal.copy(alpha = 0.92f),
                        MidnightBlack,
                    ),
                ),
            )
            .safeDrawingPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = {
                        viewModel.endLiveVoiceSession()
                        onClose()
                    },
                    shape = CircleShape,
                    color = ObsidianSurface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("voice_live_close_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, contentDescription = "Close live voice", tint = SilverText)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = MetallicGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "LIVE VOICE · $avatarName",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = IvoryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "On-Device STT/TTS · Streaming Gemini",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Surface(
                    onClick = { showVoicePicker = true },
                    shape = CircleShape,
                    color = ObsidianSurface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("voice_picker_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Tune, contentDescription = "Choose Nancy voice", tint = MetallicGold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            StatusPill(label = phaseLabel, dotColor = phaseColor, backgroundColor = phaseBgColor)

            // Main centerpiece & waveform rings
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                if (!hasMicPermission && permissionDenied) {
                    GlassCard(
                        modifier = Modifier.widthIn(max = 360.dp),
                        borderColor = CoralError.copy(alpha = 0.5f),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.MicOff,
                                contentDescription = null,
                                tint = CoralError,
                                modifier = Modifier.size(42.dp),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Microphone permission needed",
                                style = MaterialTheme.typography.titleMedium,
                                color = IvoryText,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Grant microphone access so Nancy can listen to you in real time using Android on-device speech recognition.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MetallicGold,
                                    contentColor = MidnightBlack,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("voice_grant_permission_button"),
                            ) {
                                Text("Enable Microphone", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(292.dp)
                                .clickable(
                                    onClickLabel = "Interrupt or speak to Nancy",
                                ) {
                                    if (hasMicPermission) {
                                        viewModel.interruptAndListen()
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                                .testTag("voice_avatar_tap_target"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val minDim = size.minDimension
                                val baseRadius = minDim * 0.37f
                                val activeEnergy = when (effectivePhase) {
                                    VoiceTurnPhase.LISTENING, VoiceTurnPhase.SPEAKING ->
                                        audioLevel.coerceIn(0.18f, 1f)
                                    VoiceTurnPhase.THINKING -> 0.32f * pulseFactor
                                    else -> 0.08f
                                }

                                // Soft ambient glow ring
                                drawCircle(
                                    color = phaseColor.copy(alpha = 0.08f + 0.14f * activeEnergy),
                                    radius = baseRadius + 24.dp.toPx() * activeEnergy + 8.dp.toPx(),
                                )

                                // Three concentric reactive rings
                                for (ringIdx in 1..3) {
                                    val ripple = ((sin(wavePhase + ringIdx * 1.4f) + 1f) / 2f)
                                    val radiusOffset = ringIdx * 12.dp.toPx() + (ripple * activeEnergy * 16.dp.toPx())
                                    val alpha = (0.34f / ringIdx) * (0.5f + activeEnergy)
                                    drawCircle(
                                        color = phaseColor.copy(alpha = alpha.coerceIn(0.05f, 0.55f)),
                                        radius = (baseRadius + radiusOffset).coerceAtMost(minDim / 2f - 2.dp.toPx()),
                                        style = Stroke(width = (2.2f - ringIdx * 0.4f).dp.toPx()),
                                    )
                                }
                            }

                            NancyAvatarView(
                                avatarId = avatarId,
                                privateAvatarUri = privateUri,
                                speaking = isSpeaking,
                                listening = isListening,
                                audioLevel = audioLevel,
                                size = 216.dp,
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = phaseHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Live Captions & Error Panel
            AnimatedVisibility(visible = captionsEnabled && (userTranscript.isNotBlank() || nancyCaption.isNotBlank() || voiceError != null || chatError != null)) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .padding(bottom = 12.dp),
                    borderColor = if (voiceError != null || chatError != null) CoralError.copy(alpha = 0.45f) else GlassBorder,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val activeErr = chatError ?: voiceError
                        if (activeErr != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = activeErr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CoralError,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        viewModel.clearChatError()
                                        viewModel.clearVoiceError()
                                    },
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Dismiss error",
                                        tint = CoralError,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                        if (userTranscript.isNotBlank()) {
                            Column {
                                Text(
                                    text = "YOU",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = EmeraldConnected,
                                )
                                Text(
                                    text = userTranscript,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = IvoryText,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (nancyCaption.isNotBlank()) {
                            Column {
                                Text(
                                    text = avatarName.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MetallicGold,
                                )
                                Text(
                                    text = nancyCaption,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SilverText,
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Honest capability notice
            Text(
                text = "On-Device STT/TTS + Streaming Gemini · Neural Lip-Sync Awaiting Endpoint",
                style = MaterialTheme.typography.labelSmall,
                color = MutedText.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 12.dp),
            )

            // Bottom Call-Control Dock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ControlCircleButton(
                    icon = if (isMicMuted) Icons.Default.MicOff else Icons.Default.Mic,
                    contentDescription = if (isMicMuted) "Unmute microphone" else "Mute microphone",
                    label = if (isMicMuted) "Muted" else "Mic",
                    containerColor = if (isMicMuted) CoralContainer else ObsidianSurface,
                    tint = if (isMicMuted) CoralError else SilverText,
                    borderColor = if (isMicMuted) CoralError.copy(alpha = 0.6f) else GlassBorder,
                    tag = "voice_mute_button",
                    onClick = { viewModel.toggleMicMute() },
                )

                ControlCircleButton(
                    icon = Icons.Default.Loop,
                    contentDescription = if (handsFree) "Disable hands-free auto-listen" else "Enable hands-free auto-listen",
                    label = if (handsFree) "Auto" else "Manual",
                    containerColor = if (handsFree) EmeraldContainer else ObsidianSurface,
                    tint = if (handsFree) EmeraldConnected else MutedText,
                    borderColor = if (handsFree) EmeraldConnected.copy(alpha = 0.55f) else GlassBorder,
                    tag = "voice_handsfree_button",
                    onClick = { viewModel.toggleHandsFree() },
                )

                // Primary center Talk / Interrupt action
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        onClick = {
                            if (hasMicPermission) {
                                viewModel.interruptAndListen()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        shape = CircleShape,
                        color = if (isSpeaking || effectivePhase == VoiceTurnPhase.THINKING) MetallicGold else phaseColor,
                        border = BorderStroke(2.dp, IvoryText.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .size(64.dp)
                            .testTag("voice_interrupt_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isSpeaking || effectivePhase == VoiceTurnPhase.THINKING) {
                                    Icons.Default.RecordVoiceOver
                                } else {
                                    Icons.Default.GraphicEq
                                },
                                contentDescription = if (isSpeaking) "Interrupt Nancy and speak" else "Talk now",
                                tint = MidnightBlack,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isSpeaking) "Interrupt" else "Talk",
                        style = MaterialTheme.typography.labelSmall,
                        color = IvoryText,
                    )
                }

                ControlCircleButton(
                    icon = if (captionsEnabled) Icons.Default.ClosedCaption else Icons.Default.ClosedCaptionOff,
                    contentDescription = if (captionsEnabled) "Hide live captions" else "Show live captions",
                    label = "CC",
                    containerColor = if (captionsEnabled) BlueContainer else ObsidianSurface,
                    tint = if (captionsEnabled) ElectricBlue else MutedText,
                    borderColor = if (captionsEnabled) ElectricBlue.copy(alpha = 0.55f) else GlassBorder,
                    tag = "voice_captions_button",
                    onClick = { viewModel.setCaptionsEnabled(!captionsEnabled) },
                )

                ControlCircleButton(
                    icon = Icons.Default.CallEnd,
                    contentDescription = "End live voice session",
                    label = "End",
                    containerColor = CoralError,
                    tint = MidnightBlack,
                    borderColor = CoralError,
                    tag = "voice_end_button",
                    onClick = {
                        viewModel.endLiveVoiceSession()
                        onClose()
                    },
                )
            }
        }
    }

    if (showVoicePicker) {
        VoicePickerSheet(
            viewModel = viewModel,
            availableVoices = availableVoices.map { it.id to it.label },
            selectedVoiceId = selectedVoiceId,
            initialRate = (profile?.voiceSpeechRate ?: 1.0).toFloat(),
            initialPitch = (profile?.voicePitch ?: 1.0).toFloat(),
            avatarId = avatarId,
            preferredProvider = profile?.preferredProvider ?: "gemini-4-hydrogen",
            onDismiss = { showVoicePicker = false },
        )
    }
}

@Composable
private fun ControlCircleButton(
    icon: ImageVector,
    contentDescription: String,
    label: String,
    containerColor: Color,
    tint: Color,
    borderColor: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .size(50.dp)
                .testTag(tag),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = SilverText)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoicePickerSheet(
    viewModel: NanceViewModel,
    availableVoices: List<Pair<String, String>>,
    selectedVoiceId: String?,
    initialRate: Float,
    initialPitch: Float,
    avatarId: String,
    preferredProvider: String,
    onDismiss: () -> Unit,
) {
    var rate by remember(initialRate) { mutableFloatStateOf(initialRate.coerceIn(0.7f, 1.5f)) }
    var pitch by remember(initialPitch) { mutableFloatStateOf(initialPitch.coerceIn(0.7f, 1.4f)) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Voice & Delivery",
                style = MaterialTheme.typography.headlineSmall,
                color = IvoryText,
            )
            Text(
                text = "Select an on-device or high-quality network English voice available on this Android device.",
                style = MaterialTheme.typography.bodySmall,
                color = SilverText,
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (availableVoices.isEmpty()) {
                    Text(
                        text = "No selectable TTS voices reported yet. Using system default voice.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText,
                    )
                } else {
                    availableVoices.forEach { (id, label) ->
                        val isSelected = id == selectedVoiceId
                        Surface(
                            onClick = { viewModel.selectTtsVoice(id) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) GoldContainer else ElevatedCharcoal,
                            border = BorderStroke(1.dp, if (isSelected) MetallicGold else GlassBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("voice_option_$id"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isSelected) MetallicGold else IvoryText,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isSelected) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = MetallicGold,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column {
                Text(
                    text = "Speech Rate: ${"%.2f".format(rate)}x",
                    style = MaterialTheme.typography.labelLarge,
                    color = SilverText,
                )
                Slider(
                    value = rate,
                    onValueChange = { rate = it },
                    valueRange = 0.7f..1.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = MetallicGold,
                        activeTrackColor = MetallicGold,
                    ),
                )
            }

            Column {
                Text(
                    text = "Voice Pitch: ${"%.2f".format(pitch)}x",
                    style = MaterialTheme.typography.labelLarge,
                    color = SilverText,
                )
                Slider(
                    value = pitch,
                    onValueChange = { pitch = it },
                    valueRange = 0.7f..1.4f,
                    colors = SliderDefaults.colors(
                        thumbColor = ElectricBlue,
                        activeTrackColor = ElectricBlue,
                    ),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    onClick = {
                        viewModel.speakText("Hi, I am Nancy. This is how my live voice sounds right now.")
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("voice_preview_button"),
                ) {
                    Text("Preview Voice", color = ElectricBlue)
                }
                Button(
                    onClick = {
                        viewModel.updateAvatarAndVoiceSettings(
                            avatarId = avatarId,
                            rate = rate.toDouble(),
                            pitch = pitch.toDouble(),
                            provider = preferredProvider,
                        )
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MetallicGold,
                        contentColor = MidnightBlack,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("voice_save_tuning_button"),
                ) {
                    Text("Save Tuning", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
