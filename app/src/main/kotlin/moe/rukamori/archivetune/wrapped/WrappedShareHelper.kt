/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.wrapped

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.rukamori.archivetune.utils.ComposeToImage

object WrappedShareHelper {
    private const val POSTER_WIDTH = 1080
    private const val POSTER_HEIGHT = 1920

    suspend fun shareWrapped(
        context: Context,
        data: WrappedData,
        accentColor: Int,
        backgroundColor: Int,
        textColor: Int,
        secondaryTextColor: Int,
    ) {
        val bitmap =
            withContext(Dispatchers.Default) {
                renderPoster(
                    context = context,
                    data = data,
                    accentColor = accentColor,
                    backgroundColor = backgroundColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                )
            }
        val fileName =
            "archivetune_wrapped_" +
                data.yearLabel.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_") +
                "_" +
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
        val uri = withContext(Dispatchers.IO) { ComposeToImage.saveBitmapAsFile(context, bitmap, fileName) }
        val shareIntent =
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        ContextCompat.startActivity(
            context,
            Intent.createChooser(shareIntent, "Share Archive Wrapped"),
            null,
        )
    }

    private suspend fun renderPoster(
        context: Context,
        data: WrappedData,
        accentColor: Int,
        backgroundColor: Int,
        textColor: Int,
        secondaryTextColor: Int,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(POSTER_WIDTH, POSTER_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val background =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader =
                    LinearGradient(
                        0f,
                        0f,
                        POSTER_WIDTH.toFloat(),
                        POSTER_HEIGHT.toFloat(),
                        intArrayOf(backgroundColor, blendColor(backgroundColor, accentColor, 0.55f), backgroundColor),
                        floatArrayOf(0f, 0.52f, 1f),
                        Shader.TileMode.CLAMP,
                    )
            }
        canvas.drawRect(0f, 0f, POSTER_WIDTH.toFloat(), POSTER_HEIGHT.toFloat(), background)

        val accent =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
            }
        canvas.drawCircle(POSTER_WIDTH * 0.85f, POSTER_HEIGHT * 0.12f, 260f, accent.apply { alpha = 46 })
        canvas.drawCircle(POSTER_WIDTH * 0.12f, POSTER_HEIGHT * 0.88f, 300f, accent.apply { alpha = 38 })

        val padding = 84f
        var y = 150f

        val labelPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                textSize = 34f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                letterSpacing = 0.18f
            }
        canvas.drawText("ARCHIVETUNE", padding, y, labelPaint)
        y += 30f
        canvas.drawText("WRAPPED", padding, y + 90f, labelPaint.apply { textSize = 132f })

        y += 180f
        val yearPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = 52f
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            }
        canvas.drawText(data.yearLabel, padding, y, yearPaint)

        y += 120f
        val minutesPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = 190f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
            }
        canvas.drawText(formatNumber(data.totalMinutes), padding, y + 150f, minutesPaint)

        val minutesLabel =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = secondaryTextColor
                textSize = 44f
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            }
        canvas.drawText("minutes of music", padding, y + 210f, minutesLabel)

        y += 300f
        val topSong = data.topSong
        if (topSong != null) {
            val artworkSize = 300f
            val left = padding
            val top = y
            val artwork = loadArtwork(context, topSong.thumbnailUrl)
            if (artwork != null) {
                val scaled = centerCrop(artwork, artworkSize.toInt(), artworkSize.toInt())
                val rect = RectF(left, top, left + artworkSize, top + artworkSize)
                val clipPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                canvas.save()
                canvas.clipPath(Path().apply { addRoundRect(rect, 42f, 42f, Path.Direction.CW) })
                canvas.drawBitmap(scaled, null, rect, clipPaint)
                canvas.restore()
            } else {
                val placeholder =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = blendColor(backgroundColor, accentColor, 0.4f)
                    }
                canvas.drawRoundRect(
                    RectF(left, top, left + artworkSize, top + artworkSize),
                    42f,
                    42f,
                    placeholder,
                )
            }

            val textLeft = left + artworkSize + 48f
            val smallLabel =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    textSize = 32f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    letterSpacing = 0.12f
                }
            canvas.drawText("TOP SONG", textLeft, top + 52f, smallLabel)

            val titlePaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textColor
                    textSize = 64f
                    typeface = Typeface.create("sans-serif", Typeface.BOLD)
                }
            val artistPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = secondaryTextColor
                    textSize = 40f
                    typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                }
            val maxWidth = POSTER_WIDTH - textLeft - padding
            canvas.drawText(ellipsize(topSong.title, titlePaint, maxWidth), textLeft, top + 140f, titlePaint)
            val artists = topSong.artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" }
            canvas.drawText(ellipsize(artists, artistPaint, maxWidth), textLeft, top + 200f, artistPaint)

            val plays = data.topSongStats?.songCountListened ?: 0
            val playsPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textColor
                    textSize = 42f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                }
            canvas.drawText("$plays plays", textLeft, top + 268f, playsPaint)
        }

        y += 420f
        drawStatCard(canvas, padding, y, "SONGS", data.uniqueSongsCount.toString(), textColor, secondaryTextColor, accentColor)
        drawStatCard(
            canvas,
            padding + 316f,
            y,
            "ARTISTS",
            data.uniqueArtistsCount.toString(),
            textColor,
            secondaryTextColor,
            accentColor,
        )
        drawStatCard(
            canvas,
            padding + 632f,
            y,
            "ALBUMS",
            data.uniqueAlbumsCount.toString(),
            textColor,
            secondaryTextColor,
            accentColor,
        )

        y += 250f
        val vibeLabel =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = secondaryTextColor
                textSize = 34f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                letterSpacing = 0.14f
            }
        canvas.drawText("YOUR MUSICAL PERSONA", padding, y, vibeLabel)
        y += 70f
        val vibePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = 76f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
            }
        canvas.drawText(ellipsize(data.dominantVibe, vibePaint, POSTER_WIDTH - padding * 2), padding, y, vibePaint)

        val footer =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = secondaryTextColor
                textSize = 30f
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                letterSpacing = 0.08f
            }
        canvas.drawText("archivetune • wrapped", padding, POSTER_HEIGHT - 90f, footer)

        return bitmap
    }

    private fun drawStatCard(
        canvas: Canvas,
        left: Float,
        top: Float,
        label: String,
        value: String,
        textColor: Int,
        secondaryTextColor: Int,
        accentColor: Int,
    ) {
        val width = 280f
        val height = 170f
        val cardPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = blendColor(0xFF000000.toInt(), accentColor, 0.16f)
            }
        canvas.drawRoundRect(RectF(left, top, left + width, top + height), 38f, 38f, cardPaint)
        val valuePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = 70f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
            }
        canvas.drawText(value, left + 28f, top + 92f, valuePaint)
        val labelPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = secondaryTextColor
                textSize = 28f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                letterSpacing = 0.12f
            }
        canvas.drawText(label, left + 28f, top + 138f, labelPaint)
    }

    private suspend fun loadArtwork(
        context: Context,
        url: String?,
    ): Bitmap? {
        if (url.isNullOrBlank()) return null
        return runCatching {
            val result =
                context.imageLoader.execute(
                    ImageRequest.Builder(context)
                        .data(url)
                        .allowHardware(false)
                        .build(),
                )
            result.image?.toBitmap()
        }.getOrNull()
    }

    private fun centerCrop(
        source: Bitmap,
        width: Int,
        height: Int,
    ): Bitmap {
        val scale = maxOf(width.toFloat() / source.width, height.toFloat() / source.height)
        val scaledWidth = (source.width * scale).toInt().coerceAtLeast(width)
        val scaledHeight = (source.height * scale).toInt().coerceAtLeast(height)
        val scaled = Bitmap.createScaledBitmap(source, scaledWidth, scaledHeight, true)
        val x = (scaledWidth - width) / 2
        val y = (scaledHeight - height) / 2
        return Bitmap.createBitmap(scaled, x, y, width, height)
    }

    private fun ellipsize(
        text: String,
        paint: Paint,
        maxWidth: Float,
    ): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }

    private fun blendColor(
        base: Int,
        overlay: Int,
        fraction: Float,
    ): Int {
        val inverse = 1f - fraction
        val r = ((base shr 16 and 0xFF) * inverse + (overlay shr 16 and 0xFF) * fraction).toInt()
        val g = ((base shr 8 and 0xFF) * inverse + (overlay shr 8 and 0xFF) * fraction).toInt()
        val b = ((base and 0xFF) * inverse + (overlay and 0xFF) * fraction).toInt()
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun formatNumber(value: Long): String =
        String.format(Locale.US, "%,d", value)
}
