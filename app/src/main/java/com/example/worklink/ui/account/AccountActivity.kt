package com.example.worklink.ui.account

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.fragment.app.FragmentContainerView
import com.example.worklink.R
import com.example.worklink.core.base.BaseActivity

/** Mở [AccountFragment] thành một màn riêng (Nhà tuyển dụng chưa có tab Tài khoản, vào từ lối tắt "Cài đặt tài khoản"). */
class AccountActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = FragmentContainerView(this).apply { id = R.id.account_container }
        setContentView(container)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .setReorderingAllowed(true)
                .replace(R.id.account_container, AccountFragment.newInstance(showBack = true))
                .commit()
        }
    }

    companion object {
        fun newIntent(context: Context) = Intent(context, AccountActivity::class.java)
    }
}
