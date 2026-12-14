package com.example.worklink.data.repository

import com.example.worklink.data.db.dao.ApplicationDao
import com.example.worklink.data.db.dao.CompanyDao
import com.example.worklink.data.db.dao.InterviewDao
import com.example.worklink.data.db.dao.JobDao
import com.example.worklink.data.db.dao.NotificationDao
import com.example.worklink.data.db.dao.UserDao
import com.example.worklink.data.model.ApplicationStatus
import com.example.worklink.data.model.EmployerHomeState
import com.example.worklink.data.model.EmployerInboxState
import com.example.worklink.data.model.JobStatus
import com.example.worklink.data.model.RecentApplicant
import com.example.worklink.data.model.RecruitmentSummary
import com.example.worklink.data.sample.EmployerInboxSampleData
import com.example.worklink.data.session.SessionManager
import java.util.Calendar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class EmployerRepositoryImpl(
    private val userDao: UserDao,
    private val jobDao: JobDao,
    private val applicationDao: ApplicationDao,
    private val interviewDao: InterviewDao,
    private val notificationDao: NotificationDao,
    private val companyDao: CompanyDao,
    private val session: SessionManager
) : EmployerRepository {

    override fun observeHome(): Flow<EmployerHomeState> {
        val employerId = session.current()?.userId ?: return emptyFlow()
        val (dayStart, dayEnd) = todayRange()
        val now = System.currentTimeMillis()

        // Tên hiển thị: tên trong Hồ sơ công ty, chưa có thì tên tài khoản.
        val companyName = companyDao.observeByUser(employerId).map { company ->
            company?.name?.takeIf { it.isNotBlank() } ?: userDao.findById(employerId)?.name.orEmpty()
        }
        val summary = combine(
            jobDao.observeCountByEmployer(employerId, JobStatus.APPROVED),
            applicationDao.observeCountForEmployer(employerId, ApplicationStatus.NEW),
            interviewDao.observeCountBetween(employerId, dayStart, dayEnd),
            jobDao.observeExpiringCount(employerId, now, now + EXPIRING_WINDOW_MS)
        ) { activePosts, newApplications, interviewsToday, expiring ->
            RecruitmentSummary(
                activePosts = activePosts,
                newApplications = newApplications,
                interviewsToday = interviewsToday,
                expiringPosts = expiring
            )
        }
        return combine(
            companyName,
            summary,
            notificationDao.observeUnreadCount(employerId),
            applicationDao.observeRecentForEmployer(employerId, RECENT_LIMIT)
        ) { name, counts, unread, recent ->
            EmployerHomeState(
                companyName = name,
                unreadNotifications = unread,
                unreadMessages = EmployerInboxSampleData.state.unreadTotal,
                summary = counts,
                recentApplicants = recent.map {
                    RecentApplicant(
                        id = it.applicationId,
                        name = it.name,
                        position = it.position,
                        experienceYears = it.experienceYears,
                        status = it.status,
                        avatarPath = it.avatarPath
                    )
                }
            )
        }
    }

    override fun observeInbox(): Flow<EmployerInboxState> = flowOf(EmployerInboxSampleData.state)

    private fun todayRange(): Pair<Long, Long> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        return start to cal.timeInMillis
    }

    private companion object {
        const val RECENT_LIMIT = 3
        /** "Tin sắp hết hạn": hạn nộp trong 3 ngày tới. */
        const val EXPIRING_WINDOW_MS = 3L * 24 * 60 * 60 * 1000
    }
}
