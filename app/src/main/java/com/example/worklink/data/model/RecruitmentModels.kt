package com.example.worklink.data.model

import com.example.worklink.data.db.entity.ApplicationEntity
import com.example.worklink.data.db.entity.CvEntity
import com.example.worklink.data.db.entity.CvWithDetails
import com.example.worklink.data.db.entity.InterviewEntity
import com.example.worklink.data.db.entity.JobEntity

/** Một hồ sơ ứng tuyển trong danh sách của nhà tuyển dụng, kèm điểm khớp với tin (0..100). */
data class ApplicantItem(
    val applicationId: Long,
    val jobId: Long,
    val cvId: Long,
    val candidateId: Long,
    val name: String,
    val position: String,
    val experienceYears: Int,
    val avatarPath: String?,
    val address: String,
    val email: String,
    val jobTitle: String,
    val status: ApplicationStatus,
    val appliedAt: Long,
    val matchScore: Int
)

/** Màn Chi tiết ứng viên: hồ sơ ứng tuyển (null nếu mở từ "Tìm ứng viên"), CV đầy đủ, tin, các lịch hẹn. */
data class ApplicantDetail(
    val application: ApplicationEntity?,
    val cv: CvWithDetails,
    val job: JobEntity?,
    val interviews: List<InterviewEntity>
)

/** Điều kiện tìm ứng viên (D4). Chuỗi rỗng / danh sách rỗng = không lọc theo điều kiện đó. */
data class CandidateSearchFilter(
    val keyword: String = "",
    val skills: List<String> = emptyList(),
    val position: String = "",
    val location: String = "",
    val minYears: Int = 0
) {
    val hasCriteria: Boolean
        get() = skills.isNotEmpty() || position.isNotBlank() || location.isNotBlank()
}

/** Một CV trong kết quả tìm ứng viên, đã chấm điểm khớp. */
data class CandidateMatch(
    val cv: CvEntity,
    val skills: List<String>,
    val score: Int
)

/** Hồ sơ công ty hiển thị (lấy từ bảng companies, chưa có thì dựng từ tên tài khoản). */
data class CompanyProfile(
    val userId: Long,
    val name: String,
    val industry: String = "",
    val size: String = "",
    val description: String = "",
    val address: String = "",
    val contactName: String = "",
    val email: String = "",
    val phone: String = "",
    val website: String = ""
)
