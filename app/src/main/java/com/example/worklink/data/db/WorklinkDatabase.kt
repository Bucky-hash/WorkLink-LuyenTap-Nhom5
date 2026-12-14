package com.example.worklink.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.worklink.data.db.dao.ApplicationDao
import com.example.worklink.data.db.dao.CompanyDao
import com.example.worklink.data.db.dao.CvDao
import com.example.worklink.data.db.dao.InterviewDao
import com.example.worklink.data.db.dao.JobDao
import com.example.worklink.data.db.dao.NotificationDao
import com.example.worklink.data.db.dao.UserDao
import com.example.worklink.data.db.entity.ApplicationEntity
import com.example.worklink.data.db.entity.CompanyEntity
import com.example.worklink.data.db.entity.CvEducationEntity
import com.example.worklink.data.db.entity.CvEntity
import com.example.worklink.data.db.entity.CvExperienceEntity
import com.example.worklink.data.db.entity.CvSkillEntity
import com.example.worklink.data.db.entity.InterviewEntity
import com.example.worklink.data.db.entity.JobEntity
import com.example.worklink.data.db.entity.NotificationEntity
import com.example.worklink.data.db.entity.SavedJobEntity
import com.example.worklink.data.db.entity.UserEntity

/**
 * CSDL Room của app. exportSchema = true (schema xuất vào app/schemas).
 * KHÔNG dùng fallbackToDestructiveMigration: đổi schema thì phải tăng version và viết Migration.
 */
@Database(
    entities = [
        UserEntity::class,
        CvEntity::class,
        CvEducationEntity::class,
        CvExperienceEntity::class,
        CvSkillEntity::class,
        JobEntity::class,
        SavedJobEntity::class,
        ApplicationEntity::class,
        InterviewEntity::class,
        NotificationEntity::class,
        CompanyEntity::class
    ],
    // 1: giai đoạn B. 2: giai đoạn C (xem Migrations.MIGRATION_1_2).
    version = 2,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class WorklinkDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao
    abstract fun cvDao(): CvDao
    abstract fun jobDao(): JobDao
    abstract fun applicationDao(): ApplicationDao
    abstract fun interviewDao(): InterviewDao
    abstract fun notificationDao(): NotificationDao
    abstract fun companyDao(): CompanyDao

    companion object {
        private const val DB_NAME = "worklink.db"

        fun build(context: Context): WorklinkDatabase =
            Room.databaseBuilder(context.applicationContext, WorklinkDatabase::class.java, DB_NAME)
                .addMigrations(*Migrations.ALL)
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        // Bảo đảm khóa ngoại (xóa cascade) luôn được thực thi.
                        db.execSQL("PRAGMA foreign_keys = ON")
                    }
                })
                .build()
    }
}
