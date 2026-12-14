package com.example.worklink.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.worklink.appContainer
import com.example.worklink.data.model.InterviewStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Nhận báo thức nhắc lịch: lịch vẫn còn hẹn thì tạo thông báo cho ứng viên và nhà tuyển dụng. */
class InterviewReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_REMIND) return
        val interviewId = intent.getLongExtra(EXTRA_INTERVIEW_ID, -1L)
        val minutes = intent.getIntExtra(EXTRA_MINUTES_BEFORE, 0)
        if (interviewId <= 0) return

        val pending = goAsync()
        val container = context.appContainer
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val row = container.database.interviewDao().findRow(interviewId)
                // Lịch đã hủy / đã xóa / đã qua thì thôi.
                if (row != null && row.status == InterviewStatus.SCHEDULED && row.startAt > System.currentTimeMillis()) {
                    container.notifier.interviewReminder(row, minutes)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Không tạo được thông báo nhắc lịch", e)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_REMIND = "com.example.worklink.action.REMIND_INTERVIEW"
        const val EXTRA_INTERVIEW_ID = "interview_id"
        const val EXTRA_MINUTES_BEFORE = "minutes_before"
        private const val TAG = "InterviewReminder"
    }
}
