package com.chirag.signagedemoone

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

/**
 * SignagePlayerScreen
 *
 * The single composable that represents App 1's entire screen.
 *
 * Layout:
 *   ┌────────────────────────────────┐
 *   │  ExoPlayer (fills everything)  │
 *   │                                │
 *   │  [No video message — centered] │  ← only visible when noVideoMessage != ""
 *   └────────────────────────────────┘
 *
 * The camera overlay is drawn by [CameraOverlayService] via WindowManager
 * and lives completely outside this composable tree.
 *
 * @param player          The prepared [ExoPlayer] instance (null while initialising)
 * @param noVideoMessage  Non-empty string shown when no playable media is found
 */
@OptIn(UnstableApi::class)
@Composable
fun SignagePlayerScreen(
    player: ExoPlayer?,
    noVideoMessage: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // ── ExoPlayer surface via AndroidView ──────────────────────────
        // PlayerView is a classic View — AndroidView bridges it into Compose.
        if (player != null) {
            AndroidView(
                factory = { context ->
                    PlayerView(context).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        useController  = false   // kiosk — no touch controls
                        resizeMode     = AspectRatioFrameLayout.RESIZE_MODE_FILL
                        this.player    = player
                        keepScreenOn   = true
                    }
                },
                update = { view ->
                    view.player = player
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        AnimatedVisibility(
            visible  = noVideoMessage.isNotEmpty(),
            enter    = fadeIn(),
            exit     = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Text(
                text      = noVideoMessage,
                color     = Color.White.copy(alpha = 0.85f),
                fontSize  = 18.sp,
                textAlign = TextAlign.Center,
                lineHeight = 28.sp,
                modifier  = Modifier
                    .background(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 32.dp, vertical = 20.dp)
            )
        }
    }
}