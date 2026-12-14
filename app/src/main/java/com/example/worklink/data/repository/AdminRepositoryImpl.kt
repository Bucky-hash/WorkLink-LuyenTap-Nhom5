package com.example.worklink.data.repository

import com.example.worklink.data.db.dao.JobDao
import com.example.worklink.data.db.dao.UserDao
import com.example.worklink.data.db.entity.JobEntity
import com.example.worklink.data.db.entity.UserEntity
import com.example.worklink.data.model.JobStatus
import com.example.worklink.data.model.UserStatus
import com.example.worklink.data.notify.AppNotifier
import kotlinx.coroutines.flow.Flow

class AdminRepositoryImpl(
    private val jobDao: JobDao,
    private val userDao: UserDao,
    private val notifier: AppNotifier
) : AdminRepository {

    override fun observeJobs(): Flow<List<JobEntity>> = jobDao.observeAll()

    override fun observeUsers(): Flow<List<UserEntity>> = userDao.observeManageable()

    override fun observeRecentJobs(limit: Int): Flow<List<JobEntity>> = jobDao.observeRecent(limit)

    override suspend fun approveJob(jobId: Long) {
        jobDao.updateStatus(jobId, JobStatus.APPROVED, null)
        jobDao.findById(jobId)?.let { notifier.jobReviewed(it.employerId, it.title, approved = true, reason = null) }
    }

    override suspend fun rejectJob(jobId: Long, reason: String): Boolean {
        if (reason.isBlank()) return false
        jobDao.updateStatus(jobId, JobStatus.REJECTED, reason.trim())
        jobDao.findById(jobId)?.let { notifier.jobReviewed(it.employerId, it.title, approved = false, reason = reason.trim()) }
        return true
    }

    override suspend fun setUserStatus(userId: Long, status: UserStatus) =
        userDao.updateStatus(userId, status)
}
