package com.example.worklink.data.model

/** Dữ liệu màn Trang chủ Nhà tuyển dụng, tổng hợp từ Room. Giao diện chỉ đọc. */
data class EmployerHomeState(
    val companyName: String,
    val unreadNotifications: Int,
    val unreadMessages: Int,
    val summary: RecruitmentSummary,
    val recentApplicants: List<RecentApplicant>
)

/** Bốn số liệu ở đầu trang. */
data class RecruitmentSummary(
    val activePosts: Int,
    val newApplications: Int,
    val interviewsToday: Int,
    /** Tin đang hiển thị có hạn nộp trong 3 ngày tới. */
    val expiringPosts: Int
)

data class RecentApplicant(
    val id: Long,
    val name: String,
    val position: String,
    val experienceYears: Int,
    val status: ApplicationStatus,
    /** Đường dẫn ảnh đại diện trong CV. null thì hiện biểu tượng người mặc định. */
    val avatarPath: String? = null
)
