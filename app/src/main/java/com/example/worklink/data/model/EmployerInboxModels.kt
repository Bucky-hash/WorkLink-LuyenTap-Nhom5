package com.example.worklink.data.model

import com.example.worklink.data.util.foldForSearch
import androidx.annotation.DrawableRes

/** Toàn bộ dữ liệu màn Hộp thư Nhà tuyển dụng. Chat chưa có bảng riêng nên lấy từ [com.example.worklink.data.sample.EmployerInboxSampleData]. */
data class EmployerInboxState(
    val conversations: List<Conversation>
) {
    /** Tổng số tin chưa đọc: dùng cho nhãn "Chưa đọc" và huy hiệu trên nút chat nổi. */
    val unreadTotal: Int get() = conversations.sumOf { it.unreadCount }
}

data class Conversation(
    val id: Long,
    val name: String,
    val timeLabel: String,
    val lastMessage: String,
    val unreadCount: Int = 0,
    /** Hiện ở dải "đang hoạt động" phía trên danh sách. */
    val isOnline: Boolean = false,
    /** Trợ lý Woli AI: đổi avatar sang biểu tượng AI, không hiện ở dải đang hoạt động. */
    val isAi: Boolean = false,
    @DrawableRes val avatarRes: Int? = null
) {
    val isUnread: Boolean get() = unreadCount > 0
}

/** Hai bộ lọc ở đầu danh sách (Figma: "Tất cả" · "Chưa đọc"). */
enum class InboxFilter { ALL, UNREAD }

/**
 * Lọc theo bộ lọc và từ khóa. Tìm không phân biệt hoa thường và dấu tiếng Việt,
 * tìm trong tên và tin nhắn cuối.
 */
fun List<Conversation>.filterBy(tab: InboxFilter, query: String): List<Conversation> {
    val keyword = query.trim().foldForSearch()
    return filter { conversation ->
        (tab == InboxFilter.ALL || conversation.isUnread) &&
            (keyword.isEmpty() ||
                conversation.name.foldForSearch().contains(keyword) ||
                conversation.lastMessage.foldForSearch().contains(keyword))
    }
}
