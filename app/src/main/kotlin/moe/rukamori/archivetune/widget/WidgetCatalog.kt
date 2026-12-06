/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.annotation.StringRes
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import moe.rukamori.archivetune.R

internal data class WidgetCatalogEntry(
    val key: String,
    @StringRes val nameRes: Int,
    @StringRes val descriptionRes: Int,
    val receiver: Class<out GlanceAppWidgetReceiver>,
    val widgetClass: Class<out GlanceAppWidget>,
    val widget: GlanceAppWidget,
)

internal object WidgetCatalog {
    val entries: List<WidgetCatalogEntry> =
        listOf(
            WidgetCatalogEntry(
                key = "music",
                nameRes = R.string.widget_player_name,
                descriptionRes = R.string.widget_description,
                receiver = MusicWidgetReceiver::class.java,
                widgetClass = MusicWidget::class.java,
                widget = MusicWidget(),
            ),
            WidgetCatalogEntry(
                key = "now_playing_card",
                nameRes = R.string.widget_now_playing_card_name,
                descriptionRes = R.string.widget_now_playing_card_description,
                receiver = NowPlayingCardWidgetReceiver::class.java,
                widgetClass = NowPlayingCardWidget::class.java,
                widget = NowPlayingCardWidget(),
            ),
            WidgetCatalogEntry(
                key = "artwork_now_playing",
                nameRes = R.string.widget_artwork_now_playing_name,
                descriptionRes = R.string.widget_artwork_now_playing_description,
                receiver = ArtworkNowPlayingWidgetReceiver::class.java,
                widgetClass = ArtworkNowPlayingWidget::class.java,
                widget = ArtworkNowPlayingWidget(),
            ),
            WidgetCatalogEntry(
                key = "listening_insights",
                nameRes = R.string.widget_listening_insights_name,
                descriptionRes = R.string.widget_listening_insights_description,
                receiver = ListeningInsightsWidgetReceiver::class.java,
                widgetClass = ListeningInsightsWidget::class.java,
                widget = ListeningInsightsWidget(),
            ),
            WidgetCatalogEntry(
                key = "album_art",
                nameRes = R.string.widget_album_art_name,
                descriptionRes = R.string.widget_album_art_description,
                receiver = AlbumArtWidgetReceiver::class.java,
                widgetClass = AlbumArtWidget::class.java,
                widget = AlbumArtWidget(),
            ),
            WidgetCatalogEntry(
                key = "mini_player",
                nameRes = R.string.widget_mini_player_name,
                descriptionRes = R.string.widget_mini_player_description,
                receiver = MiniPlayerWidgetReceiver::class.java,
                widgetClass = MiniPlayerWidget::class.java,
                widget = MiniPlayerWidget(),
            ),
            WidgetCatalogEntry(
                key = "playback_deck",
                nameRes = R.string.widget_playback_deck_name,
                descriptionRes = R.string.widget_playback_deck_description,
                receiver = PlaybackDeckWidgetReceiver::class.java,
                widgetClass = PlaybackDeckWidget::class.java,
                widget = PlaybackDeckWidget(),
            ),
            WidgetCatalogEntry(
                key = "playback_capsule",
                nameRes = R.string.widget_playback_capsule_name,
                descriptionRes = R.string.widget_playback_capsule_description,
                receiver = PlaybackCapsuleWidgetReceiver::class.java,
                widgetClass = PlaybackCapsuleWidget::class.java,
                widget = PlaybackCapsuleWidget(),
            ),
            WidgetCatalogEntry(
                key = "playback_spotlight",
                nameRes = R.string.widget_playback_spotlight_name,
                descriptionRes = R.string.widget_playback_spotlight_description,
                receiver = PlaybackSpotlightWidgetReceiver::class.java,
                widgetClass = PlaybackSpotlightWidget::class.java,
                widget = PlaybackSpotlightWidget(),
            ),
            WidgetCatalogEntry(
                key = "playback_command",
                nameRes = R.string.widget_playback_command_name,
                descriptionRes = R.string.widget_playback_command_description,
                receiver = PlaybackCommandWidgetReceiver::class.java,
                widgetClass = PlaybackCommandWidget::class.java,
                widget = PlaybackCommandWidget(),
            ),
            WidgetCatalogEntry(
                key = "up_next",
                nameRes = R.string.widget_up_next_name,
                descriptionRes = R.string.widget_up_next_description,
                receiver = UpNextWidgetReceiver::class.java,
                widgetClass = UpNextWidget::class.java,
                widget = UpNextWidget(),
            ),
            WidgetCatalogEntry(
                key = "recently_played",
                nameRes = R.string.widget_recently_played_name,
                descriptionRes = R.string.widget_recently_played_description,
                receiver = RecentlyPlayedWidgetReceiver::class.java,
                widgetClass = RecentlyPlayedWidget::class.java,
                widget = RecentlyPlayedWidget(),
            ),
        )

    fun requestPin(
        context: Context,
        entry: WidgetCatalogEntry,
    ): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        return manager.requestPinAppWidget(ComponentName(context, entry.receiver), null, null)
    }

    suspend fun refreshInstalled(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        entries.forEach { entry ->
            manager
                .getGlanceIds(entry.widgetClass)
                .forEach { id -> entry.widget.update(context, id) }
        }
    }
}
