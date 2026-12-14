package com.example.worklink.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.worklink.data.model.JobStatus

@Entity(
    tableName = "jobs",
    foreignKeys = [ForeignKey(entity = UserEntity::class, parentColumns = ["id"], childColumns = ["employerId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("employerId"), Index("status"), Index("category")]
)
data class JobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val employerId: Long,
    val title: String,
    val company: String,
    val location: String,
    /** Đơn vị VND. 0 nghĩa là thỏa thuận. */
    val salaryMin: Long,
    val salaryMax: Long,
    val jobType: String,
    val category: String,
    val isRemote: Boolean,
    /** Danh sách kỹ năng yêu cầu (TypeConverter lưu thành một chuỗi). */
    val skills: List<String>,
    val description: String,
    val requirements: String,
    /** Mili giây epoch. */
    val postedAt: Long,
    val status: JobStatus,
    val rejectReason: String? = null,
    // ---- Thêm ở version 2 (form "Đăng tin tuyển dụng" của Figma). Có DEFAULT để migration 1 -> 2 thêm cột được.
    /** Số lượng cần tuyển. */
    @ColumnInfo(defaultValue = "1") val quantity: Int = 1,
    /** Hạn nộp hồ sơ, mili giây epoch. 0 = không đặt hạn. */
    @ColumnInfo(defaultValue = "0") val deadlineAt: Long = 0,
    @ColumnInfo(defaultValue = "''") val workAddress: String = "",
    @ColumnInfo(defaultValue = "''") val experienceRequirement: String = "",
    @ColumnInfo(defaultValue = "''") val educationRequirement: String = "",
    @ColumnInfo(defaultValue = "''") val benefits: String = "",
    @ColumnInfo(defaultValue = "''") val contactName: String = "",
    @ColumnInfo(defaultValue = "''") val contactEmail: String = "",
    @ColumnInfo(defaultValue = "''") val contactPhone: String = ""
)

/** Khóa chính kép (userId, jobId). */
@Entity(
    tableName = "saved_jobs",
    primaryKeys = ["userId", "jobId"],
    foreignKeys = [
        ForeignKey(entity = UserEntity::class, parentColumns = ["id"], childColumns = ["userId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = JobEntity::class, parentColumns = ["id"], childColumns = ["jobId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("jobId")]
)
data class SavedJobEntity(
    val userId: Long,
    val jobId: Long
)
