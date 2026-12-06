/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlin.math.roundToInt
import moe.rukamori.archivetune.constants.WidgetGlassBlurKey
import moe.rukamori.archivetune.constants.WidgetGlassHighlightKey
import moe.rukamori.archivetune.constants.WidgetGlassSourceKey
import moe.rukamori.archivetune.constants.WidgetGlassTintKey
import moe.rukamori.archivetune.extensions.toEnum
import moe.rukamori.archivetune.utils.dataStore

internal enum class WidgetGlassSource {
    AlbumArt,
    Wallpaper,
    Blend,
}

@Immutable
internal data class WidgetGlassConfig(
    val source: WidgetGlassSource = WidgetGlassSource.AlbumArt,
    val blur: Float = 0.55f,
    val tintAlpha: Float = 0.42f,
    val highlight: Boolean = true,
) {
    val blurPx: Int
        get() = (4f + blur.coerceIn(0f, 1f) * 20f).roundToInt()
}

internal fun Preferences.toWidgetGlassConfig(): WidgetGlassConfig =
    WidgetGlassConfig(
        source = this[WidgetGlassSourceKey].toEnum(WidgetGlassSource.AlbumArt),
        blur = (this[WidgetGlassBlurKey] ?: 0.55f).coerceIn(0f, 1f),
        tintAlpha = (this[WidgetGlassTintKey] ?: 0.42f).coerceIn(0.08f, 0.72f),
        highlight = this[WidgetGlassHighlightKey] ?: true,
    )

@Composable
internal fun rememberWidgetGlassConfig(context: Context): WidgetGlassConfig {
    val preferences by context.dataStore.data.collectAsState(initial = emptyPreferences())
    return remember(preferences) { preferences.toWidgetGlassConfig() }
}
