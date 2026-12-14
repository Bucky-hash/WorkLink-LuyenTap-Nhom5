package com.example.worklink.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.worklink.data.model.ApplicationStatus
import com.example.worklink.data.model.InterviewMode
import com.example.worklink.data.model.InterviewStatus
import com.example.worklink.data.model.NotificationType

/** Mỗi ứng viên chỉ ứng tuyển một tin một lần (index duy nhất jobId + candidateId). */
@Entity(
    tableName = "applications",
    foreignKeys = [
        ForeignKey(entity = JobEntity::class, parentColumns = ["id"], childColumns = ["jobId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = UserEntity::class, parentColumns = ["id"], childColumns = ["candidateId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = CvEntity::class, parentColumns = ["id"], childColumns = ["cvId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [
        Index(value = ["jobId", "candidateId"], unique = true),
        Index("candidateId"),
        Index("cvId")
    ]
)
data class ApplicationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val jobId: Long,
    val candidateId: Long,
    val cvId: Long,
    val status: ApplicationStatus = ApplicationStatus.NEW,
    val appliedAt: Long,
    /** Ghi chú nội bộ của nhà tuyển dụng (Figma "Ghi chú tuyển dụng"). Thêm ở version 2. */
    @ColumnInfo(defaultValue = "''") val note: String = ""
)

data class ApplicationWithJob(
    @Embedded val application: ApplicationEntity,
    @Relation(parentColumn = "jobId", entityColumn = "id") val job: JobEntity
)

@Entity(
    tableName = "interviews",
    foreignKeys = [ForeignKey(entity = ApplicationEntity::class, parentColumns = ["id"], childColumns = ["applicationId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("applicationId")]
)
data class InterviewEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val applicationId: Long,
    /** Mili giây epoch. */
    val startAt: Long,
    val mode: InterviewMode,
    val note: String,
    val status: InterviewStatus = InterviewStatus.SCHEDULED
)

@Entity(
    tableName = "notifications",
    foreignKeys = [ForeignKey(entity = UserEntity::class, parentColumns = ["id"], childColumns = ["userId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("userId")]
)
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val type: NotificationType,
    val title: String,
    val body: String,
    val createdAt: Long,
    val isRead: Boolean = false
)
