package com.example.worklink.ui.candidate

import android.content.Context
import com.example.worklink.R
import com.example.worklink.data.db.entity.JobEntity
import com.example.worklink.ui.common.jobLocationText
import com.example.worklink.ui.common.jobSalaryText
import com.example.worklink.ui.common.relativeTime

/**
 * Một thẻ việc làm ở các màn của Ứng viên (Khám phá, Đã lưu). Dữ liệu bất biến cho DiffUtil.
 * [badge]: dòng nhỏ ở thẻ — "Phù hợp 85%" khi có điểm gợi ý, ngược lại là mức lương.
 */
data class CandidateJobItem(
    val id: Long,
    val title: String,
    val company: String,
    val location: String,
    val postedTime: String,
    val badge: String,
    val isSaved: Boolean
)

fun JobEntity.toCandidateItem(context: Context, saved: Boolean, matchScore: Int? = null) = CandidateJobItem(
    id = id,
    title = title,
    company = company,
    location = context.jobLocationText(this),
    postedTime = context.relativeTime(postedAt),
    badge = matchScore?.let { context.getString(R.string.match_percent, it) } ?: context.jobSalaryText(this),
    isSaved = saved
)
