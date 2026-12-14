package com.example.worklink.ui.employer.home

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.IdRes
import androidx.annotation.StringRes
import com.example.worklink.R
import com.example.worklink.data.model.ApplicationStatus

/** Nhãn + màu của trạng thái hồ sơ (màu theo Figma). Enum dữ liệu nằm ở data.model. */
@StringRes
fun ApplicationStatus.labelRes(): Int = when (this) {
    ApplicationStatus.NEW -> R.string.employer_applicant_status_new
    ApplicationStatus.CV_APPROVED -> R.string.employer_applicant_status_cv_approved
    ApplicationStatus.INTERVIEW -> R.string.employer_applicant_status_interview
    ApplicationStatus.REJECTED -> R.string.employer_applicant_status_rejected
}

@DrawableRes
fun ApplicationStatus.badgeBackground(): Int = when (this) {
    ApplicationStatus.NEW -> R.drawable.bg_status_badge_new
    ApplicationStatus.CV_APPROVED, ApplicationStatus.INTERVIEW -> R.drawable.bg_status_badge_positive
    ApplicationStatus.REJECTED -> R.drawable.bg_admin_status_rejected
}

@ColorRes
fun ApplicationStatus.badgeTextColor(): Int = when (this) {
    ApplicationStatus.NEW -> R.color.wl_status_new_text
    ApplicationStatus.CV_APPROVED, ApplicationStatus.INTERVIEW -> R.color.wl_primary_dark
    ApplicationStatus.REJECTED -> R.color.wl_error
}

/**
 * Tám lối tắt trong "Tiện ích tuyển dụng", đúng thứ tự Figma.
 * [targetTabId] là tab sẽ chuyển tới; null nghĩa là màn đó chưa làm (hiện thông báo tạm).
 */
enum class EmployerShortcut(
    @DrawableRes val icon: Int,
    @StringRes val label: Int,
    @IdRes val targetTabId: Int? = null
) {
    POST_JOB(R.drawable.ic_emp_sc_post_job, R.string.employer_shortcut_post_job),
    MANAGE_POSTS(R.drawable.ic_emp_sc_manage_posts, R.string.employer_shortcut_manage_posts, R.id.tab_employer_posts),
    MANAGE_CANDIDATES(R.drawable.ic_emp_sc_candidates, R.string.employer_shortcut_manage_candidates, R.id.tab_employer_candidates),
    INTERVIEWS(R.drawable.ic_emp_sc_calendar, R.string.employer_shortcut_interviews, R.id.tab_employer_calendar),
    COMPANY_PROFILE(R.drawable.ic_emp_sc_company, R.string.employer_shortcut_company_profile),
    MESSAGES(R.drawable.ic_emp_sc_messages, R.string.employer_shortcut_messages, R.id.tab_employer_inbox),
    STATISTICS(R.drawable.ic_emp_sc_stats, R.string.employer_shortcut_statistics),
    ACCOUNT_SETTINGS(R.drawable.ic_emp_sc_settings, R.string.employer_shortcut_account_settings)
}
