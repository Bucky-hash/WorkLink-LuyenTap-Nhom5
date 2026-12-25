package com.example.worklink.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.worklink.data.model.AdminJob
import com.example.worklink.data.model.AdminUser
import com.example.worklink.data.model.JobStatus
import com.example.worklink.data.model.UserRole
import com.example.worklink.data.model.UserStatus
import com.example.worklink.data.model.toAdminJob
import com.example.worklink.data.model.toAdminUser
import com.example.worklink.data.repository.AdminRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData

private const val STOP_TIMEOUT_MS = 5_000L

/** Số liệu Dashboard, đếm từ Room (phát lại khi dữ liệu đổi). */
data class AdminStats(val totalUsers: Int, val totalJobs: Int, val recruiters: Int, val activeJobs: Int)

class AdminDashboardViewModel(repo: AdminRepository) : ViewModel() {
    val stats: LiveData<AdminStats> = combine(repo.observeUsers(), repo.observeJobs()) { users, jobs ->
        AdminStats(
            totalUsers = users.size,
            totalJobs = jobs.size,
            recruiters = users.count { it.role == UserRole.EMPLOYER },
            activeJobs = jobs.count { it.status == JobStatus.APPROVED }
        )
    }.asLiveData()
}

/** Duyệt tin. Bộ lọc và từ khóa nằm trong ViewModel nên xoay màn hình không mất. */
class AdminJobsViewModel(private val repo: AdminRepository) : ViewModel() {

    private val _status = MutableStateFlow<JobStatus?>(null)
    private val _query = MutableStateFlow("")

    // Thống kê số lượng tin theo trạng thái real-time
    val statusCounts: LiveData<Map<JobStatus?, Int>> =
        repo.observeJobs().map { all ->
            mapOf(
                null to all.size,
                JobStatus.PENDING to all.count {
                    it.status == JobStatus.PENDING
                },
                JobStatus.APPROVED to all.count {
                    it.status == JobStatus.APPROVED
                },
                JobStatus.REJECTED to all.count {
                    it.status == JobStatus.REJECTED
                }
            )
        }.asLiveData()


    val status: LiveData<JobStatus?> = _status.asLiveData()
    val jobs: LiveData<List<AdminJob>> = combine(
        repo.observeJobs().map { list -> list.map { it.toAdminJob() } }, _status, _query
    ) { all, status, query ->
        val keyword = query.trim()
        all.filter { job ->
            (status == null || job.status == status) &&
                (keyword.isEmpty() ||
                    job.title.contains(keyword, ignoreCase = true) ||
                    job.company.contains(keyword, ignoreCase = true) ||
                    job.location.contains(keyword, ignoreCase = true))
        }
    }.asLiveData()

    fun setStatus(status: JobStatus?) { _status.value = status }
    fun setQuery(query: String) { _query.value = query }

    fun approve(jobId: Long) { viewModelScope.launch { repo.approveJob(jobId) } }

    /** Lý do rỗng thì repository không ghi gì (giao diện đã chặn trước). */
    fun reject(jobId: Long, reason: String) { viewModelScope.launch { repo.rejectJob(jobId, reason) } }
}

class AdminUsersViewModel(private val repo: AdminRepository) : ViewModel() {

    private val _role = MutableStateFlow<UserRole?>(null)
    private val _query = MutableStateFlow("")

    val role: LiveData<UserRole?> = _role.asLiveData()
    val users: LiveData<List<AdminUser>> = combine(
        repo.observeUsers().map { list -> list.map { it.toAdminUser() } }, _role, _query
    ) { all, role, query ->
        val keyword = query.trim()
        all.filter { user ->
            (role == null || user.role == role) &&
                (keyword.isEmpty() ||
                    user.name.contains(keyword, ignoreCase = true) ||
                    user.email.contains(keyword, ignoreCase = true))
        }
    }.asLiveData()

    fun setRole(role: UserRole?) { _role.value = role }
    fun setQuery(query: String) { _query.value = query }

    fun toggleLock(user: AdminUser) {
        val next = if (user.status == UserStatus.LOCKED) UserStatus.ACTIVE else UserStatus.LOCKED
        viewModelScope.launch { repo.setUserStatus(user.id, next) }
    }
}
