package com.example.worklink.data.repository

import com.example.worklink.data.model.EmployerHomeState
import com.example.worklink.data.model.EmployerInboxState
import kotlinx.coroutines.flow.Flow

interface EmployerRepository {
    /** Số liệu Trang chủ của nhà tuyển dụng đang đăng nhập; tự phát lại khi dữ liệu đổi. */
    fun observeHome(): Flow<EmployerHomeState>

    /** Hộp thư. Chat chưa có bảng Room nên đọc dữ liệu mẫu. */
    fun observeInbox(): Flow<EmployerInboxState>
}
