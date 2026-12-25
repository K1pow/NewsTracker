package com.group6.newstracker.digest

import android.Manifest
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
import com.group6.newstracker.MainActivity
import com.group6.newstracker.R
import com.group6.newstracker.domain.Article

class DigestNotifier(private val context: Context) {

    fun show(articles: List<Article>) {
        if (!context.canPostNotifications()) return

        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.digest_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )

        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val style = NotificationCompat.InboxStyle()
        articles.forEach { style.addLine(it.title) }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.digest_title))
            .setContentText(articles.firstOrNull()?.title ?: context.getString(R.string.digest_empty))
            .setStyle(style.takeIf { articles.isNotEmpty() })
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()

        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Разрешение отозвали между проверкой и показом.
        }
    }

    private companion object {
        const val CHANNEL_ID = "morning_digest"
        const val NOTIFICATION_ID = 1
    }
}

/** До Android 13 отдельное разрешение на уведомления не требуется. */
fun Context.canPostNotifications(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
