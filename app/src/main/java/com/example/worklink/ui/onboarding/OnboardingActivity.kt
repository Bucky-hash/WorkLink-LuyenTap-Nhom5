package com.example.worklink.ui.onboarding

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.core.view.isVisible
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseActivity
import com.example.worklink.ui.candidate.auth.LoginActivity
import com.example.worklink.ui.candidate.auth.RegisterActivity
import com.example.worklink.databinding.ActivityOnboardingBinding

/**
 * Màn giới thiệu khi mở app lần đầu (Figma "Ứng viên - Giới thiệu 1, 2, 3").
 * Xem xong / Bỏ qua thì ghi cờ vào AppPreferences, lần sau MainActivity không mở lại.
 */
class OnboardingActivity : BaseActivity() {

    private lateinit var binding: ActivityOnboardingBinding

    private var step = 0

    private val pages = listOf(
        Page(R.string.onboarding_page1, R.drawable.ic_compass),
        Page(R.string.onboarding_page2, R.drawable.ic_file_check),
        Page(R.string.onboarding_page3, R.drawable.ic_briefcase)
    )

    private class Page(val textRes: Int, val iconRes: Int)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOnboardingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        step = savedInstanceState?.getInt(KEY_STEP) ?: 0

        binding.tvOnboardingSkip.setOnClickListener { finishOnboarding(LoginActivity::class.java) }
        binding.btnOnboardingBack.setOnClickListener { goTo(step - 1) }
        binding.btnOnboardingNext.setOnClickListener {
            if (step < pages.lastIndex) goTo(step + 1) else finishOnboarding(LoginActivity::class.java)
        }
        binding.btnOnboardingRegister.setOnClickListener {
            finishOnboarding(RegisterActivity::class.java)
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (step > 0) goTo(step - 1) else finish()
            }
        })
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_STEP, step)
    }

    private fun goTo(target: Int) {
        step = target.coerceIn(0, pages.lastIndex)
        render()
    }

    private fun render() {
        val page = pages[step]
        val last = step == pages.lastIndex
        binding.tvOnboardingStep.text = getString(R.string.onboarding_step, step + 1)
        binding.tvOnboardingText.setText(page.textRes)
        binding.ivOnboardingArt.setImageResource(page.iconRes)
        binding.tvOnboardingSources.isVisible = step == 0
        binding.tvOnboardingSkip.isVisible = !last
        binding.btnOnboardingBack.isVisible = step > 0
        binding.btnOnboardingRegister.isVisible = last
        binding.tvOnboardingOr.isVisible = last
        binding.btnOnboardingNext
            .setText(if (last) R.string.onboarding_login else R.string.onboarding_continue)
    }

    private fun finishOnboarding(target: Class<*>) {
        appContainer.preferences.onboardingDone = true
        startActivity(Intent(this, target))
        finish()
    }

    companion object {
        private const val KEY_STEP = "step"
        fun newIntent(context: Context) = Intent(context, OnboardingActivity::class.java)
    }
}
