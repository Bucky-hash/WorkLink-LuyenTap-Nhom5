package com.example.worklink.data.match

import com.example.worklink.data.db.entity.CvEntity
import com.example.worklink.data.db.entity.CvWithDetails
import com.example.worklink.data.db.entity.JobEntity
import com.example.worklink.data.model.CandidateSearchFilter

/** Đổi dữ liệu Room sang đầu vào của [JobMatcher] (tách riêng để JobMatcher không phụ thuộc Room). */
fun CvEntity.toCandidateProfile(skills: List<String>) = CandidateProfile(
    skills = skills,
    targetPosition = targetPosition,
    location = address,
    experienceYears = experienceYears
)

fun CvWithDetails.toCandidateProfile() = cv.toCandidateProfile(skills.map { it.skill })

fun JobEntity.toJobProfile() = JobProfile(
    title = title,
    skills = skills,
    location = location,
    isRemote = isRemote,
    salaryMin = salaryMin,
    salaryMax = salaryMax
)

/** D4: bộ lọc tìm ứng viên dùng như một "tin tuyển dụng" để chấm điểm theo chiều ngược. */
fun CandidateSearchFilter.toRequirement() = JobProfile(
    title = position.ifBlank { keyword },
    skills = skills.ifEmpty { listOfNotNull(keyword.takeIf { it.isNotBlank() }) },
    location = location
)
