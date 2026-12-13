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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MS = 5_000L

/** Trang chủ Nhà tuyển dụng. null = đang tải. */
class EmployerHomeViewModel(repo: EmployerRepository) : ViewModel() {
    val state: StateFlow<EmployerHomeState?> = repo.observeHome()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)
}

/** Hộp thư. Bộ lọc + từ khóa giữ ở đây để xoay màn hình không mất. */
class EmployerInboxViewModel(repo: EmployerRepository) : ViewModel() {

    private val _filter = MutableStateFlow(InboxFilter.ALL)
    private val _query = MutableStateFlow("")

    val filter: StateFlow<InboxFilter> = _filter
    val query: StateFlow<String> get() = _query

    private val inbox: StateFlow<EmployerInboxState> = repo.observeInbox()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), EmployerInboxState(emptyList()))

    /** Toàn bộ cuộc trò chuyện (dải đang hoạt động + tổng chưa đọc). */
    val state: StateFlow<EmployerInboxState> = inbox

    /** Danh sách đã lọc theo bộ lọc + từ khóa. */
    val visible: StateFlow<List<Conversation>> = combine(inbox, _filter, _query) { state, filter, query ->
        state.conversations.filterBy(filter, query)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    fun setFilter(filter: InboxFilter) { _filter.value = filter }
    fun setQuery(query: String) { _query.value = query }
}
