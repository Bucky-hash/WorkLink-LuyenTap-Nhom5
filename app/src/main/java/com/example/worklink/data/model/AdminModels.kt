package com.example.worklink.data.model

import com.example.worklink.data.db.entity.JobEntity
import com.example.worklink.data.db.entity.UserEntity

/** Tin tuyển dụng hiển thị ở màn Duyệt tin của Quản trị. Bất biến: đổi trạng thái thì tạo bản sao. */
data class AdminJob(
    val id: Long,
    val title: String,
    val company: String,
    val location: String,
    /** VND, 0/0 nghĩa là thỏa thuận. Định dạng chữ làm ở giao diện (cần strings). */
    val salaryMin: Long,
    val salaryMax: Long,
    /** Mili giây epoch. */
    val postedAt: Long,
    val jobType: String,
    val status: JobStatus,
    val rejectReason: String? = null
)

/** Người dùng hiển thị ở màn Quản lý người dùng của Quản trị. */
data class AdminUser(
    val id: Long,
    val name: String,
    val email: String,
    val role: UserRole,
    val status: UserStatus
)

fun JobEntity.toAdminJob() = AdminJob(
    id = id, title = title, company = company, location = location,
    salaryMin = salaryMin, salaryMax = salaryMax, postedAt = postedAt,
    jobType = jobType, status = status, rejectReason = rejectReason
)

fun UserEntity.toAdminUser() = AdminUser(id, name, email, role, status)
