package com.example.worklink.data.util

import java.text.Normalizer
import java.util.Locale

private val COMBINING_MARKS = Regex("\\p{InCombiningDiacriticalMarks}+")

/**
 * Chuẩn hóa để tìm kiếm / so khớp: chữ thường, bỏ dấu tiếng Việt, đ -> d.
 * "Lập trình viên Đà Nẵng" -> "lap trinh vien da nang". Kotlin thuần, dùng được trong unit test.
 */
fun String.foldForSearch(): String =
    Normalizer.normalize(lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(COMBINING_MARKS, "")
        .replace('đ', 'd')
