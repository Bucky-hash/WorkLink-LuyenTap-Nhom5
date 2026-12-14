package com.example.worklink.ui.candidate

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseFragment
import com.example.worklink.core.ext.simpleViewModelFactory
import com.example.worklink.data.db.entity.JobEntity
import com.example.worklink.data.repository.JobRepository
import kotlinx.coroutines.launch
import android.view.LayoutInflater
import android.view.ViewGroup
import com.example.worklink.databinding.FragmentCandidateListBinding
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData

class CandidateSavedViewModel(private val repository: JobRepository) : ViewModel() {
    val saved: LiveData<List<JobEntity>> = repository.observeSavedJobs()
        .asLiveData()

    fun toggleSaved(jobId: Long) {
        viewModelScope.launch { repository.toggleSaved(jobId) }
    }
}

/** Tab "Đã lưu" của Ứng viên (Figma "Ứng viên - Việc làm đã lưu"): bảng saved_jobs, bấm dấu trang để bỏ lưu. */
class CandidateSavedFragment : BaseFragment() {

    private var _binding: FragmentCandidateListBinding? = null
    private val binding get() = _binding!!

    private val viewModel by lazy {
        val repo = requireContext().appContainer.jobRepository
        ViewModelProvider(this, simpleViewModelFactory { CandidateSavedViewModel(repo) })[CandidateSavedViewModel::class.java]
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCandidateListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.tvListTitle.setText(R.string.candidate_saved_title)
        val subtitle = binding.tvListSubtitle
        val empty = binding.tvListEmpty.apply { setText(R.string.candidate_saved_empty) }

        val adapter = CandidateJobAdapter(
            isHorizontalCard = false,
            onJobClick = { openJobDetail(it.id) },
            onBookmarkClick = {
                viewModel.toggleSaved(it.id)
                // Snackbar có nút HOÀN TÁC (Lecture 5): lưu lại tin vừa bỏ.
                snack(R.string.candidate_detail_unsaved_success, R.string.common_undo) { viewModel.toggleSaved(it.id) }
            }
        )
        binding.rvList.apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }

        viewModel.saved.observe(viewLifecycleOwner) { jobs ->
            adapter.submitList(jobs.map { it.toCandidateItem(requireContext(), saved = true) })
            subtitle.text = getString(R.string.candidate_saved_count, jobs.size)
            empty.isVisible = jobs.isEmpty()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // BẮT BUỘC: giải phóng ViewBinding khi View bị hủy (Lecture 7)
    }
}
