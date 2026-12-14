package com.example.worklink.ui.employer.applicants

import android.widget.RadioGroup
import android.widget.TextView
import androidx.fragment.app.FragmentActivity
import com.example.worklink.R
import com.example.worklink.core.ext.toast
import com.example.worklink.data.model.InterviewMode
import com.example.worklink.ui.common.formatDateTime
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import java.util.Calendar
import java.util.TimeZone

/**
 * Đặt lịch phỏng vấn: chọn ngày -> chọn giờ -> hình thức + ghi chú -> [onPicked].
 * Giờ phải ở tương lai. Giờ mặc định = 30 phút nữa (tiện demo nhắc lịch 15 phút).
 */
fun FragmentActivity.showScheduleInterview(onPicked: (startAt: Long, mode: InterviewMode, note: String) -> Unit) {
    val defaultTime = Calendar.getInstance().apply { add(Calendar.MINUTE, DEFAULT_OFFSET_MINUTES) }
    val datePicker = MaterialDatePicker.Builder.datePicker()
        .setTitleText(R.string.schedule_pick_date)
        .setSelection(MaterialDatePicker.todayInUtcMilliseconds())
        .setCalendarConstraints(
            CalendarConstraints.Builder().setValidator(DateValidatorPointForward.now()).build()
        )
        .build()
    datePicker.addOnPositiveButtonClickListener { utcDay ->
        val timePicker = MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setHour(defaultTime.get(Calendar.HOUR_OF_DAY))
            .setMinute(defaultTime.get(Calendar.MINUTE))
            .setTitleText(R.string.schedule_pick_time)
            .build()
        timePicker.addOnPositiveButtonClickListener {
            // MaterialDatePicker trả 00:00 UTC của ngày đã chọn: đổi sang giờ máy.
            val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcDay }
            val startAt = Calendar.getInstance().apply {
                clear()
                set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH),
                    timePicker.hour, timePicker.minute)
            }.timeInMillis
            if (startAt <= System.currentTimeMillis()) {
                toast(R.string.schedule_error_past)
                return@addOnPositiveButtonClickListener
            }
            askModeAndNote(startAt, onPicked)
        }
        timePicker.show(supportFragmentManager, TAG_TIME)
    }
    datePicker.show(supportFragmentManager, TAG_DATE)
}

private fun FragmentActivity.askModeAndNote(startAt: Long, onPicked: (Long, InterviewMode, String) -> Unit) {
    val content = layoutInflater.inflate(R.layout.dialog_schedule_interview, null)
    content.findViewById<TextView>(R.id.tv_schedule_time).text = formatDateTime(startAt)
    MaterialAlertDialogBuilder(this)
        .setTitle(R.string.schedule_title)
        .setView(content)
        .setNegativeButton(R.string.common_cancel, null)
        .setPositiveButton(R.string.schedule_confirm) { _, _ ->
            val mode = if (content.findViewById<RadioGroup>(R.id.rg_schedule_mode).checkedRadioButtonId == R.id.rb_schedule_onsite) {
                InterviewMode.ONSITE
            } else {
                InterviewMode.ONLINE
            }
            val note = content.findViewById<TextInputEditText>(R.id.et_schedule_note).text?.toString().orEmpty()
            onPicked(startAt, mode, note)
        }
        .show()
}

private const val DEFAULT_OFFSET_MINUTES = 30
private const val TAG_DATE = "schedule_date"
private const val TAG_TIME = "schedule_time"
