package com.example.worklink.ui.candidate

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseFragment
import com.example.worklink.core.ext.simpleViewModelFactory
import kotlinx.coroutines.launch

/**
 * Tab Khám phá của Ứng viên, đọc tin đã duyệt từ Room qua [CandidateExploreViewModel].
 *  - "Đề xuất cho bạn": có CV thì xếp theo điểm phù hợp (D3), chưa có CV thì theo bộ lọc chip.
 *  - Ba chip bật/tắt độc lập, cùng áp dụng (AND) với ô tìm kiếm:
 *    Lập trình (category) · Địa điểm (vùng của CV, mặc định Đà Nẵng) · Làm việc từ xa (isRemote).
 * Bấm một việc thì mở [CandidateJobDetailActivity] (không thay Fragment trong khung tab).
 */
class CandidateExploreFragment : BaseFragment(R.layout.fragment_candidate_explore) {

    private val viewModel by lazy {
        val container = requireContext().appContainer
        val region = getString(R.string.candidate_region_default)
        val programming = getString(R.string.job_category_programming)
        ViewModelProvider(
            this,
            simpleViewModelFactory {
                CandidateExploreViewModel(container.jobRepository, container.cvRepository, region, programming)
            }
        )[CandidateExploreViewModel::class.java]
    }

    private lateinit var recommendedAdapter: CandidateJobAdapter
    private lateinit var latestAdapter: CandidateJobAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        recommendedAdapter = CandidateJobAdapter(
            isHorizontalCard = true,
            onJobClick = ::openJobDetail,
            onBookmarkClick = ::toggleSaveJob
        )
        latestAdapter = CandidateJobAdapter(
            isHorizontalCard = false,
            onJobClick = ::openJobDetail,
            onBookmarkClick = ::toggleSaveJob
        )

        view.findViewById<RecyclerView>(R.id.rv_candidate_recommended_jobs).apply {
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            adapter = recommendedAdapter
        }
        view.findViewById<RecyclerView>(R.id.rv_candidate_latest_jobs).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = latestAdapter
        }

        // Ô tìm kiếm: hệ thống tự khôi phục chữ khi xoay; ViewModel nhận lại cùng giá trị nên không lặp.
        view.findViewById<EditText>(R.id.et_candidate_search).doAfterTextChanged {
            viewModel.setKeyword(it?.toString().orEmpty())
        }
        view.findViewById<View>(R.id.chip_candidate_programming).setOnClickListener { viewModel.toggleProgramming() }
        view.findViewById<View>(R.id.chip_candidate_location).setOnClickListener { viewModel.toggleRegion() }
        view.findViewById<View>(R.id.chip_candidate_remote).setOnClickListener { viewModel.toggleRemote() }

        // Các nút chưa có màn đích.
        view.findViewById<View>(R.id.btn_candidate_filter_settings).setOnClickListener {
            notReady(getString(R.string.candidate_cd_filter))
        }
        view.findViewById<View>(R.id.tv_candidate_recommended_see_all).setOnClickListener {
            notReady(getString(R.string.candidate_section_recommended))
        }
        view.findViewById<View>(R.id.tv_candidate_latest_see_all).setOnClickListener {
            notReady(getString(R.string.candidate_section_latest))
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { render(view, it) }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            // Lời chào: tên trong CV, chưa có CV thì tên tài khoản.
            val user = requireContext().appContainer.authRepository.currentUser()
            val name = viewModel.state.value.displayName.ifEmpty { user?.name.orEmpty() }
            if (name.isNotEmpty()) view.findViewById<TextView>(R.id.tv_candidate_user_name).text = name
        }
    }

    private fun render(root: View, state: ExploreState) {
        val context = requireContext()
        applyChipState(root.findViewById(R.id.chip_candidate_programming), state.filter.onlyProgramming)
        applyChipState(root.findViewById(R.id.chip_candidate_location), state.filter.onlyRegion)
        applyChipState(root.findViewById(R.id.chip_candidate_remote), state.filter.onlyRemote)

        root.findViewById<TextView>(R.id.tv_candidate_recommended_hint).setText(
            if (state.recommendedByCv) R.string.candidate_recommend_by_cv else R.string.candidate_recommend_by_filter
        )
        if (state.displayName.isNotEmpty()) {
            root.findViewById<TextView>(R.id.tv_candidate_user_name).text = state.displayName
        }

        val recommended = state.recommended.map {
            it.job.toCandidateItem(context, it.job.id in state.savedIds, it.score)
        }
        val latest = state.latest.map { it.toCandidateItem(context, it.id in state.savedIds) }
        recommendedAdapter.submitList(recommended)
        latestAdapter.submitList(latest)
        root.findViewById<View>(R.id.tv_candidate_recommended_empty).isVisible = recommended.isEmpty()
        root.findViewById<View>(R.id.tv_candidate_latest_empty).isVisible = latest.isEmpty()
    }

    private fun applyChipState(chip: TextView, isSelected: Boolean) {
        chip.setBackgroundResource(
            if (isSelected) R.drawable.bg_candidate_chip_selected else R.drawable.bg_candidate_chip_normal
        )
        chip.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (isSelected) R.color.candidate_bg_white else R.color.candidate_text_primary
            )
        )
    }

    private fun toggleSaveJob(job: CandidateJobItem) {
        viewModel.toggleSaved(job.id) { nowSaved ->
            if (isAdded) {
                toast(if (nowSaved) R.string.candidate_detail_saved_success else R.string.candidate_detail_unsaved_success)
            }
        }
    }

    private fun openJobDetail(job: CandidateJobItem) {
        startActivity(CandidateJobDetailActivity.newIntent(requireContext(), job.id))
    }
}
