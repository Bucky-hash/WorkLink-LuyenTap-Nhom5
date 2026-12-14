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
import com.example.worklink.databinding.ActivityRegisterBinding
import com.example.worklink.ui.candidate.cv.CreateCvActivity
import kotlinx.coroutines.launch

/** Ứng viên - Đăng ký (Figma "Ứng viên - Đăng ký"): Email, Mật khẩu, điều khoản. */
class RegisterActivity : BaseActivity() {

    private lateinit var binding: ActivityRegisterBinding

    private val repository: AuthRepository by lazy { appContainer.authRepository }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Figma Đăng ký không có dòng phụ dưới "worklink" nên ẩn đi.
        binding.authHeader.setupTabs(AuthTab.REGISTER, subtitleRes = null) { tab ->
            if (tab == AuthTab.LOGIN) switchTo(LoginActivity::class.java)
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

            btnRegister.setOnClickListener { submit() }
            tvTerms.setOnClickListener { toast(R.string.auth_feature_wip) }
            tvGoLogin.setOnClickListener { switchTo(LoginActivity::class.java) }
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

        binding.btnRegister.isEnabled = false
        lifecycleScope.launch {
            val result = repository.register(email, password)
            binding.btnRegister.isEnabled = true
            when (result) {
                // Đăng ký xong thì sang Tạo CV; Lưu CV mới vào màn chính của Ứng viên.
                is AuthResult.Success -> switchTo(CreateCvActivity::class.java)
                is AuthResult.Failure -> binding.tilEmail.error = getString(result.messageRes)
            }
        }
    }
}
