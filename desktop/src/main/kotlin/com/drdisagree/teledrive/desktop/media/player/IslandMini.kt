package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Dynamic island mini players (2.1.24, study
 * dynamic-island-study-2026-12-26): one top-centre island
 * replaces the bottom mini bars for audio and video, every
 * style (PC has the one mini face; style changes tint, not
 * island logic). Collapsed pill = glance; tap = expanded
 * card with controls/seek/(x); morph is one spring on
 * size+radius in a single composable — no window swap, so
 * no flicker/ghost class. Backup of the pre-island minis:
 * tag pc2124-miniplayer-backup-20261226.
 */
const val ISLAND_MAX_WIDTH_DP = 560
const val ISLAND_AUTO_COLLAPSE_MS = 6_000L
const val ISLAND_SPRING_DAMPING = 0.68f
const val ISLAND_SPRING_STIFFNESS = 380f

@Composable
fun IslandHost(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = ISLAND_MAX_WIDTH_DP.dp)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = ISLAND_SPRING_DAMPING,
                        stiffness = ISLAND_SPRING_STIFFNESS
                    )
                ),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            content()
        }
    }
}

/**
 * Animated equalizer for the collapsed audio pill. Composed
 * only while playing and visible — paused/hidden stops the
 * animation entirely (no background motion cost).
 */
@Composable
fun IslandEqBars(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "island-eq")
    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (index in 0 until 3) {
            val fraction by transition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 420 + index * 140,
                        easing = LinearEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "island-eq-$index"
            )
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((16 * fraction).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}
