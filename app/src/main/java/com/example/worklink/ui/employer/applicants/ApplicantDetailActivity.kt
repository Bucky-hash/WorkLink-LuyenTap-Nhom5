package com.example.worklink.ui.employer.applicants

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseActivity
import com.example.worklink.core.ext.simpleViewModelFactory
import com.example.worklink.core.ext.toast
import com.example.worklink.data.match.JobMatcher
import com.example.worklink.data.match.toCandidateProfile
import com.example.worklink.data.match.toJobProfile
import com.example.worklink.data.model.ApplicantDetail
import com.example.worklink.data.model.ApplicationStatus
import com.example.worklink.data.model.InterviewMode
import com.example.worklink.data.model.InterviewStatus
import com.example.worklink.data.repository.ApplicationRepository
import com.example.worklink.data.repository.CvRepository
import com.example.worklink.data.repository.InterviewRepository
import com.example.worklink.ui.common.formatDateTime
import com.example.worklink.ui.employer.home.badgeBackground
import com.example.worklink.ui.employer.home.badgeTextColor
import com.example.worklink.ui.employer.home.labelRes
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** null trong [state] = đang tải; [Loaded.detail] null = hồ sơ / CV đã bị xóa. */
class ApplicantDetailViewModel(
    applicationId: Long,
    cvId: Long,
    private val applicationRepository: ApplicationRepository,
    cvRepository: CvRepository,
    private val interviewRepository: InterviewRepository
) : ViewModel() {

    data class Loaded(val detail: ApplicantDetail?)

    private val source: Flow<ApplicantDetail?> = if (applicationId > 0) {
        applicationRepository.observeDetail(applicationId)
    } else {
        cvRepository.observeCv(cvId).map { cv -> cv?.let { ApplicantDetail(null, it, null, emptyList()) } }
    }

    val state: StateFlow<Loaded?> = source.map { Loaded(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setStatus(applicationId: Long, status: ApplicationStatus) {
        viewModelScope.launch { applicationRepository.updateStatus(applicationId, status) }
    }

    fun saveNote(applicationId: Long, note: String) {
        viewModelScope.launch { applicationRepository.updateNote(applicationId, note) }
    }

    fun schedule(applicationId: Long, startAt: Long, mode: InterviewMode, note: String) {
        viewModelScope.launch { interviewRepository.schedule(applicationId, startAt, mode, note) }
    }
}

/**
 * Chi tiết ứng viên (Figma "Nhà tuyển dụng - Chi tiết ứng viên"): xem CV đầy đủ, Duyệt CV / Từ chối,
 * Đặt lịch phỏng vấn (tạo nhắc lịch D2), ghi chú nội bộ. Mở từ "Tìm ứng viên" (chỉ có CV) thì ẩn thao tác.
 */
class ApplicantDetailActivity : BaseActivity() {

    private val viewModel by lazy {
        val c = appContainer
        val applicationId = intent.getLongExtra(EXTRA_APPLICATION_ID, 0L)
        val cvId = intent.getLongExtra(EXTRA_CV_ID, 0L)
        ViewModelProvider(
            this,
            simpleViewModelFactory {
                ApplicantDetailViewModel(applicationId, cvId, c.applicationRepository, c.cvRepository, c.interviewRepository)
            }
        )[ApplicantDetailViewModel::class.java]
    }

    private var noteFilled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_applicant_detail)
        noteFilled = savedInstanceState != null
        findViewById<View>(R.id.btn_applicant_back).setOnClickListener { finish() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { loaded ->
                    if (loaded == null) return@collect
                    val detail = loaded.detail
                    if (detail == null) {
                        toast(R.string.applicant_missing)
                        finish()
                        return@collect
                    }
                    render(detail)
                }
            }
        }
    }

    private fun render(detail: ApplicantDetail) {
        val cv = detail.cv.cv
        val application = detail.application
        findViewById<TextView>(R.id.tv_detail_name).text = cv.fullName
        findViewById<TextView>(R.id.tv_detail_position).text = detail.job?.let { getString(R.string.applicant_applied_for, it.title) }
            ?: cv.targetPosition
        findViewById<TextView>(R.id.tv_detail_experience).text = getString(R.string.applicant_experience_years, cv.experienceYears)
        findViewById<TextView>(R.id.tv_detail_contact).text =
            listOf(cv.email, cv.phone, cv.address, cv.website).filter { it.isNotBlank() }.joinToString("\n")
        bindAvatar(cv.avatarPath)

        val match = findViewById<TextView>(R.id.tv_detail_match)
        val job = detail.job
        match.isVisible = job != null
        if (job != null) {
            match.text = getString(R.string.candidates_match, JobMatcher.score(detail.cv.toCandidateProfile(), job.toJobProfile()).total)
        }

        val status = findViewById<TextView>(R.id.tv_detail_status)
        status.isVisible = application != null
        application?.let {
            status.setText(it.status.labelRes())
            status.setBackgroundResource(it.status.badgeBackground())
            status.setTextColor(ContextCompat.getColor(this, it.status.badgeTextColor()))
        }

        val chips = findViewById<ChipGroup>(R.id.cg_detail_skills)
        chips.removeAllViews()
        detail.cv.skills.forEach { skill ->
            chips.addView(Chip(this).apply {
                text = skill.skill
                isClickable = false
                setChipBackgroundColorResource(R.color.wl_primary_light)
            })
        }

        setSection(R.id.sec_detail_objective, R.id.sec_detail_objective_body, cv.careerObjective)
        val current = getString(R.string.applicant_current)
        setSection(R.id.sec_detail_education, R.id.sec_detail_education_body, detail.cv.educations.joinToString("\n\n") {
            getString(R.string.applicant_edu_line, it.school, listOf(it.degree, it.major).filter(String::isNotBlank).joinToString(" "), it.start, it.end)
        })
        setSection(R.id.sec_detail_experience, R.id.sec_detail_experience_body, detail.cv.experiences.joinToString("\n\n") {
            getString(R.string.applicant_exp_line, it.position, it.company, it.start, if (it.isCurrent) current else it.end) +
                if (it.description.isNotBlank()) "\n" + it.description else ""
        })
        setSection(R.id.sec_detail_interviews, R.id.sec_detail_interviews_body, detail.interviews.joinToString("\n") {
            val mode = getString(if (it.mode == InterviewMode.ONLINE) R.string.interview_mode_online else R.string.interview_mode_onsite)
            val state = getString(
                when (it.status) {
                    InterviewStatus.SCHEDULED -> R.string.applicant_interview_scheduled
                    InterviewStatus.DONE -> R.string.applicant_interview_done
                    InterviewStatus.CANCELLED -> R.string.applicant_interview_cancelled
                }
            )
            getString(R.string.applicant_interview_line, formatDateTime(it.startAt), mode, state)
        })

        // Không có hồ sơ ứng tuyển (mở từ Tìm ứng viên): chỉ xem CV.
        findViewById<View>(R.id.ll_detail_actions).isVisible = application != null
        findViewById<View>(R.id.ll_detail_note).isVisible = application != null
        findViewById<View>(R.id.tv_detail_no_application).isVisible = application == null
        if (application == null) return

        val noteInput = findViewById<TextInputEditText>(R.id.et_detail_note)
        if (!noteFilled) {
            noteInput.setText(application.note)
            noteFilled = true
        }
        findViewById<TextInputLayout>(R.id.til_detail_note).setEndIconOnClickListener {
            viewModel.saveNote(application.id, noteInput.text?.toString().orEmpty())
            toast(R.string.applicant_note_saved)
        }

        val approve = findViewById<View>(R.id.btn_detail_approve)
        approve.isEnabled = application.status == ApplicationStatus.NEW
        approve.setOnClickListener {
            viewModel.setStatus(application.id, ApplicationStatus.CV_APPROVED)
            toast(R.string.applicant_approved_toast)
        }
        val reject = findViewById<View>(R.id.btn_detail_reject)
        reject.isEnabled = application.status != ApplicationStatus.REJECTED
        reject.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.applicant_reject_title)
                .setMessage(getString(R.string.applicant_reject_message, cv.fullName))
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.applicant_reject) { _, _ ->
                    viewModel.setStatus(application.id, ApplicationStatus.REJECTED)
                    toast(R.string.applicant_rejected_toast)
                }
                .show()
        }
        val schedule = findViewById<View>(R.id.btn_detail_schedule)
        schedule.isEnabled = application.status != ApplicationStatus.REJECTED
        schedule.setOnClickListener {
            showScheduleInterview { startAt, mode, note ->
                viewModel.schedule(application.id, startAt, mode, note)
                toast(getString(R.string.schedule_done, formatDateTime(startAt), getString(R.string.schedule_reminder_offsets)))
            }
        }
    }

    private fun setSection(sectionId: Int, bodyId: Int, text: String) {
        findViewById<View>(sectionId).isVisible = text.isNotBlank()
        findViewById<TextView>(bodyId).text = text
    }

    private fun bindAvatar(path: String?) {
        val file = path?.takeIf { it.startsWith("/") }?.let(::File)?.takeIf { it.exists() } ?: return
        findViewById<ImageView>(R.id.iv_detail_avatar).apply {
            setPadding(0, 0, 0, 0)
            imageTintList = null
            setImageURI(Uri.fromFile(file))
        }
    }

    companion object {
        private const val EXTRA_APPLICATION_ID = "application_id"
        private const val EXTRA_CV_ID = "cv_id"

        fun forApplication(context: Context, applicationId: Long): Intent =
            Intent(context, ApplicantDetailActivity::class.java).putExtra(EXTRA_APPLICATION_ID, applicationId)

        fun forCv(context: Context, cvId: Long): Intent =
            Intent(context, ApplicantDetailActivity::class.java).putExtra(EXTRA_CV_ID, cvId)
    }
}
