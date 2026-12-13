package com.mediastudio.app.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediastudio.app.model.EditorDockTab
import com.mediastudio.app.model.EditorProject
import com.mediastudio.app.ui.theme.IosTheme
import java.util.Locale

@Composable
fun MultiTrackTimeline(
    project: EditorProject,
    selectedClipId: String?,
    playheadSec: Double,
    onScrub: (Double) -> Unit,
    onSelectClip: (String) -> Unit,
    onAppendClip: () -> Unit,
    onOpenDock: (EditorDockTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = IosTheme.colors
    val totalDur = project.totalDurationSec.coerceAtLeast(0.5)
    val pxPerSec = 52.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.cardBackground)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        // Playhead Scrub Bar & Time Ruler
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = String.format(Locale.US, "%05.2fs", playheadSec),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.blue,
            )
            Slider(
                value = playheadSec.toFloat().coerceIn(0f, totalDur.toFloat()),
                onValueChange = { onScrub(it.toDouble()) },
                valueRange = 0f..totalDur.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = colors.blue,
                    activeTrackColor = colors.blue,
                    inactiveTrackColor = colors.secondaryFill,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(26.dp)
                    .padding(horizontal = 8.dp),
            )
            Text(
                text = String.format(Locale.US, "%05.2fs", totalDur),
                fontSize = 11.sp,
                color = colors.labelSecondary,
            )
        }

        Spacer(Modifier.height(6.dp))

        // Scrollable 5-Track Timeline
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // V1: Video Clips Track + Transition Diamonds + Append '+'
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                project.videoClips.forEachIndexed { idx, clip ->
                    val isSel = clip.id == selectedClipId
                    val w = (pxPerSec * clip.effectiveDurationSec.toFloat()).coerceAtLeast(64.dp)
                    Box(
                        modifier = Modifier
                            .width(w)
                            .height(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSel) colors.blue.copy(alpha = 0.24f) else colors.secondaryFill)
                            .border(
                                width = if (isSel) 2.dp else 0.5.dp,
                                color = if (isSel) colors.blue else colors.separator,
                                shape = RoundedCornerShape(10.dp),
                            )
                            .clickable {
                                onSelectClip(clip.id)
                                onOpenDock(EditorDockTab.EDIT)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxHeight()) {
                            Text(
                                text = clip.displayName,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = String.format(Locale.US, "%.1fs • %.2fx", clip.effectiveDurationSec, clip.speed),
                                fontSize = 10.sp,
                                color = colors.labelSecondary,
                                maxLines = 1,
                            )
                        }
                    }

                    // Transition diamond between clips
                    if (idx < project.videoClips.lastIndex) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (clip.transitionOut != "none") colors.indigo else colors.elevatedBackground
                                )
                                .border(0.5.dp, colors.separator, RoundedCornerShape(6.dp))
                                .clickable {
                                    onSelectClip(clip.id)
                                    onOpenDock(EditorDockTab.EDIT)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "◇",
                                fontSize = 12.sp,
                                color = if (clip.transitionOut != "none") Color.White else colors.labelSecondary,
                            )
                        }
                    }
                }

                // Append Clip '+' Button
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.blue)
                        .clickable(onClick = onAppendClip),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add clip", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }

            // T1: Text & Captions Track
            TrackStripRow(
                label = "Text",
                icon = Icons.Rounded.TextFields,
                tint = colors.orange,
                items = project.textLayers.map { it.text },
                onClick = { onOpenDock(EditorDockTab.TEXT) },
            )

            // O1: Overlay / PiP / Cutout Track
            TrackStripRow(
                label = "Overlay",
                icon = Icons.Rounded.Layers,
                tint = colors.purple,
                items = project.overlays.map { it.displayName + if (it.chromaKeyEnabled) " (Cutout)" else "" },
                onClick = { onOpenDock(EditorDockTab.OVERLAY) },
            )

            // A1: Audio & Voiceover Track
            TrackStripRow(
                label = "Audio",
                icon = Icons.Rounded.GraphicEq,
                tint = colors.pink,
                items = project.audioLayers.map {
                    it.displayName + if (it.voiceEffect != "none") " • ${it.voiceEffect}" else ""
                },
                onClick = { onOpenDock(EditorDockTab.AUDIO) },
            )

            // FX1: Effects & Filters Track
            val fxLabels = buildList {
                project.colorAdjust.presetKey?.let { add("Look: $it") }
                project.effects.forEach { add(it.fxType.replace("_", " ")) }
            }
            TrackStripRow(
                label = "FX",
                icon = Icons.Rounded.AutoAwesome,
                tint = colors.teal,
                items = fxLabels,
                onClick = { onOpenDock(EditorDockTab.EFFECTS) },
            )
        }
    }
}

@Composable
private fun TrackStripRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    items: List<String>,
    onClick: () -> Unit,
) {
    val colors = IosTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.groupedBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(14.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.labelSecondary,
        )
        if (items.isEmpty()) {
            Text(
                text = "+ Tap to add",
                fontSize = 11.sp,
                color = colors.labelTertiary,
            )
        } else {
            items.forEach { txt ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = txt,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = tint,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
