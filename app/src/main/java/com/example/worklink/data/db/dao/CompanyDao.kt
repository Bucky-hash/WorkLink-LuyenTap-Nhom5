package com.example.worklink.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.worklink.data.db.entity.CompanyEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CompanyDao {

    /** Mỗi nhà tuyển dụng một hồ sơ (khóa chính userId) nên ghi đè là đủ. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(company: CompanyEntity)

    @Query("SELECT * FROM companies WHERE userId = :userId LIMIT 1")
    suspend fun findByUser(userId: Long): CompanyEntity?

    @Query("SELECT * FROM companies WHERE userId = :userId LIMIT 1")
    fun observeByUser(userId: Long): Flow<CompanyEntity?>
}
