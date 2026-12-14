package com.example.worklink.ui.admin

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.lifecycle.ViewModelProvider
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseFragment
import com.example.worklink.core.ext.simpleViewModelFactory
import java.text.NumberFormat
import java.util.Locale
import android.view.LayoutInflater
import android.view.ViewGroup
import com.example.worklink.databinding.FragmentAdminDashboardBinding

/** Tab Tổng quan của Quản trị: bốn số liệu đếm từ Room, tự cập nhật khi dữ liệu đổi. */
class AdminDashboardFragment : BaseFragment() {

    private var _binding: FragmentAdminDashboardBinding? = null
    private val binding get() = _binding!!

    private val numberFormat = NumberFormat.getInstance(Locale("vi", "VN"))

    private val viewModel by lazy {
        val repo = requireContext().appContainer.adminRepository
        ViewModelProvider(this, simpleViewModelFactory { AdminDashboardViewModel(repo) })[AdminDashboardViewModel::class.java]
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAdminDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel.stats.observe(viewLifecycleOwner) { s ->
            with(binding) {
                setStat(tvAdminStatTotalUsers, s.totalUsers)
                setStat(tvAdminStatTotalJobs, s.totalJobs)
                setStat(tvAdminStatRecruiters, s.recruiters)
                setStat(tvAdminStatActiveJobs, s.activeJobs)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // BẮT BUỘC: giải phóng ViewBinding khi View bị hủy (Lecture 7)
    }

    private fun setStat(target: TextView, value: Int) {
        target.text = numberFormat.format(value)
    }
}
