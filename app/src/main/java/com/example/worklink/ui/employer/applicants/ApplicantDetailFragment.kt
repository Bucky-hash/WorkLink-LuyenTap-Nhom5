package com.example.worklink.ui.employer.applicants

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.setFragmentResult
import androidx.fragment.app.setFragmentResultListener
import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseFragment
import com.example.worklink.core.ext.simpleViewModelFactory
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
import com.example.worklink.databinding.FragmentApplicantDetailBinding
import com.example.worklink.ui.common.formatDateTime
import com.example.worklink.ui.employer.home.badgeBackground
import com.example.worklink.ui.employer.home.badgeTextColor
import com.example.worklink.ui.employer.home.labelRes
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** [Loaded.detail] null = hồ sơ / CV đã bị xóa. LiveData chưa phát giá trị = đang tải. */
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

    /** Flow của Room đổi sang LiveData để Fragment observe(viewLifecycleOwner) (Lecture 8). */
    val state: LiveData<Loaded> = source.map { Loaded(it) }.asLiveData()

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

/** Bên gửi (Lecture 7, Bước B): mở chi tiết một hồ sơ ứng tuyển. */
fun BaseFragment.openApplicantDetail(applicationId: Long) =
    sendAndOpen(bundleOf(ApplicantDetailFragment.KEY_APPLICATION_ID to applicationId))

/** Bên gửi: mở chi tiết một CV tìm được ở "Tìm ứng viên" (chưa ứng tuyển, chỉ xem). */
fun BaseFragment.openCvDetail(cvId: Long) =
    sendAndOpen(bundleOf(ApplicantDetailFragment.KEY_CV_ID to cvId))

/** Gửi Bundle lên FragmentManager bằng setFragmentResult() rồi mở màn chi tiết có Back Stack. */
private fun BaseFragment.sendAndOpen(bundle: Bundle) {
    setFragmentResult(ApplicantDetailFragment.REQUEST_KEY, bundle)
    openOnTop(ApplicantDetailFragment())
}

/**
 * Chi tiết ứng viên (Figma "Nhà tuyển dụng - Chi tiết ứng viên"): xem CV đầy đủ, Duyệt CV / Từ chối,
 * Đặt lịch phỏng vấn (tạo nhắc lịch D2), ghi chú nội bộ. Mở từ "Tìm ứng viên" (chỉ có CV) thì ẩn thao tác.
 * Nhận mã hồ sơ / mã CV qua Fragment Result API (Lecture 7): listener đăng ký trong onCreate().
 * Mã được lưu trong onSaveInstanceState vì kết quả chỉ giao một lần.
 */
class ApplicantDetailFragment : BaseFragment() {

    private var _binding: FragmentApplicantDetailBinding? = null
    private val binding get() = _binding!!

    private var applicationId = 0L
    private var cvId = 0L
    private val hasTarget get() = applicationId > 0 || cvId > 0

    private val viewModel by lazy {
        val c = requireContext().appContainer
        val appId = applicationId
        val cv = cvId
        ViewModelProvider(
            this,
            simpleViewModelFactory {
                ApplicantDetailViewModel(appId, cv, c.applicationRepository, c.cvRepository, c.interviewRepository)
            }
        )[ApplicantDetailViewModel::class.java]
    }

    private var noteFilled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applicationId = savedInstanceState?.getLong(KEY_APPLICATION_ID, 0L) ?: 0L
        cvId = savedInstanceState?.getLong(KEY_CV_ID, 0L) ?: 0L
        noteFilled = savedInstanceState != null

        // Lắng nghe kết quả ngay trong onCreate() để sẵn sàng đón dữ liệu (Lecture 7).
        setFragmentResultListener(REQUEST_KEY) { _, bundle ->
            applicationId = bundle.getLong(KEY_APPLICATION_ID, 0L)
            cvId = bundle.getLong(KEY_CV_ID, 0L)
            if (_binding != null) observeViewModel()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentApplicantDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.btnApplicantBack.setOnClickListener { closeDetail() }
        // Đã có mã (xoay màn hình): quan sát luôn. Lần đầu thì đợi Fragment Result.
        if (hasTarget) observeViewModel()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(KEY_APPLICATION_ID, applicationId)
        outState.putLong(KEY_CV_ID, cvId)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // BẮT BUỘC: giải phóng ViewBinding khi View bị hủy (Lecture 7)
    }

    private fun observeViewModel() {
        viewModel.state.observe(viewLifecycleOwner) { loaded ->
            val detail = loaded.detail
            if (detail == null) {
                toast(R.string.applicant_missing)
                closeDetail()
                return@observe
            }
            render(detail)
        }
    }

    private fun render(detail: ApplicantDetail) {
        val cv = detail.cv.cv
        val application = detail.application
        binding.tvDetailName.text = cv.fullName
        binding.tvDetailPosition.text = detail.job?.let { getString(R.string.applicant_applied_for, it.title) }
            ?: cv.targetPosition
        binding.tvDetailExperience.text = getString(R.string.applicant_experience_years, cv.experienceYears)
        binding.tvDetailContact.text =
            listOf(cv.email, cv.phone, cv.address, cv.website).filter { it.isNotBlank() }.joinToString("\n")
        bindAvatar(cv.avatarPath)

        val match = binding.tvDetailMatch
        val job = detail.job
        match.isVisible = job != null
        if (job != null) {
            match.text = getString(R.string.candidates_match, JobMatcher.score(detail.cv.toCandidateProfile(), job.toJobProfile()).total)
        }

        val status = binding.tvDetailStatus
        status.isVisible = application != null
        application?.let {
            status.setText(it.status.labelRes())
            status.setBackgroundResource(it.status.badgeBackground())
            status.setTextColor(ContextCompat.getColor(requireContext(), it.status.badgeTextColor()))
        }

        val chips = binding.cgDetailSkills
        chips.removeAllViews()
        detail.cv.skills.forEach { skill ->
            chips.addView(Chip(requireContext()).apply {
                text = skill.skill
                isClickable = false
                setChipBackgroundColorResource(R.color.wl_primary_light)
            })
        }

        setSection(binding.secDetailObjective, binding.secDetailObjectiveBody, cv.careerObjective)
        val current = getString(R.string.applicant_current)
        setSection(binding.secDetailEducation, binding.secDetailEducationBody, detail.cv.educations.joinToString("\n\n") {
            getString(R.string.applicant_edu_line, it.school, listOf(it.degree, it.major).filter(String::isNotBlank).joinToString(" "), it.start, it.end)
        })
        setSection(binding.secDetailExperience, binding.secDetailExperienceBody, detail.cv.experiences.joinToString("\n\n") {
            getString(R.string.applicant_exp_line, it.position, it.company, it.start, if (it.isCurrent) current else it.end) +
                if (it.description.isNotBlank()) "\n" + it.description else ""
        })
        setSection(binding.secDetailInterviews, binding.secDetailInterviewsBody, detail.interviews.joinToString("\n") {
            val mode = getString(if (it.mode == InterviewMode.ONLINE) R.string.interview_mode_online else R.string.interview_mode_onsite)
            val state = getString(
                when (it.status) {
                    InterviewStatus.SCHEDULED -> R.string.applicant_interview_scheduled
                    InterviewStatus.DONE -> R.string.applicant_interview_done
                    InterviewStatus.CANCELLED -> R.string.applicant_interview_cancelled
                }
            )
            getString(R.string.applicant_interview_line, requireContext().formatDateTime(it.startAt), mode, state)
        })

        // Không có hồ sơ ứng tuyển (mở từ Tìm ứng viên): chỉ xem CV.
        binding.llDetailActions.isVisible = application != null
        binding.llDetailNote.isVisible = application != null
        binding.tvDetailNoApplication.isVisible = application == null
        if (application == null) return

        val noteInput = binding.etDetailNote
        if (!noteFilled) {
            noteInput.setText(application.note)
            noteFilled = true
        }
        binding.tilDetailNote.setEndIconOnClickListener {
            viewModel.saveNote(application.id, noteInput.text?.toString().orEmpty())
            snack(R.string.applicant_note_saved)
        }

        val approve = binding.btnDetailApprove
        approve.isEnabled = application.status == ApplicationStatus.NEW
        approve.setOnClickListener {
            viewModel.setStatus(application.id, ApplicationStatus.CV_APPROVED)
            snack(R.string.applicant_approved_toast)
        }
        val reject = binding.btnDetailReject
        reject.isEnabled = application.status != ApplicationStatus.REJECTED
        reject.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.applicant_reject_title)
                .setMessage(getString(R.string.applicant_reject_message, cv.fullName))
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.applicant_reject) { _, _ ->
                    viewModel.setStatus(application.id, ApplicationStatus.REJECTED)
                    snack(R.string.applicant_rejected_toast)
                }
                .show()
        }
        val schedule = binding.btnDetailSchedule
        schedule.isEnabled = application.status != ApplicationStatus.REJECTED
        schedule.setOnClickListener {
            requireActivity().showScheduleInterview { startAt, mode, note ->
                viewModel.schedule(application.id, startAt, mode, note)
                snack(getString(R.string.schedule_done, requireContext().formatDateTime(startAt), getString(R.string.schedule_reminder_offsets)))
            }
        }
    }

    private fun setSection(section: View, body: TextView, text: String) {
        section.isVisible = text.isNotBlank()
        body.text = text
    }

    private fun bindAvatar(path: String?) {
        val file = path?.takeIf { it.startsWith("/") }?.let(::File)?.takeIf { it.exists() } ?: return
        binding.ivDetailAvatar.apply {
            setPadding(0, 0, 0, 0)
            imageTintList = null
            setImageURI(Uri.fromFile(file))
        }
    }

    companion object {
        /** Khóa định danh của Fragment Result (bên gửi và bên nhận dùng chung). */
        const val REQUEST_KEY = "APPLICANT_DETAIL_REQ"
        const val KEY_APPLICATION_ID = "APPLICATION_ID"
        const val KEY_CV_ID = "CV_ID"
    }
}
