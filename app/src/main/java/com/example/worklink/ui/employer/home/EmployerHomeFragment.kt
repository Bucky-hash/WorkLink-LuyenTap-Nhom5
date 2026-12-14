package com.example.worklink.ui.employer.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.Space
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.example.worklink.R
import com.example.worklink.core.base.BaseFragment
import androidx.lifecycle.ViewModelProvider
import com.example.worklink.appContainer
import com.example.worklink.core.ext.dp
import com.example.worklink.core.ext.simpleViewModelFactory
import com.example.worklink.data.model.EmployerHomeState
import com.example.worklink.data.model.RecentApplicant
import com.example.worklink.data.model.RecruitmentSummary
import com.example.worklink.ui.account.AccountActivity
import com.example.worklink.ui.employer.applicants.openApplicantDetail
import com.example.worklink.ui.employer.company.CompanyProfileActivity
import com.example.worklink.ui.employer.post.PostJobActivity
import com.example.worklink.ui.notifications.NotificationsActivity
import com.example.worklink.ui.employer.EmployerHomeViewModel
import java.io.File
import com.example.worklink.ui.employer.EmployerTabNavigator
import android.view.ViewGroup
import com.example.worklink.databinding.FragmentEmployerHomeBinding
import com.example.worklink.databinding.ItemEmployerSummaryBinding
import com.example.worklink.databinding.ItemEmployerShortcutBinding
import com.example.worklink.databinding.ItemEmployerApplicantBinding

/**
 * Trang chủ Nhà tuyển dụng (Figma: "Nhà tuyển dụng - Trang chủ"):
 * lời chào + chuông, 4 số liệu tuyển dụng, 8 lối tắt, 3 hồ sơ mới nhất.
 *
 * Màn này chỉ hiển thị. Dữ liệu lấy từ Room qua [EmployerHomeViewModel] (LiveData), tự vẽ lại khi dữ liệu đổi.
 */
class EmployerHomeFragment : BaseFragment() {

    private var _binding: FragmentEmployerHomeBinding? = null
    private val binding get() = _binding!!

    private val tabNavigator get() = activity as? EmployerTabNavigator

    private val viewModel by lazy {
        val repo = requireContext().appContainer.employerRepository
        ViewModelProvider(this, simpleViewModelFactory { EmployerHomeViewModel(repo) })[EmployerHomeViewModel::class.java]
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentEmployerHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel.state.observe(viewLifecycleOwner) { state -> render(state) }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // BẮT BUỘC: giải phóng ViewBinding khi View bị hủy (Lecture 7)
    }

    private fun render(state: EmployerHomeState) {
        bindHeader(state)
        bindSummary(binding.summaryContainer, state.summary)
        bindShortcuts(binding.shortcutContainer)
        bindApplicants(state.recentApplicants)
    }

    // ------------------------------------------------------------------ Lời chào + chuông

    private fun bindHeader(state: EmployerHomeState) {
        binding.companyName.text = state.companyName

        val badge = binding.notificationBadge
        badge.isVisible = state.unreadNotifications > 0
        badge.text = if (state.unreadNotifications > 99) {
            getString(R.string.employer_unread_overflow)
        } else {
            state.unreadNotifications.toString()
        }

        binding.companyAvatar.setOnClickListener {
            onShortcutClick(EmployerShortcut.COMPANY_PROFILE)
        }
        binding.notificationButton.setOnClickListener {
            startActivity(NotificationsActivity.newIntent(requireContext()))
        }
    }

    // ------------------------------------------------------------------ 4 số liệu (lưới 2 x 2)

    private fun bindSummary(container: LinearLayout, summary: RecruitmentSummary) {
        val inflater = LayoutInflater.from(container.context)
        val metrics = listOf(
            SummaryMetric(summary.activePosts, R.string.employer_home_metric_active_posts, R.drawable.ic_emp_stat_posts),
            SummaryMetric(summary.newApplications, R.string.employer_home_metric_new_applications, R.drawable.ic_emp_stat_new_cv),
            SummaryMetric(summary.interviewsToday, R.string.employer_home_metric_interviews_today, R.drawable.ic_emp_stat_interview),
            SummaryMetric(summary.expiringPosts, R.string.employer_home_metric_expiring_posts, R.drawable.ic_emp_stat_expiring)
        )
        val cards = metrics.map { metric ->
            ItemEmployerSummaryBinding.inflate(inflater, container, false).apply {
                metricValue.text = getString(R.string.employer_home_metric_value, metric.value)
                metricLabel.setText(metric.label)
                metricIcon.setImageResource(metric.icon)
            }.root
        }
        fillGrid(container, cards, columns = 2, columnGapDp = 8, rowGapDp = 8)
    }

    private class SummaryMetric(
        val value: Int,
        @StringRes val label: Int,
        @DrawableRes val icon: Int
    )

    // ------------------------------------------------------------------ 8 lối tắt (lưới 4 x 2)

    private fun bindShortcuts(container: LinearLayout) {
        val inflater = LayoutInflater.from(container.context)
        val cells = EmployerShortcut.entries.map { shortcut ->
            ItemEmployerShortcutBinding.inflate(inflater, container, false).apply {
                shortcutIcon.setImageResource(shortcut.icon)
                shortcutLabel.setText(shortcut.label)
                // Nhãn có xuống dòng "\n"; TalkBack đọc liền một cụm cho tự nhiên.
                root.contentDescription = getString(shortcut.label).replace('\n', ' ')
                root.setOnClickListener { onShortcutClick(shortcut) }
            }.root
        }
        fillGrid(container, cells, columns = 4, columnGapDp = 4, rowGapDp = 8)
    }

    private fun onShortcutClick(shortcut: EmployerShortcut) {
        val tabId = shortcut.targetTabId
        if (tabId != null) {
            tabNavigator?.openEmployerTab(tabId)
        } else if (shortcut == EmployerShortcut.ACCOUNT_SETTINGS) {
            startActivity(AccountActivity.newIntent(requireContext()))
        } else if (shortcut == EmployerShortcut.POST_JOB) {
            startActivity(PostJobActivity.newIntent(requireContext()))
        } else if (shortcut == EmployerShortcut.COMPANY_PROFILE) {
            startActivity(CompanyProfileActivity.newIntent(requireContext()))
        } else {
            // Còn "Thống kê": chưa có màn trong Figma.
            notReady(getString(shortcut.label).replace('\n', ' '))
        }
    }

    // ------------------------------------------------------------------ Hồ sơ mới nhất

    private fun bindApplicants(applicants: List<RecentApplicant>) {
        binding.viewAllApplicants.setOnClickListener {
            tabNavigator?.openEmployerTab(R.id.tab_employer_candidates)
        }

        val container = binding.applicantContainer
        val inflater = LayoutInflater.from(container.context)
        container.removeAllViews()

        applicants.forEachIndexed { index, applicant ->
            val row = ItemEmployerApplicantBinding.inflate(inflater, container, false)
            bindApplicant(row, applicant)
            container.addView(
                row.root,
                LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                    if (index > 0) topMargin = container.context.dp(7)
                }
            )
        }
    }

    private fun bindApplicant(row: ItemEmployerApplicantBinding, applicant: RecentApplicant) {
        val context = row.root.context

        row.applicantName.text = applicant.name
        row.applicantMeta.text = getString(
            R.string.employer_applicant_meta,
            applicant.position,
            applicant.experienceYears
        )

        row.applicantStatus.apply {
            setText(applicant.status.labelRes())
            setBackgroundResource(applicant.status.badgeBackground())
            setTextColor(ContextCompat.getColor(context, applicant.status.badgeTextColor()))
        }

        // Có ảnh thật thì phủ kín khung, bỏ đệm và màu tint của biểu tượng mặc định.
        applicant.avatarPath?.takeIf { File(it).exists() }?.let { path ->
            row.applicantAvatar.apply {
                setPadding(0, 0, 0, 0)
                imageTintList = null
                setImageURI(android.net.Uri.fromFile(File(path)))
            }
        }

        row.actionViewProfile.setOnClickListener {
            openApplicantDetail(applicant.id)
        }
        row.actionMessage.setOnClickListener {
            tabNavigator?.openEmployerTab(R.id.tab_employer_inbox)
        }
    }

    // ------------------------------------------------------------------ Tiện ích

    /**
     * Xếp [cells] thành lưới [columns] cột bằng các hàng LinearLayout, mỗi ô chia đều chiều rộng.
     * Hàng cuối thiếu ô thì chèn ô trống để các ô còn lại không bị kéo giãn.
     */
    private fun fillGrid(
        container: LinearLayout,
        cells: List<View>,
        columns: Int,
        columnGapDp: Int,
        rowGapDp: Int
    ) {
        val context = container.context
        container.removeAllViews()

        cells.chunked(columns).forEachIndexed { rowIndex, rowCells ->
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }

            rowCells.forEachIndexed { column, cell ->
                row.addView(cell, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply {
                    if (column > 0) marginStart = context.dp(columnGapDp)
                })
            }
            repeat(columns - rowCells.size) {
                row.addView(Space(context), LinearLayout.LayoutParams(0, 0, 1f).apply {
                    marginStart = context.dp(columnGapDp)
                })
            }

            container.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                if (rowIndex > 0) topMargin = context.dp(rowGapDp)
            })
        }
    }
}
