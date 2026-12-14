package com.example.worklink.data.db.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import com.example.worklink.data.db.entity.JobEntity
import com.example.worklink.data.db.entity.SavedJobEntity
import com.example.worklink.data.model.JobStatus
import kotlinx.coroutines.flow.Flow

/** Một dòng ở màn "Quản lý bài đăng": tin + số hồ sơ đã nhận + số hồ sơ mới. */
data class EmployerJobRow(
    @Embedded val job: JobEntity,
    val applicantCount: Int,
    val newCount: Int
)

@Dao
interface JobDao {

    @Insert
    suspend fun insert(job: JobEntity): Long

    @Query("SELECT * FROM jobs WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): JobEntity?

    @Query("SELECT * FROM jobs WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<JobEntity?>

    @Query("SELECT * FROM jobs ORDER BY postedAt DESC")
    fun observeAll(): Flow<List<JobEntity>>

    @Query("SELECT * FROM jobs ORDER BY postedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<JobEntity>>

    @Query(
        "SELECT j.*, " +
            "(SELECT COUNT(*) FROM applications a WHERE a.jobId = j.id) AS applicantCount, " +
            "(SELECT COUNT(*) FROM applications a WHERE a.jobId = j.id AND a.status = 'NEW') AS newCount " +
            "FROM jobs j WHERE j.employerId = :employerId ORDER BY j.postedAt DESC"
    )
    fun observeRowsByEmployer(employerId: Long): Flow<List<EmployerJobRow>>

    /** Tin đang hiển thị có hạn nộp nằm trong [from, to] (số "Tin sắp hết hạn" ở Trang chủ). */
    @Query(
        "SELECT COUNT(*) FROM jobs WHERE employerId = :employerId AND status = 'APPROVED' " +
            "AND deadlineAt > 0 AND deadlineAt >= :from AND deadlineAt <= :to"
    )
    fun observeExpiringCount(employerId: Long, from: Long, to: Long): Flow<Int>

    /** Xóa tin của chính nhà tuyển dụng; hồ sơ, lịch phỏng vấn, tin đã lưu xóa theo (cascade). */
    @Query("DELETE FROM jobs WHERE id = :id AND employerId = :employerId")
    suspend fun deleteOwned(id: Long, employerId: Long): Int

    @Query("SELECT * FROM jobs WHERE status = :status ORDER BY postedAt DESC")
    fun observeByStatus(status: JobStatus): Flow<List<JobEntity>>

    @Query("SELECT * FROM jobs WHERE employerId = :employerId ORDER BY postedAt DESC")
    fun observeByEmployer(employerId: Long): Flow<List<JobEntity>>

    @Query("SELECT COUNT(*) FROM jobs WHERE employerId = :employerId AND status = :status")
    fun observeCountByEmployer(employerId: Long, status: JobStatus): Flow<Int>

    @Query("UPDATE jobs SET status = :status, rejectReason = :reason WHERE id = :id")
    suspend fun updateStatus(id: Long, status: JobStatus, reason: String?)

    // ---- tin đã lưu (saved_jobs)

    @Insert(onConflict = androidx.room.OnConflictStrategy.IGNORE)
    suspend fun insertSaved(saved: SavedJobEntity)

    @Query("DELETE FROM saved_jobs WHERE userId = :userId AND jobId = :jobId")
    suspend fun deleteSaved(userId: Long, jobId: Long)

    @Query("SELECT COUNT(*) FROM saved_jobs WHERE userId = :userId AND jobId = :jobId")
    suspend fun countSaved(userId: Long, jobId: Long): Int

    @Query("SELECT jobId FROM saved_jobs WHERE userId = :userId")
    fun observeSavedIds(userId: Long): Flow<List<Long>>

    @Query(
        "SELECT j.* FROM jobs j INNER JOIN saved_jobs s ON s.jobId = j.id " +
            "WHERE s.userId = :userId ORDER BY j.postedAt DESC"
    )
    fun observeSavedJobs(userId: Long): Flow<List<JobEntity>>
}
