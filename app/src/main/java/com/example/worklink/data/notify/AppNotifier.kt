package com.example.worklink.data.notify

import android.content.Context
import com.example.worklink.R
import com.example.worklink.data.db.dao.InterviewRow
import com.example.worklink.data.db.dao.NotificationDao
import com.example.worklink.data.db.dao.UserDao
import com.example.worklink.data.db.entity.NotificationEntity
import com.example.worklink.data.model.ApplicationStatus
import com.example.worklink.data.model.InterviewMode
import com.example.worklink.data.model.NotificationType
import com.example.worklink.data.model.UserRole
import com.example.worklink.reminder.SystemNotifications
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Một chỗ duy nhất tạo thông báo cho các sự kiện liên kết 3 vai trò:
 * ghi vào bảng notifications (tab Thông báo của từng người) và, với lịch phỏng vấn, hiện thông báo hệ thống.
 * Chuỗi lấy từ strings_notifications.xml (không gõ cứng).
 */
class AppNotifier(
    context: Context,
    private val notificationDao: NotificationDao,
    private val userDao: UserDao,
    private val system: SystemNotifications
) {
    private val res = context.applicationContext

    private fun formatTime(millis: Long): String =
        SimpleDateFormat(res.getString(R.string.notif_datetime_pattern), Locale("vi", "VN")).format(Date(millis))

    private fun modeLabel(mode: InterviewMode) = res.getString(
        if (mode == InterviewMode.ONLINE) R.string.interview_mode_online else R.string.interview_mode_onsite
    )

    private suspend fun insert(userId: Long, type: NotificationType, title: String, body: String) {
        notificationDao.insert(
            NotificationEntity(
                userId = userId, type = type, title = title, body = body,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    /** Nhà tuyển dụng gửi tin -> mọi Admin đang hoạt động. */
    suspend fun jobSubmitted(employerName: String, jobTitle: String) {
        val title = res.getString(R.string.notif_job_submitted_title)
        val body = res.getString(R.string.notif_job_submitted_body, employerName, jobTitle)
        userDao.findActiveIdsByRole(UserRole.ADMIN).forEach { insert(it, NotificationType.JOB_STATUS, title, body) }
    }

    /** Admin duyệt / từ chối -> nhà tuyển dụng đăng tin. */
    suspend fun jobReviewed(employerId: Long, jobTitle: String, approved: Boolean, reason: String?) {
        if (approved) {
            insert(
                employerId, NotificationType.JOB_STATUS,
                res.getString(R.string.notif_job_approved_title),
                res.getString(R.string.notif_job_approved_body, jobTitle)
            )
        } else {
            insert(
                employerId, NotificationType.JOB_STATUS,
                res.getString(R.string.notif_job_rejected_title),
                res.getString(R.string.notif_job_rejected_body, jobTitle, reason.orEmpty())
            )
        }
    }

    /** Ứng viên ứng tuyển -> nhà tuyển dụng (hồ sơ mới) + ứng viên (xác nhận đã gửi). */
    suspend fun applicationSubmitted(
        employerId: Long, candidateId: Long, candidateName: String, jobTitle: String, company: String
    ) {
        insert(
            employerId, NotificationType.APPLICATION_UPDATE,
            res.getString(R.string.notif_application_new_title),
            res.getString(R.string.notif_application_new_body, candidateName, jobTitle)
        )
        insert(
            candidateId, NotificationType.APPLICATION_UPDATE,
            res.getString(R.string.notif_application_sent_title),
            res.getString(R.string.notif_application_sent_body, jobTitle, company)
        )
    }

    /** Nhà tuyển dụng duyệt CV / từ chối -> ứng viên. */
    suspend fun applicationStatusChanged(candidateId: Long, jobTitle: String, status: ApplicationStatus) {
        val label = res.getString(
            when (status) {
                ApplicationStatus.NEW -> R.string.employer_applicant_status_new
                ApplicationStatus.CV_APPROVED -> R.string.employer_applicant_status_cv_approved
                ApplicationStatus.INTERVIEW -> R.string.employer_applicant_status_interview
                ApplicationStatus.REJECTED -> R.string.employer_applicant_status_rejected
            }
        )
        insert(
            candidateId, NotificationType.APPLICATION_UPDATE,
            res.getString(R.string.notif_application_status_title),
            res.getString(R.string.notif_application_status_body, jobTitle, label)
        )
    }

    /** Đặt lịch phỏng vấn -> ứng viên + nhà tuyển dụng (bảng notifications + thông báo hệ thống cho ứng viên). */
    suspend fun interviewScheduled(row: InterviewRow) {
        val time = formatTime(row.startAt)
        val title = res.getString(R.string.notif_interview_new_title)
        val candidateBody = res.getString(
            R.string.notif_interview_new_candidate_body, row.company, row.jobTitle, time, modeLabel(row.mode)
        )
        insert(row.candidateId, NotificationType.INTERVIEW_REMINDER, title, candidateBody)
        insert(
            row.employerId, NotificationType.INTERVIEW_REMINDER, title,
            res.getString(R.string.notif_interview_new_employer_body, row.candidateName, row.jobTitle, time)
        )
        system.post(systemId(row.interviewId, 0), title, candidateBody, reminder = false)
    }

    suspend fun interviewCancelled(row: InterviewRow) {
        insert(
            row.candidateId, NotificationType.INTERVIEW_REMINDER,
            res.getString(R.string.notif_interview_cancel_title),
            res.getString(R.string.notif_interview_cancel_body, row.jobTitle, formatTime(row.startAt))
        )
    }

    /** Nhắc lịch trước giờ hẹn [minutesBefore] phút: cho cả ứng viên và nhà tuyển dụng (D2). */
    suspend fun interviewReminder(row: InterviewRow, minutesBefore: Int) {
        val time = formatTime(row.startAt)
        val title = res.getString(R.string.notif_reminder_title)
        val candidateBody = res.getString(
            R.string.notif_reminder_candidate_body, minutesBefore, row.jobTitle, row.company, time
        )
        val employerBody = res.getString(
            R.string.notif_reminder_employer_body, minutesBefore, row.candidateName, row.jobTitle, time
        )
        insert(row.candidateId, NotificationType.INTERVIEW_REMINDER, title, candidateBody)
        insert(row.employerId, NotificationType.INTERVIEW_REMINDER, title, employerBody)
        // Demo trên một máy: hiện cả hai thông báo (ứng viên và nhà tuyển dụng).
        system.post(systemId(row.interviewId, minutesBefore * 2), title, candidateBody, reminder = true)
        system.post(systemId(row.interviewId, minutesBefore * 2 + 1), title, employerBody, reminder = true)
    }

    private fun systemId(interviewId: Long, slot: Int): Int = (interviewId * 1000 + slot).toInt()
}
