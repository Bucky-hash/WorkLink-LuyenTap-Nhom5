package com.example.worklink.data.db.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(
    tableName = "cvs",
    foreignKeys = [ForeignKey(entity = UserEntity::class, parentColumns = ["id"], childColumns = ["userId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("userId")]
)
data class CvEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val title: String,
    val fullName: String,
    /** dd/MM/yyyy, đúng như hiển thị. */
    val birthDate: String,
    val gender: String,
    val email: String,
    val phone: String,
    val address: String,
    val website: String,
    val targetPosition: String,
    val careerObjective: String,
    val avatarPath: String?,
    val allowEmployerView: Boolean,
    val experienceYears: Int
)

@Entity(
    tableName = "cv_educations",
    foreignKeys = [ForeignKey(entity = CvEntity::class, parentColumns = ["id"], childColumns = ["cvId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("cvId")]
)
data class CvEducationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cvId: Long,
    val school: String,
    val major: String,
    val degree: String,
    val start: String,
    val end: String,
    val description: String
)

@Entity(
    tableName = "cv_experiences",
    foreignKeys = [ForeignKey(entity = CvEntity::class, parentColumns = ["id"], childColumns = ["cvId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("cvId")]
)
data class CvExperienceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cvId: Long,
    val company: String,
    val position: String,
    val start: String,
    val end: String,
    val isCurrent: Boolean,
    val description: String
)

/** Index theo skill để tìm ứng viên theo kỹ năng (giai đoạn D4). */
@Entity(
    tableName = "cv_skills",
    foreignKeys = [ForeignKey(entity = CvEntity::class, parentColumns = ["id"], childColumns = ["cvId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("cvId"), Index("skill")]
)
data class CvSkillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cvId: Long,
    val skill: String
)

data class CvWithDetails(
    @Embedded val cv: CvEntity,
    @Relation(parentColumn = "id", entityColumn = "cvId") val educations: List<CvEducationEntity>,
    @Relation(parentColumn = "id", entityColumn = "cvId") val experiences: List<CvExperienceEntity>,
    @Relation(parentColumn = "id", entityColumn = "cvId") val skills: List<CvSkillEntity>
)

/** CV kèm kỹ năng: kết quả tìm ứng viên (D4). */
data class CvWithSkills(
    @Embedded val cv: CvEntity,
    @Relation(parentColumn = "id", entityColumn = "cvId") val skills: List<CvSkillEntity>
)
