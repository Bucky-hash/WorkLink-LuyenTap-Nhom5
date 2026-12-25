package com.example.worklink.ui.candidate

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseFragment
import com.example.worklink.core.ext.simpleViewModelFactory
import com.example.worklink.databinding.FragmentCandidateExploreBinding
import kotlinx.coroutines.launch
import com.google.android.material.dialog.MaterialAlertDialogBuilder
/**
 * Tab Khám phá của Ứng viên, đọc tin đã duyệt từ Room qua [CandidateExploreViewModel].
 *  - "Đề xuất cho bạn": có CV thì xếp theo điểm phù hợp (D3), chưa có CV thì theo bộ lọc chip.
 *  - Ba chip bật/tắt độc lập, cùng áp dụng (AND) với ô tìm kiếm:
 *    Lập trình (category) · Địa điểm (vùng của CV, mặc định Đà Nẵng) · Làm việc từ xa (isRemote).
 * Bấm một việc thì mở [CandidateJobDetailFragment] đè lên tab (Fragment Result API + Back Stack).
 */
class CandidateExploreFragment : BaseFragment() {

    private var _binding: FragmentCandidateExploreBinding? = null
    private val binding get() = _binding!!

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

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCandidateExploreBinding.inflate(inflater, container, false)
        return binding.root
    }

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

        with(binding) {
            rvCandidateRecommendedJobs.apply {
                layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
                adapter = recommendedAdapter
            }
            rvCandidateLatestJobs.apply {
                layoutManager = LinearLayoutManager(requireContext())
                adapter = latestAdapter
            }

            // Ô tìm kiếm: hệ thống tự khôi phục chữ khi xoay; ViewModel nhận lại cùng giá trị nên không lặp.
            etCandidateSearch.doAfterTextChanged {
                viewModel.setKeyword(it?.toString().orEmpty())
            }
            chipCandidateProgramming.setOnClickListener { viewModel.toggleProgramming() }
            chipCandidateLocation.setOnClickListener { viewModel.toggleRegion() }
            chipCandidateRemote.setOnClickListener { viewModel.toggleRemote() }

            // Các nút chưa có màn đích.
            btnCandidateFilterSettings.setOnClickListener {
                showSalaryFilter()
            }
            tvCandidateRecommendedSeeAll.setOnClickListener {
                notReady(getString(R.string.candidate_section_recommended))
            }
            tvCandidateLatestSeeAll.setOnClickListener {
                notReady(getString(R.string.candidate_section_latest))
            }
        }

        viewModel.state.observe(viewLifecycleOwner) { render(it) }
        viewLifecycleOwner.lifecycleScope.launch {
            // Lời chào: tên trong CV, chưa có CV thì tên tài khoản.
            val user = requireContext().appContainer.authRepository.currentUser()
            val name = viewModel.state.value?.displayName.orEmpty().ifEmpty { user?.name.orEmpty() }
            if (name.isNotEmpty()) binding.tvCandidateUserName.text = name
        }
    }
    private fun showSalaryFilter() {

        val labels = arrayOf(
            "Tất cả",
            "Từ 10tr",
            "Từ 15tr",
            "Từ 20tr"
        )

        val salaries = intArrayOf(
            0,
            10_000_000,
            15_000_000,
            20_000_000
        )

        val currentSalary =
            viewModel.state.value?.filter?.minSalary ?: 0

        val selected =
            salaries.indexOf(currentSalary).coerceAtLeast(0)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Lọc theo mức lương")
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                viewModel.setMinSalary(salaries[which])
                dialog.dismiss()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }
    private fun render(state: ExploreState) = with(binding) {
        val context = requireContext()
        applyChipState(chipCandidateProgramming, state.filter.onlyProgramming)
        applyChipState(chipCandidateLocation, state.filter.onlyRegion)
        applyChipState(chipCandidateRemote, state.filter.onlyRemote)

        tvCandidateRecommendedHint.setText(
            if (state.recommendedByCv) R.string.candidate_recommend_by_cv else R.string.candidate_recommend_by_filter
        )
        if (state.displayName.isNotEmpty()) {
            tvCandidateUserName.text = state.displayName
        }

        val recommended = state.recommended.map {
            it.job.toCandidateItem(context, it.job.id in state.savedIds, it.score)
        }
        val latest = state.latest.map { it.toCandidateItem(context, it.id in state.savedIds) }
        recommendedAdapter.submitList(recommended)
        latestAdapter.submitList(latest)
        tvCandidateRecommendedEmpty.isVisible = recommended.isEmpty()
        tvCandidateLatestEmpty.isVisible = latest.isEmpty()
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
            // Snackbar có nút HOÀN TÁC (Lecture 5); snack() tự bỏ qua nếu View đã bị hủy.
            snack(
                if (nowSaved) R.string.candidate_detail_saved_success else R.string.candidate_detail_unsaved_success,
                R.string.common_undo
            ) { viewModel.toggleSaved(job.id) { } }
        }
    }

    private fun openJobDetail(job: CandidateJobItem) {
        openJobDetail(job.id)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // Giải phóng ViewBinding, tránh rò rỉ bộ nhớ khi Fragment còn sống mà View đã hủy
    }
}
