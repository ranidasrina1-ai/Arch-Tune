/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package moe.rukamori.archivetune.ui.screens.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import moe.rukamori.archivetune.LocalPlayerAwareWindowInsets
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.constants.WidgetGlassBlurKey
import moe.rukamori.archivetune.constants.WidgetGlassHighlightKey
import moe.rukamori.archivetune.constants.WidgetGlassSourceKey
import moe.rukamori.archivetune.constants.WidgetGlassTintKey
import moe.rukamori.archivetune.ui.component.IconButton
import moe.rukamori.archivetune.ui.component.PreferenceEntry
import moe.rukamori.archivetune.ui.component.PreferenceGroup
import moe.rukamori.archivetune.ui.component.SwitchPreference
import moe.rukamori.archivetune.ui.utils.backToMain
import moe.rukamori.archivetune.utils.rememberEnumPreference
import moe.rukamori.archivetune.utils.rememberPreference
import moe.rukamori.archivetune.widget.WidgetCatalog
import moe.rukamori.archivetune.widget.WidgetCatalogEntry
import moe.rukamori.archivetune.widget.WidgetGlassSource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetStudioScreen(navController: NavController) {
    val context = LocalContext.current
    val (source, onSourceChange) =
        rememberEnumPreference(
            WidgetGlassSourceKey,
            defaultValue = WidgetGlassSource.AlbumArt,
        )
    val (blur, onBlurChange) = rememberPreference(WidgetGlassBlurKey, defaultValue = 0.55f)
    val (tint, onTintChange) = rememberPreference(WidgetGlassTintKey, defaultValue = 0.42f)
    val (highlight, onHighlightChange) = rememberPreference(WidgetGlassHighlightKey, defaultValue = true)
    var previewBlur by remember { mutableFloatStateOf(blur) }

    LaunchedEffect(source, blur, tint, highlight) {
        previewBlur = blur
        delay(350)
        try {
            WidgetCatalog.refreshInstalled(context)
        } catch (_: Exception) {
            // Widget refresh is best-effort; the launcher may have no active instances.
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.widget_studio_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = navController::navigateUp,
                        onLongClick = navController::backToMain,
                    ) {
                        Icon(
                            painterResource(R.drawable.arrow_back),
                            contentDescription = null,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            Modifier
                .padding(top = innerPadding.calculateTopPadding())
                .windowInsetsPadding(
                    LocalPlayerAwareWindowInsets.current.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                    ),
                )
                .verticalScroll(rememberScrollState())
                .padding(bottom = SettingsDimensions.ScreenBottomPadding),
        ) {
            WidgetGlassPreview(
                tint = tint,
                highlight = highlight,
                blur = previewBlur,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SettingsDimensions.ScreenHorizontalPadding, vertical = 8.dp),
            )

            PreferenceGroup(title = stringResource(R.string.widget_glass_title)) {
                item {
                    WidgetGlassSourceRow(
                        source = source,
                        onSourceChange = onSourceChange,
                    )
                }
                item {
                    WidgetGlassSliderRow(
                        title = stringResource(R.string.widget_glass_blur),
                        valueLabel = stringResource(R.string.widget_glass_blur_value, (blur * 100f).toInt()),
                        value = blur,
                        onValueChange = { value ->
                            previewBlur = value
                            onBlurChange(value)
                        },
                    )
                }
                item {
                    WidgetGlassSliderRow(
                        title = stringResource(R.string.widget_glass_tint),
                        valueLabel = stringResource(R.string.widget_glass_tint_value, (tint * 100f).toInt()),
                        value = tint,
                        onValueChange = onTintChange,
                    )
                }
                item {
                    SwitchPreference(
                        title = { Text(stringResource(R.string.widget_glass_highlight)) },
                        description = stringResource(R.string.widget_glass_highlight_desc),
                        icon = { Icon(painterResource(R.drawable.blur_on), null) },
                        checked = highlight,
                        onCheckedChange = onHighlightChange,
                    )
                }
            }

            PreferenceGroup(title = stringResource(R.string.widget_add_title)) {
                WidgetCatalog.entries.forEach { entry ->
                    item {
                        WidgetAddRow(entry = entry, context = context)
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetGlassPreview(
    tint: Float,
    highlight: Boolean,
    blur: Float,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(28.dp)
    val accent = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.tertiary
    val tertiary = MaterialTheme.colorScheme.secondary
    Box(
        modifier =
            modifier
                .height(164.dp)
                .clip(shape)
                .border(1.dp, Color.White.copy(alpha = 0.22f), shape),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(accent, secondary, tertiary),
                        start = androidx.compose.ui.geometry.Offset.Zero,
                        end = androidx.compose.ui.geometry.Offset(900f, 900f),
                    ),
                ),
        )
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = tint)))
        if (highlight) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.22f),
                                Color.Transparent,
                                Color.White.copy(alpha = 0.06f),
                            ),
                        ),
                    ),
            )
        }
        Column(
            modifier =
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(18.dp),
        ) {
            Text(
                text = stringResource(R.string.widget_glass_preview_title),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text =
                    stringResource(
                        R.string.widget_glass_preview_subtitle,
                        (blur * 100f).toInt(),
                    ),
                color = Color.White.copy(alpha = 0.74f),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun WidgetGlassSourceRow(
    source: WidgetGlassSource,
    onSourceChange: (WidgetGlassSource) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
        Text(
            text = stringResource(R.string.widget_glass_source),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = stringResource(R.string.widget_glass_source_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WidgetGlassSource.entries.forEach { option ->
                FilterChip(
                    selected = source == option,
                    onClick = { onSourceChange(option) },
                    label = { Text(stringResource(option.labelRes())) },
                )
            }
        }
    }
}

@Composable
private fun WidgetGlassSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(4.dp))
        Slider(value = value, onValueChange = onValueChange)
    }
}

@Composable
private fun WidgetAddRow(
    entry: WidgetCatalogEntry,
    context: android.content.Context,
) {
    PreferenceEntry(
        title = { Text(stringResource(entry.nameRes)) },
        description = stringResource(entry.descriptionRes),
        icon = { Icon(painterResource(R.drawable.grid_view), null) },
        trailingContent = {
            Icon(
                painter = painterResource(R.drawable.add_circle),
                contentDescription = stringResource(R.string.widget_add_action),
                modifier = Modifier.size(24.dp),
            )
        },
        onClick = {
            val pinned = runCatching { WidgetCatalog.requestPin(context, entry) }.getOrDefault(false)
            if (!pinned) {
                Toast.makeText(context, R.string.widget_add_unsupported, Toast.LENGTH_SHORT).show()
            }
        },
    )
}

private fun WidgetGlassSource.labelRes(): Int =
    when (this) {
        WidgetGlassSource.AlbumArt -> R.string.widget_glass_source_artwork
        WidgetGlassSource.Wallpaper -> R.string.widget_glass_source_wallpaper
        WidgetGlassSource.Blend -> R.string.widget_glass_source_blend
    }
