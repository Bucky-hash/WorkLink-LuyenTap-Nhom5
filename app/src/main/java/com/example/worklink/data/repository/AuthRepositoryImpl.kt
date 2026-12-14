package com.example.worklink.data.repository

import android.database.sqlite.SQLiteConstraintException
import com.example.worklink.R
import com.example.worklink.data.db.dao.UserDao
import com.example.worklink.data.db.entity.UserEntity
import com.example.worklink.data.model.UserRole
import com.example.worklink.data.model.UserStatus
import com.example.worklink.data.session.SessionManager
import com.example.worklink.data.util.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext

class AuthRepositoryImpl(
    private val userDao: UserDao,
    private val session: SessionManager,
    /** Việc chèn dữ liệu mẫu lúc khởi động; đợi xong rồi mới đọc người dùng. */
    private val seedJob: Job
) : AuthRepository {

    override suspend fun login(email: String, password: String, remember: Boolean): AuthResult {
        seedJob.join()
        val user = userDao.findByEmail(normalize(email))
        val valid = user != null && withContext(Dispatchers.Default) {
            PasswordHasher.verify(password, user.salt, user.passwordHash)
        }
        // Sai email và sai mật khẩu dùng chung một thông báo để không lộ email nào đã đăng ký.
        if (user == null || !valid) return AuthResult.Failure(R.string.auth_error_invalid_credentials)
        if (user.status == UserStatus.LOCKED) return AuthResult.Failure(R.string.auth_error_account_locked)

        session.start(user.id, user.role, remember)
        return AuthResult.Success(user.role)
    }

    override suspend fun register(email: String, password: String): AuthResult {
        seedJob.join()
        val normalized = normalize(email)
        if (userDao.findByEmail(normalized) != null) {
            return AuthResult.Failure(R.string.auth_error_email_taken)
        }
        val salt = PasswordHasher.newSalt()
        val hash = withContext(Dispatchers.Default) { PasswordHasher.hash(password, salt) }
        val user = UserEntity(
            email = normalized,
            passwordHash = hash,
            salt = salt,
            role = UserRole.CANDIDATE,
            name = normalized.substringBefore('@')
        )
        val id = try {
            userDao.insert(user)
        } catch (e: SQLiteConstraintException) {
            // Hai lần đăng ký cùng lúc: index duy nhất chặn lần sau.
            return AuthResult.Failure(R.string.auth_error_email_taken)
        }
        session.start(id, UserRole.CANDIDATE, remember = false)
        return AuthResult.Success(UserRole.CANDIDATE)
    }

    override suspend fun restoreSession(): UserRole? {
        seedJob.join()
        val saved = session.current() ?: return null
        val user = userDao.findById(saved.userId)
        if (user == null || user.status == UserStatus.LOCKED) {
            session.clear()
            return null
        }
        return user.role
    }

    override suspend fun currentUser(): UserEntity? =
        session.current()?.let { userDao.findById(it.userId) }

    override suspend fun changePassword(currentPassword: String, newPassword: String): AuthResult {
        val user = currentUser() ?: return AuthResult.Failure(R.string.cv_error_no_session)
        val valid = withContext(Dispatchers.Default) {
            PasswordHasher.verify(currentPassword, user.salt, user.passwordHash)
        }
        if (!valid) return AuthResult.Failure(R.string.account_error_wrong_password)
        val salt = PasswordHasher.newSalt()
        val hash = withContext(Dispatchers.Default) { PasswordHasher.hash(newPassword, salt) }
        userDao.updatePassword(user.id, hash, salt)
        return AuthResult.Success(user.role)
    }

    override fun logout() = session.clear()

    private fun normalize(email: String) = email.trim().lowercase()
}
