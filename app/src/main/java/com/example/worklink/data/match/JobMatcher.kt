package com.example.worklink.data.match

import com.example.worklink.data.util.foldForSearch
import kotlin.math.roundToInt

/** Phía ứng viên khi chấm điểm (lấy từ CV). */
data class CandidateProfile(
    val skills: List<String>,
    val targetPosition: String,
    /** Địa chỉ trong CV, ví dụ "Cầu Giấy, Hà Nội". */
    val location: String,
    val experienceYears: Int
) {
    /** Có đủ thông tin để gợi ý không (chưa có kỹ năng lẫn vị trí thì dùng bộ lọc thủ công). */
    val isUsable: Boolean get() = skills.any { it.isNotBlank() } || targetPosition.isNotBlank()
}

/** Phía công việc khi chấm điểm (lấy từ tin tuyển dụng, hoặc từ bộ lọc tìm ứng viên ở D4). */
data class JobProfile(
    val title: String,
    val skills: List<String>,
    val location: String,
    val isRemote: Boolean = false,
    /** VND. 0 / 0 = thỏa thuận. */
    val salaryMin: Long = 0,
    val salaryMax: Long = 0
)

/** Điểm phù hợp 0..100 và các thành phần (để giải thích / kiểm thử). */
data class MatchScore(
    val skills: Int,
    val title: Int,
    val location: Int,
    val salary: Int
) {
    val total: Int get() = skills + title + location + salary
}

/**
 * Hàm chấm điểm phù hợp giữa CV và tin tuyển dụng (giai đoạn D3), dùng lại theo chiều ngược ở D4.
 * Kotlin thuần, không phụ thuộc Android, có unit test (JobMatcherTest).
 *
 * Trọng số (tổng 100):
 *  - Kỹ năng   [WEIGHT_SKILLS]   : tỉ lệ kỹ năng yêu cầu của tin mà CV có.
 *  - Vị trí    [WEIGHT_TITLE]    : từ khóa trùng giữa tên tin và vị trí mong muốn (+ kỹ năng) của CV.
 *  - Địa điểm  [WEIGHT_LOCATION] : cùng tỉnh / thành = đủ điểm; tin làm từ xa = 2/3 số điểm.
 *  - Lương     [WEIGHT_SALARY]   : lương tối đa của tin so với mức kỳ vọng ước theo số năm kinh nghiệm.
 */
object JobMatcher {

    const val WEIGHT_SKILLS = 50
    const val WEIGHT_TITLE = 25
    const val WEIGHT_LOCATION = 15
    const val WEIGHT_SALARY = 10

    /** Mức lương kỳ vọng (triệu VND) = BASE + PER_YEAR * số năm, tối đa CAP. */
    private const val EXPECTED_BASE_MILLION = 8
    private const val EXPECTED_PER_YEAR_MILLION = 3
    private const val EXPECTED_CAP_MILLION = 60
    private const val MILLION = 1_000_000L

    /** Hai kỹ năng coi là trùng khi giống hệt, hoặc một bên là tiền tố của bên kia và đủ dài (React / ReactJS). */
    private const val MIN_PREFIX_MATCH = 3

    /** Từ chung chung trong tên vị trí: không tính là trùng "chuyên môn", chỉ cho điểm an ủi. */
    private val GENERIC_TITLE_WORDS = setOf(
        "lap", "trinh", "vien", "ky", "su", "chuyen", "nhan", "developer", "engineer", "dev",
        "senior", "junior", "intern", "thuc", "tap", "sinh", "truong", "nhom", "va", "cho", "the", "of", "and"
    )
    private const val GENERIC_TITLE_SCORE = 8

    /** Tên tỉnh / thành viết khác nhau quy về một mã. */
    private val CITY_ALIASES = listOf(
        listOf("tp.hcm", "tp hcm", "tphcm", "ho chi minh", "hcm", "sai gon", "saigon") to "hcm",
        listOf("ha noi", "hanoi") to "hanoi",
        listOf("da nang", "danang") to "danang"
    )

    fun score(candidate: CandidateProfile, job: JobProfile): MatchScore = MatchScore(
        skills = skillScore(candidate.skills, job.skills),
        title = titleScore(candidate, job.title),
        location = locationScore(candidate.location, job),
        salary = salaryScore(candidate.experienceYears, job)
    )

    /** D3: sắp các tin theo điểm phù hợp với CV, giảm dần; cùng điểm giữ thứ tự cũ. */
    fun <T> rankJobs(candidate: CandidateProfile, jobs: List<T>, profileOf: (T) -> JobProfile): List<Pair<T, MatchScore>> =
        jobs.map { it to score(candidate, profileOf(it)) }
            .sortedByDescending { it.second.total }

    /** D4 (chiều ngược): sắp các CV theo mức khớp với yêu cầu tuyển dụng, dùng cùng hàm [score]. */
    fun <T> rankCandidates(requirement: JobProfile, candidates: List<T>, profileOf: (T) -> CandidateProfile): List<Pair<T, MatchScore>> =
        candidates.map { it to score(profileOf(it), requirement) }
            .sortedByDescending { it.second.total }

    // ------------------------------------------------------------------ thành phần

    internal fun skillScore(candidateSkills: List<String>, required: List<String>): Int {
        val have = candidateSkills.flatMap(::skillAtoms).toSet()
        val need = required.flatMap(::skillAtoms).distinct()
        if (have.isEmpty()) return 0
        // Tin không ghi kỹ năng: không phân biệt được, cho nửa số điểm.
        if (need.isEmpty()) return WEIGHT_SKILLS / 2
        val matched = need.count { n -> have.any { h -> skillEquals(h, n) } }
        return (WEIGHT_SKILLS * matched.toDouble() / need.size).roundToInt()
    }

    internal fun titleScore(candidate: CandidateProfile, jobTitle: String): Int {
        val jobWords = words(jobTitle)
        if (jobWords.isEmpty()) return 0
        val candidateWords = words(candidate.targetPosition) + candidate.skills.flatMap(::skillAtoms)
        if (candidateWords.isEmpty()) return 0

        val jobSpecific = jobWords - GENERIC_TITLE_WORDS
        val overlap = jobSpecific.count { w -> candidateWords.any { skillEquals(it, w) } }
        if (jobSpecific.isNotEmpty() && overlap > 0) {
            return (WEIGHT_TITLE * overlap.toDouble() / jobSpecific.size).roundToInt()
        }
        // Chỉ trùng phần chung chung ("lập trình viên") thì vẫn có chút liên quan.
        val genericOverlap = (jobWords intersect GENERIC_TITLE_WORDS).count { it in candidateWords }
        return if (genericOverlap >= 2) GENERIC_TITLE_SCORE else 0
    }

    internal fun locationScore(candidateLocation: String, job: JobProfile): Int {
        val remoteScore = WEIGHT_LOCATION * 2 / 3
        val jobCity = city(job.location)
        val candidateCity = city(candidateLocation)
        return when {
            jobCity.isNotEmpty() && candidateCity.isNotEmpty() &&
                (candidateCity.contains(jobCity) || jobCity.contains(candidateCity)) -> WEIGHT_LOCATION
            job.isRemote -> remoteScore
            else -> 0
        }
    }

    internal fun salaryScore(experienceYears: Int, job: JobProfile): Int {
        if (job.salaryMin <= 0 && job.salaryMax <= 0) return WEIGHT_SALARY / 2 // thỏa thuận
        val expected = minOf(
            EXPECTED_BASE_MILLION + EXPECTED_PER_YEAR_MILLION * experienceYears.coerceAtLeast(0),
            EXPECTED_CAP_MILLION
        ) * MILLION
        val offered = maxOf(job.salaryMin, job.salaryMax)
        if (offered >= expected) return WEIGHT_SALARY
        return (WEIGHT_SALARY * offered.toDouble() / expected).roundToInt()
    }

    // ------------------------------------------------------------------ chuẩn hóa

    /** "HTML / CSS" -> [html, css]; "React.js" -> [reactjs]; "C++" giữ dấu +. */
    internal fun skillAtoms(skill: String): List<String> =
        skill.split('/', ',', ';', '|')
            .map { part -> part.foldForSearch().filter { it.isLetterOrDigit() || it == '+' || it == '#' } }
            .filter { it.isNotEmpty() }

    internal fun skillEquals(a: String, b: String): Boolean {
        if (a == b) return true
        val (short, long) = if (a.length <= b.length) a to b else b to a
        return short.length >= MIN_PREFIX_MATCH && long.startsWith(short)
    }

    private fun words(text: String): Set<String> =
        text.foldForSearch()
            .split(Regex("[^a-z0-9+#]+"))
            .filter { it.length >= 2 || it == "c" }
            .toSet()

    private fun city(location: String): String {
        var folded = location.foldForSearch()
        CITY_ALIASES.forEach { (names, code) ->
            names.forEach { name -> folded = folded.replace(name, code) }
        }
        // Lấy phần tỉnh / thành: sau dấu phẩy cuối, bỏ phần ghi chú trong ngoặc.
        return folded.substringBefore('(').substringAfterLast(',').trim()
    }
}
