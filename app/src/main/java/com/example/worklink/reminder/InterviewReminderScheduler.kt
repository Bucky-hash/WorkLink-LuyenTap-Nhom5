package com.example.worklink.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.worklink.data.db.dao.InterviewDao

/**
 * Đặt / hủy nhắc lịch phỏng vấn bằng AlarmManager (D2). Mỗi lịch có [OFFSETS_MINUTES] mốc nhắc.
 * Báo thức mất khi khởi động lại máy hoặc cài lại app nên [rescheduleAll] được gọi từ
 * [BootCompletedReceiver] và lúc mở app (WorklinkApp).
 *
 * Báo thức chính xác: Android 12+ chỉ dùng được khi có quyền SCHEDULE_EXACT_ALARM; không có thì dùng
 * báo thức không chính xác (setAndAllowWhileIdle), hệ thống có thể trễ vài phút.
 */
class InterviewReminderScheduler(context: Context) {

    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(AlarmManager::class.java)

    fun schedule(interviewId: Long, startAt: Long, now: Long = System.currentTimeMillis()) {
        if (startAt <= now) return
        var scheduled = false
        OFFSETS_MINUTES.forEachIndexed { index, minutes ->
            val triggerAt = startAt - minutes * MINUTE
            if (triggerAt > now) {
                setAlarm(triggerAt, pendingIntent(interviewId, index, minutes))
                scheduled = true
            }
        }
        // Lịch đặt sát giờ (ít hơn mốc nhắc nhỏ nhất): nhắc ngay để không bỏ lỡ.
        if (!scheduled) {
            val minutesLeft = ((startAt - now + MINUTE - 1) / MINUTE).toInt()
            setAlarm(now + IMMEDIATE_DELAY_MS, pendingIntent(interviewId, OFFSETS_MINUTES.size, minutesLeft))
        }
    }

    fun cancel(interviewId: Long) {
        for (index in 0..OFFSETS_MINUTES.size) {
            val intent = PendingIntent.getBroadcast(
                appContext, requestCode(interviewId, index), baseIntent(),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE
            ) ?: continue
            alarmManager?.cancel(intent)
            intent.cancel()
        }
    }

    /** Đặt lại toàn bộ nhắc lịch cho các lịch còn hẹn trong tương lai. */
    suspend fun rescheduleAll(interviewDao: InterviewDao) {
        val now = System.currentTimeMillis()
        interviewDao.findUpcomingScheduled(now).forEach { schedule(it.id, it.startAt, now) }
    }

    private fun setAlarm(triggerAt: Long, operation: PendingIntent) {
        val manager = alarmManager ?: return
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
        try {
            if (canExact) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
            }
        } catch (e: SecurityException) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
        }
    }

    private fun baseIntent() = Intent(appContext, InterviewReminderReceiver::class.java)
        .setAction(InterviewReminderReceiver.ACTION_REMIND)

    private fun pendingIntent(interviewId: Long, index: Int, minutesBefore: Int): PendingIntent =
        PendingIntent.getBroadcast(
            appContext,
            requestCode(interviewId, index),
            baseIntent()
                .putExtra(InterviewReminderReceiver.EXTRA_INTERVIEW_ID, interviewId)
                .putExtra(InterviewReminderReceiver.EXTRA_MINUTES_BEFORE, minutesBefore),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun requestCode(interviewId: Long, index: Int): Int = (interviewId * 10 + index).toInt()

    companion object {
        /** Các mốc nhắc trước giờ phỏng vấn (phút). */
        val OFFSETS_MINUTES = listOf(60, 15)
        private const val MINUTE = 60_000L
        private const val IMMEDIATE_DELAY_MS = 5_000L
    }
}
