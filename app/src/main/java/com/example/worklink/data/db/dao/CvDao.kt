package com.example.worklink.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.worklink.data.db.entity.CvEducationEntity
import com.example.worklink.data.db.entity.CvEntity
import com.example.worklink.data.db.entity.CvExperienceEntity
import com.example.worklink.data.db.entity.CvSkillEntity
import com.example.worklink.data.db.entity.CvWithDetails
import com.example.worklink.data.db.entity.CvWithSkills
import kotlinx.coroutines.flow.Flow

@Dao
interface CvDao {

    @Insert
    suspend fun insertCv(cv: CvEntity): Long

    @Update
    suspend fun updateCv(cv: CvEntity)

    @Insert
    suspend fun insertEducations(items: List<CvEducationEntity>)

    @Insert
    suspend fun insertExperiences(items: List<CvExperienceEntity>)

    @Insert
    suspend fun insertSkills(items: List<CvSkillEntity>)

    @Query("DELETE FROM cv_educations WHERE cvId = :cvId")
    suspend fun deleteEducations(cvId: Long)

    @Query("DELETE FROM cv_experiences WHERE cvId = :cvId")
    suspend fun deleteExperiences(cvId: Long)

    @Query("DELETE FROM cv_skills WHERE cvId = :cvId")
    suspend fun deleteSkills(cvId: Long)

    @Query("SELECT * FROM cvs WHERE userId = :userId ORDER BY id DESC LIMIT 1")
    suspend fun findLatestCv(userId: Long): CvEntity?

    @Transaction
    @Query("SELECT * FROM cvs WHERE userId = :userId ORDER BY id DESC LIMIT 1")
    suspend fun findLatestDetails(userId: Long): CvWithDetails?

    @Transaction
    @Query("SELECT * FROM cvs WHERE id = :cvId")
    suspend fun findDetails(cvId: Long): CvWithDetails?

    @Query("SELECT * FROM cvs WHERE userId = :userId ORDER BY id DESC")
    fun observeByUser(userId: Long): Flow<List<CvEntity>>

    @Transaction
    @Query("SELECT * FROM cvs WHERE userId = :userId ORDER BY id DESC LIMIT 1")
    fun observeLatestDetails(userId: Long): Flow<CvWithDetails?>

    @Transaction
    @Query("SELECT * FROM cvs WHERE id = :cvId")
    fun observeDetails(cvId: Long): Flow<CvWithDetails?>

    @Query("SELECT * FROM cv_skills WHERE cvId IN (:cvIds)")
    suspend fun findSkills(cvIds: List<Long>): List<CvSkillEntity>

    @Query("DELETE FROM cvs WHERE id = :cvId AND userId = :userId")
    suspend fun deleteOwned(cvId: Long, userId: Long)

    /**
     * Tìm ứng viên (D4): chỉ CV cho phép nhà tuyển dụng xem, đủ số năm kinh nghiệm.
     * [keyword] tìm trong kỹ năng (bảng cv_skills), vị trí mong muốn và họ tên; [position], [location]
     * lọc thêm theo vị trí / địa chỉ. Chuỗi rỗng = bỏ qua điều kiện đó. Xếp hạng theo mức khớp làm ở repository.
     */
    @Transaction
    @Query(
        "SELECT DISTINCT c.* FROM cvs c LEFT JOIN cv_skills s ON s.cvId = c.id " +
            "WHERE c.allowEmployerView = 1 AND c.experienceYears >= :minYears " +
            "AND (:keyword = '' OR s.skill LIKE '%' || :keyword || '%' " +
            "OR c.targetPosition LIKE '%' || :keyword || '%' OR c.fullName LIKE '%' || :keyword || '%') " +
            "AND (:position = '' OR c.targetPosition LIKE '%' || :position || '%') " +
            "AND (:location = '' OR c.address LIKE '%' || :location || '%') " +
            "ORDER BY c.id DESC"
    )
    fun searchVisible(keyword: String, position: String, location: String, minYears: Int): Flow<List<CvWithSkills>>

    /** Ghi CV và các bảng con trong một giao dịch: xóa con cũ rồi chèn lại. Trả về id CV. */
    @Transaction
    suspend fun replaceCv(
        cv: CvEntity,
        educations: List<CvEducationEntity>,
        experiences: List<CvExperienceEntity>,
        skills: List<CvSkillEntity>
    ): Long {
        val cvId = if (cv.id == 0L) {
            insertCv(cv)
        } else {
            updateCv(cv)
            deleteEducations(cv.id)
            deleteExperiences(cv.id)
            deleteSkills(cv.id)
            cv.id
        }
        insertEducations(educations.map { it.copy(id = 0, cvId = cvId) })
        insertExperiences(experiences.map { it.copy(id = 0, cvId = cvId) })
        insertSkills(skills.map { it.copy(id = 0, cvId = cvId) })
        return cvId
    }
}
