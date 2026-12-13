package com.example.worklink.ui.employer.posts

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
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
import com.example.worklink.core.base.BaseFragment
import com.example.worklink.core.ext.simpleViewModelFactory
import com.example.worklink.data.db.dao.EmployerJobRow
import com.example.worklink.data.model.JobStatus
import com.example.worklink.data.repository.JobRepository
import com.example.worklink.data.util.foldForSearch
import com.example.worklink.ui.admin.badgeBackground
import com.example.worklink.ui.admin.badgeTextColor
import com.example.worklink.ui.common.formatDate
import com.example.worklink.ui.common.jobLocationText
import com.example.worklink.ui.common.jobSalaryText
import com.example.worklink.ui.common.showJobDetailDialog
import com.example.worklink.ui.employer.applicants.JobApplicantsActivity
import com.example.worklink.ui.employer.post.PostJobActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class EmployerPostsViewModel(private val repository: JobRepository) : ViewModel() {

    private val _status = MutableStateFlow<JobStatus?>(null)
    private val query = MutableStateFlow("")
    val status: StateFlow<JobStatus?> = _status

    /** null = đang tải. */
    val rows: StateFlow<List<EmployerJobRow>?> = combine(repository.observeMyJobRows(), _status, query) { all, s, q ->
        val k = q.trim().foldForSearch()
        all.filter { row ->
            (s == null || row.job.status == s) &&
                (k.isEmpty() || row.job.title.foldForSearch().contains(k) || row.job.location.foldForSearch().contains(k))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setStatus(value: JobStatus?) { _status.value = value }
    fun setQuery(value: String) { query.value = value }
    fun delete(jobId: Long) { viewModelScope.launch { repository.deleteMyJob(jobId) } }
}

/** Tab "Bài đăng" của Nhà tuyển dụng (Figma "Quản lý bài đăng"): tin của tôi + số hồ sơ, lọc theo trạng thái. */
class EmployerPostsFragment : BaseFragment(R.layout.fragment_employer_posts) {

    private val viewModel by lazy {
        val repo = requireContext().appContainer.jobRepository
        ViewModelProvider(this, simpleViewModelFactory { EmployerPostsViewModel(repo) })[EmployerPostsViewModel::class.java]
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<View>(R.id.btn_posts_create).setOnClickListener {
            startActivity(PostJobActivity.newIntent(requireContext()))
        }
        val chips = linkedMapOf<JobStatus?, TextView>(
            null to view.findViewById(R.id.tv_posts_filter_all),
            JobStatus.APPROVED to view.findViewById(R.id.tv_posts_filter_active),
            JobStatus.PENDING to view.findViewById(R.id.tv_posts_filter_pending),
            JobStatus.REJECTED to view.findViewById(R.id.tv_posts_filter_rejected)
        )
        chips.forEach { (status, chip) -> chip.setOnClickListener { viewModel.setStatus(status) } }
        view.findViewById<EditText>(R.id.et_posts_search).doAfterTextChanged { viewModel.setQuery(it?.toString().orEmpty()) }

        val count = view.findViewById<TextView>(R.id.tv_posts_count)
        val empty = view.findViewById<View>(R.id.tv_posts_empty)
        val adapter = PostAdapter(
            onApplicants = { startActivity(JobApplicantsActivity.newIntent(requireContext(), it.job.id, it.job.title)) },
            onView = { requireContext().showJobDetailDialog(it.job) },
            onDelete = ::confirmDelete
        )
        view.findViewById<RecyclerView>(R.id.rv_posts).apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.rows.collect { rows ->
                        if (rows == null) return@collect
                        adapter.submitList(rows)
                        count.text = getString(R.string.posts_count, rows.size)
                        empty.isVisible = rows.isEmpty()
                    }
                }
                launch {
                    viewModel.status.collect { selected -> chips.forEach { (s, chip) -> chip.isSelected = s == selected } }
                }
            }
        }
    }

    private fun confirmDelete(row: EmployerJobRow) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.posts_delete_title)
            .setMessage(getString(R.string.posts_delete_message, row.job.title))
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.common_delete) { _, _ ->
                viewModel.delete(row.job.id)
                toast(R.string.posts_deleted)
            }
            .show()
    }

    private class PostAdapter(
        private val onApplicants: (EmployerJobRow) -> Unit,
        private val onView: (EmployerJobRow) -> Unit,
        private val onDelete: (EmployerJobRow) -> Unit
    ) : ListAdapter<EmployerJobRow, RecyclerView.ViewHolder>(DIFF) {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder =
            object : RecyclerView.ViewHolder(
                LayoutInflater.from(parent.context).inflate(R.layout.item_employer_post, parent, false)
            ) {}

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val row = getItem(position)
            val job = row.job
            val v = holder.itemView
            val c = v.context
            v.findViewById<TextView>(R.id.tv_post_status).apply {
                text = c.getString(if (job.status == JobStatus.APPROVED) R.string.posts_status_active else job.status.labelResForPost())
                setBackgroundResource(job.status.badgeBackground())
                setTextColor(ContextCompat.getColor(c, job.status.badgeTextColor()))
            }
            v.findViewById<TextView>(R.id.tv_post_new_applicants).apply {
                isVisible = row.newCount > 0
                text = c.getString(R.string.posts_new_applicants, row.newCount)
            }
            v.findViewById<TextView>(R.id.tv_post_title).text = job.title
            v.findViewById<TextView>(R.id.tv_post_salary).text =
                c.getString(R.string.candidate_job_meta, c.jobSalaryText(job), job.jobType)
            v.findViewById<TextView>(R.id.tv_post_location).text = c.jobLocationText(job)
            v.findViewById<TextView>(R.id.tv_post_posted).text = c.getString(R.string.posts_posted_on, c.formatDate(job.postedAt))
            v.findViewById<TextView>(R.id.tv_post_deadline).text = c.getString(
                R.string.posts_deadline_on,
                if (job.deadlineAt > 0) c.formatDate(job.deadlineAt) else c.getString(R.string.candidate_detail_no_deadline)
            )
            v.findViewById<TextView>(R.id.tv_post_applicants).text = c.getString(R.string.posts_applicants, row.applicantCount)
            v.findViewById<TextView>(R.id.tv_post_reject_reason).apply {
                isVisible = job.status == JobStatus.REJECTED && !job.rejectReason.isNullOrBlank()
                text = c.getString(R.string.posts_reject_reason, job.rejectReason.orEmpty())
            }
            v.findViewById<View>(R.id.btn_post_applicants).setOnClickListener { onApplicants(row) }
            v.findViewById<View>(R.id.btn_post_view).setOnClickListener { onView(row) }
            v.findViewById<View>(R.id.btn_post_delete).setOnClickListener { onDelete(row) }
        }

        private fun JobStatus.labelResForPost(): Int = when (this) {
            JobStatus.PENDING -> R.string.posts_filter_pending
            JobStatus.APPROVED -> R.string.posts_status_active
            JobStatus.REJECTED -> R.string.posts_filter_rejected
        }

        private companion object {
            val DIFF = object : DiffUtil.ItemCallback<EmployerJobRow>() {
                override fun areItemsTheSame(oldItem: EmployerJobRow, newItem: EmployerJobRow) = oldItem.job.id == newItem.job.id
                override fun areContentsTheSame(oldItem: EmployerJobRow, newItem: EmployerJobRow) = oldItem == newItem
            }
        }
    }
}
