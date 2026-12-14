package com.example.worklink.ui.admin

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.worklink.R
import com.example.worklink.data.model.JobStatus
import com.example.worklink.data.model.UserRole
import com.example.worklink.data.model.UserStatus

/** Ánh xạ enum của lớp dữ liệu sang chuỗi / màu hiển thị cho các màn Quản trị. */

@StringRes
fun JobStatus.labelRes(): Int = when (this) {
    JobStatus.PENDING -> R.string.admin_job_status_pending
    JobStatus.APPROVED -> R.string.admin_job_status_approved
    JobStatus.REJECTED -> R.string.admin_job_status_rejected
}

/** Ba trạng thái ba màu: Chờ duyệt (vàng nâu), Đã duyệt (xanh), Đã từ chối (đỏ). */
@DrawableRes
fun JobStatus.badgeBackground(): Int = when (this) {
    JobStatus.PENDING -> R.drawable.bg_admin_status_pending
    JobStatus.APPROVED -> R.drawable.bg_admin_status_approved
    JobStatus.REJECTED -> R.drawable.bg_admin_status_rejected
}

@ColorRes
fun JobStatus.badgeTextColor(): Int = when (this) {
    JobStatus.PENDING -> R.color.wl_status_new_text
    JobStatus.APPROVED -> R.color.wl_primary_dark
    JobStatus.REJECTED -> R.color.wl_error
}

@StringRes
fun UserRole.labelRes(): Int = when (this) {
    UserRole.CANDIDATE -> R.string.admin_users_role_candidate
    UserRole.EMPLOYER -> R.string.admin_users_role_recruiter
    UserRole.ADMIN -> R.string.admin_users_role_admin
}

@StringRes
fun UserStatus.labelRes(): Int = when (this) {
    UserStatus.ACTIVE -> R.string.admin_user_status_active
    UserStatus.LOCKED -> R.string.admin_user_status_locked
}

@DrawableRes
fun UserStatus.badgeBackground(): Int = when (this) {
    UserStatus.ACTIVE -> R.drawable.bg_admin_status_approved
    UserStatus.LOCKED -> R.drawable.bg_admin_status_rejected
}

@ColorRes
fun UserStatus.badgeTextColor(): Int = when (this) {
    UserStatus.ACTIVE -> R.color.wl_primary_dark
    UserStatus.LOCKED -> R.color.wl_error
}
