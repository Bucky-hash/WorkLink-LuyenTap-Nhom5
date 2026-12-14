package com.example.worklink.data.session

import android.content.Context
import androidx.core.content.edit

/**
 * Cài đặt của app không gắn với phiên đăng nhập (đăng xuất KHÔNG xóa): đã xem giới thiệu chưa,
 * đã xin quyền thông báo chưa, bản nháp tin tuyển dụng.
 */
class AppPreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var onboardingDone: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        set(value) = prefs.edit { putBoolean(KEY_ONBOARDING_DONE, value) }

    var notificationPermissionAsked: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATION_ASKED, false)
        set(value) = prefs.edit { putBoolean(KEY_NOTIFICATION_ASKED, value) }

    /** Nháp tin tuyển dụng của từng nhà tuyển dụng: map tên ô -> nội dung. */
    fun loadJobDraft(userId: Long): Map<String, String> {
        val prefix = draftPrefix(userId)
        return prefs.all
            .filterKeys { it.startsWith(prefix) }
            .mapKeys { it.key.removePrefix(prefix) }
            .mapValues { it.value?.toString().orEmpty() }
    }

    fun saveJobDraft(userId: Long, fields: Map<String, String>) {
        val prefix = draftPrefix(userId)
        prefs.edit {
            prefs.all.keys.filter { it.startsWith(prefix) }.forEach { remove(it) }
            fields.forEach { (key, value) -> putString(prefix + key, value) }
        }
    }

    fun clearJobDraft(userId: Long) = saveJobDraft(userId, emptyMap())

    private fun draftPrefix(userId: Long) = "$KEY_JOB_DRAFT_PREFIX$userId."

    private companion object {
        const val PREFS_NAME = "worklink_app"
        const val KEY_ONBOARDING_DONE = "onboarding_done"
        const val KEY_NOTIFICATION_ASKED = "notification_permission_asked"
        const val KEY_JOB_DRAFT_PREFIX = "job_draft."
    }
}
