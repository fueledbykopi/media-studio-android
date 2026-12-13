package com.mediastudio.app.ui.editor

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.mediastudio.app.model.EditorProject
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.ceil

@OptIn(UnstableApi::class)
@Composable
fun ExoPreviewPlayer(
    project: EditorProject,
    playheadSec: Double,
    isPlaying: Boolean,
    showSafeZone: Boolean,
    onPlayheadTick: (Double) -> Unit,
    onPlaybackEnded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val firstClip = project.videoClips.firstOrNull()

    val aspectFloat = when (project.aspectRatio) {
        "16:9" -> 16f / 9f
        "1:1" -> 1f
        "4:5" -> 4f / 5f
        "21:9" -> 21f / 9f
        else -> 9f / 16f
    }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }

    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    // Load media items whenever clips change
    LaunchedEffect(project.videoClips.map { "${it.sourcePath}:${it.trimStartSec}:${it.trimEndSec}" }) {
        val items = project.videoClips.mapNotNull { clip ->
            val f = File(clip.sourcePath)
            if (f.exists()) MediaItem.fromUri(Uri.fromFile(f)) else null
        }
        if (items.isNotEmpty()) {
            exoPlayer.setMediaItems(items)
            exoPlayer.prepare()
        }
    }

    // Sync Play / Pause
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            exoPlayer.play()
        } else {
            exoPlayer.pause()
        }
    }

    // Seek when scrubbed while paused
    LaunchedEffect(playheadSec, isPlaying) {
        if (!isPlaying && firstClip != null) {
            val targetMs = (playheadSec * 1000.0).toLong().coerceAtLeast(0L)
            if (kotlin.math.abs(exoPlayer.currentPosition - targetMs) > 120L) {
                exoPlayer.seekTo(targetMs)
            }
        }
    }

    // Tick playhead during playback
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            val posSec = exoPlayer.currentPosition / 1000.0
            onPlayheadTick(posSec)
            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                onPlaybackEnded()
                break
            }
            delay(50)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(aspectFloat, matchHeightConstraintsFirst = true)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF0A0A0C)),
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = if (project.fitMode == "crop") {
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        } else {
                            AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        player = exoPlayer
                    }
                },
                update = { pv ->
                    pv.resizeMode = if (project.fitMode == "crop") {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            // Live Color Grade Tint Preview
            if (project.colorAdjust.grayscale) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.25f)),
                )
            }

            // Live WYSIWYG Text, Vox Highlighter & Procedural HUD Overlays
            project.textLayers.forEach { tl ->
                if (tl.stylePreset == "progress_bar") {
                    val pct = (playheadSec / project.totalDurationSec.coerceAtLeast(0.1)).toFloat().coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth(pct)
                            .padding(bottom = 2.dp)
                            .background(Color(0xFF38BDF8))
                            .aspectRatio(60f),
                    )
                } else if (tl.stylePreset == "countdown") {
                    val rem = ceil((project.totalDurationSec - playheadSec).coerceAtLeast(0.0)).toInt()
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text("${rem}s", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                } else if (playheadSec >= tl.startSec && playheadSec <= tl.endSec) {
                    val isVox = tl.stylePreset == "vox_highlight"
                    val isLower = tl.stylePreset == "lower_third"
                    Box(
                        modifier = Modifier
                            .align(if (isLower) Alignment.BottomStart else Alignment.BottomCenter)
                            .padding(
                                horizontal = 14.dp,
                                vertical = if (isLower) 20.dp else 36.dp,
                            )
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when {
                                    isVox -> Color(0xFFFACC15)
                                    isLower -> Color(0xCC0F172A)
                                    else -> Color.Black.copy(alpha = 0.55f)
                                }
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = tl.text,
                            color = if (isVox) Color(0xFF18181B) else Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isLower) 13.sp else 16.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Live Safe-Zone HUD Guide (TikTok / Reels / Shorts)
            if (showSafeZone) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Top UI bar
                    drawRect(
                        color = Color.Red.copy(alpha = 0.22f),
                        topLeft = Offset.Zero,
                        size = Size(size.width, size.height * 0.12f),
                    )
                    // Right action buttons
                    drawRect(
                        color = Color.Yellow.copy(alpha = 0.22f),
                        topLeft = Offset(size.width * 0.84f, size.height * 0.45f),
                        size = Size(size.width * 0.16f, size.height * 0.38f),
                    )
                    // Bottom caption zone
                    drawRect(
                        color = Color.Red.copy(alpha = 0.22f),
                        topLeft = Offset(0f, size.height * 0.80f),
                        size = Size(size.width, size.height * 0.20f),
                    )
                    // Safe center border
                    drawRect(
                        color = Color(0xFF38BDF8),
                        topLeft = Offset(size.width * 0.04f, size.height * 0.13f),
                        size = Size(size.width * 0.79f, size.height * 0.66f),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(0.5.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(8.dp)),
                )
            }
        }
    }
}
