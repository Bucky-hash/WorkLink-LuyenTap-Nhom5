package com.example.worklink.data.db

import androidx.room.withTransaction
import com.example.worklink.data.db.entity.ApplicationEntity
import com.example.worklink.data.db.entity.CompanyEntity
import com.example.worklink.data.db.entity.CvEducationEntity
import com.example.worklink.data.db.entity.CvEntity
import com.example.worklink.data.db.entity.CvExperienceEntity
import com.example.worklink.data.db.entity.CvSkillEntity
import com.example.worklink.data.db.entity.JobEntity
import com.example.worklink.data.db.entity.NotificationEntity
import com.example.worklink.data.db.entity.UserEntity
import com.example.worklink.data.model.ApplicationStatus
import com.example.worklink.data.model.JobStatus
import com.example.worklink.data.model.NotificationType
import com.example.worklink.data.model.UserRole
import com.example.worklink.data.model.UserStatus
import com.example.worklink.data.util.PasswordHasher

/**
 * Dữ liệu mẫu chèn MỘT LẦN: chỉ chạy khi bảng users còn trống, trong một giao dịch (hỏng giữa chừng
 * thì không để lại nửa vời). Mọi tài khoản mẫu dùng mật khẩu [PASSWORD], lưu băm có salt riêng.
 */
object SeedData {

    const val PASSWORD = "123456"
    const val ADMIN_EMAIL = "admin@worklink.vn"
    const val EMPLOYER_EMAIL = "employer@worklink.vn"
    const val CANDIDATE_EMAIL = "candidate@worklink.vn"
    const val LOCKED_EMAIL = "locked@worklink.vn"

    private const val HOUR = 3_600_000L

    suspend fun insertIfEmpty(db: WorklinkDatabase) {
        if (db.userDao().count() > 0) return
        db.withTransaction { insertAll(db) }
    }

    private suspend fun insertAll(db: WorklinkDatabase) {
        val now = System.currentTimeMillis()
        val users = db.userDao()
        val jobs = db.jobDao()
        val cvs = db.cvDao()
        val applications = db.applicationDao()

        suspend fun user(email: String, name: String, role: UserRole, status: UserStatus = UserStatus.ACTIVE): Long {
            val salt = PasswordHasher.newSalt()
            return users.insert(
                UserEntity(
                    email = email, passwordHash = PasswordHasher.hash(PASSWORD, salt), salt = salt,
                    role = role, status = status, name = name
                )
            )
        }

        user(ADMIN_EMAIL, "Quản trị viên", UserRole.ADMIN)
        val abc = user(EMPLOYER_EMAIL, "Công ty ABC", UserRole.EMPLOYER)
        val fpt = user("fpt@worklink.vn", "FPT Software", UserRole.EMPLOYER)
        val chien = user(CANDIDATE_EMAIL, "Trương Văn Chiến", UserRole.CANDIDATE)
        val linh = user("linh@worklink.vn", "Nguyễn Thảo Linh", UserRole.CANDIDATE)
        val tuan = user("tuan@worklink.vn", "Trần Minh Tuấn", UserRole.CANDIDATE)
        val nam = user("nam@worklink.vn", "Lê Hoàng Nam", UserRole.CANDIDATE)
        user(LOCKED_EMAIL, "Nguyễn Bảo Phúc", UserRole.CANDIDATE, UserStatus.LOCKED)

        // Hồ sơ công ty (bảng companies, từ version 2).
        val companies = db.companyDao()
        companies.upsert(CompanyEntity(
            userId = abc, name = "Công ty ABC", industry = "Phần mềm & Ứng dụng di động", size = "50 - 100 nhân viên",
            description = "Công ty ABC phát triển ứng dụng di động và web cho khách hàng trong nước và quốc tế.",
            address = "Tầng 5, 12 Duy Tân, Cầu Giấy, Hà Nội", contactName = "Nguyễn Hà My",
            email = EMPLOYER_EMAIL, phone = "024 3555 0101", website = "abc.example.com"
        ))
        companies.upsert(CompanyEntity(
            userId = fpt, name = "FPT Software", industry = "Dịch vụ phần mềm", size = "Trên 10.000 nhân viên",
            description = "FPT Software Đà Nẵng quy tụ hàng nghìn kỹ sư phát triển sản phẩm cho khách hàng toàn cầu.",
            address = "FPT Complex, Ngũ Hành Sơn, Đà Nẵng", contactName = "Trần Quốc Bảo",
            email = "fpt@worklink.vn", phone = "0236 3555 0202", website = "fptsoftware.com"
        ))

        fun job(
            employer: Long, title: String, company: String, location: String, min: Long, max: Long,
            type: String, category: String, remote: Boolean, skills: List<String>,
            description: String, requirements: String, hoursAgo: Long, status: JobStatus
        ) = JobEntity(
            employerId = employer, title = title, company = company, location = location,
            salaryMin = min * MILLION, salaryMax = max * MILLION, jobType = type, category = category,
            isRemote = remote, skills = skills, description = description, requirements = requirements,
            postedAt = now - hoursAgo * HOUR, status = status,
            quantity = 2, deadlineAt = now + 30 * 24 * HOUR, contactEmail = EMPLOYER_EMAIL
        )

        val flutterApproved = jobs.insert(job(
            abc, "Lập trình viên Mobile (Flutter)", "Công ty ABC", "Hà Nội", 15, 22, "Toàn thời gian",
            "Lập trình", false, listOf("Flutter", "Dart", "REST API", "Git"),
            "Công ty ABC phát triển ứng dụng di động cho khách hàng trong nước và quốc tế.",
            "• Thành thạo Flutter, Dart.\n• Có kinh nghiệm tích hợp REST API.\n• Biết Git và làm việc nhóm.",
            30, JobStatus.APPROVED
        ).copy(deadlineAt = now + 48 * HOUR))
        jobs.insert(job(
            fpt, "Lập trình viên Android", "FPT Software", "Đà Nẵng", 18, 28, "Toàn thời gian",
            "Lập trình", true, listOf("Kotlin", "Android SDK", "MVVM", "REST API", "Git"),
            "FPT Software Đà Nẵng quy tụ hàng nghìn kỹ sư phần mềm phát triển sản phẩm cho khách hàng toàn cầu.",
            "• Thành thạo Kotlin, Android SDK, MVVM và REST API.\n• Có kinh nghiệm Git và Agile/Scrum.",
            48, JobStatus.APPROVED
        ))
        jobs.insert(job(
            fpt, "Lập trình viên Frontend", "Viettel", "Đà Nẵng", 15, 25, "Toàn thời gian",
            "Lập trình", true, listOf("HTML", "CSS", "JavaScript", "ReactJS", "Git"),
            "Trung tâm Phần mềm Viettel phát triển các nền tảng số phục vụ hàng triệu người dùng.",
            "• Thành thạo HTML, CSS, JavaScript, ReactJS hoặc TypeScript.\n• Biết Git và tích hợp RESTful API.",
            9, JobStatus.APPROVED
        ))
        jobs.insert(job(
            fpt, "Kế toán tổng hợp", "Viettel", "Đà Nẵng", 12, 18, "Toàn thời gian",
            "Kế toán", true, listOf("MISA", "Excel", "Báo cáo tài chính"),
            "Viettel tiên phong kiến tạo xã hội số với môi trường làm việc chuyên nghiệp.",
            "• Tốt nghiệp Kế toán, Kiểm toán hoặc Tài chính.\n• Thành thạo MISA và Excel nâng cao.",
            120, JobStatus.APPROVED
        ))
        jobs.insert(job(
            fpt, "Chuyên viên Marketing", "VNG", "TP.HCM", 14, 20, "Toàn thời gian",
            "Marketing", true, listOf("Content", "Google Ads", "Phân tích dữ liệu"),
            "VNG là công ty công nghệ hàng đầu Việt Nam trong lĩnh vực trò chơi và nền tảng số.",
            "• Lập kế hoạch và triển khai chiến dịch truyền thông.\n• Phân tích dữ liệu tăng trưởng người dùng.",
            9, JobStatus.APPROVED
        ))
        // Hai tin chờ duyệt, giống dữ liệu giả ở màn Duyệt tin.
        jobs.insert(job(
            abc, "Lập trình viên Flutter", "Công ty ABC", "Hà Nội", 18, 25, "Toàn thời gian",
            "Lập trình", false, listOf("Flutter", "Dart", "Firebase"),
            "Phát triển ứng dụng Flutter cho dự án mới.", "• Tối thiểu 2 năm kinh nghiệm Flutter.", 2, JobStatus.PENDING
        ))
        jobs.insert(job(
            fpt, "Lập trình viên Java", "FPT Software", "Hà Nội", 20, 30, "Toàn thời gian",
            "Lập trình", false, listOf("Java", "Spring Boot", "SQL"),
            "Phát triển dịch vụ backend cho khách hàng doanh nghiệp.", "• Thành thạo Java, Spring Boot.", 3, JobStatus.PENDING
        ))

        fun cv(user: Long, name: String, email: String, position: String, years: Int, view: Boolean = true) = CvEntity(
            userId = user, title = "CV $position", fullName = name, birthDate = "15/08/2000", gender = "Nam",
            email = email, phone = "0912 345 678", address = "Hà Nội", website = "", targetPosition = position,
            careerObjective = "Phát triển sản phẩm có giá trị cho người dùng.", avatarPath = null,
            allowEmployerView = view, experienceYears = years
        )

        // CV đầy đủ của ứng viên mẫu (nội dung lấy từ Figma "Tạo CV").
        cvs.replaceCv(
            cv(chien, "Trương Văn Chiến", "chien@example.com", "Lập trình viên Frontend", 4)
                .copy(website = "github.com/chien-dev", address = "Cầu Giấy, Hà Nội"),
            listOf(CvEducationEntity(cvId = 0, school = "Đại học Công nghệ – ĐHQGHN", major = "Công nghệ thông tin",
                degree = "Cử nhân", start = "09/2018", end = "06/2022", description = "GPA: 3.5/4.0.")),
            listOf(CvExperienceEntity(cvId = 0, company = "Công ty TNHH Công nghệ ABC", position = "Lập trình viên Frontend",
                start = "07/2022", end = "", isCurrent = true, description = "• Phát triển giao diện web với ReactJS.")),
            listOf("HTML / CSS", "JavaScript", "ReactJS", "Git", "Làm việc nhóm").map { CvSkillEntity(cvId = 0, skill = it) }
        )

        suspend fun sampleCv(user: Long, name: String, email: String, position: String, years: Int, skills: List<String>): Long =
            cvs.replaceCv(cv(user, name, email, position, years), emptyList(), emptyList(),
                skills.map { CvSkillEntity(cvId = 0, skill = it) })

        val linhCv = sampleCv(linh, "Nguyễn Thảo Linh", "linh@example.com", "Lập trình Flutter", 3, listOf("Flutter", "Dart", "Firebase"))
        val tuanCv = sampleCv(tuan, "Trần Minh Tuấn", "tuan@example.com", "Lập trình di động", 4, listOf("Kotlin", "Android SDK", "MVVM"))
        val namCv = sampleCv(nam, "Lê Hoàng Nam", "nam@example.com", "Lập trình Flutter", 2, listOf("Flutter", "Dart", "REST API"))

        fun app(candidate: Long, cv: Long, status: ApplicationStatus, hoursAgo: Long) = ApplicationEntity(
            jobId = flutterApproved, candidateId = candidate, cvId = cv, status = status, appliedAt = now - hoursAgo * HOUR
        )
        applications.insert(app(linh, linhCv, ApplicationStatus.NEW, 1))
        applications.insert(app(tuan, tuanCv, ApplicationStatus.CV_APPROVED, 5))
        applications.insert(app(nam, namCv, ApplicationStatus.INTERVIEW, 10))

        val notifications = db.notificationDao()
        notifications.insertAll(listOf(
            NotificationEntity(userId = abc, type = NotificationType.APPLICATION_UPDATE, title = "Hồ sơ mới",
                body = "Nguyễn Thảo Linh vừa ứng tuyển vị trí Flutter", createdAt = now - HOUR),
            NotificationEntity(userId = abc, type = NotificationType.APPLICATION_UPDATE, title = "Hồ sơ mới",
                body = "Trần Minh Tuấn vừa ứng tuyển vị trí Flutter", createdAt = now - 5 * HOUR),
            NotificationEntity(userId = abc, type = NotificationType.SYSTEM, title = "Chào mừng",
                body = "Tin của bạn sẽ hiển thị cho ứng viên sau khi Admin duyệt", createdAt = now - 24 * HOUR),
            NotificationEntity(userId = chien, type = NotificationType.SYSTEM, title = "Chào mừng",
                body = "Hoàn thiện CV để nhận gợi ý việc làm phù hợp", createdAt = now - 2 * HOUR)
        ))
    }

    private const val MILLION = 1_000_000L
}
