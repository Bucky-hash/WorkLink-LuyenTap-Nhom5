package com.example.worklink.data.repository

import com.example.worklink.data.db.dao.EmployerJobRow
import com.example.worklink.data.db.dao.JobDao
import com.example.worklink.data.db.dao.UserDao
import com.example.worklink.data.db.entity.JobEntity
import com.example.worklink.data.db.entity.SavedJobEntity
import com.example.worklink.data.model.JobStatus
import com.example.worklink.data.notify.AppNotifier
import com.example.worklink.data.session.SessionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

class JobRepositoryImpl(
    private val jobDao: JobDao,
    private val userDao: UserDao,
    private val notifier: AppNotifier,
    private val session: SessionManager
) : JobRepository {

    override fun observeApprovedJobs(): Flow<List<JobEntity>> = jobDao.observeByStatus(JobStatus.APPROVED)

    override fun observeSavedJobIds(): Flow<List<Long>> =
        session.current()?.let { jobDao.observeSavedIds(it.userId) } ?: emptyFlow()

    override fun observeSavedJobs(): Flow<List<JobEntity>> =
        session.current()?.let { jobDao.observeSavedJobs(it.userId) } ?: emptyFlow()

    override suspend fun toggleSaved(jobId: Long): Boolean {
        val userId = session.current()?.userId ?: return false
        return if (jobDao.countSaved(userId, jobId) > 0) {
            jobDao.deleteSaved(userId, jobId)
            false
        } else {
            jobDao.insertSaved(SavedJobEntity(userId, jobId))
            true
        }
    }

    override suspend fun findJob(jobId: Long): JobEntity? = jobDao.findById(jobId)

    override fun observeJob(jobId: Long): Flow<JobEntity?> = jobDao.observeById(jobId)

    override suspend fun postJob(job: JobEntity): Long {
        val employerId = session.current()?.userId ?: return -1L
        val id = jobDao.insert(
            job.copy(
                id = 0, employerId = employerId, status = JobStatus.PENDING, rejectReason = null,
                postedAt = System.currentTimeMillis()
            )
        )
        val employerName = userDao.findById(employerId)?.name ?: job.company
        notifier.jobSubmitted(employerName, job.title)
        return id
    }

    override fun observeMyJobs(): Flow<List<JobEntity>> =
        session.current()?.let { jobDao.observeByEmployer(it.userId) } ?: emptyFlow()

    override fun observeMyJobRows(): Flow<List<EmployerJobRow>> =
        session.current()?.let { jobDao.observeRowsByEmployer(it.userId) } ?: emptyFlow()

    override suspend fun deleteMyJob(jobId: Long) {
        val employerId = session.current()?.userId ?: return
        jobDao.deleteOwned(jobId, employerId)
    }
}
