package com.example.worklink.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.worklink.data.db.entity.InterviewEntity
import com.example.worklink.data.model.InterviewMode
import com.example.worklink.data.model.InterviewStatus
import kotlinx.coroutines.flow.Flow

/** Lịch phỏng vấn kèm tên ứng viên, tin, công ty: dùng cho màn Lịch và nội dung thông báo nhắc. */
data class InterviewRow(
    val interviewId: Long,
    val applicationId: Long,
    val startAt: Long,
    val mode: InterviewMode,
    val note: String,
    val status: InterviewStatus,
    val candidateName: String,
    val candidateId: Long,
    val jobTitle: String,
    val company: String,
    val employerId: Long
)

private const val ROW_SELECT =
    "SELECT i.id AS interviewId, i.applicationId AS applicationId, i.startAt AS startAt, i.mode AS mode, " +
        "i.note AS note, i.status AS status, c.fullName AS candidateName, a.candidateId AS candidateId, " +
        "j.title AS jobTitle, j.company AS company, j.employerId AS employerId " +
        "FROM interviews i INNER JOIN applications a ON a.id = i.applicationId " +
        "INNER JOIN jobs j ON j.id = a.jobId INNER JOIN cvs c ON c.id = a.cvId "

@Dao
interface InterviewDao {

    @Insert
    suspend fun insert(interview: InterviewEntity): Long

    @Query("UPDATE interviews SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: InterviewStatus)

    @Query(ROW_SELECT + "WHERE i.id = :interviewId LIMIT 1")
    suspend fun findRow(interviewId: Long): InterviewRow?

    @Query(ROW_SELECT + "WHERE j.employerId = :employerId AND i.status != 'CANCELLED' ORDER BY i.startAt")
    fun observeRowsForEmployer(employerId: Long): Flow<List<InterviewRow>>

    @Query(ROW_SELECT + "WHERE a.candidateId = :candidateId AND i.status != 'CANCELLED' ORDER BY i.startAt")
    fun observeRowsForCandidate(candidateId: Long): Flow<List<InterviewRow>>

    /** Lịch còn hẹn và chưa diễn ra: đặt lại nhắc lịch sau khi khởi động máy / mở app. */
    @Query("SELECT * FROM interviews WHERE status = 'SCHEDULED' AND startAt > :now")
    suspend fun findUpcomingScheduled(now: Long): List<InterviewEntity>

    /** Các lịch còn hẹn của một hồ sơ (để hủy nhắc khi hồ sơ bị từ chối). */
    @Query("SELECT * FROM interviews WHERE applicationId = :applicationId AND status = 'SCHEDULED'")
    suspend fun findScheduledForApplication(applicationId: Long): List<InterviewEntity>

    @Query("SELECT * FROM interviews WHERE applicationId = :applicationId ORDER BY startAt")
    fun observeByApplication(applicationId: Long): Flow<List<InterviewEntity>>

    @Query(
        "SELECT i.* FROM interviews i INNER JOIN applications a ON a.id = i.applicationId " +
            "WHERE a.candidateId = :candidateId AND i.status = 'SCHEDULED' ORDER BY i.startAt"
    )
    fun observeForCandidate(candidateId: Long): Flow<List<InterviewEntity>>

    @Query(
        "SELECT i.* FROM interviews i INNER JOIN applications a ON a.id = i.applicationId " +
            "INNER JOIN jobs j ON j.id = a.jobId " +
            "WHERE j.employerId = :employerId AND i.status = 'SCHEDULED' ORDER BY i.startAt"
    )
    fun observeForEmployer(employerId: Long): Flow<List<InterviewEntity>>

    /** Đếm lịch đang hẹn trong khoảng [from, to) của một nhà tuyển dụng (số "phỏng vấn hôm nay"). */
    @Query(
        "SELECT COUNT(*) FROM interviews i INNER JOIN applications a ON a.id = i.applicationId " +
            "INNER JOIN jobs j ON j.id = a.jobId " +
            "WHERE j.employerId = :employerId AND i.status = 'SCHEDULED' " +
            "AND i.startAt >= :from AND i.startAt < :to"
    )
    fun observeCountBetween(employerId: Long, from: Long, to: Long): Flow<Int>
}
