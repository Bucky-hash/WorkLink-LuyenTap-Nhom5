package com.example.worklink.reminder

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
import com.example.worklink.MainActivity
import com.example.worklink.R

/**
 * Thông báo hệ thống (thanh thông báo của Android). Hai kênh: nhắc lịch phỏng vấn (quan trọng cao)
 * và hoạt động chung. Android 13+ cần quyền POST_NOTIFICATIONS (xin lúc chạy ở BaseHostActivity);
 * chưa có quyền thì chỉ ghi bảng notifications, không hiện lên thanh thông báo.
 */
class SystemNotifications(context: Context) {

    private val appContext = context.applicationContext

    fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_REMINDER,
                appContext.getString(R.string.notif_channel_reminder_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = appContext.getString(R.string.notif_channel_reminder_desc) }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_GENERAL,
                appContext.getString(R.string.notif_channel_general_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = appContext.getString(R.string.notif_channel_general_desc) }
        )
    }

    fun canPost(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** [notificationId] khác nhau thì hiện thành các thông báo riêng. */
    fun post(notificationId: Int, title: String, body: String, reminder: Boolean) {
        if (!canPost()) return
        val openApp = PendingIntent.getActivity(
            appContext,
            0,
            Intent(appContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(appContext, if (reminder) CHANNEL_REMINDER else CHANNEL_GENERAL)
            .setSmallIcon(R.drawable.ic_bell)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (reminder) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(if (reminder) NotificationCompat.CATEGORY_REMINDER else NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(appContext).notify(notificationId, notification)
        } catch (e: SecurityException) {
            // Người dùng vừa thu hồi quyền: bỏ qua, thông báo vẫn nằm trong bảng notifications.
        }
    }

    companion object {
        const val CHANNEL_REMINDER = "interview_reminder"
        const val CHANNEL_GENERAL = "general"
    }
}
