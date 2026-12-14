package com.example.worklink.ui.common

import android.app.Activity
import com.example.worklink.core.nav.Role
import com.example.worklink.data.model.UserRole
import com.example.worklink.ui.admin.AdminMainActivity
import com.example.worklink.ui.candidate.CandidateMainActivity
import com.example.worklink.ui.employer.EmployerMainActivity

fun UserRole.toRole(): Role = when (this) {
    UserRole.CANDIDATE -> Role.CANDIDATE
    UserRole.EMPLOYER -> Role.EMPLOYER
    UserRole.ADMIN -> Role.ADMIN
}

/** Màn chính của từng vai trò sau khi đăng nhập. */
fun UserRole.mainActivityClass(): Class<out Activity> = when (this) {
    UserRole.CANDIDATE -> CandidateMainActivity::class.java
    UserRole.EMPLOYER -> EmployerMainActivity::class.java
    UserRole.ADMIN -> AdminMainActivity::class.java
}
