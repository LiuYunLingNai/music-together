package io.github.yueby.musictogether.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.yueby.musictogether.MainActivity
import io.github.yueby.musictogether.R

/**
 * Shared in-place live lyric notification manager usable by both Classic and Folia modes.
 * Uses Android 16 ProgressStyle when available and falls back to a standard ongoing
 * low-importance progress notification on API 26–35.
 */
class LiveLyricNotificationManager(context: Context) {
    private val appContext = context.applicationContext
    private val manager = NotificationManagerCompat.from(appContext)
    private var lastSignature: String? = null

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "实时歌词通知",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "在通知栏与锁屏原地更新当前播放的逐词歌词"
                setShowBadge(false)
            }
            appContext.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    fun update(
        phrase: String,
        fullLine: String,
        trackTitle: String,
        progress: Int,
        maxProgress: Int,
    ) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val title = phrase.ifBlank { trackTitle }
        val body = fullLine.ifBlank { trackTitle }
        val safeMax = maxProgress.coerceAtLeast(1)
        val safeProgress = progress.coerceIn(0, safeMax)
        val bucket = (safeProgress * 100) / safeMax
        val signature = "$title|$body|$bucket"
        if (signature == lastSignature) return
        lastSignature = signature

        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            val style = Notification.ProgressStyle()
                .setProgress(safeProgress)
                .setProgressSegments(
                    listOf(
                        Notification.ProgressStyle.Segment(safeMax),
                    ),
                )
            Notification.Builder(appContext, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setSubText(trackTitle)
                .setStyle(style)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_PROGRESS)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .build()
        } else {
            NotificationCompat.Builder(appContext, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setSubText(trackTitle)
                .setProgress(safeMax, safeProgress, false)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .build()
        }

        manager.notify(NOTIFICATION_ID, notification)
    }

    fun clear() {
        lastSignature = null
        manager.cancel(NOTIFICATION_ID)
    }

    companion object {
        const val CHANNEL_ID = "music_together_live_lyric"
        const val NOTIFICATION_ID = 4102
    }
}
