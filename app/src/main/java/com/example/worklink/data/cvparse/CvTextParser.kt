package com.example.worklink.data.cvparse

import com.example.worklink.data.model.CvDraft
import com.example.worklink.data.model.CvEducation
import com.example.worklink.data.model.CvExperience
import com.example.worklink.data.util.foldForSearch

/**
 * Tách chữ của một CV (đã lấy từ PDF / DOCX) thành [CvDraft] bằng quy tắc: regex cho email, số điện thoại,
 * website, ngày sinh; từ khóa tiêu đề ("Học vấn", "Kinh nghiệm", "Kỹ năng", "Mục tiêu"...) để chia mục.
 *
 * Kết quả chỉ là bản nháp: màn Tạo CV đổ vào form để người dùng kiểm tra, sửa rồi mới lưu.
 * Không gửi gì ra mạng. Kotlin thuần, có unit test (CvTextParserTest).
 */
object CvTextParser {

    /** Ít hơn số ký tự chữ này thì coi như không đọc được chữ (PDF dạng ảnh scan). */
    const val MIN_TEXT_LETTERS = 30

    private const val MAX_HEADING_LENGTH = 40
    private const val MAX_SKILLS = 30
    private const val MAX_SKILL_LENGTH = 40
    private const val MAX_NAME_WORDS = 6
    private const val MAX_POSITION_WORDS = 8

    private enum class Section { NONE, OBJECTIVE, EDUCATION, EXPERIENCE, SKILLS, OTHER }

    /** Từ khóa tiêu đề mục, đã bỏ dấu. Thứ tự quan trọng: kiểm tra cụm dài trước. */
    private val HEADINGS: List<Pair<String, Section>> = listOf(
        "muc tieu nghe nghiep" to Section.OBJECTIVE, "career objective" to Section.OBJECTIVE,
        "gioi thieu ban than" to Section.OBJECTIVE, "muc tieu" to Section.OBJECTIVE,
        "objective" to Section.OBJECTIVE, "summary" to Section.OBJECTIVE, "tom tat" to Section.OBJECTIVE,
        "trinh do hoc van" to Section.EDUCATION, "qua trinh hoc tap" to Section.EDUCATION,
        "hoc van" to Section.EDUCATION, "education" to Section.EDUCATION,
        "kinh nghiem lam viec" to Section.EXPERIENCE, "qua trinh cong tac" to Section.EXPERIENCE,
        "work experience" to Section.EXPERIENCE, "kinh nghiem" to Section.EXPERIENCE,
        "experience" to Section.EXPERIENCE,
        "ky nang chuyen mon" to Section.SKILLS, "ky nang" to Section.SKILLS, "skills" to Section.SKILLS,
        // Các mục khác: chỉ để kết thúc mục trước, không đọc vào form.
        "thong tin ca nhan" to Section.OTHER, "thong tin lien he" to Section.OTHER, "lien he" to Section.OTHER,
        "chung chi" to Section.OTHER, "du an" to Section.OTHER, "hoat dong" to Section.OTHER,
        "so thich" to Section.OTHER, "nguoi tham chieu" to Section.OTHER, "giai thuong" to Section.OTHER,
        "ngoai ngu" to Section.OTHER, "certifications" to Section.OTHER, "projects" to Section.OTHER,
        "activities" to Section.OTHER, "interests" to Section.OTHER, "references" to Section.OTHER,
        "awards" to Section.OTHER, "languages" to Section.OTHER, "contact" to Section.OTHER
    )

    private val EMAIL = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val PHONE = Regex("(?<![\\d/])(?:\\+?84|0)(?:[\\s.\\-]?\\d){8,10}(?![\\d/])")
    private val URL = Regex(
        "(?i)\\b(?:https?://\\S+|www\\.\\S+|(?:github|gitlab|linkedin|behance|dribbble)\\.com/\\S+)"
    )
    private val FULL_DATE = Regex("\\b(\\d{1,2})[/\\-.](\\d{1,2})[/\\-.](\\d{4})\\b")
    private val MONTH_OR_YEAR = "(?:\\d{1,2}/\\d{4}|\\d{4})"
    private val END_WORDS = "nay|hiện tại|hien tai|present|now|current"
    private val DATE_RANGE = Regex(
        "(?i)($MONTH_OR_YEAR)\\s*(?:-|–|—|~|đến|den|to)\\s*($MONTH_OR_YEAR|$END_WORDS)"
    )
    private val BULLET = Regex("^[•●▪◦‣*+\\-–—·]+\\s*")
    private val LABEL = Regex("^([^:]{2,30}):\\s*(.*)$")

    private val SCHOOL_WORDS = listOf("dai hoc", "cao dang", "truong", "hoc vien", "university", "college", "institute", "academy")
    private val COMPANY_WORDS = listOf(
        "cong ty", "company", "tnhh", "jsc", "corp", "co phan", "tap doan", "ltd", "inc", "software",
        "studio", "technology", "technologies", "group", "bank", "ngan hang", "agency"
    )
    private val DEGREES = listOf(
        listOf("tien si", "phd", "doctor") to "Tiến sĩ",
        listOf("thac si", "master") to "Thạc sĩ",
        listOf("ky su", "engineer") to "Kỹ sư",
        listOf("cu nhan", "bachelor") to "Cử nhân",
        listOf("cao dang") to "Cao đẳng",
        listOf("trung cap") to "Trung cấp"
    )

    /** Chữ quá ít (PDF scan, file rỗng) thì không tách được. */
    fun hasReadableText(text: String): Boolean = text.count { it.isLetter() } >= MIN_TEXT_LETTERS

    fun parse(text: String): CvDraft {
        val lines = text.replace(' ', ' ').lines()
            .map { it.replace(Regex("[\\t ]+"), " ").trim() }
            .filter { it.isNotEmpty() }

        val email = EMAIL.find(text)?.value.orEmpty()
        val phone = PHONE.findAll(text).map { it.value.trim() }.firstOrNull().orEmpty()
        val website = URL.findAll(text).map { it.value.trimEnd('.', ',', ';', ')') }
            .firstOrNull { !it.contains('@') }.orEmpty()

        val labeled = labeledValues(lines)
        val sections = splitSections(lines)
        val header = sections[Section.NONE].orEmpty()

        val fullName = labeled.firstOf("ho va ten", "ho ten", "full name", "name", "ten")
            ?: guessName(header)
        val position = labeled.firstOf("vi tri ung tuyen", "vi tri mong muon", "vi tri", "position", "chuc danh", "desired position")
            ?: guessPosition(header, fullName)

        val draftPosition = position.orEmpty()
        return CvDraft(
            title = if (draftPosition.isNotEmpty()) "CV $draftPosition" else "",
            fullName = fullName.orEmpty(),
            birthDate = birthDate(lines),
            gender = gender(labeled),
            email = email,
            phone = phone,
            address = labeled.firstOf("dia chi", "address", "noi o").orEmpty(),
            website = website,
            targetPosition = draftPosition,
            careerObjective = sections[Section.OBJECTIVE].orEmpty()
                .joinToString(" ") { it.replace(BULLET, "") }.trim(),
            educations = parseEducations(sections[Section.EDUCATION].orEmpty()).ifEmpty { listOf(CvEducation()) },
            experiences = parseExperiences(sections[Section.EXPERIENCE].orEmpty()).ifEmpty { listOf(CvExperience()) },
            skills = parseSkills(sections[Section.SKILLS].orEmpty())
        )
    }

    // ------------------------------------------------------------------ chia mục

    private fun headingOf(line: String): Section? {
        if (line.length > MAX_HEADING_LENGTH) return null
        val folded = line.replace(BULLET, "").foldForSearch().trim().trimEnd(':').trim()
        if (folded.any { it.isDigit() }) return null
        // "Kinh nghiệm: 3 năm" là dòng thông tin, không phải tiêu đề.
        if (line.contains(':') && line.substringAfter(':').isNotBlank()) return null
        return HEADINGS.firstOrNull { (keyword, _) ->
            folded == keyword || (folded.startsWith("$keyword ") && folded.length <= keyword.length + 15)
        }?.second
    }

    private fun splitSections(lines: List<String>): Map<Section, List<String>> {
        val result = LinkedHashMap<Section, MutableList<String>>()
        var current = Section.NONE
        for (line in lines) {
            val heading = headingOf(line)
            if (heading != null) {
                current = heading
                result.getOrPut(current) { mutableListOf() }
                continue
            }
            result.getOrPut(current) { mutableListOf() }.add(line)
        }
        return result
    }

    /** Các dòng dạng "Nhãn: giá trị" -> map nhãn (bỏ dấu) -> giá trị. */
    private fun labeledValues(lines: List<String>): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        lines.forEach { line ->
            val match = LABEL.find(line.replace(BULLET, "")) ?: return@forEach
            val key = match.groupValues[1].foldForSearch().trim()
            val value = match.groupValues[2].trim()
            if (value.isNotEmpty() && key !in map) map[key] = value
        }
        return map
    }

    private fun Map<String, String>.firstOf(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { this[it] }

    // ------------------------------------------------------------------ thông tin cá nhân

    private fun isContactLine(line: String) =
        EMAIL.containsMatchIn(line) || PHONE.containsMatchIn(line) || URL.containsMatchIn(line)

    private fun guessName(header: List<String>): String? = header.firstOrNull { line ->
        val words = line.split(' ')
        !isContactLine(line) && !line.contains(':') && line.none { it.isDigit() } &&
            words.size in 2..MAX_NAME_WORDS && words.all { w -> w.firstOrNull()?.isLetter() == true } &&
            words.all { w -> w.first().isUpperCase() }
    }

    private fun guessPosition(header: List<String>, name: String?): String? {
        val start = if (name == null) 0 else header.indexOf(name) + 1
        return header.drop(start).firstOrNull { line ->
            !isContactLine(line) && !line.contains(':') && line.none { it.isDigit() } &&
                line.split(' ').size in 1..MAX_POSITION_WORDS
        }
    }

    private fun birthDate(lines: List<String>): String {
        val line = lines.firstOrNull { l ->
            val folded = l.foldForSearch()
            ("sinh" in folded || "birth" in folded || "dob" in folded) && FULL_DATE.containsMatchIn(l)
        } ?: return ""
        val m = FULL_DATE.find(line) ?: return ""
        val (d, mo, y) = m.destructured
        return "%02d/%02d/%s".format(d.toInt(), mo.toInt(), y)
    }

    private fun gender(labeled: Map<String, String>): String {
        val value = labeled.firstOf("gioi tinh", "gender")?.foldForSearch()?.trim() ?: return ""
        return when {
            value.startsWith("nu") || value.startsWith("female") -> "Nữ"
            value.startsWith("nam") || value.startsWith("male") -> "Nam"
            else -> "Khác"
        }
    }

    // ------------------------------------------------------------------ kỹ năng

    internal fun parseSkills(lines: List<String>): List<String> {
        val result = LinkedHashMap<String, String>() // khóa bỏ dấu -> chữ gốc, để không trùng
        lines.forEach { raw ->
            var line = raw.replace(BULLET, "")
            // "Ngôn ngữ: Java, Kotlin" -> chỉ lấy phần sau dấu hai chấm.
            if (line.contains(':')) line = line.substringAfter(':')
            line.split(',', ';', '•', '|', '·')
                .map { it.replace(BULLET, "").trim().trimEnd('.') }
                .filter { it.length in 1..MAX_SKILL_LENGTH && it.split(' ').size <= 5 }
                .forEach { skill -> result.putIfAbsent(skill.foldForSearch(), skill) }
        }
        return result.values.take(MAX_SKILLS)
    }

    // ------------------------------------------------------------------ học vấn

    private class Range(val start: String, val end: String, val isCurrent: Boolean)

    /** "09/2018 - 06/2022", "2018 – nay"... Năm không có tháng thì dùng [defaultStartMonth] / [defaultEndMonth]. */
    private fun findRange(line: String, defaultStartMonth: Int, defaultEndMonth: Int): Range? {
        val m = DATE_RANGE.find(line) ?: return null
        val start = monthYear(m.groupValues[1], defaultStartMonth)
        val endRaw = m.groupValues[2]
        val current = endRaw.foldForSearch() in setOf("nay", "hien tai", "present", "now", "current")
        val end = if (current) "" else monthYear(endRaw, defaultEndMonth)
        return Range(start, end, current)
    }

    private fun monthYear(raw: String, defaultMonth: Int): String =
        if (raw.contains('/')) {
            val (m, y) = raw.split('/')
            "%02d/%s".format(m.toInt(), y)
        } else {
            "%02d/%s".format(defaultMonth, raw)
        }

    private fun stripRange(line: String) =
        line.replace(DATE_RANGE, "").replace(BULLET, "").trim().trim('|', '-', '–', ',', '(', ')').trim()

    private fun hasAny(line: String, words: List<String>): Boolean {
        val folded = line.foldForSearch()
        return words.any { folded.contains(it) }
    }

    internal fun parseEducations(lines: List<String>): List<CvEducation> {
        val result = mutableListOf<CvEducation>()
        var current: CvEducation? = null
        val extra = mutableListOf<String>()

        fun flush() {
            current?.let { result += it.copy(description = extra.joinToString("\n").trim()) }
            current = null
            extra.clear()
        }

        for (line in lines) {
            val range = findRange(line, defaultStartMonth = 9, defaultEndMonth = 6)
            val isSchool = hasAny(line, SCHOOL_WORDS)
            if (isSchool && (current?.school?.isNotEmpty() == true)) flush()
            val edu = current ?: CvEducation()
            var updated = edu
            if (isSchool && edu.school.isEmpty()) updated = updated.copy(school = stripRange(line))
            if (range != null && edu.start.isEmpty()) updated = updated.copy(start = range.start, end = range.end)

            val label = LABEL.find(line.replace(BULLET, ""))
            val labelKey = label?.groupValues?.get(1)?.foldForSearch()?.trim()
            when {
                labelKey != null && (labelKey.contains("nganh") || labelKey == "major") ->
                    updated = updated.copy(major = label.groupValues[2].trim())
                updated.degree.isEmpty() && degreeOf(line) != null -> {
                    updated = updated.copy(degree = degreeOf(line)!!)
                    // "Cử nhân Công nghệ thông tin" -> chuyên ngành là phần còn lại.
                    if (updated.major.isEmpty() && !isSchool) updated = updated.copy(major = majorFromDegreeLine(line))
                }
                !isSchool && range == null && updated.major.isEmpty() && !line.matches(BULLET_START) &&
                    !line.contains(':') -> updated = updated.copy(major = line)
                !isSchool && range?.let { stripRange(line).isEmpty() } != true -> extra += line.replace(BULLET, "")
            }
            current = updated
        }
        flush()
        return result.filter { it.school.isNotEmpty() || it.major.isNotEmpty() }
    }

    private val BULLET_START = Regex("^[•●▪◦‣*+\\-–—·].*")

    private fun degreeOf(line: String): String? {
        val folded = line.foldForSearch()
        return DEGREES.firstOrNull { (keys, _) -> keys.any { folded.contains(it) } }?.second
    }

    private fun majorFromDegreeLine(line: String): String {
        var rest = stripRange(line)
        val folded = rest.foldForSearch()
        val key = DEGREES.flatMap { it.first }.firstOrNull { folded.startsWith(it) } ?: return ""
        rest = rest.drop(key.length).trim().trimStart(':', '-', '–').trim()
        if (rest.foldForSearch().startsWith("nganh ")) rest = rest.drop(6).trim()
        return rest
    }

    // ------------------------------------------------------------------ kinh nghiệm

    internal fun parseExperiences(lines: List<String>): List<CvExperience> {
        val result = mutableListOf<CvExperience>()
        var current: CvExperience? = null
        val description = mutableListOf<String>()

        fun flush() {
            current?.let { result += it.copy(description = description.joinToString("\n").trim()) }
            current = null
            description.clear()
        }

        for (line in lines) {
            val isBullet = line.matches(BULLET_START)
            val range = findRange(line, defaultStartMonth = 1, defaultEndMonth = 12)
            val isCompany = !isBullet && hasAny(line, COMPANY_WORDS)
            val text = stripRange(line)

            // Mục mới khi gặp công ty / khoảng thời gian mà mục hiện tại đã có đủ.
            val cur = current
            if (cur != null && ((isCompany && cur.company.isNotEmpty()) || (range != null && cur.start.isNotEmpty()))) flush()

            var exp = current ?: CvExperience()
            if (range != null && exp.start.isEmpty()) {
                exp = exp.copy(start = range.start, end = range.end, isCurrent = range.isCurrent)
            }
            val label = LABEL.find(line.replace(BULLET, ""))
            val labelKey = label?.groupValues?.get(1)?.foldForSearch()?.trim()
            when {
                labelKey != null && (labelKey.contains("vi tri") || labelKey.contains("chuc vu") ||
                    labelKey == "position" || labelKey == "role") ->
                    exp = exp.copy(position = label.groupValues[2].trim())
                labelKey != null && (labelKey.contains("cong ty") || labelKey == "company") ->
                    exp = exp.copy(company = label.groupValues[2].trim())
                isCompany && exp.company.isEmpty() -> exp = splitPositionCompany(text, exp)
                !isBullet && text.isNotEmpty() && exp.position.isEmpty() &&
                    text.split(' ').size <= MAX_POSITION_WORDS -> exp = exp.copy(position = text)
                text.isNotEmpty() -> description += "• " + text
            }
            current = exp
        }
        flush()
        return result.filter { it.company.isNotEmpty() || it.position.isNotEmpty() }
    }

    /** "Lập trình viên Frontend - Công ty ABC", "Developer tại Công ty ABC", "Công ty ABC | Developer". */
    private fun splitPositionCompany(text: String, exp: CvExperience): CvExperience {
        val separators = listOf(" tại ", " at ", " - ", " – ", " | ", " @ ")
        for (sep in separators) {
            if (!text.contains(sep, ignoreCase = true)) continue
            val left = text.substringBefore(sep).trim()
            val right = text.substringAfter(sep).trim()
            return if (hasAny(right, COMPANY_WORDS) && !hasAny(left, COMPANY_WORDS)) {
                exp.copy(company = right, position = exp.position.ifEmpty { left })
            } else {
                exp.copy(company = left, position = exp.position.ifEmpty { right })
            }
        }
        return exp.copy(company = text)
    }
}
