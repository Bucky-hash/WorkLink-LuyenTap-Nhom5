package com.example.worklink.data.repository

import androidx.annotation.StringRes
import com.example.worklink.data.db.entity.ApplicationEntity
import com.example.worklink.data.db.entity.ApplicationWithJob
import com.example.worklink.data.model.ApplicantDetail
import com.example.worklink.data.model.ApplicantItem
import com.example.worklink.data.model.ApplicationStatus
import kotlinx.coroutines.flow.Flow

sealed interface ApplyResult {
    data class Success(val applicationId: Long) : ApplyResult
    data class Failure(@StringRes val messageRes: Int) : ApplyResult
}

interface ApplicationRepository {
    /** Ứng viên đang đăng nhập ứng tuyển [jobId] bằng CV [cvId]. Ứng tuyển lần hai báo lỗi. */
    suspend fun apply(jobId: Long, cvId: Long): ApplyResult

    fun observeMine(): Flow<List<ApplicationWithJob>>

    /** Hồ sơ của tôi cho một tin (null = chưa ứng tuyển): nút Ứng tuyển ở Chi tiết việc làm. */
    fun observeMineForJob(jobId: Long): Flow<ApplicationEntity?>

    fun observeForJob(jobId: Long): Flow<List<ApplicationEntity>>

    /**
     * Hồ sơ gửi tới các tin của nhà tuyển dụng đang đăng nhập, kèm điểm khớp CV - tin.
     * [jobId] = 0: mọi tin.
     */
    fun observeForMyJobs(jobId: Long = 0): Flow<List<ApplicantItem>>

    /** Chi tiết một hồ sơ ứng tuyển (CV đầy đủ + tin + lịch hẹn). */
    fun observeDetail(applicationId: Long): Flow<ApplicantDetail?>

    /** Đổi trạng thái và báo cho ứng viên. Từ chối thì hủy luôn các lịch hẹn còn lại của hồ sơ. */
    suspend fun updateStatus(applicationId: Long, status: ApplicationStatus)

    suspend fun updateNote(applicationId: Long, note: String)
}
