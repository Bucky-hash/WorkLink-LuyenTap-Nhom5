package com.example.worklink.data.repository

import com.example.worklink.data.db.dao.EmployerJobRow
import com.example.worklink.data.db.entity.JobEntity
import kotlinx.coroutines.flow.Flow

/** Dữ liệu tin tuyển dụng cho phía Ứng viên và Nhà tuyển dụng. */
interface JobRepository {
    /** Chỉ tin đã duyệt: cái ứng viên được thấy. */
    fun observeApprovedJobs(): Flow<List<JobEntity>>

    fun observeSavedJobIds(): Flow<List<Long>>

    fun observeSavedJobs(): Flow<List<JobEntity>>

    /** Lưu nếu chưa lưu, bỏ lưu nếu đã lưu. Trả về trạng thái sau khi đổi (true = đang lưu). */
    suspend fun toggleSaved(jobId: Long): Boolean

    suspend fun findJob(jobId: Long): JobEntity?

    fun observeJob(jobId: Long): Flow<JobEntity?>

    /** Nhà tuyển dụng đăng tin: luôn vào trạng thái PENDING chờ Admin duyệt (báo cho Admin). Trả về id tin, -1 nếu chưa đăng nhập. */
    suspend fun postJob(job: JobEntity): Long

    fun observeMyJobs(): Flow<List<JobEntity>>

    /** Màn Quản lý bài đăng: tin của tôi kèm số hồ sơ. */
    fun observeMyJobRows(): Flow<List<EmployerJobRow>>

    /** Xóa tin của chính mình (hồ sơ / lịch hẹn của tin xóa theo). */
    suspend fun deleteMyJob(jobId: Long)
}
