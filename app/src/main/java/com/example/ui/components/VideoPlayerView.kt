package com.example.ui.components

import android.content.Context
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

@OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun VideoPlayerView(
    videoUrl: String,
    creatorUsername: String,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = true
) {
    val context = LocalContext.current
    var playerError by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var useSimulator by remember { mutableStateOf(false) }
    var isPlayingState by remember { mutableStateOf(true) }

    // ExoPlayer Setup
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
            playWhenReady = true
        }
    }

    // Handle updates when URL changes or current page changes
    LaunchedEffect(videoUrl, isCurrent) {
        if (isCurrent) {
            isLoading = true
            playerError = false
            try {
                exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(videoUrl)))
                exoPlayer.prepare()
                exoPlayer.playWhenReady = isPlayingState
                useSimulator = false
            } catch (e: Exception) {
                playerError = true
                useSimulator = true
            }
        } else {
            exoPlayer.pause()
        }
    }

    // Setup listener to catch network / decoder errors
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                isLoading = state == Player.STATE_BUFFERING
            }

            override fun onPlayerError(error: PlaybackException) {
                playerError = true
                useSimulator = true
                isLoading = false
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            exoPlayer.removeListener(listener)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exoPlayer.release()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable {
                isPlayingState = !isPlayingState
                if (isPlayingState) {
                    exoPlayer.play()
                } else {
                    exoPlayer.pause()
                }
            }
            .testTag("video_player_container")
    ) {
        if (!useSimulator) {
            // Live Streaming ExoPlayer View
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Custom Visual Simulator fallback (Always running or used as fallback on render error)
        if (useSimulator) {
            CreativeGraphicSimulator(
                creatorUsername = creatorUsername,
                isPlaying = isPlayingState,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Overlay states (Loading, Paused, Offline indicator)
        if (isLoading) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(48.dp)
                    .testTag("video_loading_indicator")
            )
        }

        // Pause state overlay
        AnimatedVisibility(
            visible = !isPlayingState,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(Color.Black.copy(alpha = 0.5f), shape = MaterialTheme.shapes.large),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Paused",
                    tint = Color.White,
                    modifier = Modifier.size(48.dp)
                )
            }
        }

        // Indicator showing that simulator is active
        if (useSimulator) {
            Surface(
                color = Color.Black.copy(alpha = 0.7f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 16.dp, top = 80.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WifiOff,
                        contentDescription = "Offline / Simulator Mode",
                        tint = Color(0xFF00E676),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "SIMULATOR ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF00E676)
                    )
                }
            }
        }

        // Manual simulator toggle (for testing/inspection)
        IconButton(
            onClick = { useSimulator = !useSimulator },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 80.dp, end = 16.dp)
                .testTag("simulator_toggle_button")
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Toggle Video/Simulator Mode",
                tint = if (useSimulator) Color(0xFF00E676) else Color.White.copy(alpha = 0.4f)
            )
        }
    }
}

/**
 * A ultra-polished 60FPS Custom Canvas Animator. It maps each creator context
 * to an incredibly vivid interactive digital simulation, satisfying offline
 * and virtualization requirements beautifully.
 */
@Composable
fun CreativeGraphicSimulator(
    creatorUsername: String,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    var animationFrame by remember { mutableStateOf(0f) }

    if (isPlaying) {
        LaunchedEffect(Unit) {
            while (true) {
                animationFrame += 1f
                delay(16) // ~60 FPS
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B0B0E))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height
            val centerX = width / 2f
            val centerY = height / 2f

            when (creatorUsername) {
                "synth_master" -> {
                    // Visual Theme: Retro futuristic pocket synthesizer (glowing grid + neon EQ lines)
                    // Drawing retro grid
                    val gridYStart = height * 0.6f
                    val gridColor = Color(0xFFE91E63).copy(alpha = 0.3f)
                    val glowColor = Color(0xFF00FFFF).copy(alpha = 0.6f)

                    for (i in -10..10) {
                        val xOffset = i * (width / 15f)
                        drawLine(
                            color = gridColor,
                            start = Offset(centerX, gridYStart),
                            end = Offset(centerX + xOffset * 3, height),
                            strokeWidth = 2.dp.toPx()
                        )
                    }

                    val horizLines = 10
                    for (i in 0..horizLines) {
                        val progress = i / horizLines.toFloat()
                        val y = gridYStart + (height - gridYStart) * (progress * progress)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(width, y),
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }

                    // Floating Synthesizer sound waves
                    val wavePoints = 120
                    for (w in 0..2) {
                        val color = if (w == 0) Color(0xFF00FFFF) else if (w == 1) Color(0xFFFF007F) else Color(0xFFFFD700)
                        val stroke = if (w == 0) 3.dp.toPx() else 1.5.dp.toPx()
                        val frequency = 0.03f + w * 0.015f
                        val phase = animationFrame * 0.05f + w * 2.0f

                        var prevOffset: Offset? = null
                        for (i in 0..wavePoints) {
                            val x = i * (width / wavePoints.toFloat())
                            val amplitude = height * 0.06f * sin((i * 0.1f) + phase) * sin(i * 0.015f)
                            val y = centerY - 100.dp.toPx() + amplitude

                            val currentOffset = Offset(x, y)
                            if (prevOffset != null) {
                                drawLine(
                                    color = color.copy(alpha = 0.8f),
                                    start = prevOffset,
                                    end = currentOffset,
                                    strokeWidth = stroke
                                )
                            }
                            prevOffset = currentOffset
                        }
                    }

                    // Drawing neon beats pulses
                    val radius = 40.dp.toPx() + (5.dp.toPx() * sin(animationFrame * 0.15f))
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF00FFFF).copy(alpha = 0.4f), Color.Transparent),
                            center = Offset(centerX, centerY - 100.dp.toPx()),
                            radius = radius * 2
                        ),
                        center = Offset(centerX, centerY - 100.dp.toPx()),
                        radius = radius * 2
                    )
                }

                "cyber_coder" -> {
                    // Visual Theme: Developer compilation shader matrix grid
                    val gridColor = Color(0xFF00E676).copy(alpha = 0.15f)
                    val dotColor = Color(0xFF00E676).copy(alpha = 0.8f)

                    // Draw subtle grid
                    val spacing = 40.dp.toPx()
                    for (x in 0..(width / spacing).toInt()) {
                        drawLine(
                            color = gridColor,
                            start = Offset(x * spacing, 0f),
                            end = Offset(x * spacing, height),
                            strokeWidth = 0.5.dp.toPx()
                        )
                    }
                    for (y in 0..(height / spacing).toInt()) {
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y * spacing),
                            end = Offset(width, y * spacing),
                            strokeWidth = 0.5.dp.toPx()
                        )
                    }

                    // Rotating compiling dodecahedron particles
                    val angle = animationFrame * 0.4f
                    rotate(angle, pivot = Offset(centerX, centerY - 50.dp.toPx())) {
                        drawRect(
                            color = Color(0xFF00E676).copy(alpha = 0.2f),
                            topLeft = Offset(centerX - 60.dp.toPx(), centerY - 110.dp.toPx()),
                            size = Size(120.dp.toPx(), 120.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawCircle(
                            color = Color(0xFF00E676),
                            radius = 6.dp.toPx(),
                            center = Offset(centerX - 60.dp.toPx(), centerY - 110.dp.toPx())
                        )
                        drawCircle(
                            color = Color(0xFF00E676),
                            radius = 6.dp.toPx(),
                            center = Offset(centerX + 60.dp.toPx(), centerY - 110.dp.toPx())
                        )
                        drawCircle(
                            color = Color(0xFF00E676),
                            radius = 6.dp.toPx(),
                            center = Offset(centerX - 60.dp.toPx(), centerY + 10.dp.toPx())
                        )
                        drawCircle(
                            color = Color(0xFF00E676),
                            radius = 6.dp.toPx(),
                            center = Offset(centerX + 60.dp.toPx(), centerY + 10.dp.toPx())
                        )
                    }

                    // Draw floating binary code raindrops
                    for (col in 0..12) {
                        val x = col * (width / 12f) + 15.dp.toPx()
                        val speed = 3f + (col % 4) * 2f
                        val y = (animationFrame * speed + col * 150f) % (height + 100f) - 50f
                        
                        // Draw simulated binary digits
                        val value = if (col % 2 == 0) "1" else "0"
                        drawCircle(
                            color = dotColor.copy(alpha = 0.4f),
                            radius = 4.dp.toPx(),
                            center = Offset(x, y)
                        )
                        drawCircle(
                            color = dotColor.copy(alpha = 0.7f),
                            radius = 2.dp.toPx(),
                            center = Offset(x, y - 20.dp.toPx())
                        )
                    }
                }

                "cosmic_vibe" -> {
                    // Visual Theme: Gravity orbital deck (Stardust orbits)
                    // Central glowing planet/nebula
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF673AB7).copy(alpha = 0.5f), Color(0xFF3F51B5).copy(alpha = 0.2f), Color.Transparent),
                            center = Offset(centerX, centerY),
                            radius = 180.dp.toPx()
                        ),
                        center = Offset(centerX, centerY),
                        radius = 180.dp.toPx()
                    )

                    // Rings of orbiting stars
                    val orbitsCount = 3
                    for (o in 1..orbitsCount) {
                        val radiusX = (80 * o).dp.toPx()
                        val radiusY = (30 * o).dp.toPx()
                        val orbitAngle = animationFrame * (0.015f / o)

                        // Draw orbital path ellipse
                        rotate(25f * o, pivot = Offset(centerX, centerY)) {
                            drawRect(
                                color = Color(0xFFE040FB).copy(alpha = 0.15f),
                                topLeft = Offset(centerX - radiusX, centerY - radiusY),
                                size = Size(radiusX * 2, radiusY * 2),
                                style = Stroke(width = 1.dp.toPx())
                            )

                            // Orbiting Planet Particle
                            val pX = centerX + radiusX * cos(orbitAngle)
                            val pY = centerY + radiusY * sin(orbitAngle)
                            drawCircle(
                                color = if (o == 1) Color(0xFF00E5FF) else if (o == 2) Color(0xFFFF4081) else Color(0xFFFFD740),
                                radius = (6 + o * 2).dp.toPx(),
                                center = Offset(pX, pY)
                            )
                        }
                    }
                }

                "rhythm_runner" -> {
                    // Visual Theme: Parkour extreme lines (zooming perspective lines + speed sparks)
                    val numLines = 8
                    val speed = animationFrame * 0.12f
                    for (i in 0 until numLines) {
                        val angle = (i * (360f / numLines) + animationFrame * 0.2f) * (Math.PI / 180).toFloat()
                        val zoom = (speed + i * 0.5f) % 2.0f
                        val startLen = 30.dp.toPx() * zoom
                        val endLen = 150.dp.toPx() * zoom

                        val startX = centerX + startLen * cos(angle)
                        val startY = centerY - 50.dp.toPx() + startLen * sin(angle)
                        val endX = centerX + endLen * cos(angle)
                        val endY = centerY - 50.dp.toPx() + endLen * sin(angle)

                        drawLine(
                            color = Color(0xFFFF5722).copy(alpha = 1.0f - (zoom / 2.0f)),
                            start = Offset(startX, startY),
                            end = Offset(endX, endY),
                            strokeWidth = (2 + zoom * 3).dp.toPx()
                        )
                    }

                    // Speed camera vignette glow
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color(0xFFFF5722).copy(alpha = 0.15f)),
                            center = Offset(centerX, centerY),
                            radius = width * 0.6f
                        ),
                        topLeft = Offset.Zero,
                        size = size
                    )
                }

                "zero_fol_boss" -> {
                    // Visual Theme: Celebratory instant-verification holographic visual
                    // Rotating holographic trophy badge
                    val sizeTrophy = 120.dp.toPx()
                    val rotationAngle = animationFrame * 0.6f

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFFD700).copy(alpha = 0.3f), Color.Transparent),
                            center = Offset(centerX, centerY - 50.dp.toPx()),
                            radius = 160.dp.toPx()
                        ),
                        center = Offset(centerX, centerY - 50.dp.toPx()),
                        radius = 160.dp.toPx()
                    )

                    rotate(rotationAngle, pivot = Offset(centerX, centerY - 50.dp.toPx())) {
                        drawRect(
                            color = Color(0xFFFFD700).copy(alpha = 0.3f),
                            topLeft = Offset(centerX - sizeTrophy / 2, centerY - 50.dp.toPx() - sizeTrophy / 2),
                            size = Size(sizeTrophy, sizeTrophy),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        // Outer floating star orbits
                        for (s in 0..3) {
                            val starAngle = s * Math.PI / 2
                            val sX = centerX + (sizeTrophy * 0.8f) * cos(starAngle).toFloat()
                            val sY = centerY - 50.dp.toPx() + (sizeTrophy * 0.8f) * sin(starAngle).toFloat()
                            drawCircle(
                                color = Color(0xFF00E5FF),
                                radius = 8.dp.toPx(),
                                center = Offset(sX, sY)
                            )
                        }
                    }

                    // A large vector glowing tick mark in center
                    rotate(sin(animationFrame * 0.08f) * 15f, pivot = Offset(centerX, centerY - 50.dp.toPx())) {
                        drawLine(
                            color = Color(0xFF00E5FF),
                            start = Offset(centerX - 30.dp.toPx(), centerY - 50.dp.toPx()),
                            end = Offset(centerX - 10.dp.toPx(), centerY - 30.dp.toPx()),
                            strokeWidth = 8.dp.toPx()
                        )
                        drawLine(
                            color = Color(0xFF00E5FF),
                            start = Offset(centerX - 10.dp.toPx(), centerY - 30.dp.toPx()),
                            end = Offset(centerX + 35.dp.toPx(), centerY - 70.dp.toPx()),
                            strokeWidth = 8.dp.toPx()
                        )
                    }
                }
            }
        }
    }
}
