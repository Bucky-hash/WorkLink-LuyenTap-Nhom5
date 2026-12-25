package com.example.worklink.ui.candidate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.worklink.data.db.entity.JobEntity
import com.example.worklink.data.match.JobMatcher
import com.example.worklink.data.match.toCandidateProfile
import com.example.worklink.data.match.toJobProfile
import com.example.worklink.data.repository.CvRepository
import com.example.worklink.data.repository.JobRepository
import com.example.worklink.data.util.foldForSearch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData

/** Bộ lọc thủ công của màn Khám phá (giữ trong ViewModel nên xoay màn hình không mất). */
data class ExploreFilter(
    val keyword: String = "",
    val onlyProgramming: Boolean = true,
    val onlyRegion: Boolean = false,
    val onlyRemote: Boolean = false,
    val minSalary: Int = 0
)

data class ScoredJob(val job: JobEntity, val score: Int?)

data class ExploreState(
    val filter: ExploreFilter = ExploreFilter(),
    /** true: "Đề xuất" xếp theo CV (D3); false: chưa có CV, dùng bộ lọc thủ công. */
    val recommendedByCv: Boolean = false,
    val recommended: List<ScoredJob> = emptyList(),
    val latest: List<JobEntity> = emptyList(),
    val savedIds: Set<Long> = emptySet(),
    val displayName: String = ""
)

/**
 * Khám phá: tin đã duyệt từ Room.
 *  - Có CV dùng được: "Đề xuất" = tin sắp theo điểm phù hợp (JobMatcher, D3), chỉ lọc theo ô tìm kiếm.
 *  - Chưa có CV: "Đề xuất" dùng bộ lọc chip như cũ.
 *  - "Cập nhật mới": mọi tin, mới nhất trước, áp dụng ô tìm kiếm + chip.
 */
class CandidateExploreViewModel(
    private val jobRepository: JobRepository,
    cvRepository: CvRepository,
    /** Chip "Địa điểm" khi CV chưa ghi tỉnh / thành (R.string.candidate_region_default). */
    private val defaultRegion: String,
    /** Giá trị cột category của tin "Lập trình" (R.string.job_category_programming, dùng chung với form Đăng tin). */
    private val programmingCategory: String
) : ViewModel() {

    private val filter = MutableStateFlow(ExploreFilter())

    val state: LiveData<ExploreState> = combine(
        jobRepository.observeApprovedJobs(),
        jobRepository.observeSavedJobIds(),
        cvRepository.observeMyLatest(),
        filter
    ) { jobs, savedIds, cv, f ->
        val profile = cv?.toCandidateProfile()
        val region = cv?.cv?.address?.substringAfterLast(',')?.trim()?.takeIf { it.isNotEmpty() } ?: defaultRegion
        val byKeyword = jobs.filter {
            matchesKeyword(it, f.keyword) &&
                    it.salaryMax >= f.minSalary.toLong()
        }
        val byChips = byKeyword.filter { matchesChips(it, f, region) }

        val recommended = if (profile != null && profile.isUsable) {
            JobMatcher.rankJobs(profile, byKeyword) { it.toJobProfile() }
                .filter { (_, score) -> score.total > 0 }
                .take(RECOMMENDED_LIMIT)
                .map { (job, score) -> ScoredJob(job, score.total) }
        } else {
            byChips.take(RECOMMENDED_LIMIT).map { ScoredJob(it, null) }
        }
        ExploreState(
            filter = f,
            recommendedByCv = profile?.isUsable == true,
            recommended = recommended,
            latest = byChips,
            savedIds = savedIds.toSet(),
            displayName = cv?.cv?.fullName.orEmpty()
        )
    }.asLiveData()

    fun setKeyword(keyword: String) { filter.value = filter.value.copy(keyword = keyword.trim()) }
    fun toggleProgramming() { filter.value = filter.value.copy(onlyProgramming = !filter.value.onlyProgramming) }
    fun toggleRegion() { filter.value = filter.value.copy(onlyRegion = !filter.value.onlyRegion) }
    fun toggleRemote() { filter.value = filter.value.copy(onlyRemote = !filter.value.onlyRemote) }
    fun setMinSalary(minSalary: Int) {
        filter.value = filter.value.copy(
            minSalary = minSalary
        )
    }
    fun toggleSaved(jobId: Long, onDone: (Boolean) -> Unit) {
        viewModelScope.launch { onDone(jobRepository.toggleSaved(jobId)) }
    }

    private fun matchesKeyword(job: JobEntity, keyword: String): Boolean {
        if (keyword.isEmpty()) return true
        val k = keyword.foldForSearch()
        return job.title.foldForSearch().contains(k) || job.company.foldForSearch().contains(k) ||
            job.location.foldForSearch().contains(k) || job.skills.any { it.foldForSearch().contains(k) }
    }

    private fun matchesChips(job: JobEntity, f: ExploreFilter, region: String): Boolean =
        (!f.onlyProgramming || job.category.equals(programmingCategory, ignoreCase = true)) &&
            (!f.onlyRegion || job.location.foldForSearch().contains(region.foldForSearch())) &&
            (!f.onlyRemote || job.isRemote)

    private companion object {
        const val RECOMMENDED_LIMIT = 10
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
