/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.constants.MiniPlayerBackgroundStyle

@Composable
fun SongVideoPill(
    style: MiniPlayerBackgroundStyle,
    isVideo: Boolean,
    enabled: Boolean,
    onSongClick: () -> Unit,
    onVideoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(50)
    val colors = MaterialTheme.colorScheme
    val lightContent =
        style == MiniPlayerBackgroundStyle.GLASS ||
            style == MiniPlayerBackgroundStyle.GRADIENT ||
            style == MiniPlayerBackgroundStyle.GLOW
    val contentColor = if (lightContent) Color.White else colors.onSurface
    val selectedBackground =
        if (lightContent) {
            Color.White.copy(alpha = 0.18f)
        } else {
            colors.primary.copy(alpha = 0.18f)
        }

    val styleModifier =
        when (style) {
            MiniPlayerBackgroundStyle.THEME ->
                Modifier.background(colors.surfaceContainerHigh.copy(alpha = 0.94f))
            MiniPlayerBackgroundStyle.ACRYLIC,
            MiniPlayerBackgroundStyle.BLUR ->
                Modifier
                    .background(colors.surfaceContainerHigh.copy(alpha = 0.62f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
            MiniPlayerBackgroundStyle.GLASS ->
                Modifier
                    .background(Color.Black.copy(alpha = 0.2f))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.24f),
                                Color.White.copy(alpha = 0.07f),
                            ),
                        ),
                    )
                    .border(
                        1.dp,
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.55f),
                                Color.White.copy(alpha = 0.08f),
                                Color.White.copy(alpha = 0.3f),
                            ),
                        ),
                        shape,
                    )
            MiniPlayerBackgroundStyle.GRADIENT ->
                Modifier.background(
                    Brush.linearGradient(
                        listOf(colors.primary, colors.tertiary, colors.secondary),
                    ),
                )
            MiniPlayerBackgroundStyle.GLOW ->
                Modifier
                    .drawBehind {
                        drawRect(
                            brush =
                                Brush.radialGradient(
                                    colors = listOf(colors.primary.copy(alpha = 0.85f), colors.primary.copy(alpha = 0.2f), Color.Transparent),
                                    center = Offset(size.width * 0.12f, size.height * 0.5f),
                                    radius = size.width * 0.7f,
                                ),
                        )
                        drawRect(
                            brush =
                                Brush.radialGradient(
                                    colors = listOf(colors.tertiary.copy(alpha = 0.85f), colors.tertiary.copy(alpha = 0.2f), Color.Transparent),
                                    center = Offset(size.width * 0.88f, size.height * 0.5f),
                                    radius = size.width * 0.7f,
                                ),
                        )
                    }.background(Color.Black.copy(alpha = 0.28f))
        }

    Box(
        modifier =
            modifier
                .shadow(10.dp, shape, clip = false)
                .clip(shape)
                .then(styleModifier),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PillTab(
                label = "Song",
                iconRes = R.drawable.music_note,
                selected = !isVideo,
                enabled = enabled,
                contentColor = contentColor,
                selectedBackground = selectedBackground,
                onClick = onSongClick,
            )
            Spacer(Modifier.width(2.dp))
            PillTab(
                label = "Video",
                iconRes = R.drawable.play,
                selected = isVideo,
                enabled = enabled,
                contentColor = contentColor,
                selectedBackground = selectedBackground,
                onClick = onVideoClick,
            )
        }
    }
}

@Composable
private fun PillTab(
    label: String,
    iconRes: Int,
    selected: Boolean,
    enabled: Boolean,
    contentColor: Color,
    selectedBackground: Color,
    onClick: () -> Unit,
) {
    val alpha = if (enabled) 1f else 0.45f
    Row(
        modifier =
            Modifier
                .clip(CircleShape)
                .background(if (selected) selectedBackground else Color.Transparent)
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = contentColor.copy(alpha = if (selected) alpha else alpha * 0.7f),
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = contentColor.copy(alpha = if (selected) alpha else alpha * 0.7f),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}
