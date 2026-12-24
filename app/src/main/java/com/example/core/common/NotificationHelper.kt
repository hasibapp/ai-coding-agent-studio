package com.example.core.common

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

object NotificationHelper {
    const val CHANNEL_BROWSER_MCP = "browser_mcp_channel"
    const val CHANNEL_OPENCODE_RUNTIME = "opencode_runtime_channel"
    const val NOTIFICATION_ID_BROWSER_MCP = 4101
    const val NOTIFICATION_ID_OPENCODE = 4102

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val mcpChannel = NotificationChannel(
            CHANNEL_BROWSER_MCP,
            "Browser MCP",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shows when the localhost Browser MCP server is running."
        }
        val openCodeChannel = NotificationChannel(
            CHANNEL_OPENCODE_RUNTIME,
            "OpenCode Runtime",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shows when the on-device OpenCode server runtime is active."
        }
        manager.createNotificationChannel(mcpChannel)
        manager.createNotificationChannel(openCodeChannel)
    }

    fun buildServiceNotification(
        context: Context,
        channelId: String,
        title: String,
        content: String,
        stopIntent: Intent,
        requestCode: Int,
    ): Notification {
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            requestCode,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopPending = PendingIntent.getService(
            context,
            requestCode + 100,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(content)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(contentPending)
            .addAction(0, "Stop", stopPending)
            .build()
    }
}
