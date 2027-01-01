package com.classical.clone.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.RemoteViews
import com.classical.clone.MainActivity
import com.classical.clone.R
import com.classical.clone.service.ClassicalMediaService

/**
 * Lightweight native 4x2 Now Playing home-screen AppWidgetProvider (zero Glance bloat).
 */
class ClassicalNowPlayingWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (appWidgetId in appWidgetIds) {
            appWidgetManager.updateAppWidget(
                appWidgetId,
                buildRemoteViews(
                    context = context,
                    title = lastTitle,
                    artist = lastArtist,
                    isPlaying = lastIsPlaying,
                    artwork = lastArtwork,
                ),
            )
        }
    }

    companion object {
        @Volatile private var lastTitle: String = "Not Playing"
        @Volatile private var lastArtist: String = "Tap to open Classical"
        @Volatile private var lastIsPlaying: Boolean = false
        @Volatile private var lastArtwork: Bitmap? = null

        fun updateWidgets(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean,
            artwork: Bitmap?,
        ) {
            lastTitle = title.ifBlank { "Not Playing" }
            lastArtist = artist.ifBlank { "Tap to open Classical" }
            lastIsPlaying = isPlaying
            lastArtwork = artwork

            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, ClassicalNowPlayingWidget::class.java)
            val ids = runCatching { manager.getAppWidgetIds(component) }.getOrNull() ?: return
            if (ids.isEmpty()) return

            val views = buildRemoteViews(context, lastTitle, lastArtist, lastIsPlaying, lastArtwork)
            for (id in ids) {
                runCatching { manager.updateAppWidget(id, views) }
            }
        }

        private fun buildRemoteViews(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean,
            artwork: Bitmap?,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_now_playing)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_artist, artist)
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
            )
            if (artwork != null && !artwork.isRecycled) {
                views.setImageViewBitmap(R.id.widget_art, artwork)
            } else {
                views.setImageViewResource(R.id.widget_art, R.drawable.ic_launcher_classical)
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                100,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)
            views.setOnClickPendingIntent(R.id.widget_art, openPending)

            views.setOnClickPendingIntent(
                R.id.widget_prev,
                servicePendingIntent(context, ClassicalMediaService.ACTION_WIDGET_PREV, 101),
            )
            views.setOnClickPendingIntent(
                R.id.widget_play_pause,
                servicePendingIntent(context, ClassicalMediaService.ACTION_WIDGET_PLAY_PAUSE, 102),
            )
            views.setOnClickPendingIntent(
                R.id.widget_next,
                servicePendingIntent(context, ClassicalMediaService.ACTION_WIDGET_NEXT, 103),
            )
            return views
        }

        private fun servicePendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, ClassicalMediaService::class.java).apply {
                this.action = action
            }
            return PendingIntent.getService(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
