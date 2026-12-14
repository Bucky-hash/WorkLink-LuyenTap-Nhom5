package com.example.worklink.data.repository

import androidx.annotation.StringRes
import com.example.worklink.data.db.entity.UserEntity
import com.example.worklink.data.model.UserRole

/** Kết quả đăng nhập / đăng ký. [Success.role] quyết định mở màn chính nào. */
sealed interface AuthResult {
    data class Success(val role: UserRole) : AuthResult
    data class Failure(@StringRes val messageRes: Int) : AuthResult
}

interface AuthRepository {
    /** [remember] = true thì lưu phiên xuống máy, mở lại app vào thẳng màn chính. */
    suspend fun login(email: String, password: String, remember: Boolean): AuthResult

    /** Tạo tài khoản Ứng viên và đăng nhập luôn (không ghi nhớ) để màn Tạo CV có người dùng. */
    suspend fun register(email: String, password: String): AuthResult

    /** Vai trò của phiên đang lưu, hoặc null nếu chưa đăng nhập / tài khoản đã bị khóa hoặc xóa. */
    suspend fun restoreSession(): UserRole?

    suspend fun currentUser(): UserEntity?

    /** Đổi mật khẩu của tài khoản đang đăng nhập (màn Tài khoản). Sai mật khẩu hiện tại thì Failure. */
    suspend fun changePassword(currentPassword: String, newPassword: String): AuthResult

    fun logout()
}
