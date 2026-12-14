package com.example.worklink.data.session

import android.content.Context
import androidx.core.content.edit
import com.example.worklink.data.model.UserRole

data class Session(val userId: Long, val role: UserRole)

/**
 * Phiên đăng nhập. Luôn giữ trong bộ nhớ khi đang chạy; chỉ ghi xuống SharedPreferences khi
 * người dùng tick "Ghi nhớ", nên tắt hẳn app rồi mở lại sẽ yêu cầu đăng nhập nếu không tick.
 */
class SessionManager(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var memory: Session? = null

    fun current(): Session? {
        memory?.let { return it }
        val id = prefs.getLong(KEY_USER_ID, NO_USER)
        val role = prefs.getString(KEY_ROLE, null)
            ?.let { name -> UserRole.entries.firstOrNull { it.name == name } }
        if (id == NO_USER || role == null) return null
        return Session(id, role).also { memory = it }
    }

    fun start(userId: Long, role: UserRole, remember: Boolean) {
        memory = Session(userId, role)
        prefs.edit {
            if (remember) {
                putLong(KEY_USER_ID, userId)
                putString(KEY_ROLE, role.name)
            } else {
                remove(KEY_USER_ID)
                remove(KEY_ROLE)
            }
        }
    }

    fun clear() {
        memory = null
        prefs.edit { clear() }
    }

    private companion object {
        const val PREFS_NAME = "worklink_session"
        const val KEY_USER_ID = "user_id"
        const val KEY_ROLE = "role"
        const val NO_USER = -1L
    }
}
