package com.example.worklink.ui.common

import android.content.Context
import com.example.worklink.R
import com.example.worklink.data.db.entity.JobEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Định dạng hiển thị dùng chung (chữ lấy từ strings_common.xml). */

private const val MINUTE = 60_000L
private const val HOUR = 60 * MINUTE
private const val DAY = 24 * HOUR
private const val MILLION = 1_000_000L
private const val RELATIVE_DAYS_LIMIT = 7

private val VI = Locale("vi", "VN")

/** "Vừa xong", "5 phút trước", "3 giờ trước", "2 ngày trước"; quá 7 ngày thì ghi ngày. */
fun Context.relativeTime(millis: Long, now: Long = System.currentTimeMillis()): String {
    val diff = (now - millis).coerceAtLeast(0)
    return when {
        diff < MINUTE -> getString(R.string.time_just_now)
        diff < HOUR -> getString(R.string.time_minutes_ago, (diff / MINUTE).toInt())
        diff < DAY -> getString(R.string.time_hours_ago, (diff / HOUR).toInt())
        diff < RELATIVE_DAYS_LIMIT * DAY -> getString(R.string.time_days_ago, (diff / DAY).toInt())
        else -> formatDate(millis)
    }
}

fun Context.formatDate(millis: Long): String =
    SimpleDateFormat(getString(R.string.pattern_date), VI).format(Date(millis))

fun Context.formatTime(millis: Long): String =
    SimpleDateFormat(getString(R.string.pattern_time), VI).format(Date(millis))

fun Context.formatDateTime(millis: Long): String =
    SimpleDateFormat(getString(R.string.pattern_date_time), VI).format(Date(millis))

/** Lương VND -> "15 - 22 triệu" / "Từ 15 triệu" / "Thỏa thuận". */
fun Context.salaryText(min: Long, max: Long): String = when {
    min <= 0 && max <= 0 -> getString(R.string.salary_negotiable)
    max <= 0 || max <= min -> getString(R.string.salary_from_million, (min / MILLION).toInt())
    else -> getString(R.string.salary_range_million, (min / MILLION).toInt(), (max / MILLION).toInt())
}

fun Context.jobLocationText(job: JobEntity): String =
    if (job.isRemote) getString(R.string.location_remote_suffix, job.location) else job.location

fun Context.jobSalaryText(job: JobEntity): String = salaryText(job.salaryMin, job.salaryMax)
