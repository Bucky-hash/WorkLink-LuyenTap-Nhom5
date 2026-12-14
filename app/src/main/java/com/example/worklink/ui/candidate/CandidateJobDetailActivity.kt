package com.example.worklink.ui.candidate

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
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
import com.example.worklink.ui.candidate.cv.CreateCvActivity
import com.example.worklink.ui.common.formatDate
import com.example.worklink.ui.common.jobLocationText
import com.example.worklink.ui.common.jobSalaryText
import com.example.worklink.ui.common.relativeTime
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class JobDetailState(
    val loaded: Boolean = false,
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

    val state: StateFlow<JobDetailState> = combine(
        jobRepository.observeJob(jobId),
        jobRepository.observeSavedJobIds(),
        applicationRepository.observeMineForJob(jobId),
        cvRepository.observeMyCvs(),
        cvRepository.observeMyLatest()
    ) { job, savedIds, application, cvs, latestCv ->
        val profile = latestCv?.toCandidateProfile()
        JobDetailState(
            loaded = true,
            job = job,
            isSaved = jobId in savedIds,
            myApplication = application,
            myCvs = cvs,
            matchScore = if (job != null && profile?.isUsable == true) {
                JobMatcher.score(profile, job.toJobProfile()).total
            } else null
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), JobDetailState())

    /** Mô tả công ty (mục "Về chúng tôi"), lấy từ Hồ sơ công ty của nhà tuyển dụng. */
    val about = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            val job = jobRepository.findJob(jobId) ?: return@launch
            about.value = companyRepository.findByEmployer(job.employerId)?.description?.takeIf { it.isNotBlank() }
        }
    }

    fun toggleSaved(onDone: (Boolean) -> Unit) {
        viewModelScope.launch { onDone(jobRepository.toggleSaved(jobId)) }
    }

    fun apply(cvId: Long, onDone: (ApplyResult) -> Unit) {
        viewModelScope.launch { onDone(applicationRepository.apply(jobId, cvId)) }
    }
}

/** Chi tiết việc làm. Mở từ Khám phá / Đã lưu / Đã ứng tuyển bằng [newIntent]; Back quay về đúng tab đó. */
class CandidateJobDetailActivity : BaseActivity() {

    private val viewModel by lazy {
        val c = appContainer
        val jobId = intent.getLongExtra(EXTRA_JOB_ID, -1L)
        ViewModelProvider(
            this,
            simpleViewModelFactory {
                CandidateJobDetailViewModel(jobId, c.jobRepository, c.applicationRepository, c.cvRepository, c.companyRepository)
            }
        )[CandidateJobDetailViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_candidate_job_detail)

        findViewById<ImageButton>(R.id.btn_candidate_detail_back).setOnClickListener { finish() }
        findViewById<ImageButton>(R.id.btn_candidate_detail_bookmark).setOnClickListener {
            viewModel.toggleSaved { saved ->
                toast(if (saved) R.string.candidate_detail_saved_success else R.string.candidate_detail_unsaved_success)
            }
        }
        // Chat chưa làm: báo rõ đang phát triển.
        findViewById<ImageButton>(R.id.btn_candidate_detail_chat).setOnClickListener { toast(R.string.chat_wip) }
        findViewById<Button>(R.id.btn_candidate_detail_apply_cv).setOnClickListener { onApplyClick() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect(::render) }
                launch {
                    viewModel.about.collect { about ->
                        if (about != null) findViewById<TextView>(R.id.tv_candidate_detail_about_content).text = about
                    }
                }
            }
        }
    }

    private fun render(state: JobDetailState) {
        if (!state.loaded) return
        val job = state.job
        if (job == null) {
            // Tin đã bị xóa / ẩn trong lúc đang mở.
            toast(R.string.candidate_job_missing)
            finish()
            return
        }
        findViewById<TextView>(R.id.tv_candidate_detail_job_title).text = job.title
        findViewById<TextView>(R.id.tv_candidate_detail_company_name).text = job.company
        findViewById<TextView>(R.id.tv_candidate_detail_location).text = jobLocationText(job)
        findViewById<TextView>(R.id.tv_candidate_detail_posted_time).text =
            getString(R.string.time_posted, relativeTime(job.postedAt))
        findViewById<TextView>(R.id.tv_candidate_detail_source).text = state.matchScore
            ?.let { getString(R.string.candidate_detail_match, it) } ?: jobSalaryText(job)
        if (viewModel.about.value == null) {
            findViewById<TextView>(R.id.tv_candidate_detail_about_content).text = job.description
        }
        findViewById<TextView>(R.id.tv_candidate_detail_requirements_content).text = requirementsText(job)
        findViewById<ImageButton>(R.id.btn_candidate_detail_bookmark).renderBookmark(state.isSaved)

        val applyButton = findViewById<Button>(R.id.btn_candidate_detail_apply_cv)
        val application = state.myApplication
        applyButton.isEnabled = application == null
        applyButton.text = if (application == null) {
            getString(R.string.candidate_detail_apply_with_cv)
        } else {
            getString(R.string.candidate_apply_done, formatDate(application.appliedAt))
        }
    }

    /** Mức lương, hình thức, số lượng, hạn nộp + yêu cầu + kỹ năng + quyền lợi. */
    private fun requirementsText(job: JobEntity): String = buildString {
        val deadline = if (job.deadlineAt > 0) formatDate(job.deadlineAt) else getString(R.string.candidate_detail_no_deadline)
        append(getString(R.string.candidate_detail_summary, jobSalaryText(job), job.jobType, job.quantity, deadline))
        if (job.skills.isNotEmpty()) {
            append("\n\n").append(getString(R.string.candidate_detail_skills, job.skills.joinToString(", ")))
        }
        if (job.requirements.isNotBlank()) append("\n\n").append(job.requirements)
        if (job.benefits.isNotBlank()) append("\n\n").append(getString(R.string.candidate_detail_benefits, job.benefits))
    }

    /** Ứng tuyển: chưa có CV thì mời tạo CV; có thì chọn CV rồi tạo hồ sơ (bảng applications). */
    private fun onApplyClick() {
        val state = viewModel.state.value
        val job = state.job ?: return
        if (state.myApplication != null) return
        if (state.myCvs.isEmpty()) {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.candidate_apply_no_cv_title)
                .setMessage(R.string.candidate_apply_no_cv_message)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.candidate_apply_create_cv) { _, _ ->
                    startActivity(CreateCvActivity.newIntent(this))
                }
                .show()
            return
        }
        val labels = state.myCvs.map { cv -> cv.title.ifBlank { cv.fullName } }.toTypedArray()
        var selected = 0
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.candidate_apply_choose_cv)
            .setSingleChoiceItems(labels, selected) { _, which -> selected = which }
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.candidate_apply_confirm) { _, _ ->
                viewModel.apply(state.myCvs[selected].id) { result ->
                    when (result) {
                        is ApplyResult.Success -> toast(getString(R.string.candidate_apply_success, job.title))
                        is ApplyResult.Failure -> toast(result.messageRes)
                    }
                }
            }
            .show()
    }

    companion object {
        private const val EXTRA_JOB_ID = "extra_job_id"

        fun newIntent(context: Context, jobId: Long): Intent =
            Intent(context, CandidateJobDetailActivity::class.java).putExtra(EXTRA_JOB_ID, jobId)
    }
}
