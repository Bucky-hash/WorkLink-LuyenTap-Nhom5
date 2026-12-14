package com.example.worklink.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Migration thủ công (KHÔNG dùng fallbackToDestructiveMigration).
 *
 * 1 -> 2 (giai đoạn C):
 *  - jobs: thêm các cột của form "Đăng tin tuyển dụng" (số lượng, hạn nộp, địa chỉ, kinh nghiệm,
 *    học vấn, quyền lợi, người liên hệ, email, số điện thoại).
 *  - applications: thêm cột note (ghi chú tuyển dụng).
 *  - bảng mới companies (hồ sơ công ty).
 *
 * Câu SQL phải khớp đúng schema Room sinh ra từ entity (tên cột, kiểu, NOT NULL, DEFAULT),
 * nếu lệch Room sẽ báo "Migration didn't properly handle" khi mở DB. Đối chiếu với app/schemas/.../2.json sau khi build.
 */
object Migrations {

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `jobs` ADD COLUMN `quantity` INTEGER NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE `jobs` ADD COLUMN `deadlineAt` INTEGER NOT NULL DEFAULT 0")
            listOf(
                "workAddress", "experienceRequirement", "educationRequirement", "benefits",
                "contactName", "contactEmail", "contactPhone"
            ).forEach { column ->
                db.execSQL("ALTER TABLE `jobs` ADD COLUMN `$column` TEXT NOT NULL DEFAULT ''")
            }

            db.execSQL("ALTER TABLE `applications` ADD COLUMN `note` TEXT NOT NULL DEFAULT ''")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `companies` (" +
                    "`userId` INTEGER NOT NULL, `name` TEXT NOT NULL, `industry` TEXT NOT NULL, " +
                    "`size` TEXT NOT NULL, `description` TEXT NOT NULL, `address` TEXT NOT NULL, " +
                    "`contactName` TEXT NOT NULL, `email` TEXT NOT NULL, `phone` TEXT NOT NULL, " +
                    "`website` TEXT NOT NULL, PRIMARY KEY(`userId`), " +
                    "FOREIGN KEY(`userId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
        }
    }

    val ALL = arrayOf(MIGRATION_1_2)
}
