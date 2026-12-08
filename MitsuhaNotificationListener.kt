package com.mitsuha.island

import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Bridges media-app notification changes to the user-enabled island service. */
class MitsuhaNotificationListener : NotificationListenerService() {
    override fun onListenerConnected() = notifyIsland()
    override fun onNotificationPosted(sbn: StatusBarNotification?) = notifyIsland()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = notifyIsland()

    private fun notifyIsland() {
        sendBroadcast(Intent(IslandOverlayService.ACTION_REFRESH).setPackage(packageName))
    }
}
