package com.example.worklink.ui.admin

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseFragment
import com.example.worklink.core.ext.simpleViewModelFactory
import com.example.worklink.data.model.AdminUser
import com.example.worklink.data.model.UserRole
import com.example.worklink.data.model.UserStatus
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import android.view.LayoutInflater
import android.view.ViewGroup
import com.example.worklink.databinding.FragmentAdminUserManagementBinding

/** Tab Người dùng của Quản trị: tìm theo tên / email, lọc theo vai trò, bấm một dòng để Khóa / Mở khóa. */
class UserManagementFragment : BaseFragment() {

    private var _binding: FragmentAdminUserManagementBinding? = null
    private val binding get() = _binding!!

    private val viewModel by lazy {
        val repo = requireContext().appContainer.adminRepository
        ViewModelProvider(this, simpleViewModelFactory { AdminUsersViewModel(repo) })[AdminUsersViewModel::class.java]
    }

    /** Chip lọc: khóa null = "Tất cả". Lấy từ binding, không giữ View trong field của Fragment. */
    private val chips: Map<UserRole?, TextView>
        get() = linkedMapOf(
            null to binding.tvAdminFilterAll,
            UserRole.CANDIDATE to binding.tvAdminFilterCandidate,
            UserRole.EMPLOYER to binding.tvAdminFilterRecruiter
        )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAdminUserManagementBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        chips.forEach { (role, chip) -> chip.setOnClickListener { viewModel.setRole(role) } }

        val adapter = AdminUserAdapter(onClick = ::confirmToggleLock)
        binding.rvAdminUsers.apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }

        binding.edtAdminUsersSearch
            .doAfterTextChanged { viewModel.setQuery(it?.toString().orEmpty()) }

        viewModel.users.observe(viewLifecycleOwner) { adapter.submitList(it) }
        viewModel.role.observe(viewLifecycleOwner) { selected ->
            chips.forEach { (role, chip) -> chip.isSelected = role == selected }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // BẮT BUỘC: giải phóng ViewBinding khi View bị hủy (Lecture 7)
    }

    private fun confirmToggleLock(user: AdminUser) {
        val locking = user.status == UserStatus.ACTIVE
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (locking) R.string.admin_user_lock_title else R.string.admin_user_unlock_title)
            .setMessage(
                getString(
                    if (locking) R.string.admin_user_lock_message else R.string.admin_user_unlock_message,
                    user.name
                )
            )
            .setNegativeButton(R.string.admin_action_cancel, null)
            .setPositiveButton(if (locking) R.string.admin_user_lock else R.string.admin_user_unlock) { _, _ ->
                viewModel.toggleLock(user)
                // Snackbar có nút HOÀN TÁC (Lecture 5): đảo lại trạng thái vừa đổi.
                snack(
                    if (locking) R.string.admin_user_locked_toast else R.string.admin_user_unlocked_toast,
                    R.string.common_undo
                ) {
                    viewModel.toggleLock(user.copy(status = if (locking) UserStatus.LOCKED else UserStatus.ACTIVE))
                }
            }
            .show()
    }
}
