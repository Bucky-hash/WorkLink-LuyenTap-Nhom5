package com.example.worklink.ui.admin

import android.content.DialogInterface
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.worklink.R
import com.example.worklink.ui.common.showJobDetailDialog
import com.example.worklink.core.base.BaseFragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.worklink.appContainer
import com.example.worklink.core.ext.simpleViewModelFactory
import kotlinx.coroutines.launch
import com.example.worklink.data.model.AdminJob
import com.example.worklink.data.model.JobStatus
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import android.view.LayoutInflater
import android.view.ViewGroup
import com.example.worklink.databinding.FragmentAdminJobApprovalBinding
import com.example.worklink.databinding.DialogAdminRejectReasonBinding

/**
 * Tab Duyệt tin của Quản trị. Duyệt và Từ chối đều có hộp thoại xác nhận;
 * Từ chối bắt buộc nhập lý do trong hộp thoại (không còn ô nhập trong từng dòng).
 */
class JobApprovalFragment : BaseFragment() {

    private var _binding: FragmentAdminJobApprovalBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: AdminJobAdapter

    /**
     * Chip lọc: khóa null = "Tất cả". Tính lại từ binding mỗi lần gọi,
     * không giữ tham chiếu View trong field của Fragment (tránh rò rỉ khi View bị hủy).
     */
    private val chips: Map<JobStatus?, TextView>
        get() = linkedMapOf(
            null to binding.tvAdminJobFilterAll,
            JobStatus.PENDING to binding.tvAdminJobFilterPending,
            JobStatus.APPROVED to binding.tvAdminJobFilterApproved,
            JobStatus.REJECTED to binding.tvAdminJobFilterRejected
        )

    private val viewModel by lazy {
        val repo = requireContext().appContainer.adminRepository
        ViewModelProvider(this, simpleViewModelFactory { AdminJobsViewModel(repo) })[AdminJobsViewModel::class.java]
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAdminJobApprovalBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        chips.forEach { (status, chip) ->
            chip.setOnClickListener { viewModel.setStatus(status) }
        }

        adapter = AdminJobAdapter(
            onDetail = { job ->
                viewLifecycleOwner.lifecycleScope.launch {
                    requireContext().appContainer.jobRepository.findJob(job.id)?.let { requireContext().showJobDetailDialog(it) }
                }
            },
            onApprove = ::confirmApprove,
            onReject = ::askRejectReason
        )
        binding.rvAdminJobs.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@JobApprovalFragment.adapter
        }

        binding.edtAdminJobsSearch.doAfterTextChanged { viewModel.setQuery(it?.toString().orEmpty()) }

        viewModel.jobs.observe(viewLifecycleOwner) { adapter.submitList(it) }
        // Quan sát số lượng tin theo trạng thái
        viewModel.statusCounts.observe(viewLifecycleOwner) { counts ->

            binding.tvAdminJobFilterAll.text =
                "Tất cả (${counts[null] ?: 0})"

            binding.tvAdminJobFilterPending.text =
                "Chờ duyệt (${counts[JobStatus.PENDING] ?: 0})"

            binding.tvAdminJobFilterApproved.text =
                "Đã duyệt (${counts[JobStatus.APPROVED] ?: 0})"

            binding.tvAdminJobFilterRejected.text =
                "Từ chối (${counts[JobStatus.REJECTED] ?: 0})"
        }
        viewModel.status.observe(viewLifecycleOwner) { selected ->
            chips.forEach { (status, chip) -> chip.isSelected = status == selected }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // BẮT BUỘC: giải phóng ViewBinding khi View bị hủy (Lecture 7)
    }

    private fun confirmApprove(job: AdminJob) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.admin_job_approve_dialog_title)
            .setMessage(getString(R.string.admin_job_approve_dialog_message, job.title))
            .setNegativeButton(R.string.admin_action_cancel, null)
            .setPositiveButton(R.string.admin_job_approve) { _, _ ->
                viewModel.approve(job.id)
                snack(R.string.admin_job_approved_toast)
            }
            .show()
    }

    /** Hộp thoại từ chối: bắt buộc có lý do, thiếu thì báo lỗi và giữ hộp thoại mở. */
    private fun askRejectReason(job: AdminJob) {
        val dialogBinding = DialogAdminRejectReasonBinding.inflate(layoutInflater)
        val reasonLayout = dialogBinding.tilAdminRejectReason
        val reasonInput = dialogBinding.etAdminRejectReason
        reasonInput.doAfterTextChanged { reasonLayout.error = null }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.admin_job_reject_dialog_title)
            .setMessage(getString(R.string.admin_job_reject_dialog_message, job.title))
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.admin_action_cancel, null)
            // Gán null rồi tự bắt sự kiện ở onShow để không tự đóng khi thiếu lý do.
            .setPositiveButton(R.string.admin_job_reject, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val reason = reasonInput.text?.toString().orEmpty().trim()
                if (reason.isEmpty()) {
                    reasonLayout.error = getString(R.string.admin_job_reject_reason_required)
                    return@setOnClickListener
                }
                viewModel.reject(job.id, reason)
                dialog.dismiss()
                snack(R.string.admin_job_rejected_toast)
            }
        }
        dialog.show()
    }
}
