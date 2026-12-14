package com.example.worklink.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.worklink.data.db.entity.UserEntity
import com.example.worklink.data.model.UserRole
import com.example.worklink.data.model.UserStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {

    /** Ném SQLiteConstraintException nếu email đã tồn tại (index duy nhất). */
    @Insert
    suspend fun insert(user: UserEntity): Long

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun findByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): UserEntity?

    @Query("SELECT COUNT(*) FROM users")
    suspend fun count(): Int

    /** Danh sách cho màn quản trị: không gồm tài khoản Admin. */
    @Query("SELECT * FROM users WHERE role != 'ADMIN' ORDER BY name COLLATE NOCASE")
    fun observeManageable(): Flow<List<UserEntity>>

    @Query("UPDATE users SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: UserStatus)

    @Query("UPDATE users SET passwordHash = :hash, salt = :salt WHERE id = :id")
    suspend fun updatePassword(id: Long, hash: String, salt: String)

    @Query("UPDATE users SET name = :name WHERE id = :id")
    suspend fun updateName(id: Long, name: String)

    @Query("SELECT id FROM users WHERE role = :role AND status = 'ACTIVE'")
    suspend fun findActiveIdsByRole(role: UserRole): List<Long>
}
