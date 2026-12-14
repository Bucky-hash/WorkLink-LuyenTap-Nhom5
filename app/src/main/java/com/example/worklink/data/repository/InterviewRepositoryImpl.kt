package com.example.worklink.data.repository

import com.example.worklink.data.db.dao.ApplicationDao
import com.example.worklink.data.db.dao.InterviewDao
import com.example.worklink.data.db.dao.InterviewRow
import com.example.worklink.data.db.entity.InterviewEntity
import com.example.worklink.data.model.ApplicationStatus
import com.example.worklink.data.model.InterviewMode
import com.example.worklink.data.model.InterviewStatus
import com.example.worklink.data.notify.AppNotifier
import com.example.worklink.data.session.SessionManager
import com.example.worklink.reminder.InterviewReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

class InterviewRepositoryImpl(
    private val interviewDao: InterviewDao,
    private val applicationDao: ApplicationDao,
    private val notifier: AppNotifier,
    private val reminderScheduler: InterviewReminderScheduler,
    private val session: SessionManager
) : InterviewRepository {

    override suspend fun schedule(
        applicationId: Long,
        startAt: Long,
        mode: InterviewMode,
        note: String
    ): Long {
        val id = interviewDao.insert(
            InterviewEntity(applicationId = applicationId, startAt = startAt, mode = mode, note = note.trim())
        )
        applicationDao.updateStatus(applicationId, ApplicationStatus.INTERVIEW)
        reminderScheduler.schedule(id, startAt)
        interviewDao.findRow(id)?.let { notifier.interviewScheduled(it) }
        return id
    }

    override suspend fun cancel(interviewId: Long) {
        interviewDao.updateStatus(interviewId, InterviewStatus.CANCELLED)
        reminderScheduler.cancel(interviewId)
        interviewDao.findRow(interviewId)?.let { notifier.interviewCancelled(it) }
    }

    override suspend fun markDone(interviewId: Long) {
        interviewDao.updateStatus(interviewId, InterviewStatus.DONE)
        reminderScheduler.cancel(interviewId)
    }

    override fun observeMineAsCandidate(): Flow<List<InterviewEntity>> =
        session.current()?.let { interviewDao.observeForCandidate(it.userId) } ?: emptyFlow()

    override fun observeMineAsEmployer(): Flow<List<InterviewEntity>> =
        session.current()?.let { interviewDao.observeForEmployer(it.userId) } ?: emptyFlow()

    override fun observeEmployerSchedule(): Flow<List<InterviewRow>> =
        session.current()?.let { interviewDao.observeRowsForEmployer(it.userId) } ?: emptyFlow()

    override fun observeCandidateSchedule(): Flow<List<InterviewRow>> =
        session.current()?.let { interviewDao.observeRowsForCandidate(it.userId) } ?: emptyFlow()
}
