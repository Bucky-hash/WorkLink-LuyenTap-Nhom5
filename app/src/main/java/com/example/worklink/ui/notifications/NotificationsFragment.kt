package com.example.worklink.ui.notifications

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseActivity
import com.example.worklink.core.base.BaseFragment
import com.example.worklink.core.ext.simpleViewModelFactory
import com.example.worklink.data.db.entity.NotificationEntity
import com.example.worklink.data.repository.NotificationRepository
import com.example.worklink.ui.common.relativeTime
import java.util.Calendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotificationsState(
    val loaded: Boolean = false,
    val onlyUnread: Boolean = false,
    val unreadCount: Int = 0,
    val items: List<NotificationEntity> = emptyList()
)

class NotificationsViewModel(private val repository: NotificationRepository) : ViewModel() {

    private val onlyUnread = MutableStateFlow(false)

    val state: StateFlow<NotificationsState> = combine(repository.observeMine(), onlyUnread) { all, unread ->
        NotificationsState(
            loaded = true,
            onlyUnread = unread,
            unreadCount = all.count { !it.isRead },
            items = if (unread) all.filter { !it.isRead } else all
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotificationsState())

    fun setOnlyUnread(value: Boolean) { onlyUnread.value = value }
    fun markRead(id: Long) { viewModelScope.launch { repository.markRead(id) } }
    fun markAllRead() { viewModelScope.launch { repository.markAllMineRead() } }
}

/**
 * Tab Thông báo dùng chung cho 3 vai trò (Figma "Ứng viên - Thông báo"), đọc bảng notifications.
 * Bấm một thông báo để đánh dấu đã đọc. Nhóm theo Hôm nay / Hôm qua / Trước đó.
 */
class NotificationsFragment : BaseFragment(R.layout.fragment_notifications) {

    private val viewModel by lazy {
        val repo = requireContext().appContainer.notificationRepository
        ViewModelProvider(this, simpleViewModelFactory { NotificationsViewModel(repo) })[NotificationsViewModel::class.java]
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<View>(R.id.btn_notifications_back).apply {
            isVisible = arguments?.getBoolean(ARG_SHOW_BACK) == true
            setOnClickListener { requireActivity().finish() }
        }
        val unread = view.findViewById<TextView>(R.id.tv_notifications_unread)
        val empty = view.findViewById<TextView>(R.id.tv_notifications_empty)
        val filterAll = view.findViewById<TextView>(R.id.tv_notifications_filter_all)
        val filterUnread = view.findViewById<TextView>(R.id.tv_notifications_filter_unread)
        filterAll.setOnClickListener { viewModel.setOnlyUnread(false) }
        filterUnread.setOnClickListener { viewModel.setOnlyUnread(true) }
        view.findViewById<View>(R.id.tv_notifications_mark_all).setOnClickListener { viewModel.markAllRead() }

        val adapter = NotificationAdapter { viewModel.markRead(it.id) }
        view.findViewById<RecyclerView>(R.id.rv_notifications).apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    if (!state.loaded) return@collect
                    filterAll.isSelected = !state.onlyUnread
                    filterUnread.isSelected = state.onlyUnread
                    unread.text = if (state.unreadCount > 0) {
                        getString(R.string.notifications_unread_count, state.unreadCount)
                    } else {
                        getString(R.string.notifications_all_read)
                    }
                    adapter.submitList(group(state.items))
                    empty.isVisible = state.items.isEmpty()
                    empty.setText(if (state.onlyUnread) R.string.notifications_empty_unread else R.string.notifications_empty)
                }
            }
        }
    }

    /** Chèn tiêu đề nhóm theo ngày (danh sách đã sắp mới nhất trước). */
    private fun group(items: List<NotificationEntity>): List<Row> {
        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val yesterdayStart = todayStart - DAY_MS
        val rows = mutableListOf<Row>()
        var lastHeader = 0
        items.forEach { n ->
            val header = when {
                n.createdAt >= todayStart -> R.string.notifications_group_today
                n.createdAt >= yesterdayStart -> R.string.notifications_group_yesterday
                else -> R.string.notifications_group_earlier
            }
            if (header != lastHeader) {
                rows += Row.Header(header)
                lastHeader = header
            }
            rows += Row.Item(n)
        }
        return rows
    }

    private sealed interface Row {
        data class Header(val titleRes: Int) : Row
        data class Item(val notification: NotificationEntity) : Row
    }

    private class NotificationAdapter(
        private val onClick: (NotificationEntity) -> Unit
    ) : ListAdapter<Row, RecyclerView.ViewHolder>(DIFF) {

        override fun getItemViewType(position: Int) = if (getItem(position) is Row.Header) TYPE_HEADER else TYPE_ITEM

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            val layout = if (viewType == TYPE_HEADER) R.layout.item_section_header else R.layout.item_notification
            return object : RecyclerView.ViewHolder(inflater.inflate(layout, parent, false)) {}
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val view = holder.itemView
            when (val row = getItem(position)) {
                is Row.Header -> (view as TextView).setText(row.titleRes)
                is Row.Item -> {
                    val n = row.notification
                    view.findViewById<TextView>(R.id.tv_notification_title).text = n.title
                    view.findViewById<TextView>(R.id.tv_notification_body).text = n.body
                    view.findViewById<TextView>(R.id.tv_notification_time).text = view.context.relativeTime(n.createdAt)
                    view.findViewById<View>(R.id.v_notification_unread_dot).isVisible = !n.isRead
                    view.alpha = if (n.isRead) READ_ALPHA else 1f
                    view.setOnClickListener { if (!n.isRead) onClick(n) }
                }
            }
        }

        private companion object {
            const val TYPE_HEADER = 0
            const val TYPE_ITEM = 1
            const val READ_ALPHA = 0.75f
            val DIFF = object : DiffUtil.ItemCallback<Row>() {
                override fun areItemsTheSame(oldItem: Row, newItem: Row) = when {
                    oldItem is Row.Header && newItem is Row.Header -> oldItem.titleRes == newItem.titleRes
                    oldItem is Row.Item && newItem is Row.Item -> oldItem.notification.id == newItem.notification.id
                    else -> false
                }
                override fun areContentsTheSame(oldItem: Row, newItem: Row) = oldItem == newItem
            }
        }
    }

    companion object {
        private const val ARG_SHOW_BACK = "show_back"
        private const val DAY_MS = 24 * 60 * 60 * 1000L

        /** [showBack] = true khi mở thành màn riêng (chuông ở Trang chủ Nhà tuyển dụng). */
        fun newInstance(showBack: Boolean = false) = NotificationsFragment().apply {
            arguments = Bundle().apply { putBoolean(ARG_SHOW_BACK, showBack) }
        }
    }
}

/** Mở tab Thông báo thành màn riêng (Nhà tuyển dụng không có tab Thông báo, vào từ chuông ở Trang chủ). */
class NotificationsActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = FrameLayout(this).apply { id = R.id.notifications_container }
        setContentView(container)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.notifications_container, NotificationsFragment.newInstance(showBack = true))
                .commit()
        }
    }

    companion object {
        fun newIntent(context: Context) = Intent(context, NotificationsActivity::class.java)
    }
}
