package com.example.worklink.data.repository

import com.example.worklink.R
import com.example.worklink.data.db.dao.CvDao
import com.example.worklink.data.db.entity.CvEducationEntity
import com.example.worklink.data.db.entity.CvEntity
import com.example.worklink.data.db.entity.CvExperienceEntity
import com.example.worklink.data.db.entity.CvSkillEntity
import com.example.worklink.data.db.entity.CvWithDetails
import com.example.worklink.data.match.JobMatcher
import com.example.worklink.data.match.toCandidateProfile
import com.example.worklink.data.match.toRequirement
import com.example.worklink.data.model.CandidateMatch
import com.example.worklink.data.model.CandidateSearchFilter
import com.example.worklink.data.model.CvDraft
import com.example.worklink.data.model.CvEducation
import com.example.worklink.data.model.CvExperience
import com.example.worklink.data.model.CvResult
import com.example.worklink.data.session.SessionManager
import com.example.worklink.data.util.ExperienceCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class CvRepositoryImpl(
    private val cvDao: CvDao,
    private val session: SessionManager
) : CvRepository {

    override suspend fun initialDraft(): CvDraft {
        val userId = session.current()?.userId ?: return CvDraft()
        return cvDao.findLatestDetails(userId)?.toDraft() ?: CvDraft()
    }

    override suspend fun saveDraft(draft: CvDraft): CvResult = save(draft, publish = false)

    override suspend fun saveCv(draft: CvDraft): CvResult = save(draft, publish = true)

    override fun observeMyLatest(): Flow<CvWithDetails?> =
        session.current()?.let { cvDao.observeLatestDetails(it.userId) } ?: flowOf(null)

    override fun observeMyCvs(): Flow<List<CvEntity>> =
        session.current()?.let { cvDao.observeByUser(it.userId) } ?: emptyFlow()

    override fun observeCv(cvId: Long): Flow<CvWithDetails?> = cvDao.observeDetails(cvId)

    override suspend fun deleteMyCv(cvId: Long) {
        val userId = session.current()?.userId ?: return
        cvDao.deleteOwned(cvId, userId)
    }

    override fun searchCandidates(filter: CandidateSearchFilter): Flow<List<CandidateMatch>> {
        val requirement = filter.toRequirement()
        return cvDao.searchVisible(
            keyword = filter.keyword.trim(),
            position = filter.position.trim(),
            location = filter.location.trim(),
            minYears = filter.minYears.coerceAtLeast(0)
        ).map { rows ->
            JobMatcher.rankCandidates(requirement, rows) { row ->
                row.cv.toCandidateProfile(row.skills.map { it.skill })
            }
                // Có điều kiện kỹ năng thì CV phải có ít nhất một kỹ năng khớp.
                .filter { (_, score) -> filter.skills.isEmpty() || score.skills > 0 }
                .map { (row, score) -> CandidateMatch(row.cv, row.skills.map { it.skill }, score.total) }
        }
    }

    private suspend fun save(draft: CvDraft, publish: Boolean): CvResult {
        val userId = session.current()?.userId ?: return CvResult.Failure(R.string.cv_error_no_session)
        val existing = cvDao.findLatestCv(userId)
        val cv = CvEntity(
            id = existing?.id ?: 0,
            userId = userId,
            title = draft.title,
            fullName = draft.fullName,
            birthDate = draft.birthDate,
            gender = draft.gender,
            email = draft.email,
            phone = draft.phone,
            address = draft.address,
            website = draft.website,
            targetPosition = draft.targetPosition,
            careerObjective = draft.careerObjective,
            avatarPath = draft.avatarUri,
            // Lưu nháp không đổi trạng thái công khai của CV đã có.
            allowEmployerView = if (publish) true else existing?.allowEmployerView ?: false,
            experienceYears = ExperienceCalculator.years(draft.experiences)
        )
        // Bỏ các mục trống (form luôn có sẵn một dòng học vấn / kinh nghiệm trống).
        val educations = draft.educations
            .filter { it.school.isNotBlank() || it.major.isNotBlank() }
            .map { CvEducationEntity(cvId = 0, school = it.school, major = it.major, degree = it.degree, start = it.start, end = it.end, description = it.description) }
        val experiences = draft.experiences
            .filter { it.company.isNotBlank() || it.position.isNotBlank() }
            .map { CvExperienceEntity(cvId = 0, company = it.company, position = it.position, start = it.start, end = it.end, isCurrent = it.isCurrent, description = it.description) }
        val skills = draft.skills.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            .map { CvSkillEntity(cvId = 0, skill = it) }

        cvDao.replaceCv(cv, educations, experiences, skills)
        return CvResult.Success
    }

    private fun CvWithDetails.toDraft() = CvDraft(
        title = cv.title,
        fullName = cv.fullName,
        birthDate = cv.birthDate,
        gender = cv.gender,
        email = cv.email,
        phone = cv.phone,
        address = cv.address,
        website = cv.website,
        targetPosition = cv.targetPosition,
        careerObjective = cv.careerObjective,
        avatarUri = cv.avatarPath,
        educations = educations.sortedBy { it.id }
            .map { CvEducation(it.school, it.major, it.degree, it.start, it.end, it.description) }
            .ifEmpty { listOf(CvEducation()) },
        experiences = experiences.sortedBy { it.id }
            .map { CvExperience(it.company, it.position, it.start, it.end, it.isCurrent, it.description) }
            .ifEmpty { listOf(CvExperience()) },
        skills = skills.sortedBy { it.id }.map { it.skill }
    )
}
