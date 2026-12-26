package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AvatarCatalog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GlassCard
import com.example.ui.components.NancyAvatarView
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.BlueContainer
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
fun ClassroomScreen(viewModel: NanceViewModel) {
    val lessonsState by viewModel.lessonsState.collectAsStateWithLifecycle()
    val activeLesson by viewModel.activeLesson.collectAsStateWithLifecycle()
    val lessonLoading by viewModel.lessonLoading.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val speaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val listening by viewModel.isListening.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val privateUri by viewModel.privateAvatarUri.collectAsStateWithLifecycle()

    val lessons = (lessonsState as? StreamState.Ready)?.data.orEmpty()
    val completedCount = lessons.count { it.status == "completed" }
    val avatarId = (profileState as? StreamState.Ready)?.data?.selectedAvatarId ?: AvatarCatalog.OFFICIAL_ID

    var topic by remember { mutableStateOf("") }
    var level by remember { mutableStateOf("Beginner") }
    val levels = listOf("Beginner", "Intermediate", "Advanced")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Classroom & My Learning",
                subtitle = "Nancy teaches with an independent visual board (no Jitsi dependency)",
            )
        }

        // Progress card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldConnected.copy(alpha = 0.35f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("My Learning Progress", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "$completedCount of ${lessons.size} saved lessons completed",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText,
                        )
                    }
                    NancyAvatarView(
                        avatarId = avatarId,
                        privateAvatarUri = privateUri,
                        speaking = speaking,
                        listening = listening,
                        audioLevel = audioLevel,
                        size = 54.dp,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                val progress = if (lessons.isEmpty()) 0f else completedCount.toFloat() / lessons.size.toFloat()
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = EmeraldConnected,
                    trackColor = ObsidianSurface,
                )
            }
        }

        // Generator
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Start a New Lesson", style = MaterialTheme.typography.titleSmall, color = MetallicGold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("What would you like to study?") },
                    placeholder = { Text("e.g., Quadratic equations, French greetings, Solar circuits") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("classroom_topic_input"),
                    singleLine = true,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    levels.forEach { lv ->
                        FilterChip(
                            selected = level == lv,
                            onClick = { level = lv },
                            label = { Text(lv, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        viewModel.generateLesson(topic, level)
                        topic = ""
                    },
                    enabled = !lessonLoading && topic.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MetallicGold, contentColor = MidnightBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("classroom_generate_button"),
                ) {
                    if (lessonLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MidnightBlack, strokeWidth = 2.dp)
                    } else {
                        Text("Generate Lesson & Teaching Board", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Active visual board
        val lesson = activeLesson
        if (lesson != null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ElectricBlue.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(lesson.topic, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("Level: ${lesson.level}", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                        }
                        IconButton(onClick = { viewModel.speakText("${lesson.topic}. ${lesson.outline}") }) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak lesson", tint = MetallicGold)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("LESSON OUTLINE", style = MaterialTheme.typography.labelMedium, color = MetallicGold)
                    Text(lesson.outline, style = MaterialTheme.typography.bodyMedium, color = SilverText)
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("VISUAL TEACHING BOARD (DIAGRAM FALLBACK)", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(lesson.boardContent, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    if (!lesson.questionsSummary.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("4-QUESTION ASSESSMENT", style = MaterialTheme.typography.labelMedium, color = EmeraldConnected)
                        Text(lesson.questionsSummary, style = MaterialTheme.typography.bodySmall, color = SilverText)
                    }
                    if (lesson.id.isNotBlank() && lesson.status != "completed") {
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { viewModel.markLessonComplete(lesson.id, lesson.totalQuestions, lesson.totalQuestions) },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldConnected, contentColor = MidnightBlack),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mark Lesson Completed", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Saved Lessons", subtitle = "Tap any lesson to replay its board & questions")
        }

        if (lessons.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.School,
                    title = "No lessons saved yet",
                    message = "Ask Nancy to teach any subject to build your personal learning library.",
                )
            }
        } else {
            items(lessons, key = { it.id }) { item ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (item.id == activeLesson?.id) ElectricBlue else GlassBorder,
                    onClick = { viewModel.selectLesson(item) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.topic, style = MaterialTheme.typography.titleSmall)
                            Text("${item.level} · ${item.totalQuestions} questions", style = MaterialTheme.typography.bodySmall, color = MutedText)
                        }
                        if (item.status == "completed") {
                            StatusPill("DONE", EmeraldConnected, EmeraldContainer)
                        } else {
                            StatusPill("IN PROGRESS", ElectricBlue, BlueContainer)
                        }
                    }
                }
            }
        }
    }
}
