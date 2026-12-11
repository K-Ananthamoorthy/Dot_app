package dev.`fun`.dot

import android.service.notification.NotificationListenerService

/**
 * Android only lets an app see other apps' music players if it holds
 * notification access. Dot reads no notifications.
 */
class DotNotes : NotificationListenerService() {
    override fun onListenerConnected() {
        BudsService.instance?.sync()
    }
}
