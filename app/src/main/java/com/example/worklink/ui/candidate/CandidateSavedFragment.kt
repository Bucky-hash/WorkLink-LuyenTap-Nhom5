package com.example.worklink.ui.candidate

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseFragment
import com.example.worklink.core.ext.simpleViewModelFactory
import com.example.worklink.data.db.entity.JobEntity
import com.example.worklink.data.repository.JobRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CandidateSavedViewModel(private val repository: JobRepository) : ViewModel() {
    /** null = đang tải. */
    val saved: StateFlow<List<JobEntity>?> = repository.observeSavedJobs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun toggleSaved(jobId: Long) {
        viewModelScope.launch { repository.toggleSaved(jobId) }
    }
}

/** Tab "Đã lưu" của Ứng viên (Figma "Ứng viên - Việc làm đã lưu"): bảng saved_jobs, bấm dấu trang để bỏ lưu. */
class CandidateSavedFragment : BaseFragment(R.layout.fragment_candidate_list) {

    private val viewModel by lazy {
        val repo = requireContext().appContainer.jobRepository
        ViewModelProvider(this, simpleViewModelFactory { CandidateSavedViewModel(repo) })[CandidateSavedViewModel::class.java]
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<TextView>(R.id.tv_list_title).setText(R.string.candidate_saved_title)
        val subtitle = view.findViewById<TextView>(R.id.tv_list_subtitle)
        val empty = view.findViewById<TextView>(R.id.tv_list_empty).apply { setText(R.string.candidate_saved_empty) }

        val adapter = CandidateJobAdapter(
            isHorizontalCard = false,
            onJobClick = { startActivity(CandidateJobDetailActivity.newIntent(requireContext(), it.id)) },
            onBookmarkClick = {
                viewModel.toggleSaved(it.id)
                toast(R.string.candidate_detail_unsaved_success)
            }
        )
        view.findViewById<RecyclerView>(R.id.rv_list).apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.saved.collect { jobs ->
                    if (jobs == null) return@collect
                    adapter.submitList(jobs.map { it.toCandidateItem(requireContext(), saved = true) })
                    subtitle.text = getString(R.string.candidate_saved_count, jobs.size)
                    empty.isVisible = jobs.isEmpty()
                }
            }
        }
    }
}
