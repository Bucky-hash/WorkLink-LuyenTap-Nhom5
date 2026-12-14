package com.example.worklink.ui.candidate

import androidx.fragment.app.Fragment
import com.example.worklink.R
import com.example.worklink.core.base.BaseHostActivity
import com.example.worklink.core.ext.toast
import com.example.worklink.core.nav.NavTab
import com.example.worklink.core.nav.Role
import com.example.worklink.ui.account.AccountFragment
import com.example.worklink.ui.notifications.NotificationsFragment
import com.example.worklink.ui.placeholder.PlaceholderFragment

/** Khung chính của Ứng viên: Khám phá · Đã lưu · Ứng tuyển · Thông báo · Tài khoản (đều là màn thật). */
class CandidateMainActivity : BaseHostActivity() {

    override val role = Role.CANDIDATE

    override fun createFragment(tab: NavTab): Fragment = when (tab.id) {
        R.id.tab_candidate_explore -> CandidateExploreFragment()
        R.id.tab_candidate_saved -> CandidateSavedFragment()
        R.id.tab_candidate_applied -> CandidateAppliedFragment()
        R.id.tab_candidate_notifications -> NotificationsFragment.newInstance()
        R.id.tab_candidate_account -> AccountFragment.newInstance()
        else -> PlaceholderFragment.newInstance(getString(tab.label))
    }

    /** Chat chưa làm (ngoài phạm vi đợt này): báo rõ đang phát triển. */
    override fun onChatClick() = toast(R.string.chat_wip)
}
