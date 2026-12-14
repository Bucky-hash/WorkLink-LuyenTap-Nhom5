package com.example.worklink.ui.candidate

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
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
import com.example.worklink.data.db.dao.InterviewRow
import com.example.worklink.data.db.entity.ApplicationWithJob
import com.example.worklink.data.model.ApplicationStatus
import com.example.worklink.data.model.InterviewMode
import com.example.worklink.data.model.InterviewStatus
import com.example.worklink.data.repository.ApplicationRepository
import com.example.worklink.data.repository.InterviewRepository
import com.example.worklink.ui.common.formatDate
import com.example.worklink.ui.common.formatDateTime
import com.example.worklink.ui.employer.home.badgeBackground
import com.example.worklink.ui.employer.home.badgeTextColor
import com.example.worklink.ui.employer.home.labelRes
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Một dòng ở tab Ứng tuyển: hồ sơ + lịch phỏng vấn sắp tới (nếu có). */
data class AppliedItem(val application: ApplicationWithJob, val nextInterview: InterviewRow?)

class CandidateAppliedViewModel(
    applicationRepository: ApplicationRepository,
    interviewRepository: InterviewRepository
) : ViewModel() {
    val items: StateFlow<List<AppliedItem>?> = combine(
        applicationRepository.observeMine(),
        interviewRepository.observeCandidateSchedule()
    ) { applications, interviews ->
        val now = System.currentTimeMillis()
        applications.map { app ->
            AppliedItem(
                app,
                interviews.filter {
                    it.applicationId == app.application.id && it.status == InterviewStatus.SCHEDULED && it.startAt > now
                }.minByOrNull { it.startAt }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** Tab "Ứng tuyển" của Ứng viên: các hồ sơ đã gửi, trạng thái do nhà tuyển dụng cập nhật, lịch phỏng vấn. */
class CandidateAppliedFragment : BaseFragment(R.layout.fragment_candidate_list) {

    private val viewModel by lazy {
        val c = requireContext().appContainer
        ViewModelProvider(
            this,
            simpleViewModelFactory { CandidateAppliedViewModel(c.applicationRepository, c.interviewRepository) }
        )[CandidateAppliedViewModel::class.java]
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<TextView>(R.id.tv_list_title).setText(R.string.candidate_applied_title)
        val subtitle = view.findViewById<TextView>(R.id.tv_list_subtitle)
        val empty = view.findViewById<TextView>(R.id.tv_list_empty).apply { setText(R.string.candidate_applied_empty) }

        val adapter = AppliedAdapter { item ->
            startActivity(CandidateJobDetailActivity.newIntent(requireContext(), item.application.job.id))
        }
        view.findViewById<RecyclerView>(R.id.rv_list).apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.items.collect { items ->
                    if (items == null) return@collect
                    adapter.submitList(items)
                    subtitle.text = getString(R.string.candidate_applied_count, items.size)
                    empty.isVisible = items.isEmpty()
                }
            }
        }
    }

    private class AppliedAdapter(
        private val onClick: (AppliedItem) -> Unit
    ) : ListAdapter<AppliedItem, AppliedAdapter.Holder>(DIFF) {

        class Holder(view: View) : RecyclerView.ViewHolder(view) {
            val title: TextView = view.findViewById(R.id.tv_application_job_title)
            val status: TextView = view.findViewById(R.id.tv_application_status)
            val company: TextView = view.findViewById(R.id.tv_application_company)
            val date: TextView = view.findViewById(R.id.tv_application_date)
            val interview: TextView = view.findViewById(R.id.tv_application_interview)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
            LayoutInflater.from(parent.context).inflate(R.layout.item_candidate_application, parent, false)
        )

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val item = getItem(position)
            val context = holder.itemView.context
            val app = item.application.application
            val job = item.application.job
            holder.title.text = job.title
            holder.company.text = context.getString(R.string.candidate_job_meta, job.company, job.location)
            holder.date.text = context.getString(R.string.candidate_applied_date, context.formatDate(app.appliedAt))
            // Ứng viên thấy "Đã gửi" thay cho nhãn "Mới" của nhà tuyển dụng.
            holder.status.text = if (app.status == ApplicationStatus.NEW) {
                context.getString(R.string.candidate_status_new)
            } else {
                context.getString(app.status.labelRes())
            }
            holder.status.setBackgroundResource(app.status.badgeBackground())
            holder.status.setTextColor(ContextCompat.getColor(context, app.status.badgeTextColor()))

            val interview = item.nextInterview
            holder.interview.isVisible = interview != null
            if (interview != null) {
                val mode = context.getString(
                    if (interview.mode == InterviewMode.ONLINE) R.string.interview_mode_online else R.string.interview_mode_onsite
                )
                holder.interview.text = context.getString(
                    R.string.candidate_applied_interview, context.formatDateTime(interview.startAt), mode
                )
            }
            holder.itemView.setOnClickListener { onClick(item) }
        }

        private companion object {
            val DIFF = object : DiffUtil.ItemCallback<AppliedItem>() {
                override fun areItemsTheSame(oldItem: AppliedItem, newItem: AppliedItem) =
                    oldItem.application.application.id == newItem.application.application.id
                override fun areContentsTheSame(oldItem: AppliedItem, newItem: AppliedItem) = oldItem == newItem
            }
        }
    }
}
