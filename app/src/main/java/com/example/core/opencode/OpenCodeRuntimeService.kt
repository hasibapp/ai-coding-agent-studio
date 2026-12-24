package com.example.core.opencode

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.ForgeAgentApp
import com.example.core.common.NotificationHelper

class OpenCodeRuntimeService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as ForgeAgentApp).container
        if (intent?.action == ACTION_STOP) {
            container.openCodeRuntimeManager.stop()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val port = container.secureTokenStore.getOpenCodePort()
        val stopIntent = Intent(this, OpenCodeRuntimeService::class.java).apply { action = ACTION_STOP }
        val notification = NotificationHelper.buildServiceNotification(
            context = this,
            channelId = NotificationHelper.CHANNEL_OPENCODE_RUNTIME,
            title = "OpenCode Runtime",
            content = "On-device runtime on 127.0.0.1:$port",
            stopIntent = stopIntent,
            requestCode = NotificationHelper.NOTIFICATION_ID_OPENCODE,
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NotificationHelper.NOTIFICATION_ID_OPENCODE,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NotificationHelper.NOTIFICATION_ID_OPENCODE, notification)
        }

        container.openCodeRuntimeManager.start(port, container.secureTokenStore.getOpenCodeAuthHeader())
        return START_STICKY
    }

    override fun onDestroy() {
        val container = (application as ForgeAgentApp).container
        container.openCodeRuntimeManager.stop()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.action.OPENCODE_START"
        const val ACTION_STOP = "com.example.action.OPENCODE_STOP"

        fun start(context: Context) {
            val intent = Intent(context, OpenCodeRuntimeService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, OpenCodeRuntimeService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
