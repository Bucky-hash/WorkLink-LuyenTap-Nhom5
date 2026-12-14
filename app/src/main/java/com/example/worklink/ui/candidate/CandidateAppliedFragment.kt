package com.example.worklink.ui.candidate

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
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
import kotlinx.coroutines.flow.combine
import com.example.worklink.databinding.FragmentCandidateListBinding
import com.example.worklink.databinding.ItemCandidateApplicationBinding
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData

/** Một dòng ở tab Ứng tuyển: hồ sơ + lịch phỏng vấn sắp tới (nếu có). */
data class AppliedItem(val application: ApplicationWithJob, val nextInterview: InterviewRow?)

class CandidateAppliedViewModel(
    applicationRepository: ApplicationRepository,
    interviewRepository: InterviewRepository
) : ViewModel() {
    val items: LiveData<List<AppliedItem>> = combine(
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
    }.asLiveData()
}

/** Tab "Ứng tuyển" của Ứng viên: các hồ sơ đã gửi, trạng thái do nhà tuyển dụng cập nhật, lịch phỏng vấn. */
class CandidateAppliedFragment : BaseFragment() {

    private var _binding: FragmentCandidateListBinding? = null
    private val binding get() = _binding!!

    private val viewModel by lazy {
        val c = requireContext().appContainer
        ViewModelProvider(
            this,
            simpleViewModelFactory { CandidateAppliedViewModel(c.applicationRepository, c.interviewRepository) }
        )[CandidateAppliedViewModel::class.java]
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCandidateListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.tvListTitle.setText(R.string.candidate_applied_title)
        val subtitle = binding.tvListSubtitle
        val empty = binding.tvListEmpty.apply { setText(R.string.candidate_applied_empty) }

        val adapter = AppliedAdapter { item ->
            openJobDetail(item.application.job.id)
        }
        binding.rvList.apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }

        viewModel.items.observe(viewLifecycleOwner) { items ->
            adapter.submitList(items)
            subtitle.text = getString(R.string.candidate_applied_count, items.size)
            empty.isVisible = items.isEmpty()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // BẮT BUỘC: giải phóng ViewBinding khi View bị hủy (Lecture 7)
    }

    private class AppliedAdapter(
        private val onClick: (AppliedItem) -> Unit
    ) : ListAdapter<AppliedItem, AppliedAdapter.Holder>(DIFF) {

        /** ViewHolder giữ ViewBinding của dòng (Lecture 8). */
        class Holder(val binding: ItemCandidateApplicationBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
            ItemCandidateApplicationBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val item = getItem(position)
            val context = holder.binding.root.context
            val app = item.application.application
            val job = item.application.job
            holder.binding.tvApplicationJobTitle.text = job.title
            holder.binding.tvApplicationCompany.text = context.getString(R.string.candidate_job_meta, job.company, job.location)
            holder.binding.tvApplicationDate.text = context.getString(R.string.candidate_applied_date, context.formatDate(app.appliedAt))
            // Ứng viên thấy "Đã gửi" thay cho nhãn "Mới" của nhà tuyển dụng.
            holder.binding.tvApplicationStatus.text = if (app.status == ApplicationStatus.NEW) {
                context.getString(R.string.candidate_status_new)
            } else {
                context.getString(app.status.labelRes())
            }
            holder.binding.tvApplicationStatus.setBackgroundResource(app.status.badgeBackground())
            holder.binding.tvApplicationStatus.setTextColor(ContextCompat.getColor(context, app.status.badgeTextColor()))

            val interview = item.nextInterview
            holder.binding.tvApplicationInterview.isVisible = interview != null
            if (interview != null) {
                val mode = context.getString(
                    if (interview.mode == InterviewMode.ONLINE) R.string.interview_mode_online else R.string.interview_mode_onsite
                )
                holder.binding.tvApplicationInterview.text = context.getString(
                    R.string.candidate_applied_interview, context.formatDateTime(interview.startAt), mode
                )
            }
            holder.binding.root.setOnClickListener { onClick(item) }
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
