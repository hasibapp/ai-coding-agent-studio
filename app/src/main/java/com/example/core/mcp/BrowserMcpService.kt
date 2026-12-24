package com.example.core.mcp

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.ForgeAgentApp
import com.example.core.common.NotificationHelper

class BrowserMcpService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as ForgeAgentApp).container
        if (intent?.action == ACTION_STOP) {
            container.browserMcpServer.stop()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val port = intent?.getIntExtra(EXTRA_PORT, container.secureTokenStore.getMcpPort())
            ?: container.secureTokenStore.getMcpPort()
        container.secureTokenStore.setMcpPort(port)

        val stopIntent = Intent(this, BrowserMcpService::class.java).apply { action = ACTION_STOP }
        val notification = NotificationHelper.buildServiceNotification(
            context = this,
            channelId = NotificationHelper.CHANNEL_BROWSER_MCP,
            title = "Browser MCP Server",
            content = "Listening on 127.0.0.1:$port/mcp",
            stopIntent = stopIntent,
            requestCode = NotificationHelper.NOTIFICATION_ID_BROWSER_MCP,
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NotificationHelper.NOTIFICATION_ID_BROWSER_MCP,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NotificationHelper.NOTIFICATION_ID_BROWSER_MCP, notification)
        }

        val result = container.browserMcpServer.start(port)
        if (result.isFailure) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        val container = (application as ForgeAgentApp).container
        container.browserMcpServer.stop()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.action.MCP_START"
        const val ACTION_STOP = "com.example.action.MCP_STOP"
        const val EXTRA_PORT = "mcp_port"

        fun start(context: Context, port: Int) {
            val intent = Intent(context, BrowserMcpService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PORT, port)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, BrowserMcpService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
