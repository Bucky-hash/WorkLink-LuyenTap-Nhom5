package com.example.worklink.ui.employer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.worklink.data.model.Conversation
import com.example.worklink.data.model.EmployerHomeState
import com.example.worklink.data.model.EmployerInboxState
import com.example.worklink.data.model.InboxFilter
import com.example.worklink.data.model.filterBy
import com.example.worklink.data.repository.EmployerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData
import kotlinx.coroutines.flow.Flow

private const val STOP_TIMEOUT_MS = 5_000L

/** Trang chủ Nhà tuyển dụng. LiveData chưa phát = đang tải. */
class EmployerHomeViewModel(repo: EmployerRepository) : ViewModel() {
    val state: LiveData<EmployerHomeState> = repo.observeHome()
        .asLiveData()
}

/** Hộp thư. Bộ lọc + từ khóa giữ ở đây để xoay màn hình không mất. */
class EmployerInboxViewModel(repo: EmployerRepository) : ViewModel() {

    private val _filter = MutableStateFlow(InboxFilter.ALL)
    private val _query = MutableStateFlow("")

    val filter: LiveData<InboxFilter> = _filter.asLiveData()

    /** Giá trị hiện tại để Fragment đọc khi vẽ (ví dụ chọn câu báo trống phù hợp). */
    val currentFilter: InboxFilter get() = _filter.value
    val currentQuery: String get() = _query.value

    private val inbox: Flow<EmployerInboxState> = repo.observeInbox()

    /** Toàn bộ cuộc trò chuyện (dải đang hoạt động + tổng chưa đọc). */
    val state: LiveData<EmployerInboxState> = inbox.asLiveData()

    /** Danh sách đã lọc theo bộ lọc + từ khóa. */
    val visible: LiveData<List<Conversation>> = combine(inbox, _filter, _query) { state, filter, query ->
        state.conversations.filterBy(filter, query)
    }.asLiveData()

    fun setFilter(filter: InboxFilter) { _filter.value = filter }
    fun setQuery(query: String) { _query.value = query }
}
