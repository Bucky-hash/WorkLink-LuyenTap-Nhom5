package com.example.worklink

import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import com.example.worklink.core.base.BaseActivity
import com.example.worklink.ui.candidate.auth.LoginActivity
import com.example.worklink.ui.candidate.auth.openMain
import com.example.worklink.ui.common.mainActivityClass
import com.example.worklink.ui.onboarding.OnboardingActivity
import kotlinx.coroutines.launch

/**
 * Cổng vào (launcher), không có giao diện:
 *  - lần đầu mở app: màn Giới thiệu;
 *  - có phiên đã ghi nhớ và tài khoản còn hoạt động: vào thẳng màn chính đúng vai trò;
 *  - còn lại: Đăng nhập.
 */
class MainActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!appContainer.preferences.onboardingDone) {
            startActivity(OnboardingActivity.newIntent(this))
            finish()
            return
        }
        lifecycleScope.launch {
            val role = appContainer.authRepository.restoreSession()
            openMain(role?.mainActivityClass() ?: LoginActivity::class.java)
            finish()
        }
    }
}
