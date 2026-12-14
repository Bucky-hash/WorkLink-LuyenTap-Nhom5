package com.example.worklink.data.sample

import com.example.worklink.data.model.Conversation
import com.example.worklink.data.model.EmployerInboxState

/** DỮ LIỆU MẪU lấy từ Figma. Chat chưa có bảng trong Room nên Hộp thư vẫn đọc từ đây (giai đoạn C/ngoài phạm vi). */
object EmployerInboxSampleData {
    val state = EmployerInboxState(
        conversations = listOf(
            Conversation(1, "Công ty ABC", "9:38", "Cần thêm 2 hồ sơ Backend cho dự án mới", unreadCount = 1, isOnline = true),
            Conversation(2, "FPT Software", "9:25", "Gửi lịch phỏng vấn vòng 2 cho 3 ứng viên", unreadCount = 1, isOnline = true),
            Conversation(3, "Viettel", "8:50", "Chốt lịch gọi trao đổi về bài đăng mới", unreadCount = 1, isOnline = true),
            Conversation(4, "FPT Software", "8:10", "Gửi lại CV của 2 ứng viên đã duyệt", isOnline = true),
            Conversation(5, "Sendo", "Hôm qua", "Phản hồi hồ sơ ứng viên vị trí QA"),
            Conversation(6, "Tiki", "Hôm qua", "Cảm ơn đã gửi thông tin ứng viên"),
            Conversation(7, "Woli AI", "", "Đã sẵn sàng giúp bạn soạn tin nhắn cho nhà tuyển dụng", isAi = true)
        )
    )
}
