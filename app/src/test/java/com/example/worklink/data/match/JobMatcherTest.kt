package com.example.worklink.data.match

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit test cho hàm chấm điểm D3 / D4 (chạy bằng ./gradlew :app:testDebugUnitTest). */
class JobMatcherTest {

    private val frontendDev = CandidateProfile(
        skills = listOf("HTML / CSS", "JavaScript", "ReactJS", "Git", "Làm việc nhóm"),
        targetPosition = "Lập trình viên Frontend",
        location = "Cầu Giấy, Hà Nội",
        experienceYears = 4
    )

    private val frontendJob = JobProfile(
        title = "Lập trình viên Frontend",
        skills = listOf("HTML", "CSS", "JavaScript", "ReactJS", "Git"),
        location = "Hà Nội",
        salaryMin = 15_000_000, salaryMax = 25_000_000
    )

    private val accountantJob = JobProfile(
        title = "Kế toán tổng hợp",
        skills = listOf("MISA", "Excel", "Báo cáo tài chính"),
        location = "Đà Nẵng",
        isRemote = false,
        salaryMin = 12_000_000, salaryMax = 18_000_000
    )

    @Test
    fun perfectMatch_getsFullScore() {
        val score = JobMatcher.score(frontendDev, frontendJob)
        assertEquals(JobMatcher.WEIGHT_SKILLS, score.skills)
        assertEquals(JobMatcher.WEIGHT_TITLE, score.title)
        assertEquals(JobMatcher.WEIGHT_LOCATION, score.location)
        assertEquals(JobMatcher.WEIGHT_SALARY, score.salary)
        assertEquals(100, score.total)
    }

    @Test
    fun unrelatedJob_scoresLow() {
        val score = JobMatcher.score(frontendDev, accountantJob)
        assertEquals(0, score.skills)
        assertEquals(0, score.title)
        assertEquals(0, score.location)
        assertTrue(score.total < 20)
    }

    @Test
    fun skills_matchIgnoringCaseAccentsAndSuffix() {
        // "React" khớp "ReactJS", "html/css" tách thành hai kỹ năng.
        assertEquals(50, JobMatcher.skillScore(listOf("react", "html/css"), listOf("ReactJS", "HTML", "CSS")))
        assertEquals(25, JobMatcher.skillScore(listOf("Kotlin"), listOf("Kotlin", "Java")))
        // Tiền tố quá ngắn không tính là trùng.
        assertFalse(JobMatcher.skillEquals("c", "css"))
    }

    @Test
    fun noCandidateSkills_givesZeroSkillScore() {
        assertEquals(0, JobMatcher.skillScore(emptyList(), listOf("Kotlin")))
    }

    @Test
    fun remoteJob_getsPartialLocationScore() {
        val remote = accountantJob.copy(isRemote = true)
        assertEquals(JobMatcher.WEIGHT_LOCATION * 2 / 3, JobMatcher.locationScore("Hà Nội", remote))
        assertEquals(JobMatcher.WEIGHT_LOCATION, JobMatcher.locationScore("Hải Châu, Đà Nẵng", remote))
    }

    @Test
    fun cityAliases_areRecognised() {
        val hcmJob = frontendJob.copy(location = "TP.HCM")
        assertEquals(JobMatcher.WEIGHT_LOCATION, JobMatcher.locationScore("Quận 1, Hồ Chí Minh", hcmJob))
    }

    @Test
    fun negotiableSalary_givesHalfSalaryScore() {
        val negotiable = frontendJob.copy(salaryMin = 0, salaryMax = 0)
        assertEquals(JobMatcher.WEIGHT_SALARY / 2, JobMatcher.salaryScore(4, negotiable))
    }

    @Test
    fun lowSalary_forSeniorCandidate_isProportional() {
        // Kỳ vọng với 10 năm = 8 + 3*10 = 38 triệu; tin trả tối đa 19 triệu -> một nửa số điểm.
        val job = frontendJob.copy(salaryMin = 10_000_000, salaryMax = 19_000_000)
        assertEquals(5, JobMatcher.salaryScore(10, job))
    }

    @Test
    fun rankJobs_putsBestMatchFirst() {
        val ranked = JobMatcher.rankJobs(frontendDev, listOf(accountantJob, frontendJob)) { it }
        assertEquals(frontendJob, ranked.first().first)
    }

    @Test
    fun rankCandidates_isReverseOfRankJobs() {
        val flutterDev = CandidateProfile(listOf("Flutter", "Dart"), "Lập trình Flutter", "Hà Nội", 2)
        val requirement = JobProfile(title = "Frontend", skills = listOf("ReactJS"), location = "Hà Nội")
        val ranked = JobMatcher.rankCandidates(requirement, listOf(flutterDev, frontendDev)) { it }
        assertEquals(frontendDev, ranked.first().first)
        assertTrue(ranked.first().second.total > ranked.last().second.total)
    }

    @Test
    fun profileWithoutSkillsAndPosition_isNotUsable() {
        assertFalse(CandidateProfile(emptyList(), "", "Hà Nội", 0).isUsable)
        assertTrue(frontendDev.isUsable)
    }
}
