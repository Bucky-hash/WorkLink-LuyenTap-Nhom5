package com.example.worklink.data.repository

import android.database.sqlite.SQLiteConstraintException
import com.example.worklink.R
import com.example.worklink.data.db.dao.ApplicationDao
import com.example.worklink.data.db.dao.CvDao
import com.example.worklink.data.db.dao.InterviewDao
import com.example.worklink.data.db.dao.JobDao
import com.example.worklink.data.db.entity.ApplicationEntity
import com.example.worklink.data.db.entity.ApplicationWithJob
import com.example.worklink.data.match.JobMatcher
import com.example.worklink.data.match.CandidateProfile
import com.example.worklink.data.match.toJobProfile
import com.example.worklink.data.model.ApplicantDetail
import com.example.worklink.data.model.ApplicantItem
import com.example.worklink.data.model.ApplicationStatus
import com.example.worklink.data.model.InterviewStatus
import com.example.worklink.data.notify.AppNotifier
import com.example.worklink.data.session.SessionManager
import com.example.worklink.reminder.InterviewReminderScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class ApplicationRepositoryImpl(
    private val applicationDao: ApplicationDao,
    private val jobDao: JobDao,
    private val cvDao: CvDao,
    private val interviewDao: InterviewDao,
    private val notifier: AppNotifier,
    private val reminderScheduler: InterviewReminderScheduler,
    private val session: SessionManager
) : ApplicationRepository {

    override suspend fun apply(jobId: Long, cvId: Long): ApplyResult {
        val candidateId = session.current()?.userId
            ?: return ApplyResult.Failure(R.string.apply_error_no_session)
        val job = jobDao.findById(jobId) ?: return ApplyResult.Failure(R.string.apply_error_job_missing)
        val id = try {
            applicationDao.insert(
                ApplicationEntity(
                    jobId = jobId,
                    candidateId = candidateId,
                    cvId = cvId,
                    appliedAt = System.currentTimeMillis()
                )
            )
        } catch (e: SQLiteConstraintException) {
            return ApplyResult.Failure(R.string.apply_error_already_applied)
        }
        val candidateName = cvDao.findDetails(cvId)?.cv?.fullName.orEmpty()
        notifier.applicationSubmitted(job.employerId, candidateId, candidateName, job.title, job.company)
        return ApplyResult.Success(id)
    }

    override fun observeMine(): Flow<List<ApplicationWithJob>> =
        session.current()?.let { applicationDao.observeByCandidate(it.userId) } ?: emptyFlow()

    override fun observeMineForJob(jobId: Long): Flow<ApplicationEntity?> =
        session.current()?.let { applicationDao.observeByCandidateAndJob(it.userId, jobId) } ?: flowOf(null)

    override fun observeForJob(jobId: Long): Flow<List<ApplicationEntity>> =
        applicationDao.observeByJob(jobId)

    override fun observeForMyJobs(jobId: Long): Flow<List<ApplicantItem>> {
        val employerId = session.current()?.userId ?: return emptyFlow()
        return applicationDao.observeRowsForEmployer(employerId, jobId).map { rows ->
            // Điểm khớp CV - tin (dùng chung hàm chấm điểm D3).
            val skillsByCv = cvDao.findSkills(rows.map { it.cvId }.distinct())
                .groupBy({ it.cvId }, { it.skill })
            val jobs = rows.map { it.jobId }.distinct().associateWith { jobDao.findById(it) }
            rows.map { row ->
                val job = jobs[row.jobId]
                val profile = CandidateProfile(
                    skills = skillsByCv[row.cvId].orEmpty(),
                    targetPosition = row.position,
                    location = row.address,
                    experienceYears = row.experienceYears
                )
                val score = job?.let { JobMatcher.score(profile, it.toJobProfile()).total } ?: 0
                ApplicantItem(
                    applicationId = row.applicationId, jobId = row.jobId, cvId = row.cvId,
                    candidateId = row.candidateId, name = row.name, position = row.position,
                    experienceYears = row.experienceYears, avatarPath = row.avatarPath,
                    address = row.address, email = row.email, jobTitle = row.jobTitle,
                    status = row.status, appliedAt = row.appliedAt, matchScore = score
                )
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeDetail(applicationId: Long): Flow<ApplicantDetail?> =
        applicationDao.observeById(applicationId).flatMapLatest { application ->
            if (application == null) {
                flowOf(null)
            } else {
                combine(
                    cvDao.observeDetails(application.cvId),
                    jobDao.observeById(application.jobId),
                    interviewDao.observeByApplication(application.id)
                ) { cv, job, interviews ->
                    cv?.let { ApplicantDetail(application, it, job, interviews) }
                }
            }
        }

    override suspend fun updateStatus(applicationId: Long, status: ApplicationStatus) {
        val application = applicationDao.findById(applicationId) ?: return
        if (application.status == status) return
        applicationDao.updateStatus(applicationId, status)
        if (status == ApplicationStatus.REJECTED) {
            interviewDao.findScheduledForApplication(applicationId).forEach {
                interviewDao.updateStatus(it.id, InterviewStatus.CANCELLED)
                reminderScheduler.cancel(it.id)
            }
        }
        val job = jobDao.findById(application.jobId) ?: return
        notifier.applicationStatusChanged(application.candidateId, job.title, status)
    }

    override suspend fun updateNote(applicationId: Long, note: String) =
        applicationDao.updateNote(applicationId, note.trim())
}
