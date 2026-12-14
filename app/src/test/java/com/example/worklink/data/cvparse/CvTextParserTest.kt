package com.example.worklink.data.cvparse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit test cho bộ tách CV (D1). */
class CvTextParserTest {

    private val sampleCv = """
        TRƯƠNG VĂN CHIẾN
        Lập trình viên Frontend
        Email: chien.dev@example.com | Điện thoại: 0912 345 678
        Ngày sinh: 5/8/2000
        Giới tính: Nam
        Địa chỉ: Cầu Giấy, Hà Nội
        github.com/chien-dev

        MỤC TIÊU NGHỀ NGHIỆP
        Trở thành kỹ sư frontend vững vàng, xây dựng sản phẩm hữu ích.

        HỌC VẤN
        Đại học Công nghệ – ĐHQGHN
        09/2018 - 06/2022
        Chuyên ngành: Công nghệ thông tin
        Cử nhân
        GPA: 3.5/4.0

        KINH NGHIỆM LÀM VIỆC
        Công ty TNHH Công nghệ ABC
        Lập trình viên Frontend
        07/2022 - nay
        • Phát triển giao diện web với ReactJS.
        • Tối ưu hiệu năng trang.
        Công ty Cổ phần XYZ
        Thực tập sinh
        01/2022 - 06/2022

        KỸ NĂNG
        • HTML / CSS, JavaScript, ReactJS
        • Công cụ: Git; Figma
        • Làm việc nhóm

        SỞ THÍCH
        Đọc sách, chạy bộ
    """.trimIndent()

    @Test
    fun contactInfo_isExtracted() {
        val cv = CvTextParser.parse(sampleCv)
        assertEquals("chien.dev@example.com", cv.email)
        assertEquals("0912 345 678", cv.phone)
        assertEquals("05/08/2000", cv.birthDate)
        assertEquals("Nam", cv.gender)
        assertEquals("Cầu Giấy, Hà Nội", cv.address)
        assertEquals("github.com/chien-dev", cv.website)
    }

    @Test
    fun nameAndPosition_comeFromHeader() {
        val cv = CvTextParser.parse(sampleCv)
        assertEquals("TRƯƠNG VĂN CHIẾN", cv.fullName)
        assertEquals("Lập trình viên Frontend", cv.targetPosition)
        assertEquals("CV Lập trình viên Frontend", cv.title)
        assertTrue(cv.careerObjective.startsWith("Trở thành kỹ sư frontend"))
    }

    @Test
    fun education_isSplitIntoFields() {
        val edu = CvTextParser.parse(sampleCv).educations.single()
        assertEquals("Đại học Công nghệ – ĐHQGHN", edu.school)
        assertEquals("Công nghệ thông tin", edu.major)
        assertEquals("Cử nhân", edu.degree)
        assertEquals("09/2018", edu.start)
        assertEquals("06/2022", edu.end)
        assertTrue(edu.description.contains("GPA"))
    }

    @Test
    fun experiences_areSplitPerCompany() {
        val list = CvTextParser.parse(sampleCv).experiences
        assertEquals(2, list.size)
        val first = list[0]
        assertEquals("Công ty TNHH Công nghệ ABC", first.company)
        assertEquals("Lập trình viên Frontend", first.position)
        assertEquals("07/2022", first.start)
        assertTrue(first.isCurrent)
        assertEquals("", first.end)
        assertTrue(first.description.contains("ReactJS"))
        val second = list[1]
        assertEquals("Công ty Cổ phần XYZ", second.company)
        assertEquals("Thực tập sinh", second.position)
        assertEquals("01/2022", second.start)
        assertEquals("06/2022", second.end)
        assertFalse(second.isCurrent)
    }

    @Test
    fun skills_areSplitAndDeduplicated() {
        val skills = CvTextParser.parse(sampleCv).skills
        assertEquals(listOf("HTML / CSS", "JavaScript", "ReactJS", "Git", "Figma", "Làm việc nhóm"), skills)
    }

    @Test
    fun companyAndPositionOnOneLine_areSeparated() {
        val list = CvTextParser.parseExperiences(listOf("Developer tại Công ty ABC", "2020 - 2021"))
        assertEquals("Công ty ABC", list.single().company)
        assertEquals("Developer", list.single().position)
        assertEquals("01/2020", list.single().start)
        assertEquals("12/2021", list.single().end)
    }

    @Test
    fun labeledName_winsOverGuess() {
        val cv = CvTextParser.parse("CURRICULUM VITAE\nHọ và tên: Nguyễn Thảo Linh\nVị trí ứng tuyển: Lập trình Flutter")
        assertEquals("Nguyễn Thảo Linh", cv.fullName)
        assertEquals("Lập trình Flutter", cv.targetPosition)
    }

    @Test
    fun scannedPdf_withoutText_isRejected() {
        assertFalse(CvTextParser.hasReadableText("  \n \u000c 12 "))
        assertTrue(CvTextParser.hasReadableText(sampleCv))
    }

    @Test
    fun emptyText_givesEmptyDraftWithOneBlankRow() {
        val cv = CvTextParser.parse("")
        assertEquals("", cv.fullName)
        assertEquals(1, cv.educations.size)
        assertEquals(1, cv.experiences.size)
        assertTrue(cv.skills.isEmpty())
    }
}
