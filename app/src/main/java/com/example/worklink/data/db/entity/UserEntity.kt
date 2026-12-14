package com.example.worklink.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.worklink.data.model.UserRole
import com.example.worklink.data.model.UserStatus

/** Email luôn lưu chữ thường (chuẩn hóa ở repository). Mật khẩu chỉ lưu băm PBKDF2 + salt. */
@Entity(tableName = "users", indices = [Index(value = ["email"], unique = true)])
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val email: String,
    val passwordHash: String,
    val salt: String,
    val role: UserRole,
    val status: UserStatus = UserStatus.ACTIVE,
    val name: String
)
