package com.example.worklink.data.util

import com.example.worklink.data.model.CvExperience
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** Tính số năm kinh nghiệm (làm tròn xuống) từ các mục kinh nghiệm dạng MM/yyyy. */
object ExperienceCalculator {

    private const val PATTERN = "MM/yyyy"

    fun years(experiences: List<CvExperience>, nowMillis: Long = System.currentTimeMillis()): Int {
        var months = 0L
        for (item in experiences) {
            val start = monthIndex(item.start) ?: continue
            val end = if (item.isCurrent) monthIndexOf(nowMillis) else monthIndex(item.end) ?: continue
            if (end > start) months += end - start
        }
        return (months / 12).toInt()
    }

    private fun monthIndex(text: String): Long? = try {
        val format = SimpleDateFormat(PATTERN, Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
        format.parse(text.trim())?.time?.let { monthIndexOf(it) }
    } catch (e: ParseException) {
        null
    }

    private fun monthIndexOf(millis: Long): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = millis }
        return cal.get(Calendar.YEAR) * 12L + cal.get(Calendar.MONTH)
    }
}
