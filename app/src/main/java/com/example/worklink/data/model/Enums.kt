package com.example.worklink.data.model

/** Vai trò tài khoản trong CSDL. Điều hướng giao diện dùng core.nav.Role, đổi qua ui.common.toRole(). */
enum class UserRole { CANDIDATE, EMPLOYER, ADMIN }

enum class UserStatus { ACTIVE, LOCKED }

enum class JobStatus { PENDING, APPROVED, REJECTED }

/** Trạng thái hồ sơ ứng tuyển. Ba giá trị đầu khớp nhãn trên giao diện Nhà tuyển dụng. */
enum class ApplicationStatus { NEW, CV_APPROVED, INTERVIEW, REJECTED }

enum class InterviewMode { ONLINE, ONSITE }

enum class InterviewStatus { SCHEDULED, DONE, CANCELLED }

enum class NotificationType { INTERVIEW_REMINDER, APPLICATION_UPDATE, JOB_STATUS, SYSTEM }
