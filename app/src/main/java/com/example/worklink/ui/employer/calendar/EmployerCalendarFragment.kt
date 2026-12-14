package com.example.worklink.ui.employer.calendar

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.core.view.isVisible
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseFragment
import com.example.worklink.core.ext.simpleViewModelFactory
import com.example.worklink.data.db.dao.InterviewRow
import com.example.worklink.data.model.InterviewMode
import com.example.worklink.data.model.InterviewStatus
import com.example.worklink.data.repository.InterviewRepository
import com.example.worklink.ui.common.formatDate
import com.example.worklink.ui.common.formatTime
import com.example.worklink.ui.employer.applicants.openApplicantDetail
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import android.view.ViewGroup
import com.example.worklink.databinding.FragmentEmployerCalendarBinding
import com.example.worklink.databinding.ItemCalendarDayBinding
import com.example.worklink.databinding.ItemCalendarInterviewBinding
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData

data class CalendarState(
    val loaded: Boolean = false,
    /** 00:00 của ngày đang chọn (giờ máy). */
    val selectedDay: Long = 0,
    val all: List<InterviewRow> = emptyList()
) {
    fun onDay(dayStart: Long) = all.filter { it.startAt >= dayStart && it.startAt < dayStart + DAY_MS }

    companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}

class EmployerCalendarViewModel(private val repository: InterviewRepository) : ViewModel() {

    private val selectedDay = MutableStateFlow(startOfDay(System.currentTimeMillis()))

    val state: LiveData<CalendarState> = combine(repository.observeEmployerSchedule(), selectedDay) { rows, day ->
        CalendarState(loaded = true, selectedDay = day, all = rows)
    }.asLiveData()

    fun select(day: Long) { selectedDay.value = startOfDay(day) }
    fun shiftWeek(weeks: Int) { selectedDay.value = selectedDay.value + weeks * 7 * CalendarState.DAY_MS }
    fun today() { selectedDay.value = startOfDay(System.currentTimeMillis()) }
    fun cancel(id: Long) { viewModelScope.launch { repository.cancel(id) } }
    fun markDone(id: Long) { viewModelScope.launch { repository.markDone(id) } }

    companion object {
        fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}

/** Tab "Lịch" của Nhà tuyển dụng (Figma "Lịch phỏng vấn"): đọc bảng interviews, bấm một buổi để xem / hủy. */
class EmployerCalendarFragment : BaseFragment() {

    private var _binding: FragmentEmployerCalendarBinding? = null
    private val binding get() = _binding!!

    private val viewModel by lazy {
        val repo = requireContext().appContainer.interviewRepository
        ViewModelProvider(this, simpleViewModelFactory { EmployerCalendarViewModel(repo) })[EmployerCalendarViewModel::class.java]
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentEmployerCalendarBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.btnCalendarToday.setOnClickListener { viewModel.today() }
        binding.btnCalendarPrev.setOnClickListener { viewModel.shiftWeek(-1) }
        binding.btnCalendarNext.setOnClickListener { viewModel.shiftWeek(1) }

        viewModel.state.observe(viewLifecycleOwner) { if (it.loaded) render(it) }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // BẮT BUỘC: giải phóng ViewBinding khi View bị hủy (Lecture 7)
    }

    private fun render(state: CalendarState) {
        val context = requireContext()
        // Tuần bắt đầu từ Thứ Hai.
        val cal = Calendar.getInstance().apply {
            timeInMillis = state.selectedDay
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            if (timeInMillis > state.selectedDay) add(Calendar.DAY_OF_MONTH, -7)
        }
        val weekStart = EmployerCalendarViewModel.startOfDay(cal.timeInMillis)
        val selected = Calendar.getInstance().apply { timeInMillis = state.selectedDay }
        binding.tvCalendarMonth.text =
            getString(R.string.calendar_month, selected.get(Calendar.MONTH) + 1, selected.get(Calendar.YEAR))
        val dayMonth = SimpleDateFormat(DAY_MONTH_PATTERN, Locale.getDefault())
        binding.tvCalendarWeek.text = getString(
            R.string.calendar_week_range,
            dayMonth.format(Date(weekStart)),
            dayMonth.format(Date(weekStart + 6 * CalendarState.DAY_MS))
        )

        val weekdays = resources.getStringArray(R.array.calendar_weekdays)
        val days = binding.llCalendarDays
        days.removeAllViews()
        val inflater = LayoutInflater.from(context)
        for (i in 0 until 7) {
            val day = EmployerCalendarViewModel.startOfDay(weekStart + i * CalendarState.DAY_MS + HALF_DAY_MS)
            val cell = ItemCalendarDayBinding.inflate(inflater, days, false)
            cell.tvDayWeekday.text = weekdays[i]
            cell.tvDayNumber.text =
                Calendar.getInstance().apply { timeInMillis = day }.get(Calendar.DAY_OF_MONTH).toString()
            cell.vDayDot.visibility =
                if (state.onDay(day).isNotEmpty()) View.VISIBLE else View.INVISIBLE
            cell.root.isSelected = day == state.selectedDay
            cell.root.setOnClickListener { viewModel.select(day) }
            days.addView(cell.root)
        }

        val list = state.onDay(state.selectedDay)
        binding.tvCalendarSelected.text = context.formatDate(state.selectedDay)
        binding.tvCalendarCount.text = getString(R.string.calendar_day_count, list.size)
        binding.tvCalendarEmpty.isVisible = list.isEmpty()
        val container = binding.llCalendarList
        container.removeAllViews()
        list.forEach { row ->
            val item = ItemCalendarInterviewBinding.inflate(inflater, container, false)
            item.tvInterviewTime.text = context.formatTime(row.startAt)
            item.tvInterviewCandidate.text = row.candidateName
            item.tvInterviewJob.text = row.jobTitle
            val mode = getString(if (row.mode == InterviewMode.ONLINE) R.string.interview_mode_online else R.string.interview_mode_onsite)
            val status = getString(
                if (row.status == InterviewStatus.DONE) R.string.applicant_interview_done else R.string.applicant_interview_scheduled
            )
            item.tvInterviewMode.text = getString(R.string.candidate_job_meta, mode, status)
            item.root.setOnClickListener { showActions(row) }
            container.addView(item.root)
        }
    }

    private fun showActions(row: InterviewRow) {
        val actions = arrayOf(
            getString(R.string.calendar_action_view),
            getString(R.string.calendar_action_done),
            getString(R.string.calendar_action_cancel)
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(row.candidateName)
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> openApplicantDetail(row.applicationId)
                    1 -> viewModel.markDone(row.interviewId)
                    2 -> {
                        viewModel.cancel(row.interviewId)
                        snack(R.string.calendar_cancelled)
                    }
                }
            }
            .show()
    }

    private companion object {
        const val DAY_MONTH_PATTERN = "dd/MM"
        /** Cộng nửa ngày rồi lấy 00:00 để không lệch ngày khi đổi giờ mùa hè. */
        const val HALF_DAY_MS = 12 * 60 * 60 * 1000L
    }
}
