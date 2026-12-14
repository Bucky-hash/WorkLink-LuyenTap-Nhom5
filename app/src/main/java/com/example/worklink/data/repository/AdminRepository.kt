package com.example.worklink.data.repository

import com.example.worklink.data.db.entity.JobEntity
import com.example.worklink.data.db.entity.UserEntity
import com.example.worklink.data.model.UserStatus
import kotlinx.coroutines.flow.Flow

interface AdminRepository {
    fun observeJobs(): Flow<List<JobEntity>>

    /** Người dùng cần quản lý (Ứng viên, Nhà tuyển dụng), không gồm Admin. */
    fun observeUsers(): Flow<List<UserEntity>>

    /** Tin mới nhất (mục "Hoạt động gần đây" ở Tổng quan). */
    fun observeRecentJobs(limit: Int): Flow<List<JobEntity>>

    /** Duyệt tin và báo cho nhà tuyển dụng. */
    suspend fun approveJob(jobId: Long)

    /** Trả về false (không ghi gì) nếu [reason] trống. Có lý do thì từ chối và báo cho nhà tuyển dụng. */
    suspend fun rejectJob(jobId: Long, reason: String): Boolean

    suspend fun setUserStatus(userId: Long, status: UserStatus)
}
