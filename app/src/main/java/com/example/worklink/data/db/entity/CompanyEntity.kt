package com.example.worklink.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/**
 * Hồ sơ công ty của một tài khoản Nhà tuyển dụng (Figma "Nhà tuyển dụng - Hồ sơ công ty").
 * Khóa chính chính là userId: mỗi nhà tuyển dụng một hồ sơ. Thêm ở version 2.
 */
@Entity(
    tableName = "companies",
    foreignKeys = [ForeignKey(entity = UserEntity::class, parentColumns = ["id"], childColumns = ["userId"], onDelete = ForeignKey.CASCADE)]
)
data class CompanyEntity(
    @PrimaryKey val userId: Long,
    val name: String,
    val industry: String,
    val size: String,
    val description: String,
    val address: String,
    val contactName: String,
    val email: String,
    val phone: String,
    val website: String
)
