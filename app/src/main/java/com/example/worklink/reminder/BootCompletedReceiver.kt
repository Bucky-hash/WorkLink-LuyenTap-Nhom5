package com.example.worklink.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.worklink.appContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Khởi động lại máy / cập nhật app thì báo thức bị xóa: đặt lại nhắc lịch từ bảng interviews. */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        val container = context.appContainer
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                container.reminderScheduler.rescheduleAll(container.database.interviewDao())
            } catch (e: Exception) {
                Log.e(TAG, "Không đặt lại được nhắc lịch", e)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "BootCompletedReceiver"
    }
}
