package com.example.worklink.data.db

import androidx.room.TypeConverter
import com.example.worklink.data.model.ApplicationStatus
import com.example.worklink.data.model.InterviewMode
import com.example.worklink.data.model.InterviewStatus
import com.example.worklink.data.model.JobStatus
import com.example.worklink.data.model.NotificationType
import com.example.worklink.data.model.UserRole
import com.example.worklink.data.model.UserStatus

/** Enum lưu bằng tên (name); danh sách kỹ năng lưu thành một chuỗi ngăn bằng xuống dòng. */
class Converters {

    @TypeConverter fun fromUserRole(value: UserRole): String = value.name
    @TypeConverter fun toUserRole(value: String): UserRole = UserRole.valueOf(value)

    @TypeConverter fun fromUserStatus(value: UserStatus): String = value.name
    @TypeConverter fun toUserStatus(value: String): UserStatus = UserStatus.valueOf(value)

    @TypeConverter fun fromJobStatus(value: JobStatus): String = value.name
    @TypeConverter fun toJobStatus(value: String): JobStatus = JobStatus.valueOf(value)

    @TypeConverter fun fromApplicationStatus(value: ApplicationStatus): String = value.name
    @TypeConverter fun toApplicationStatus(value: String): ApplicationStatus = ApplicationStatus.valueOf(value)

    @TypeConverter fun fromInterviewMode(value: InterviewMode): String = value.name
    @TypeConverter fun toInterviewMode(value: String): InterviewMode = InterviewMode.valueOf(value)

    @TypeConverter fun fromInterviewStatus(value: InterviewStatus): String = value.name
    @TypeConverter fun toInterviewStatus(value: String): InterviewStatus = InterviewStatus.valueOf(value)

    @TypeConverter fun fromNotificationType(value: NotificationType): String = value.name
    @TypeConverter fun toNotificationType(value: String): NotificationType = NotificationType.valueOf(value)

    @TypeConverter
    fun fromStringList(value: List<String>): String = value.joinToString(SEPARATOR)

    @TypeConverter
    fun toStringList(value: String): List<String> =
        if (value.isEmpty()) emptyList() else value.split(SEPARATOR)

    private companion object {
        const val SEPARATOR = "\n"
    }
}
