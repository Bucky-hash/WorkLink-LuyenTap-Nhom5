package com.example.worklink.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.example.worklink.data.db.entity.ApplicationEntity
import com.example.worklink.data.db.entity.ApplicationWithJob
import com.example.worklink.data.model.ApplicationStatus
import kotlinx.coroutines.flow.Flow

/** Một dòng "hồ sơ mới nhất" cho Trang chủ Nhà tuyển dụng. */
data class ApplicantRow(
    val applicationId: Long,
    val name: String,
    val position: String,
    val experienceYears: Int,
    val status: ApplicationStatus,
    val avatarPath: String?
)

/** Một hồ sơ ứng tuyển kèm tóm tắt CV và tin (màn Ứng viên / Ứng viên của một tin). */
data class ApplicantListRow(
    val applicationId: Long,
    val jobId: Long,
    val cvId: Long,
    val candidateId: Long,
    val status: ApplicationStatus,
    val appliedAt: Long,
    val name: String,
    val position: String,
    val experienceYears: Int,
    val avatarPath: String?,
    val address: String,
    val email: String,
    val jobTitle: String
)

@Dao
interface ApplicationDao {

    /** Ném SQLiteConstraintException nếu đã ứng tuyển tin này. */
    @Insert
    suspend fun insert(application: ApplicationEntity): Long

    @Query("SELECT * FROM applications WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): ApplicationEntity?

    @Query("SELECT * FROM applications WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<ApplicationEntity?>

    @Query("SELECT * FROM applications WHERE candidateId = :candidateId AND jobId = :jobId LIMIT 1")
    fun observeByCandidateAndJob(candidateId: Long, jobId: Long): Flow<ApplicationEntity?>

    @Query("UPDATE applications SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: ApplicationStatus)

    @Query("UPDATE applications SET note = :note WHERE id = :id")
    suspend fun updateNote(id: Long, note: String)

    @Query(
        "SELECT a.id AS applicationId, a.jobId AS jobId, a.cvId AS cvId, a.candidateId AS candidateId, " +
            "a.status AS status, a.appliedAt AS appliedAt, c.fullName AS name, c.targetPosition AS position, " +
            "c.experienceYears AS experienceYears, c.avatarPath AS avatarPath, c.address AS address, " +
            "c.email AS email, j.title AS jobTitle " +
            "FROM applications a INNER JOIN jobs j ON j.id = a.jobId INNER JOIN cvs c ON c.id = a.cvId " +
            "WHERE j.employerId = :employerId AND (:jobId = 0 OR a.jobId = :jobId) " +
            "ORDER BY a.appliedAt DESC"
    )
    fun observeRowsForEmployer(employerId: Long, jobId: Long): Flow<List<ApplicantListRow>>

    @Transaction
    @Query("SELECT * FROM applications WHERE candidateId = :candidateId ORDER BY appliedAt DESC")
    fun observeByCandidate(candidateId: Long): Flow<List<ApplicationWithJob>>

    @Query("SELECT * FROM applications WHERE jobId = :jobId ORDER BY appliedAt DESC")
    fun observeByJob(jobId: Long): Flow<List<ApplicationEntity>>

    @Query(
        "SELECT COUNT(*) FROM applications a INNER JOIN jobs j ON j.id = a.jobId " +
            "WHERE j.employerId = :employerId AND a.status = :status"
    )
    fun observeCountForEmployer(employerId: Long, status: ApplicationStatus): Flow<Int>

    @Query(
        "SELECT a.id AS applicationId, c.fullName AS name, c.targetPosition AS position, " +
            "c.experienceYears AS experienceYears, a.status AS status, c.avatarPath AS avatarPath " +
            "FROM applications a " +
            "INNER JOIN jobs j ON j.id = a.jobId " +
            "INNER JOIN cvs c ON c.id = a.cvId " +
            "WHERE j.employerId = :employerId ORDER BY a.appliedAt DESC LIMIT :limit"
    )
    fun observeRecentForEmployer(employerId: Long, limit: Int): Flow<List<ApplicantRow>>
}
