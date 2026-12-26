package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.IntegrationState
import com.example.ui.components.GlassCard
import com.example.ui.components.IntegrationBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberAwaiting
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.BlueContainer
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
fun CreateStudioScreen(
    viewModel: NanceViewModel,
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val jobsState by viewModel.creativeJobsState.collectAsStateWithLifecycle()
    val draftText by viewModel.studioDraft.collectAsStateWithLifecycle()
    val draftLoading by viewModel.studioDraftLoading.collectAsStateWithLifecycle()
    val studioError by viewModel.studioError.collectAsStateWithLifecycle()
    val imageState by viewModel.studioImage.collectAsStateWithLifecycle()

    val profile = (profileState as? StreamState.Ready)?.data
    val jobs = (jobsState as? StreamState.Ready)?.data.orEmpty()
    val quota = profile?.dailyImageQuota ?: 5L
    val used = profile?.imagesUsedToday ?: 0L

    var selectedType by remember { mutableStateOf("flyer") }
    var selectedStyle by remember { mutableStateOf("Cinematic Luxury") }
    var selectedRatio by remember { mutableStateOf("9:16") }
    var prompt by remember { mutableStateOf("") }

    val types = listOf("flyer", "resume", "document", "content_plan", "image", "video")
    val styles = listOf("Cinematic Luxury", "Photorealistic", "Product Ad", "Minimalist", "Documentary")
    val ratios = listOf("9:16", "1:1", "16:9")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Create Studio & Planner",
                subtitle = "Real Gemini drafting + Blaze-gated image gen + honest job queue",
                trailing = { StatusPill("$used/$quota IMG TODAY", MetallicGold, Color(0xFF332812)) },
            )
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Content Format", style = MaterialTheme.typography.labelLarge, color = SilverText)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(types) { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = t },
                            label = { Text(t.replace("_", " ").uppercase(), style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MetallicGold.copy(alpha = 0.2f),
                                selectedLabelColor = MetallicGold,
                            ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Style & Ratio", style = MaterialTheme.typography.labelLarge, color = SilverText)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(styles) { st ->
                        FilterChip(
                            selected = selectedStyle == st,
                            onClick = { selectedStyle = st },
                            label = { Text(st, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    ratios.forEach { r ->
                        FilterChip(
                            selected = selectedRatio == r,
                            onClick = { selectedRatio = r },
                            label = { Text(r, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Describe what Nancy should create") },
                    placeholder = { Text("e.g., Launch advert for an artisan coffee brand with warm gold lighting") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_prompt_input"),
                    minLines = 3,
                    shape = RoundedCornerShape(14.dp),
                )

                Spacer(modifier = Modifier.height(12.dp))
                if (selectedType == "video") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AmberContainer,
                        border = BorderStroke(1.dp, AmberAwaiting.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.Movie, contentDescription = null, tint = AmberAwaiting, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "GPU video rendering workers (Modal/ComfyUI) are awaiting credentials. Generating below creates a complete 6-scene production script and storyboard instead.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberAwaiting,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            viewModel.generateStudioDraft(
                                jobType = selectedType,
                                prompt = prompt,
                                style = selectedStyle,
                                aspectRatio = selectedRatio,
                            )
                        },
                        enabled = !draftLoading && prompt.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = MetallicGold, contentColor = MidnightBlack),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("create_draft_button"),
                    ) {
                        if (draftLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MidnightBlack, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Generate Draft", fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.generateStudioImage(prompt, selectedStyle, selectedRatio)
                        },
                        enabled = !imageState.loading && prompt.isNotBlank(),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("create_image_button"),
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Image", color = ElectricBlue)
                    }
                }
            }
        }

        if (imageState.loading || imageState.bitmap != null || imageState.error != null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Gemini Image Output", style = MaterialTheme.typography.titleSmall)
                        IntegrationBadge(IntegrationState.BLAZE_REQUIRED)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    when {
                        imageState.loading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = ElectricBlue)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("Synthesizing image (30–60s)...", style = MaterialTheme.typography.bodySmall, color = SilverText)
                                }
                            }
                        }
                        imageState.bitmap != null -> {
                            Image(
                                bitmap = imageState.bitmap!!.asImageBitmap(),
                                contentDescription = "Generated studio image",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp)),
                            )
                        }
                        imageState.error != null -> {
                            Text(
                                text = imageState.error.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralError,
                            )
                        }
                    }
                }
            }
        }

        if (draftText.isNotBlank() || studioError != null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = MetallicGold.copy(alpha = 0.4f)) {
                    Text("Studio Output", style = MaterialTheme.typography.titleSmall, color = MetallicGold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = studioError ?: draftText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (studioError != null) CoralError else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        item {
            SectionHeader(title = "Persistent Job Queue", subtitle = "${jobs.size} recorded creative job(s)")
        }

        items(jobs.take(10), key = { it.id }) { job ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(job.jobType.uppercase(), style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                    val (dot, bg) = when (job.status) {
                        "completed" -> EmeraldConnected to EmeraldContainer
                        "failed" -> CoralError to CoralContainer
                        "processing" -> ElectricBlue to BlueContainer
                        else -> AmberAwaiting to AmberContainer
                    }
                    StatusPill(job.status.uppercase(), dot, bg)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(job.prompt, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                Text("Provider: ${job.provider}", style = MaterialTheme.typography.labelSmall, color = MutedText)
                if (!job.errorMessage.isNullOrBlank()) {
                    Text(job.errorMessage, style = MaterialTheme.typography.bodySmall, color = CoralError, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}
