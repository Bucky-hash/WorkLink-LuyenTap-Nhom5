package com.example.worklink.ui.candidate.auth

import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.lifecycle.lifecycleScope
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseActivity
import com.example.worklink.core.ext.hideKeyboard
import com.example.worklink.core.ext.toast
import com.example.worklink.data.repository.AuthRepository
import com.example.worklink.data.repository.AuthResult
import com.example.worklink.databinding.ActivityLoginBinding
import com.example.worklink.ui.common.mainActivityClass
import kotlinx.coroutines.launch

/** Ứng viên - Đăng nhập (Figma "Ứng viên - Đăng nhập"). */
class LoginActivity : BaseActivity() {

    private lateinit var binding: ActivityLoginBinding

    private val repository: AuthRepository by lazy { appContainer.authRepository }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.authHeader.setupTabs(AuthTab.LOGIN, R.string.auth_login_subtitle) { tab ->
            if (tab == AuthTab.REGISTER) switchTo(RegisterActivity::class.java)
        }

        with(binding) {
            tilPassword.bindPasswordToggle()
            tilEmail.clearErrorOnTyping()
            tilPassword.clearErrorOnTyping()

            etPassword.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    submit()
                    true
                } else {
                    false
                }
            }

            btnLogin.setOnClickListener { submit() }
            tvForgotPassword.setOnClickListener { toast(R.string.auth_feature_wip) }
            tvGoRegister.setOnClickListener { switchTo(RegisterActivity::class.java) }
        }
    }

    private fun submit() {
        val email = binding.etEmail.text?.toString().orEmpty().trim()
        val password = binding.etPassword.text?.toString().orEmpty()

        val emailError = AuthFormValidator.emailError(email)
        val passwordError = AuthFormValidator.passwordError(password)
        binding.tilEmail.error = emailError?.let { getString(it) }
        binding.tilPassword.error = passwordError?.let { getString(it) }
        if (emailError != null || passwordError != null) return

        binding.etPassword.hideKeyboard()
        val remember = binding.cbRemember.isChecked

        binding.btnLogin.isEnabled = false
        lifecycleScope.launch {
            val result = repository.login(email, password, remember)
            binding.btnLogin.isEnabled = true
            when (result) {
                // Vai trò lấy từ tài khoản, không cho người dùng tự chọn.
                is AuthResult.Success -> openMain(result.role.mainActivityClass())
                is AuthResult.Failure -> toast(result.messageRes)
            }
        }
    }
}
