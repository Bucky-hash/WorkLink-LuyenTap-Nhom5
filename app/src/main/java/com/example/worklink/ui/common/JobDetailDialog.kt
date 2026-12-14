package com.example.worklink.ui.common

import android.content.Context
import com.example.worklink.R
import com.example.worklink.data.db.entity.JobEntity
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Xem nhanh nội dung một tin (Admin "Xem chi tiết" trước khi duyệt, Nhà tuyển dụng "Xem tin"). */
fun Context.showJobDetailDialog(job: JobEntity) {
    val notUpdated = getString(R.string.common_not_updated)
    MaterialAlertDialogBuilder(this)
        .setTitle(job.title)
        .setMessage(
            getString(
                R.string.job_dialog_body,
                job.company,
                jobLocationText(job),
                job.jobType,
                jobSalaryText(job),
                job.skills.joinToString(", ").ifEmpty { notUpdated },
                job.description.ifBlank { notUpdated },
                job.requirements.ifBlank { notUpdated }
            )
        )
        .setPositiveButton(R.string.common_close, null)
        .show()
}
