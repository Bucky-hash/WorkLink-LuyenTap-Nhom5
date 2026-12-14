package com.example.worklink.ui.account

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseFragment
import com.example.worklink.core.ext.simpleViewModelFactory
import com.example.worklink.data.db.entity.CvWithDetails
import com.example.worklink.data.db.entity.UserEntity
import com.example.worklink.data.model.CompanyProfile
import com.example.worklink.data.model.UserRole
import com.example.worklink.data.repository.AuthRepository
import com.example.worklink.data.repository.AuthResult
import com.example.worklink.data.repository.CompanyRepository
import com.example.worklink.data.repository.CvRepository
import com.example.worklink.ui.admin.labelRes
import com.example.worklink.ui.candidate.auth.AuthFormValidator
import com.example.worklink.ui.candidate.auth.LoginActivity
import com.example.worklink.ui.candidate.auth.openMain
import com.example.worklink.ui.candidate.cv.CreateCvActivity
import com.example.worklink.ui.employer.company.CompanyProfileActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import android.view.ViewGroup
import com.example.worklink.databinding.FragmentAccountBinding
import com.example.worklink.databinding.ItemDetailRowBinding
import com.example.worklink.databinding.DialogChangePasswordBinding
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData

data class AccountState(
    val user: UserEntity? = null,
    val cv: CvWithDetails? = null,
    val company: CompanyProfile? = null
)

class AccountViewModel(
    private val authRepository: AuthRepository,
    private val cvRepository: CvRepository,
    companyRepository: CompanyRepository
) : ViewModel() {

    // Hồ sơ công ty chỉ có với Nhà tuyển dụng; CV chỉ có với Ứng viên (vai trò khác nhận null).
    val state: LiveData<AccountState> = combine(
        flow { emit(authRepository.currentUser()) },
        cvRepository.observeMyLatest(),
        companyRepository.observeMine()
    ) { user, cv, company ->
        AccountState(
            user = user,
            cv = cv.takeIf { user?.role == UserRole.CANDIDATE },
            company = company.takeIf { user?.role == UserRole.EMPLOYER }
        )
    }.asLiveData()

    fun deleteCv(cvId: Long) {
        viewModelScope.launch { cvRepository.deleteMyCv(cvId) }
    }

    fun changePassword(current: String, new: String, onDone: (AuthResult) -> Unit) {
        viewModelScope.launch { onDone(authRepository.changePassword(current, new)) }
    }
}

/**
 * Tài khoản dùng chung cho cả ba vai trò (Figma "Ứng viên - Hồ sơ cá nhân"):
 * thông tin người dùng, CV của tôi (Ứng viên), Chỉnh sửa hồ sơ, Đổi mật khẩu, Đăng xuất.
 */
class AccountFragment : BaseFragment() {

    private var _binding: FragmentAccountBinding? = null
    private val binding get() = _binding!!

    private val viewModel by lazy {
        val c = requireContext().appContainer
        ViewModelProvider(
            this,
            simpleViewModelFactory { AccountViewModel(c.authRepository, c.cvRepository, c.companyRepository) }
        )[AccountViewModel::class.java]
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAccountBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnAccountBack.apply {
            isVisible = arguments?.getBoolean(ARG_SHOW_BACK) == true
            setOnClickListener { requireActivity().finish() }
        }
        binding.btnAccountLogout.setOnClickListener { confirmLogout() }
        binding.btnAccountChangePassword.setOnClickListener { showChangePassword() }

        viewModel.state.observe(viewLifecycleOwner) { render(it) }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // BẮT BUỘC: giải phóng ViewBinding khi View bị hủy (Lecture 7)
    }

    private fun render(state: AccountState) {
        val user = state.user ?: return
        val cv = state.cv?.cv
        val company = state.company
        val displayName = cv?.fullName?.takeIf { it.isNotBlank() } ?: company?.name?.takeIf { it.isNotBlank() } ?: user.name

        binding.tvAccountAvatar.text = displayName.firstOrNull()?.uppercase() ?: "?"
        binding.tvAccountName.text = displayName
        binding.tvAccountEmail.text = user.email
        binding.tvAccountRole.setText(user.role.labelRes())
        bindAvatar(cv?.avatarPath)

        // Ba dòng chi tiết theo vai trò.
        val notUpdated = getString(R.string.common_not_updated)
        val rows: List<Pair<Int, String>> = when (user.role) {
            UserRole.CANDIDATE -> listOf(
                R.string.account_detail_phone to (cv?.phone ?: ""),
                R.string.account_detail_address to (cv?.address ?: ""),
                R.string.account_detail_position to (cv?.targetPosition ?: "")
            )
            UserRole.EMPLOYER -> listOf(
                R.string.account_detail_company to (company?.name ?: user.name),
                R.string.account_detail_phone to (company?.phone ?: ""),
                R.string.account_detail_address to (company?.address ?: "")
            )
            UserRole.ADMIN -> emptyList()
        }
        val details = binding.llAccountDetails
        details.removeAllViews()
        rows.forEach { (label, value) ->
            val row = ItemDetailRowBinding.inflate(layoutInflater, details, false)
            row.tvDetailLabel.setText(label)
            row.tvDetailValue.text = value.ifBlank { notUpdated }
            details.addView(row.root)
        }
        details.isVisible = rows.isNotEmpty()

        bindCvSection(user, state.cv)

        binding.btnAccountEditProfile.apply {
            isVisible = user.role != UserRole.ADMIN
            setOnClickListener {
                when (user.role) {
                    UserRole.CANDIDATE -> startActivity(CreateCvActivity.newIntent(requireContext()))
                    UserRole.EMPLOYER -> startActivity(CompanyProfileActivity.newIntent(requireContext()))
                    UserRole.ADMIN -> Unit
                }
            }
        }
    }

    private fun bindAvatar(path: String?) {
        val image = binding.ivAccountAvatar
        val file = path?.takeIf { it.startsWith("/") }?.let(::File)?.takeIf { it.exists() }
        image.isVisible = file != null
        if (file != null) image.setImageURI(Uri.fromFile(file))
    }

    private fun bindCvSection(user: UserEntity, cv: CvWithDetails?) {
        val section = binding.llAccountCvSection
        section.isVisible = user.role == UserRole.CANDIDATE
        if (user.role != UserRole.CANDIDATE) return

        binding.llAccountCvItem.isVisible = cv != null
        binding.tvAccountCvEmpty.isVisible = cv == null
        val button = binding.btnAccountCv
        button.setText(if (cv == null) R.string.account_cv_create else R.string.account_cv_edit)
        button.setOnClickListener { startActivity(CreateCvActivity.newIntent(requireContext())) }
        if (cv == null) return

        val title = cv.cv.title.ifBlank { cv.cv.fullName }
        binding.tvAccountCvTitle.text = title
        binding.tvAccountCvMeta.text = getString(
            R.string.account_cv_meta,
            cv.cv.targetPosition.ifBlank { getString(R.string.common_not_updated) },
            getString(if (cv.cv.allowEmployerView) R.string.account_cv_public else R.string.account_cv_draft)
        )
        binding.tvAccountCvDelete.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.account_cv_delete_title)
                .setMessage(getString(R.string.account_cv_delete_message, title))
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.common_delete) { _, _ ->
                    viewModel.deleteCv(cv.cv.id)
                    snack(R.string.account_cv_deleted)
                }
                .show()
        }
    }

    private fun showChangePassword() {
        // ViewBinding cho layout của hộp thoại (không có parent nên chỉ truyền layoutInflater).
        val dialogBinding = DialogChangePasswordBinding.inflate(layoutInflater)
        val currentLayout = dialogBinding.tilPasswordCurrent
        val newLayout = dialogBinding.tilPasswordNew
        val confirmLayout = dialogBinding.tilPasswordConfirm
        val current = dialogBinding.etPasswordCurrent
        val newPassword = dialogBinding.etPasswordNew
        val confirm = dialogBinding.etPasswordConfirm
        listOf(current to currentLayout, newPassword to newLayout, confirm to confirmLayout).forEach { (edit, layout) ->
            edit.doAfterTextChanged { layout.error = null }
        }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.account_change_password)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.common_save, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val currentText = current.text?.toString().orEmpty()
                val newText = newPassword.text?.toString().orEmpty()
                val confirmText = confirm.text?.toString().orEmpty()
                val newError = AuthFormValidator.passwordError(newText)
                currentLayout.error = if (currentText.isEmpty()) getString(R.string.auth_error_password_empty) else null
                newLayout.error = newError?.let { getString(it) }
                confirmLayout.error = if (confirmText != newText) getString(R.string.account_password_mismatch) else null
                if (currentText.isEmpty() || newError != null || confirmText != newText) return@setOnClickListener

                viewModel.changePassword(currentText, newText) { result ->
                    when (result) {
                        is AuthResult.Success -> {
                            dialog.dismiss()
                            snack(R.string.account_password_changed)
                        }
                        is AuthResult.Failure -> currentLayout.error = getString(result.messageRes)
                    }
                }
            }
        }
        dialog.show()
    }

    private fun confirmLogout() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.account_logout_title)
            .setMessage(R.string.account_logout_message)
            .setNegativeButton(R.string.account_cancel, null)
            .setPositiveButton(R.string.account_logout) { _, _ ->
                requireContext().appContainer.authRepository.logout()
                requireActivity().openMain(LoginActivity::class.java)
            }
            .show()
    }

    companion object {
        private const val ARG_SHOW_BACK = "show_back"

        fun newInstance(showBack: Boolean = false) = AccountFragment().apply {
            arguments = Bundle().apply { putBoolean(ARG_SHOW_BACK, showBack) }
        }
    }
}
