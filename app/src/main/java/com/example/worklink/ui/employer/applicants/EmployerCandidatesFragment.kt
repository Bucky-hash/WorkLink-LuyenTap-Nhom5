package com.example.worklink.ui.employer.applicants

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseActivity
import com.example.worklink.core.base.BaseFragment
import com.example.worklink.core.ext.simpleViewModelFactory
import com.example.worklink.data.db.entity.JobEntity
import com.example.worklink.data.model.ApplicantItem
import com.example.worklink.data.model.ApplicationStatus
import com.example.worklink.data.model.CandidateMatch
import com.example.worklink.data.model.CandidateSearchFilter
import com.example.worklink.data.model.InterviewMode
import com.example.worklink.data.repository.ApplicationRepository
import com.example.worklink.data.repository.CvRepository
import com.example.worklink.data.repository.InterviewRepository
import com.example.worklink.data.repository.JobRepository
import com.example.worklink.data.util.foldForSearch
import com.example.worklink.ui.common.formatDateTime
import com.example.worklink.ui.common.relativeTime
import com.example.worklink.ui.employer.home.badgeBackground
import com.example.worklink.ui.employer.home.badgeTextColor
import com.example.worklink.ui.employer.home.labelRes
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Một dòng trong danh sách: hồ sơ ứng tuyển hoặc CV tìm được (D4). */
sealed interface CandidateRow {
    data class Applied(val item: ApplicantItem) : CandidateRow
    data class Found(val match: CandidateMatch) : CandidateRow
}

@OptIn(ExperimentalCoroutinesApi::class)
class EmployerCandidatesViewModel(
    private val applicationRepository: ApplicationRepository,
    cvRepository: CvRepository,
    jobRepository: JobRepository,
    private val interviewRepository: InterviewRepository,
    fixedJobId: Long
) : ViewModel() {

    val searchMode = MutableStateFlow(false)
    val jobId = MutableStateFlow(fixedJobId)
    val stage = MutableStateFlow<ApplicationStatus?>(null)
    private val query = MutableStateFlow("")
    val searchFilter = MutableStateFlow(CandidateSearchFilter())

    val myJobs: StateFlow<List<JobEntity>> = jobRepository.observeMyJobs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Hồ sơ ứng tuyển vào tin của tôi, lọc theo tin / giai đoạn / từ khóa. */
    val applied: StateFlow<List<ApplicantItem>?> = combine(
        jobId.flatMapLatest { applicationRepository.observeForMyJobs(it) }, stage, query
    ) { items, s, q ->
        val k = q.trim().foldForSearch()
        items.filter { item ->
            (s == null || item.status == s) &&
                (k.isEmpty() || item.name.foldForSearch().contains(k) ||
                    item.position.foldForSearch().contains(k) || item.jobTitle.foldForSearch().contains(k))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** D4: CV công khai khớp bộ lọc, đã xếp theo mức khớp. */
    val found: StateFlow<List<CandidateMatch>?> = searchFilter
        .flatMapLatest { cvRepository.searchCandidates(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setQuery(value: String) { query.value = value }

    /** Điền bộ lọc tìm ứng viên từ yêu cầu của một tin (kỹ năng, vị trí, địa điểm). */
    fun fillSearchFromJob(job: JobEntity) {
        searchFilter.value = CandidateSearchFilter(
            skills = job.skills, position = "", location = job.location, minYears = 0
        )
    }

    fun approve(applicationId: Long) {
        viewModelScope.launch { applicationRepository.updateStatus(applicationId, ApplicationStatus.CV_APPROVED) }
    }

    fun schedule(applicationId: Long, startAt: Long, mode: InterviewMode, note: String) {
        viewModelScope.launch { interviewRepository.schedule(applicationId, startAt, mode, note) }
    }
}

/**
 * Tab "Ứng viên" của Nhà tuyển dụng (Figma "Quản lý ứng viên"):
 *  - Hồ sơ ứng tuyển: lọc theo tin, giai đoạn, từ khóa; mỗi hồ sơ có điểm khớp CV - tin.
 *  - Tìm ứng viên (D4): tìm trong cvs + cv_skills theo kỹ năng / vị trí / địa điểm / số năm KN,
 *    chỉ CV cho phép nhà tuyển dụng xem, xếp theo mức khớp.
 * Mở với [ARG_JOB_ID] (từ "Quản lý bài đăng") thì cố định một tin, ẩn phần chuyển chế độ.
 */
class EmployerCandidatesFragment : BaseFragment(R.layout.fragment_employer_candidates) {

    private val fixedJobId by lazy { arguments?.getLong(ARG_JOB_ID) ?: 0L }

    private val viewModel by lazy {
        val c = requireContext().appContainer
        val jobId = fixedJobId
        ViewModelProvider(
            this,
            simpleViewModelFactory {
                EmployerCandidatesViewModel(c.applicationRepository, c.cvRepository, c.jobRepository, c.interviewRepository, jobId)
            }
        )[EmployerCandidatesViewModel::class.java]
    }

    private lateinit var adapter: CandidateAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val fixed = fixedJobId > 0

        view.findViewById<View>(R.id.tv_candidates_back).apply {
            isVisible = fixed
            setOnClickListener { requireActivity().finish() }
        }
        arguments?.getString(ARG_JOB_TITLE)?.let { view.findViewById<TextView>(R.id.tv_candidates_title).text = it }
        view.findViewById<View>(R.id.ll_candidates_modes).isVisible = !fixed

        val modeApplied = view.findViewById<TextView>(R.id.tv_candidates_mode_applied)
        val modeSearch = view.findViewById<TextView>(R.id.tv_candidates_mode_search)
        modeApplied.setOnClickListener { viewModel.searchMode.value = false }
        modeSearch.setOnClickListener { viewModel.searchMode.value = true }

        val jobSelector = view.findViewById<TextView>(R.id.tv_candidates_job)
        jobSelector.isVisible = !fixed
        jobSelector.setOnClickListener { pickJob { job -> viewModel.jobId.value = job?.id ?: 0L } }

        val stages = linkedMapOf<ApplicationStatus?, TextView>(
            null to view.findViewById(R.id.tv_stage_all),
            ApplicationStatus.NEW to view.findViewById(R.id.tv_stage_new),
            ApplicationStatus.CV_APPROVED to view.findViewById(R.id.tv_stage_cv_approved),
            ApplicationStatus.INTERVIEW to view.findViewById(R.id.tv_stage_interview),
            ApplicationStatus.REJECTED to view.findViewById(R.id.tv_stage_rejected)
        )
        stages.forEach { (s, chip) -> chip.setOnClickListener { viewModel.stage.value = s } }
        view.findViewById<EditText>(R.id.et_candidates_query).doAfterTextChanged { viewModel.setQuery(it?.toString().orEmpty()) }

        bindSearchPanel(view)

        adapter = CandidateAdapter(
            onView = ::openDetail,
            onApprove = { item ->
                viewModel.approve(item.applicationId)
                toast(R.string.applicant_approved_toast)
            },
            onSchedule = { item ->
                requireActivity().showScheduleInterview { startAt, mode, note ->
                    viewModel.schedule(item.applicationId, startAt, mode, note)
                    toast(getString(R.string.schedule_done, requireContext().formatDateTime(startAt), getString(R.string.schedule_reminder_offsets)))
                }
            }
        )
        view.findViewById<RecyclerView>(R.id.rv_candidates).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@EmployerCandidatesFragment.adapter
        }

        val count = view.findViewById<TextView>(R.id.tv_candidates_count)
        val empty = view.findViewById<TextView>(R.id.tv_candidates_empty)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    combine(viewModel.searchMode, viewModel.applied, viewModel.found) { search, applied, found ->
                        Triple(search, applied, found)
                    }.collect { (search, applied, found) ->
                        modeApplied.isSelected = !search
                        modeSearch.isSelected = search
                        view.findViewById<View>(R.id.ll_candidates_applied_panel).isVisible = !search
                        view.findViewById<View>(R.id.ll_candidates_search_panel).isVisible = search
                        if (search) {
                            val list = found ?: return@collect
                            adapter.submitList(list.map { CandidateRow.Found(it) })
                            count.text = getString(R.string.search_result_count, list.size)
                            empty.setText(R.string.search_empty)
                            empty.isVisible = list.isEmpty()
                        } else {
                            val list = applied ?: return@collect
                            adapter.submitList(list.map { CandidateRow.Applied(it) })
                            count.text = getString(R.string.candidates_total, list.size)
                            empty.setText(R.string.candidates_empty)
                            empty.isVisible = list.isEmpty()
                        }
                    }
                }
                launch { viewModel.stage.collect { s -> stages.forEach { (k, chip) -> chip.isSelected = k == s } } }
                launch {
                    combine(viewModel.jobId, viewModel.myJobs) { id, jobs -> jobs.firstOrNull { it.id == id } }
                        .collect { job ->
                            jobSelector.text = job?.let { getString(R.string.candidates_job_filter, it.title) }
                                ?: getString(R.string.candidates_job_all)
                        }
                }
            }
        }
    }

    /** Ô tìm ứng viên: đổi chữ là tìm lại ngay (truy vấn Room, nhanh với dữ liệu demo). */
    private fun bindSearchPanel(view: View) {
        val keyword = view.findViewById<EditText>(R.id.et_search_keyword)
        val skills = view.findViewById<EditText>(R.id.et_search_skills)
        val position = view.findViewById<EditText>(R.id.et_search_position)
        val location = view.findViewById<EditText>(R.id.et_search_location)
        val years = view.findViewById<EditText>(R.id.et_search_years)
        var updatingFromCode = false

        fun push() {
            if (updatingFromCode) return
            viewModel.searchFilter.value = CandidateSearchFilter(
                keyword = keyword.text.toString().trim(),
                skills = skills.text.toString().split(',', ';').map { it.trim() }.filter { it.isNotEmpty() },
                position = position.text.toString().trim(),
                location = location.text.toString().trim(),
                minYears = years.text.toString().toIntOrNull() ?: 0
            )
        }
        listOf(keyword, skills, position, location, years).forEach { it.doAfterTextChanged { push() } }

        fun fill(filter: CandidateSearchFilter) {
            updatingFromCode = true
            keyword.setText(filter.keyword)
            skills.setText(filter.skills.joinToString(", "))
            position.setText(filter.position)
            location.setText(filter.location)
            years.setText(if (filter.minYears > 0) filter.minYears.toString() else "")
            updatingFromCode = false
        }
        view.findViewById<View>(R.id.btn_search_from_job).setOnClickListener {
            pickJob(allowAll = false) { job ->
                if (job != null) {
                    viewModel.fillSearchFromJob(job)
                    fill(viewModel.searchFilter.value)
                }
            }
        }
        view.findViewById<View>(R.id.btn_search_clear).setOnClickListener {
            viewModel.searchFilter.value = CandidateSearchFilter()
            fill(CandidateSearchFilter())
        }
    }

    private fun pickJob(allowAll: Boolean = true, onPicked: (JobEntity?) -> Unit) {
        val jobs = viewModel.myJobs.value
        val labels = (if (allowAll) listOf(getString(R.string.candidates_job_all)) else emptyList()) + jobs.map { it.title }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.candidates_pick_job)
            .setItems(labels.toTypedArray()) { _, which ->
                val index = if (allowAll) which - 1 else which
                onPicked(jobs.getOrNull(index))
            }
            .show()
    }

    private fun openDetail(row: CandidateRow) {
        val intent = when (row) {
            is CandidateRow.Applied -> ApplicantDetailActivity.forApplication(requireContext(), row.item.applicationId)
            is CandidateRow.Found -> ApplicantDetailActivity.forCv(requireContext(), row.match.cv.id)
        }
        startActivity(intent)
    }

    private class CandidateAdapter(
        private val onView: (CandidateRow) -> Unit,
        private val onApprove: (ApplicantItem) -> Unit,
        private val onSchedule: (ApplicantItem) -> Unit
    ) : ListAdapter<CandidateRow, RecyclerView.ViewHolder>(DIFF) {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder =
            object : RecyclerView.ViewHolder(
                LayoutInflater.from(parent.context).inflate(R.layout.item_applicant_card, parent, false)
            ) {}

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val v = holder.itemView
            val c = v.context
            val status = v.findViewById<TextView>(R.id.tv_applicant_status)
            val match = v.findViewById<TextView>(R.id.tv_applicant_match)
            val approve = v.findViewById<View>(R.id.btn_applicant_approve)
            val schedule = v.findViewById<View>(R.id.btn_applicant_schedule)
            val row = getItem(position)
            v.findViewById<View>(R.id.btn_applicant_view).setOnClickListener { onView(row) }
            v.setOnClickListener { onView(row) }
            when (row) {
                is CandidateRow.Applied -> {
                    val item = row.item
                    status.isVisible = true
                    status.setText(item.status.labelRes())
                    status.setBackgroundResource(item.status.badgeBackground())
                    status.setTextColor(ContextCompat.getColor(c, item.status.badgeTextColor()))
                    match.text = c.getString(R.string.candidates_match, item.matchScore)
                    bindPerson(v, item.name, item.position, item.experienceYears, item.avatarPath)
                    v.findViewById<TextView>(R.id.tv_applicant_extra).text =
                        c.getString(R.string.candidates_applied_for, item.jobTitle, c.relativeTime(item.appliedAt))
                    approve.isVisible = item.status == ApplicationStatus.NEW
                    schedule.isVisible = item.status != ApplicationStatus.REJECTED
                    approve.setOnClickListener { onApprove(item) }
                    schedule.setOnClickListener { onSchedule(item) }
                }
                is CandidateRow.Found -> {
                    val cv = row.match.cv
                    status.isVisible = false
                    match.text = c.getString(R.string.candidates_match, row.match.score)
                    bindPerson(v, cv.fullName, cv.targetPosition, cv.experienceYears, cv.avatarPath)
                    v.findViewById<TextView>(R.id.tv_applicant_extra).text =
                        row.match.skills.joinToString(", ").ifEmpty { cv.address }
                    approve.isVisible = false
                    schedule.isVisible = false
                }
            }
        }

        private fun bindPerson(v: View, name: String, position: String, years: Int, avatarPath: String?) {
            v.findViewById<TextView>(R.id.tv_applicant_name).text = name
            v.findViewById<TextView>(R.id.tv_applicant_meta).text =
                v.context.getString(R.string.candidates_meta, position, years)
            val avatar = v.findViewById<ImageView>(R.id.iv_applicant_avatar)
            val file = avatarPath?.takeIf { it.startsWith("/") }?.let(::File)?.takeIf { it.exists() }
            if (file != null) {
                avatar.setPadding(0, 0, 0, 0)
                avatar.imageTintList = null
                avatar.setImageURI(Uri.fromFile(file))
            } else {
                val pad = (12 * v.resources.displayMetrics.density).toInt()
                avatar.setPadding(pad, pad, pad, pad)
                avatar.imageTintList = ContextCompat.getColorStateList(v.context, R.color.wl_primary_dark)
                avatar.setImageResource(R.drawable.ic_user)
            }
        }

        private companion object {
            val DIFF = object : DiffUtil.ItemCallback<CandidateRow>() {
                override fun areItemsTheSame(oldItem: CandidateRow, newItem: CandidateRow) = when {
                    oldItem is CandidateRow.Applied && newItem is CandidateRow.Applied ->
                        oldItem.item.applicationId == newItem.item.applicationId
                    oldItem is CandidateRow.Found && newItem is CandidateRow.Found ->
                        oldItem.match.cv.id == newItem.match.cv.id
                    else -> false
                }
                override fun areContentsTheSame(oldItem: CandidateRow, newItem: CandidateRow) = oldItem == newItem
            }
        }
    }

    companion object {
        private const val ARG_JOB_ID = "job_id"
        private const val ARG_JOB_TITLE = "job_title"

        fun forJob(jobId: Long, title: String) = EmployerCandidatesFragment().apply {
            arguments = Bundle().apply {
                putLong(ARG_JOB_ID, jobId)
                putString(ARG_JOB_TITLE, title)
            }
        }
    }
}

/** "Danh sách ứng viên của một tin" (mở từ Quản lý bài đăng). */
class JobApplicantsActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = FrameLayout(this).apply { id = R.id.job_applicants_container }
        setContentView(container)
        if (savedInstanceState == null) {
            val jobId = intent.getLongExtra(EXTRA_JOB_ID, 0L)
            val title = intent.getStringExtra(EXTRA_JOB_TITLE).orEmpty()
            supportFragmentManager.beginTransaction()
                .replace(R.id.job_applicants_container, EmployerCandidatesFragment.forJob(jobId, title))
                .commit()
        }
    }

    companion object {
        private const val EXTRA_JOB_ID = "job_id"
        private const val EXTRA_JOB_TITLE = "job_title"

        fun newIntent(context: Context, jobId: Long, title: String): Intent =
            Intent(context, JobApplicantsActivity::class.java)
                .putExtra(EXTRA_JOB_ID, jobId)
                .putExtra(EXTRA_JOB_TITLE, title)
    }
}
