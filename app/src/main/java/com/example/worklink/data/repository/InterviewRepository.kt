package com.example.worklink.data.repository

import com.example.worklink.data.db.dao.InterviewRow
import com.example.worklink.data.db.entity.InterviewEntity
import com.example.worklink.data.model.InterviewMode
import kotlinx.coroutines.flow.Flow

interface InterviewRepository {
    /**
     * Đặt lịch: ghi bảng interviews, chuyển hồ sơ sang INTERVIEW, tạo thông báo cho hai bên và
     * đặt nhắc lịch trước giờ hẹn (D2). Trả về id lịch.
     */
    suspend fun schedule(applicationId: Long, startAt: Long, mode: InterviewMode, note: String): Long

    /** Hủy lịch: hủy nhắc lịch và báo cho ứng viên. */
    suspend fun cancel(interviewId: Long)

    /** Đánh dấu đã phỏng vấn xong (không nhắc nữa). */
    suspend fun markDone(interviewId: Long)

    fun observeMineAsCandidate(): Flow<List<InterviewEntity>>

    fun observeMineAsEmployer(): Flow<List<InterviewEntity>>

    /** Màn Lịch phỏng vấn của nhà tuyển dụng (kèm tên ứng viên, tin). */
    fun observeEmployerSchedule(): Flow<List<InterviewRow>>

    /** Lịch hẹn của ứng viên đang đăng nhập (tab Ứng tuyển). */
    fun observeCandidateSchedule(): Flow<List<InterviewRow>>
}
