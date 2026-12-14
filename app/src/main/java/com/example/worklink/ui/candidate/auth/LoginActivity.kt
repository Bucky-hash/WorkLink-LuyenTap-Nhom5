package com.example.worklink.ui.candidate.auth

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.CheckBox
import com.example.worklink.R
import com.example.worklink.core.base.BaseActivity
import com.example.worklink.core.ext.hideKeyboard
import com.example.worklink.core.ext.toast
import androidx.lifecycle.lifecycleScope
import com.example.worklink.data.repository.AuthRepository
import com.example.worklink.data.repository.AuthResult
import kotlinx.coroutines.launch
import com.example.worklink.appContainer
import com.example.worklink.ui.common.mainActivityClass
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

/** Ứng viên - Đăng nhập (Figma "Ứng viên - Đăng nhập"). */
class LoginActivity : BaseActivity() {

    private val repository: AuthRepository by lazy { appContainer.authRepository }

    private lateinit var emailLayout: TextInputLayout
    private lateinit var passwordLayout: TextInputLayout
    private lateinit var emailInput: TextInputEditText
    private lateinit var passwordInput: TextInputEditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        bindAuthHeader(AuthTab.LOGIN, R.string.auth_login_subtitle) { tab ->
            if (tab == AuthTab.REGISTER) switchTo(RegisterActivity::class.java)
        }

        emailLayout = findViewById(R.id.til_email)
        passwordLayout = findViewById(R.id.til_password)
        emailInput = findViewById(R.id.et_email)
        passwordInput = findViewById(R.id.et_password)

        passwordLayout.bindPasswordToggle()
        emailLayout.clearErrorOnTyping()
        passwordLayout.clearErrorOnTyping()

        passwordInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit()
                true
            } else {
                false
            }
        }

        findViewById<View>(R.id.btn_login).setOnClickListener { submit() }
        findViewById<View>(R.id.tv_forgot_password).setOnClickListener { toast(R.string.auth_feature_wip) }
        findViewById<View>(R.id.tv_go_register).setOnClickListener { switchTo(RegisterActivity::class.java) }
    }

    private fun submit() {
        val email = emailInput.text?.toString().orEmpty().trim()
        val password = passwordInput.text?.toString().orEmpty()

        val emailError = AuthFormValidator.emailError(email)
        val passwordError = AuthFormValidator.passwordError(password)
        emailLayout.error = emailError?.let { getString(it) }
        passwordLayout.error = passwordError?.let { getString(it) }
        if (emailError != null || passwordError != null) return

        passwordInput.hideKeyboard()
        val remember = findViewById<CheckBox>(R.id.cb_remember).isChecked
        val loginButton = findViewById<View>(R.id.btn_login)

        loginButton.isEnabled = false
        lifecycleScope.launch {
            val result = repository.login(email, password, remember)
            loginButton.isEnabled = true
            when (result) {
                // Vai trò lấy từ tài khoản, không cho người dùng tự chọn.
                is AuthResult.Success -> openMain(result.role.mainActivityClass())
                is AuthResult.Failure -> toast(result.messageRes)
            }
        }
    }
}
