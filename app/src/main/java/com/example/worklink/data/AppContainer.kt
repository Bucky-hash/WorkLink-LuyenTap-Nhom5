package com.example.worklink.data

import android.content.Context
import android.util.Log
import com.example.worklink.data.db.SeedData
import com.example.worklink.data.db.WorklinkDatabase
import com.example.worklink.data.notify.AppNotifier
import com.example.worklink.data.repository.AdminRepository
import com.example.worklink.data.repository.AdminRepositoryImpl
import com.example.worklink.data.repository.ApplicationRepository
import com.example.worklink.data.repository.ApplicationRepositoryImpl
import com.example.worklink.data.repository.AuthRepository
import com.example.worklink.data.repository.AuthRepositoryImpl
import com.example.worklink.data.repository.CompanyRepository
import com.example.worklink.data.repository.CompanyRepositoryImpl
import com.example.worklink.data.repository.CvRepository
import com.example.worklink.data.repository.CvRepositoryImpl
import com.example.worklink.data.repository.EmployerRepository
import com.example.worklink.data.repository.EmployerRepositoryImpl
import com.example.worklink.data.repository.InterviewRepository
import com.example.worklink.data.repository.InterviewRepositoryImpl
import com.example.worklink.data.repository.JobRepository
import com.example.worklink.data.repository.JobRepositoryImpl
import com.example.worklink.data.repository.NotificationRepository
import com.example.worklink.data.repository.NotificationRepositoryImpl
import com.example.worklink.data.session.AppPreferences
import com.example.worklink.data.session.SessionManager
import com.example.worklink.reminder.InterviewReminderScheduler
import com.example.worklink.reminder.SystemNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Nơi tạo và giữ database + các repository (dùng chung toàn app, khởi tạo trong WorklinkApp). */
class AppContainer(context: Context) {

    /** Scope sống cùng tiến trình: chèn dữ liệu mẫu, đặt lại nhắc lịch. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: WorklinkDatabase = WorklinkDatabase.build(context)
    val sessionManager = SessionManager(context)
    val preferences = AppPreferences(context)

    val systemNotifications = SystemNotifications(context)
    val reminderScheduler = InterviewReminderScheduler(context)
    val notifier = AppNotifier(context, database.notificationDao(), database.userDao(), systemNotifications)

    /** Chèn dữ liệu mẫu lần đầu. Repository cần đọc người dùng thì đợi job này xong. */
    private val seedJob = appScope.launch {
        try {
            SeedData.insertIfEmpty(database)
        } catch (e: Exception) {
            Log.e(TAG, "Chèn dữ liệu mẫu thất bại", e)
        }
    }

    val authRepository: AuthRepository =
        AuthRepositoryImpl(database.userDao(), sessionManager, seedJob)
    val cvRepository: CvRepository = CvRepositoryImpl(database.cvDao(), sessionManager)
    val jobRepository: JobRepository =
        JobRepositoryImpl(database.jobDao(), database.userDao(), notifier, sessionManager)
    val adminRepository: AdminRepository =
        AdminRepositoryImpl(database.jobDao(), database.userDao(), notifier)
    val employerRepository: EmployerRepository = EmployerRepositoryImpl(
        database.userDao(), database.jobDao(), database.applicationDao(),
        database.interviewDao(), database.notificationDao(), database.companyDao(), sessionManager
    )
    val applicationRepository: ApplicationRepository = ApplicationRepositoryImpl(
        database.applicationDao(), database.jobDao(), database.cvDao(), database.interviewDao(),
        notifier, reminderScheduler, sessionManager
    )
    val interviewRepository: InterviewRepository = InterviewRepositoryImpl(
        database.interviewDao(), database.applicationDao(), notifier, reminderScheduler, sessionManager
    )
    val notificationRepository: NotificationRepository =
        NotificationRepositoryImpl(database.notificationDao(), sessionManager)
    val companyRepository: CompanyRepository =
        CompanyRepositoryImpl(database.companyDao(), database.userDao(), sessionManager)

    /** Gọi khi app khởi động: tạo kênh thông báo, đặt lại nhắc lịch (báo thức mất khi app bị buộc dừng / cài lại). */
    fun onAppStart() {
        systemNotifications.createChannels()
        appScope.launch {
            try {
                seedJob.join()
                reminderScheduler.rescheduleAll(database.interviewDao())
            } catch (e: Exception) {
                Log.e(TAG, "Đặt lại nhắc lịch thất bại", e)
            }
        }
    }

    private companion object {
        const val TAG = "AppContainer"
    }
}
