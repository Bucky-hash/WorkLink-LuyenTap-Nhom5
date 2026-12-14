package com.example.worklink.ui.candidate

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.setFragmentResultListener
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseFragment
import com.example.worklink.core.ext.simpleViewModelFactory
import com.example.worklink.data.db.entity.ApplicationEntity
import com.example.worklink.data.db.entity.CvEntity
import com.example.worklink.data.db.entity.JobEntity
import com.example.worklink.data.match.JobMatcher
import com.example.worklink.data.match.toCandidateProfile
import com.example.worklink.data.match.toJobProfile
import com.example.worklink.data.repository.ApplicationRepository
import com.example.worklink.data.repository.ApplyResult
import com.example.worklink.data.repository.CompanyRepository
import com.example.worklink.data.repository.CvRepository
import com.example.worklink.data.repository.JobRepository
import com.example.worklink.databinding.FragmentCandidateJobDetailBinding
import com.example.worklink.ui.candidate.cv.CreateCvActivity
import com.example.worklink.ui.common.formatDate
import com.example.worklink.ui.common.jobLocationText
import com.example.worklink.ui.common.jobSalaryText
import com.example.worklink.ui.common.relativeTime
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import androidx.core.os.bundleOf
import androidx.fragment.app.setFragmentResult

data class JobDetailState(
    val job: JobEntity? = null,
    val isSaved: Boolean = false,
    val myApplication: ApplicationEntity? = null,
    val myCvs: List<CvEntity> = emptyList(),
    val matchScore: Int? = null
)

/** Chi tiết việc làm: tin, trạng thái lưu, hồ sơ đã nộp, các CV của tôi (để chọn khi ứng tuyển). */
class CandidateJobDetailViewModel(
    private val jobId: Long,
    private val jobRepository: JobRepository,
    private val applicationRepository: ApplicationRepository,
    cvRepository: CvRepository,
    private val companyRepository: CompanyRepository
) : ViewModel() {

    /** Room trả về Flow; asLiveData() đổi sang LiveData để Fragment observe(viewLifecycleOwner) (Lecture 8). */
    val state: LiveData<JobDetailState> = combine(
        jobRepository.observeJob(jobId),
        jobRepository.observeSavedJobIds(),
        applicationRepository.observeMineForJob(jobId),
        cvRepository.observeMyCvs(),
        cvRepository.observeMyLatest()
    ) { job, savedIds, application, cvs, latestCv ->
        val profile = latestCv?.toCandidateProfile()
        JobDetailState(
            job = job,
            isSaved = jobId in savedIds,
            myApplication = application,
            myCvs = cvs,
            matchScore = if (job != null && profile?.isUsable == true) {
                JobMatcher.score(profile, job.toJobProfile()).total
            } else null
        )
    }.asLiveData()

    /** Mô tả công ty (mục "Về chúng tôi"), lấy từ Hồ sơ công ty của nhà tuyển dụng. */
    private val _about = MutableLiveData<String?>()
    val about: LiveData<String?> get() = _about
    init {
        viewModelScope.launch {
            val job = jobRepository.findJob(jobId) ?: return@launch
            _about.value = companyRepository.findByEmployer(job.employerId)?.description?.takeIf { it.isNotBlank() }
        }
    }

    fun toggleSaved(onDone: (Boolean) -> Unit) {
        viewModelScope.launch { onDone(jobRepository.toggleSaved(jobId)) }
    }

    fun apply(cvId: Long, onDone: (ApplyResult) -> Unit) {
        viewModelScope.launch { onDone(applicationRepository.apply(jobId, cvId)) }
    }
}

/**
 * Bên gửi (Lecture 7, Bước B): đóng gói mã tin vào Bundle, gửi lên FragmentManager bằng
 * setFragmentResult(), rồi mở [CandidateJobDetailFragment] đè lên màn hiện tại (có Back Stack).
 */
fun BaseFragment.openJobDetail(jobId: Long) {
    setFragmentResult(
        CandidateJobDetailFragment.REQUEST_KEY,
        bundleOf(CandidateJobDetailFragment.KEY_JOB_ID to jobId)
    )
    openOnTop(CandidateJobDetailFragment())
}

/**
 * Chi tiết việc làm (Fragment). Mở đè lên tab Khám phá / Đã lưu / Ứng tuyển và lưu vào Back Stack.
 * Nhận mã tin qua Fragment Result API (Lecture 7, mục 5.1):
 *  - Bên gửi: setFragmentResult(REQUEST_KEY, bundleOf(KEY_JOB_ID to id)) rồi openOnTop(CandidateJobDetailFragment()).
 *  - Bên nhận (màn này): setFragmentResultListener(REQUEST_KEY) đăng ký trong onCreate().
 * Kết quả chỉ được giao một lần nên mã tin được lưu lại trong onSaveInstanceState để xoay màn hình không mất.
 */
class CandidateJobDetailFragment : BaseFragment() {

    private var _binding: FragmentCandidateJobDetailBinding? = null
    private val binding get() = _binding!!

    private var jobId = NO_ID

    /** Tạo khi đã biết mã tin; xoay màn hình thì ViewModelProvider trả lại đúng ViewModel cũ. */
    private val viewModel by lazy {
        val c = requireContext().appContainer
        val id = jobId
        ViewModelProvider(
            this,
            simpleViewModelFactory {
                CandidateJobDetailViewModel(id, c.jobRepository, c.applicationRepository, c.cvRepository, c.companyRepository)
            }
        )[CandidateJobDetailViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        jobId = savedInstanceState?.getLong(KEY_JOB_ID, NO_ID) ?: NO_ID

        // Lắng nghe kết quả ngay trong onCreate() để sẵn sàng đón dữ liệu (Lecture 7).
        setFragmentResultListener(REQUEST_KEY) { _, bundle ->
            jobId = bundle.getLong(KEY_JOB_ID, NO_ID)
            // Kết quả được giao khi Fragment đã STARTED, lúc đó View đã tạo xong.
            if (_binding != null) observeViewModel()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCandidateJobDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        with(binding) {
            btnCandidateDetailBack.setOnClickListener { closeDetail() }
            btnCandidateDetailBookmark.setOnClickListener { toggleSaved() }
            // Chat chưa làm: báo rõ đang phát triển.
            btnCandidateDetailChat.setOnClickListener { toast(R.string.chat_wip) }
            btnCandidateDetailApplyCv.setOnClickListener { onApplyClick() }
        }

        // Đã có mã tin (xoay màn hình): quan sát luôn. Lần đầu thì đợi Fragment Result.
        if (jobId != NO_ID) observeViewModel()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(KEY_JOB_ID, jobId)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // BẮT BUỘC: giải phóng ViewBinding khi View bị hủy (Lecture 7)
    }

    /** Quan sát LiveData với viewLifecycleOwner để đồng bộ vòng đời View của Fragment (Lecture 8). */
    private fun observeViewModel() {
        viewModel.state.observe(viewLifecycleOwner) { render(it) }
        viewModel.about.observe(viewLifecycleOwner) { about ->
            if (about != null) binding.tvCandidateDetailAboutContent.text = about
        }
    }

    private fun render(state: JobDetailState) {
        val context = requireContext()
        val job = state.job
        if (job == null) {
            // Tin đã bị xóa / ẩn trong lúc đang mở.
            toast(R.string.candidate_job_missing)
            closeDetail()
            return
        }
        with(binding) {
            tvCandidateDetailJobTitle.text = job.title
            tvCandidateDetailCompanyName.text = job.company
            tvCandidateDetailLocation.text = context.jobLocationText(job)
            tvCandidateDetailPostedTime.text = getString(R.string.time_posted, context.relativeTime(job.postedAt))
            tvCandidateDetailSource.text = state.matchScore
                ?.let { getString(R.string.candidate_detail_match, it) } ?: context.jobSalaryText(job)
            if (viewModel.about.value == null) {
                tvCandidateDetailAboutContent.text = job.description
            }
            tvCandidateDetailRequirementsContent.text = requirementsText(job)
            btnCandidateDetailBookmark.renderBookmark(state.isSaved)

            val application = state.myApplication
            btnCandidateDetailApplyCv.isEnabled = application == null
            btnCandidateDetailApplyCv.text = if (application == null) {
                getString(R.string.candidate_detail_apply_with_cv)
            } else {
                getString(R.string.candidate_apply_done, context.formatDate(application.appliedAt))
            }
        }
    }

    /** Lưu / bỏ lưu tin, Snackbar có nút HOÀN TÁC (Lecture 5). */
    private fun toggleSaved() {
        viewModel.toggleSaved { saved ->
            snack(
                if (saved) R.string.candidate_detail_saved_success else R.string.candidate_detail_unsaved_success,
                R.string.common_undo
            ) { viewModel.toggleSaved { } }
        }
    }

    /** Mức lương, hình thức, số lượng, hạn nộp + yêu cầu + kỹ năng + quyền lợi. */
    private fun requirementsText(job: JobEntity): String = buildString {
        val context = requireContext()
        val deadline = if (job.deadlineAt > 0) context.formatDate(job.deadlineAt) else getString(R.string.candidate_detail_no_deadline)
        append(getString(R.string.candidate_detail_summary, context.jobSalaryText(job), job.jobType, job.quantity, deadline))
        if (job.skills.isNotEmpty()) {
            append("\n\n").append(getString(R.string.candidate_detail_skills, job.skills.joinToString(", ")))
        }
        if (job.requirements.isNotBlank()) append("\n\n").append(job.requirements)
        if (job.benefits.isNotBlank()) append("\n\n").append(getString(R.string.candidate_detail_benefits, job.benefits))
    }

    /** Ứng tuyển: chưa có CV thì mời tạo CV; có thì chọn CV rồi tạo hồ sơ (bảng applications). */
    private fun onApplyClick() {
        val state = viewModel.state.value ?: return
        val job = state.job ?: return
        if (state.myApplication != null) return
        if (state.myCvs.isEmpty()) {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.candidate_apply_no_cv_title)
                .setMessage(R.string.candidate_apply_no_cv_message)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.candidate_apply_create_cv) { _, _ ->
                    startActivity(CreateCvActivity.newIntent(requireContext()))
                }
                .show()
            return
        }
        val labels = state.myCvs.map { cv -> cv.title.ifBlank { cv.fullName } }.toTypedArray()
        var selected = 0
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.candidate_apply_choose_cv)
            .setSingleChoiceItems(labels, selected) { _, which -> selected = which }
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.candidate_apply_confirm) { _, _ ->
                viewModel.apply(state.myCvs[selected].id) { result ->
                    when (result) {
                        is ApplyResult.Success -> snack(getString(R.string.candidate_apply_success, job.title))
                        is ApplyResult.Failure -> snack(result.messageRes)
                    }
                }
            }
            .show()
    }

    companion object {
        /** Khóa định danh của Fragment Result (bên gửi và bên nhận dùng chung). */
        const val REQUEST_KEY = "JOB_DETAIL_REQ"
        const val KEY_JOB_ID = "JOB_ID"
        private const val NO_ID = -1L
    }
}
