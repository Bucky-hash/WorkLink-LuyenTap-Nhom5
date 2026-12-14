package com.example.worklink.ui.employer.applicants

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import com.example.worklink.databinding.FragmentEmployerCandidatesBinding
import com.example.worklink.databinding.ItemApplicantCardBinding
import androidx.fragment.app.FragmentContainerView
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData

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

    // Dữ liệu đầu vào (bộ lọc) giữ nội bộ; Fragment chỉ đổi qua các hàm set... (đóng gói như Lecture 8).
    private val _searchMode = MutableStateFlow(false)
    private val _jobId = MutableStateFlow(fixedJobId)
    private val _stage = MutableStateFlow<ApplicationStatus?>(null)
    private val _query = MutableStateFlow("")
    private val _searchFilter = MutableStateFlow(CandidateSearchFilter())

    private val myJobsFlow = jobRepository.observeMyJobs()

    // Dữ liệu ra cho giao diện: LiveData, Fragment observe(viewLifecycleOwner).
    val searchMode: LiveData<Boolean> = _searchMode.asLiveData()
    val stage: LiveData<ApplicationStatus?> = _stage.asLiveData()
    val myJobs: LiveData<List<JobEntity>> = myJobsFlow.asLiveData()

    /** Tin đang dùng để lọc (null = tất cả tin). */
    val selectedJob: LiveData<JobEntity?> = combine(_jobId, myJobsFlow) { id, jobs ->
        jobs.firstOrNull { it.id == id }
    }.asLiveData()

    /** Hồ sơ ứng tuyển vào tin của tôi, lọc theo tin / giai đoạn / từ khóa. */
    val applied: LiveData<List<ApplicantItem>> = combine(
        _jobId.flatMapLatest { applicationRepository.observeForMyJobs(it) }, _stage, _query
    ) { items, s, q ->
        val k = q.trim().foldForSearch()
        items.filter { item ->
            (s == null || item.status == s) &&
                (k.isEmpty() || item.name.foldForSearch().contains(k) ||
                    item.position.foldForSearch().contains(k) || item.jobTitle.foldForSearch().contains(k))
        }
    }.asLiveData()

    /** D4: CV công khai khớp bộ lọc, đã xếp theo mức khớp. */
    val found: LiveData<List<CandidateMatch>> = _searchFilter
        .flatMapLatest { cvRepository.searchCandidates(it) }
        .asLiveData()

    /** Bộ lọc tìm ứng viên hiện tại (để điền lại các ô nhập). */
    val currentSearchFilter: CandidateSearchFilter get() = _searchFilter.value

    fun setSearchMode(search: Boolean) { _searchMode.value = search }
    fun setJobId(id: Long) { _jobId.value = id }
    fun setStage(value: ApplicationStatus?) { _stage.value = value }
    fun setQuery(value: String) { _query.value = value }
    fun setSearchFilter(filter: CandidateSearchFilter) { _searchFilter.value = filter }

    /** Điền bộ lọc tìm ứng viên từ yêu cầu của một tin (kỹ năng, vị trí, địa điểm). */
    fun fillSearchFromJob(job: JobEntity) {
        _searchFilter.value = CandidateSearchFilter(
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
class EmployerCandidatesFragment : BaseFragment() {

    private var _binding: FragmentEmployerCandidatesBinding? = null
    private val binding get() = _binding!!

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

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentEmployerCandidatesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val fixed = fixedJobId > 0

        binding.tvCandidatesBack.apply {
            isVisible = fixed
            setOnClickListener { requireActivity().finish() }
        }
        arguments?.getString(ARG_JOB_TITLE)?.let { binding.tvCandidatesTitle.text = it }
        binding.llCandidatesModes.isVisible = !fixed

        val modeApplied = binding.tvCandidatesModeApplied
        val modeSearch = binding.tvCandidatesModeSearch
        modeApplied.setOnClickListener { viewModel.setSearchMode(false) }
        modeSearch.setOnClickListener { viewModel.setSearchMode(true) }

        val jobSelector = binding.tvCandidatesJob
        jobSelector.isVisible = !fixed
        jobSelector.setOnClickListener { pickJob { job -> viewModel.setJobId(job?.id ?: 0L) } }

        val stages = linkedMapOf<ApplicationStatus?, TextView>(
            null to binding.tvStageAll,
            ApplicationStatus.NEW to binding.tvStageNew,
            ApplicationStatus.CV_APPROVED to binding.tvStageCvApproved,
            ApplicationStatus.INTERVIEW to binding.tvStageInterview,
            ApplicationStatus.REJECTED to binding.tvStageRejected
        )
        stages.forEach { (s, chip) -> chip.setOnClickListener { viewModel.setStage(s) } }
        binding.etCandidatesQuery.doAfterTextChanged { viewModel.setQuery(it?.toString().orEmpty()) }

        bindSearchPanel()

        adapter = CandidateAdapter(
            onView = ::openDetail,
            onApprove = { item ->
                viewModel.approve(item.applicationId)
                snack(R.string.applicant_approved_toast)
            },
            onSchedule = { item ->
                requireActivity().showScheduleInterview { startAt, mode, note ->
                    viewModel.schedule(item.applicationId, startAt, mode, note)
                    snack(getString(R.string.schedule_done, requireContext().formatDateTime(startAt), getString(R.string.schedule_reminder_offsets)))
                }
            }
        )
        binding.rvCandidates.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@EmployerCandidatesFragment.adapter
        }

        val count = binding.tvCandidatesCount
        val empty = binding.tvCandidatesEmpty
        // Ba nguồn LiveData cùng quyết định danh sách hiển thị: chế độ, hồ sơ ứng tuyển, kết quả tìm.
        // Mỗi lần một nguồn đổi thì vẽ lại theo giá trị mới nhất của cả ba (Lecture 8: observe(viewLifecycleOwner)).
        fun renderList() {
            val search = viewModel.searchMode.value ?: false
            modeApplied.isSelected = !search
            modeSearch.isSelected = search
            binding.llCandidatesAppliedPanel.isVisible = !search
            binding.llCandidatesSearchPanel.isVisible = search
            if (search) {
                val list = viewModel.found.value ?: return
                adapter.submitList(list.map { CandidateRow.Found(it) })
                count.text = getString(R.string.search_result_count, list.size)
                empty.setText(R.string.search_empty)
                empty.isVisible = list.isEmpty()
            } else {
                val list = viewModel.applied.value ?: return
                adapter.submitList(list.map { CandidateRow.Applied(it) })
                count.text = getString(R.string.candidates_total, list.size)
                empty.setText(R.string.candidates_empty)
                empty.isVisible = list.isEmpty()
            }
        }
        viewModel.searchMode.observe(viewLifecycleOwner) { renderList() }
        viewModel.applied.observe(viewLifecycleOwner) { renderList() }
        viewModel.found.observe(viewLifecycleOwner) { renderList() }

        viewModel.stage.observe(viewLifecycleOwner) { s -> stages.forEach { (k, chip) -> chip.isSelected = k == s } }
        viewModel.selectedJob.observe(viewLifecycleOwner) { job ->
            jobSelector.text = job?.let { getString(R.string.candidates_job_filter, it.title) }
                ?: getString(R.string.candidates_job_all)
        }
        // Danh sách tin của tôi: dùng khi chọn tin; chưa có tin nào thì không lấy yêu cầu từ tin được.
        viewModel.myJobs.observe(viewLifecycleOwner) { jobs -> binding.btnSearchFromJob.isEnabled = jobs.isNotEmpty() }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // BẮT BUỘC: giải phóng ViewBinding khi View bị hủy (Lecture 7)
    }

    /** Ô tìm ứng viên: đổi chữ là tìm lại ngay (truy vấn Room, nhanh với dữ liệu demo). */
    private fun bindSearchPanel() {
        val keyword = binding.etSearchKeyword
        val skills = binding.etSearchSkills
        val position = binding.etSearchPosition
        val location = binding.etSearchLocation
        val years = binding.etSearchYears
        var updatingFromCode = false

        fun push() {
            if (updatingFromCode) return
            viewModel.setSearchFilter(CandidateSearchFilter(
                keyword = keyword.text.toString().trim(),
                skills = skills.text.toString().split(',', ';').map { it.trim() }.filter { it.isNotEmpty() },
                position = position.text.toString().trim(),
                location = location.text.toString().trim(),
                minYears = years.text.toString().toIntOrNull() ?: 0
            ))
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
        binding.btnSearchFromJob.setOnClickListener {
            pickJob(allowAll = false) { job ->
                if (job != null) {
                    viewModel.fillSearchFromJob(job)
                    fill(viewModel.currentSearchFilter)
                }
            }
        }
        binding.btnSearchClear.setOnClickListener {
            viewModel.setSearchFilter(CandidateSearchFilter())
            fill(CandidateSearchFilter())
        }
    }

    private fun pickJob(allowAll: Boolean = true, onPicked: (JobEntity?) -> Unit) {
        val jobs = viewModel.myJobs.value.orEmpty()
        val labels = (if (allowAll) listOf(getString(R.string.candidates_job_all)) else emptyList()) + jobs.map { it.title }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.candidates_pick_job)
            .setItems(labels.toTypedArray()) { _, which ->
                val index = if (allowAll) which - 1 else which
                onPicked(jobs.getOrNull(index))
            }
            .show()
    }

    /** Mở chi tiết bằng Fragment Result API + Back Stack (Lecture 7). */
    private fun openDetail(row: CandidateRow) {
        when (row) {
            is CandidateRow.Applied -> openApplicantDetail(row.item.applicationId)
            is CandidateRow.Found -> openCvDetail(row.match.cv.id)
        }
    }

    private class CandidateAdapter(
        private val onView: (CandidateRow) -> Unit,
        private val onApprove: (ApplicantItem) -> Unit,
        private val onSchedule: (ApplicantItem) -> Unit
    ) : ListAdapter<CandidateRow, CandidateAdapter.Holder>(DIFF) {

        /** ViewHolder giữ ViewBinding của thẻ ứng viên (Lecture 8). */
        class Holder(val binding: ItemApplicantCardBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
            Holder(ItemApplicantCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val v = holder.binding
            val c = v.root.context
            val status = v.tvApplicantStatus
            val match = v.tvApplicantMatch
            val approve = v.btnApplicantApprove
            val schedule = v.btnApplicantSchedule
            val row = getItem(position)
            v.btnApplicantView.setOnClickListener { onView(row) }
            v.root.setOnClickListener { onView(row) }
            when (row) {
                is CandidateRow.Applied -> {
                    val item = row.item
                    status.isVisible = true
                    status.setText(item.status.labelRes())
                    status.setBackgroundResource(item.status.badgeBackground())
                    status.setTextColor(ContextCompat.getColor(c, item.status.badgeTextColor()))
                    match.text = c.getString(R.string.candidates_match, item.matchScore)
                    bindPerson(v, item.name, item.position, item.experienceYears, item.avatarPath)
                    v.tvApplicantExtra.text =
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
                    v.tvApplicantExtra.text =
                        row.match.skills.joinToString(", ").ifEmpty { cv.address }
                    approve.isVisible = false
                    schedule.isVisible = false
                }
            }
        }

        private fun bindPerson(v: ItemApplicantCardBinding, name: String, position: String, years: Int, avatarPath: String?) {
            v.tvApplicantName.text = name
            v.tvApplicantMeta.text =
                v.root.context.getString(R.string.candidates_meta, position, years)
            val avatar = v.ivApplicantAvatar
            val file = avatarPath?.takeIf { it.startsWith("/") }?.let(::File)?.takeIf { it.exists() }
            if (file != null) {
                avatar.setPadding(0, 0, 0, 0)
                avatar.imageTintList = null
                avatar.setImageURI(Uri.fromFile(file))
            } else {
                val pad = (12 * v.root.resources.displayMetrics.density).toInt()
                avatar.setPadding(pad, pad, pad, pad)
                avatar.imageTintList = ContextCompat.getColorStateList(v.root.context, R.color.wl_primary_dark)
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
        // Khung chứa Fragment chuẩn Jetpack (Lecture 7): FragmentContainerView thay cho FrameLayout.
        val container = FragmentContainerView(this).apply { id = R.id.job_applicants_container }
        setContentView(container)
        if (savedInstanceState == null) {
            val jobId = intent.getLongExtra(EXTRA_JOB_ID, 0L)
            val title = intent.getStringExtra(EXTRA_JOB_TITLE).orEmpty()
            supportFragmentManager.beginTransaction()
                .setReorderingAllowed(true)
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
