package com.example.worklink.data.repository

import com.example.worklink.data.db.entity.CvEntity
import com.example.worklink.data.db.entity.CvWithDetails
import com.example.worklink.data.model.CandidateMatch
import com.example.worklink.data.model.CandidateSearchFilter
import com.example.worklink.data.model.CvDraft
import com.example.worklink.data.model.CvResult
import kotlinx.coroutines.flow.Flow

interface CvRepository {
    /** CV mới nhất của người dùng đang đăng nhập; chưa có thì trả [CvDraft] rỗng. */
    suspend fun initialDraft(): CvDraft

    /** Lưu nháp: ghi vào cùng bản ghi CV nhưng không công khai cho nhà tuyển dụng. */
    suspend fun saveDraft(draft: CvDraft): CvResult

    /** Lưu CV và cho nhà tuyển dụng xem (allowEmployerView = true). */
    suspend fun saveCv(draft: CvDraft): CvResult

    /** CV mới nhất của tôi (null = chưa có): gợi ý việc làm (D3), màn Tài khoản. */
    fun observeMyLatest(): Flow<CvWithDetails?>

    /** Các CV của tôi: chọn CV khi ứng tuyển. */
    fun observeMyCvs(): Flow<List<CvEntity>>

    fun observeCv(cvId: Long): Flow<CvWithDetails?>

    /** Xóa CV của tôi (các hồ sơ đã nộp bằng CV này bị xóa theo). */
    suspend fun deleteMyCv(cvId: Long)

    /**
     * D4: tìm CV công khai theo bộ lọc, truy vấn Room trên cvs + cv_skills, xếp theo mức khớp
     * (hàm chấm điểm D3 dùng theo chiều ngược). Có lọc kỹ năng thì CV phải khớp ít nhất một kỹ năng.
     */
    fun searchCandidates(filter: CandidateSearchFilter): Flow<List<CandidateMatch>>
}
