package com.example.worklink.ui.employer

import android.os.Bundle
import androidx.fragment.app.Fragment
import com.example.worklink.R
import com.example.worklink.core.base.BaseHostActivity
import com.example.worklink.core.ext.toast
import com.example.worklink.core.nav.NavTab
import com.example.worklink.core.nav.Role
import com.example.worklink.data.sample.EmployerInboxSampleData
import com.example.worklink.ui.employer.applicants.EmployerCandidatesFragment
import com.example.worklink.ui.employer.calendar.EmployerCalendarFragment
import com.example.worklink.ui.employer.home.EmployerHomeFragment
import com.example.worklink.ui.employer.inbox.EmployerInboxFragment
import com.example.worklink.ui.employer.posts.EmployerPostsFragment
import com.example.worklink.ui.placeholder.PlaceholderFragment

/** Khung chính của Nhà tuyển dụng: Trang chủ · Bài đăng · Ứng viên · Lịch · Hộp thư (đều là màn thật). */
class EmployerMainActivity : BaseHostActivity(), EmployerTabNavigator {

    override val role = Role.EMPLOYER

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Huy hiệu số tin chưa đọc trên nút chat nổi. Chat chưa có bảng Room nên lấy từ dữ liệu mẫu của hộp thư.
        chatFab.setUnreadCount(EmployerInboxSampleData.state.unreadTotal)
    }

    override fun createFragment(tab: NavTab): Fragment = when (tab.id) {
        R.id.tab_employer_home -> EmployerHomeFragment()
        R.id.tab_employer_posts -> EmployerPostsFragment()
        R.id.tab_employer_candidates -> EmployerCandidatesFragment()
        R.id.tab_employer_calendar -> EmployerCalendarFragment()
        R.id.tab_employer_inbox -> EmployerInboxFragment()
        else -> PlaceholderFragment.newInstance(getString(tab.label))
    }

    /** Chat chưa làm (ngoài phạm vi đợt này): báo rõ đang phát triển. */
    override fun onChatClick() = toast(R.string.chat_wip)

    override fun openEmployerTab(tabId: Int) = selectTab(tabId)
}
