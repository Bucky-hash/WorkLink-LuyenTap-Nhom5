package com.example.worklink.data.repository

import com.example.worklink.data.db.dao.NotificationDao
import com.example.worklink.data.db.entity.NotificationEntity
import com.example.worklink.data.session.SessionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

/** Tab Thông báo (dùng chung cho 3 vai trò): đọc bảng notifications của người đang đăng nhập. */
interface NotificationRepository {
    fun observeMine(): Flow<List<NotificationEntity>>
    fun observeMyUnreadCount(): Flow<Int>
    suspend fun markRead(notificationId: Long)
    suspend fun markAllMineRead()
}

class NotificationRepositoryImpl(
    private val notificationDao: NotificationDao,
    private val session: SessionManager
) : NotificationRepository {

    override fun observeMine(): Flow<List<NotificationEntity>> =
        session.current()?.let { notificationDao.observeByUser(it.userId) } ?: emptyFlow()

    override fun observeMyUnreadCount(): Flow<Int> =
        session.current()?.let { notificationDao.observeUnreadCount(it.userId) } ?: flowOf(0)

    override suspend fun markRead(notificationId: Long) = notificationDao.markRead(notificationId)

    override suspend fun markAllMineRead() {
        session.current()?.let { notificationDao.markAllRead(it.userId) }
    }
}
