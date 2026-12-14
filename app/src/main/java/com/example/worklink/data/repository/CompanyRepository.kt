package com.example.worklink.data.repository

import com.example.worklink.data.db.dao.CompanyDao
import com.example.worklink.data.db.dao.UserDao
import com.example.worklink.data.db.entity.CompanyEntity
import com.example.worklink.data.model.CompanyProfile
import com.example.worklink.data.session.SessionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map

/** Hồ sơ công ty của nhà tuyển dụng (Figma "Hồ sơ công ty"). */
interface CompanyRepository {
    /** Hồ sơ của tôi; chưa lưu lần nào thì dựng từ tên + email tài khoản. */
    fun observeMine(): Flow<CompanyProfile>

    /** Lưu hồ sơ; tên công ty đồng bộ sang tên tài khoản (hiện ở Trang chủ, thông báo). */
    suspend fun saveMine(profile: CompanyProfile)

    /** Hồ sơ của một nhà tuyển dụng bất kỳ (mục "Về chúng tôi" ở Chi tiết việc làm). */
    suspend fun findByEmployer(employerId: Long): CompanyProfile?
}

class CompanyRepositoryImpl(
    private val companyDao: CompanyDao,
    private val userDao: UserDao,
    private val session: SessionManager
) : CompanyRepository {

    override fun observeMine(): Flow<CompanyProfile> {
        val userId = session.current()?.userId ?: return emptyFlow()
        return companyDao.observeByUser(userId).map { it?.toProfile() ?: defaultProfile(userId) }
    }

    override suspend fun saveMine(profile: CompanyProfile) {
        val userId = session.current()?.userId ?: return
        companyDao.upsert(profile.copy(userId = userId).toEntity())
        if (profile.name.isNotBlank()) userDao.updateName(userId, profile.name.trim())
    }

    override suspend fun findByEmployer(employerId: Long): CompanyProfile? =
        companyDao.findByUser(employerId)?.toProfile()

    private suspend fun defaultProfile(userId: Long): CompanyProfile {
        val user = userDao.findById(userId)
        return CompanyProfile(userId = userId, name = user?.name.orEmpty(), email = user?.email.orEmpty())
    }

    private fun CompanyEntity.toProfile() = CompanyProfile(
        userId, name, industry, size, description, address, contactName, email, phone, website
    )

    private fun CompanyProfile.toEntity() = CompanyEntity(
        userId = userId, name = name.trim(), industry = industry.trim(), size = size.trim(),
        description = description.trim(), address = address.trim(), contactName = contactName.trim(),
        email = email.trim(), phone = phone.trim(), website = website.trim()
    )
}
