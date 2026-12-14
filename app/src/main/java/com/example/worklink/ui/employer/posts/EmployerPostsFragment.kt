package com.example.worklink.ui.employer.posts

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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import com.example.worklink.databinding.FragmentEmployerPostsBinding
import com.example.worklink.databinding.ItemEmployerPostBinding
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData

class EmployerPostsViewModel(private val repository: JobRepository) : ViewModel() {

    private val _status = MutableStateFlow<JobStatus?>(null)
    private val query = MutableStateFlow("")
    val status: LiveData<JobStatus?> = _status.asLiveData()
    /** null = đang tải. */
    val rows: LiveData<List<EmployerJobRow>> = combine(repository.observeMyJobRows(), _status, query) { all, s, q ->
        val k = q.trim().foldForSearch()
        all.filter { row ->
            (s == null || row.job.status == s) &&
                (k.isEmpty() || row.job.title.foldForSearch().contains(k) || row.job.location.foldForSearch().contains(k))
        }
    }.asLiveData()

    fun setStatus(value: JobStatus?) { _status.value = value }
    fun setQuery(value: String) { query.value = value }
    fun delete(jobId: Long) { viewModelScope.launch { repository.deleteMyJob(jobId) } }
}

/** Tab "Bài đăng" của Nhà tuyển dụng (Figma "Quản lý bài đăng"): tin của tôi + số hồ sơ, lọc theo trạng thái. */
class EmployerPostsFragment : BaseFragment() {

    private var _binding: FragmentEmployerPostsBinding? = null
    private val binding get() = _binding!!

    private val viewModel by lazy {
        val repo = requireContext().appContainer.jobRepository
        ViewModelProvider(this, simpleViewModelFactory { EmployerPostsViewModel(repo) })[EmployerPostsViewModel::class.java]
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentEmployerPostsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnPostsCreate.setOnClickListener {
            startActivity(PostJobActivity.newIntent(requireContext()))
        }
        val chips = linkedMapOf<JobStatus?, TextView>(
            null to binding.tvPostsFilterAll,
            JobStatus.APPROVED to binding.tvPostsFilterActive,
            JobStatus.PENDING to binding.tvPostsFilterPending,
            JobStatus.REJECTED to binding.tvPostsFilterRejected
        )
        chips.forEach { (status, chip) -> chip.setOnClickListener { viewModel.setStatus(status) } }
        binding.etPostsSearch.doAfterTextChanged { viewModel.setQuery(it?.toString().orEmpty()) }

        val count = binding.tvPostsCount
        val empty = binding.tvPostsEmpty
        val adapter = PostAdapter(
            onApplicants = { startActivity(JobApplicantsActivity.newIntent(requireContext(), it.job.id, it.job.title)) },
            onView = { requireContext().showJobDetailDialog(it.job) },
            onDelete = ::confirmDelete
        )
        binding.rvPosts.apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }

        viewModel.rows.observe(viewLifecycleOwner) { rows ->
            adapter.submitList(rows)
            count.text = getString(R.string.posts_count, rows.size)
            empty.isVisible = rows.isEmpty()
        }
        viewModel.status.observe(viewLifecycleOwner) { selected -> chips.forEach { (s, chip) -> chip.isSelected = s == selected } }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // BẮT BUỘC: giải phóng ViewBinding khi View bị hủy (Lecture 7)
    }

    private fun confirmDelete(row: EmployerJobRow) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.posts_delete_title)
            .setMessage(getString(R.string.posts_delete_message, row.job.title))
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.common_delete) { _, _ ->
                viewModel.delete(row.job.id)
                snack(R.string.posts_deleted)
            }
            .show()
    }

    private class PostAdapter(
        private val onApplicants: (EmployerJobRow) -> Unit,
        private val onView: (EmployerJobRow) -> Unit,
        private val onDelete: (EmployerJobRow) -> Unit
    ) : ListAdapter<EmployerJobRow, PostAdapter.Holder>(DIFF) {

        /** ViewHolder giữ ViewBinding của dòng (Lecture 8). */
        class Holder(val binding: ItemEmployerPostBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
            Holder(ItemEmployerPostBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val row = getItem(position)
            val job = row.job
            val b = holder.binding
            val c = b.root.context
            b.tvPostStatus.apply {
                text = c.getString(if (job.status == JobStatus.APPROVED) R.string.posts_status_active else job.status.labelResForPost())
                setBackgroundResource(job.status.badgeBackground())
                setTextColor(ContextCompat.getColor(c, job.status.badgeTextColor()))
            }
            b.tvPostNewApplicants.apply {
                isVisible = row.newCount > 0
                text = c.getString(R.string.posts_new_applicants, row.newCount)
            }
            b.tvPostTitle.text = job.title
            b.tvPostSalary.text =
                c.getString(R.string.candidate_job_meta, c.jobSalaryText(job), job.jobType)
            b.tvPostLocation.text = c.jobLocationText(job)
            b.tvPostPosted.text = c.getString(R.string.posts_posted_on, c.formatDate(job.postedAt))
            b.tvPostDeadline.text = c.getString(
                R.string.posts_deadline_on,
                if (job.deadlineAt > 0) c.formatDate(job.deadlineAt) else c.getString(R.string.candidate_detail_no_deadline)
            )
            b.tvPostApplicants.text = c.getString(R.string.posts_applicants, row.applicantCount)
            b.tvPostRejectReason.apply {
                isVisible = job.status == JobStatus.REJECTED && !job.rejectReason.isNullOrBlank()
                text = c.getString(R.string.posts_reject_reason, job.rejectReason.orEmpty())
            }
            b.btnPostApplicants.setOnClickListener { onApplicants(row) }
            b.btnPostView.setOnClickListener { onView(row) }
            b.btnPostDelete.setOnClickListener { onDelete(row) }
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
