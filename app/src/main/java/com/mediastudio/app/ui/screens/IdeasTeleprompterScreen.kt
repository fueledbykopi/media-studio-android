package com.mediastudio.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mediastudio.app.model.IdeaNote
import com.mediastudio.app.ui.components.IosGroupedCard
import com.mediastudio.app.ui.components.IosPillBadge
import com.mediastudio.app.ui.components.IosPrimaryButton
import com.mediastudio.app.ui.theme.IosTheme
import com.mediastudio.app.viewmodel.EditorUiState
import kotlinx.coroutines.delay

@Composable
fun IdeasTeleprompterScreen(
    state: EditorUiState,
    onSaveIdea: (id: String?, title: String, body: String, tag: String) -> Unit,
    onDeleteIdea: (String) -> Unit,
) {
    val colors = IosTheme.colors
    var showNewDialog by remember { mutableStateOf(false) }
    var teleprompterNote by remember { mutableStateOf<IdeaNote?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Ideas & Scripts", style = MaterialTheme.typography.displaySmall, color = colors.labelPrimary)
                    Text("Sticky Notes + Teleprompter", style = MaterialTheme.typography.bodyMedium, color = colors.labelSecondary)
                }
                Surface(
                    shape = CircleShape,
                    color = colors.blue,
                    modifier = Modifier.size(40.dp).clip(CircleShape).clickable { showNewDialog = true },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, contentDescription = "New Idea", tint = Color.White)
                    }
                }
            }
        }

        items(state.ideas, key = { it.id }) { note ->
            IosGroupedCard(contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    IosPillBadge(note.tag, colors.orange)
                    Spacer(Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.Rounded.RecordVoiceOver,
                        contentDescription = "Open Teleprompter",
                        tint = colors.blue,
                        modifier = Modifier.size(22.dp).clickable { teleprompterNote = note },
                    )
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete",
                        tint = colors.red,
                        modifier = Modifier.size(20.dp).clickable { onDeleteIdea(note.id) },
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(note.title, style = MaterialTheme.typography.titleMedium, color = colors.labelPrimary)
                Spacer(Modifier.height(4.dp))
                Text(note.body, style = MaterialTheme.typography.bodyMedium, color = colors.labelSecondary)
            }
        }
    }

    if (showNewDialog) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var tag by remember { mutableStateOf("Script") }
        Dialog(onDismissRequest = { showNewDialog = false }) {
            IosGroupedCard(contentPadding = PaddingValues(20.dp)) {
                Text("New Idea / Script", style = MaterialTheme.typography.headlineSmall, color = colors.labelPrimary)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = tag, onValueChange = { tag = it }, label = { Text("Tag (Hook / Script)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Script Text") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(14.dp))
                IosPrimaryButton(
                    text = "Save Idea",
                    onClick = {
                        onSaveIdea(null, title, body, tag)
                        showNewDialog = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    val tp = teleprompterNote
    if (tp != null) {
        TeleprompterModal(note = tp, onDismiss = { teleprompterNote = null })
    }
}

@Composable
private fun TeleprompterModal(
    note: IdeaNote,
    onDismiss: () -> Unit,
) {
    val scrollState = rememberScrollState()
    var scrolling by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(2.0f) }
    var fontSize by remember { mutableFloatStateOf(28f) }

    LaunchedEffect(scrolling, speed) {
        while (scrolling) {
            scrollState.scrollTo((scrollState.value + speed.toInt()).coerceAtMost(scrollState.maxValue))
            if (scrollState.value >= scrollState.maxValue) scrolling = false
            delay(32)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .padding(20.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Teleprompter", color = Color(0xFF0A84FF), fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(28.dp).clickable(onClick = onDismiss))
            }
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState),
            ) {
                Text(
                    text = note.body,
                    color = Color.White,
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize * 1.45f).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(220.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF0A84FF),
                    modifier = Modifier.size(48.dp).clip(CircleShape).clickable { scrolling = !scrolling },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(if (scrolling) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color.White)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Scroll Speed", color = Color.Gray, fontSize = 11.sp)
                    Slider(value = speed, onValueChange = { speed = it }, valueRange = 1f..8f)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Font Size", color = Color.Gray, fontSize = 11.sp)
                    Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 20f..44f)
                }
            }
        }
    }
}
