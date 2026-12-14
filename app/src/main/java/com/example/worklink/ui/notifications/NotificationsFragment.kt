package com.example.worklink.ui.notifications

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import com.example.worklink.databinding.FragmentNotificationsBinding
import com.example.worklink.databinding.ItemNotificationBinding
import com.example.worklink.databinding.ItemSectionHeaderBinding
import androidx.fragment.app.FragmentContainerView
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData

data class NotificationsState(
    val loaded: Boolean = false,
    val onlyUnread: Boolean = false,
    val unreadCount: Int = 0,
    val items: List<NotificationEntity> = emptyList()
)

class NotificationsViewModel(private val repository: NotificationRepository) : ViewModel() {

    private val onlyUnread = MutableStateFlow(false)

    val state: LiveData<NotificationsState> = combine(repository.observeMine(), onlyUnread) { all, unread ->
        NotificationsState(
            loaded = true,
            onlyUnread = unread,
            unreadCount = all.count { !it.isRead },
            items = if (unread) all.filter { !it.isRead } else all
        )
    }.asLiveData()

    fun setOnlyUnread(value: Boolean) { onlyUnread.value = value }
    fun markRead(id: Long) { viewModelScope.launch { repository.markRead(id) } }
    fun markAllRead() { viewModelScope.launch { repository.markAllMineRead() } }
}

/**
 * Tab Thông báo dùng chung cho 3 vai trò (Figma "Ứng viên - Thông báo"), đọc bảng notifications.
 * Bấm một thông báo để đánh dấu đã đọc. Nhóm theo Hôm nay / Hôm qua / Trước đó.
 */
class NotificationsFragment : BaseFragment() {

    private var _binding: FragmentNotificationsBinding? = null
    private val binding get() = _binding!!

    private val viewModel by lazy {
        val repo = requireContext().appContainer.notificationRepository
        ViewModelProvider(this, simpleViewModelFactory { NotificationsViewModel(repo) })[NotificationsViewModel::class.java]
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentNotificationsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnNotificationsBack.apply {
            isVisible = arguments?.getBoolean(ARG_SHOW_BACK) == true
            setOnClickListener { requireActivity().finish() }
        }
        val unread = binding.tvNotificationsUnread
        val empty = binding.tvNotificationsEmpty
        val filterAll = binding.tvNotificationsFilterAll
        val filterUnread = binding.tvNotificationsFilterUnread
        filterAll.setOnClickListener { viewModel.setOnlyUnread(false) }
        filterUnread.setOnClickListener { viewModel.setOnlyUnread(true) }
        binding.tvNotificationsMarkAll.setOnClickListener { viewModel.markAllRead() }

        val adapter = NotificationAdapter { viewModel.markRead(it.id) }
        binding.rvNotifications.apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }

        viewModel.state.observe(viewLifecycleOwner) { state ->
            if (!state.loaded) return@observe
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

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // BẮT BUỘC: giải phóng ViewBinding khi View bị hủy (Lecture 7)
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

        /** Hai kiểu dòng, mỗi kiểu một ViewHolder giữ ViewBinding riêng (Lecture 8). */
        class HeaderHolder(val binding: ItemSectionHeaderBinding) : RecyclerView.ViewHolder(binding.root)
        class ItemHolder(val binding: ItemNotificationBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            return if (viewType == TYPE_HEADER) {
                HeaderHolder(ItemSectionHeaderBinding.inflate(inflater, parent, false))
            } else {
                ItemHolder(ItemNotificationBinding.inflate(inflater, parent, false))
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val row = getItem(position)) {
                is Row.Header -> (holder as HeaderHolder).binding.tvSectionHeader.setText(row.titleRes)
                is Row.Item -> {
                    val b = (holder as ItemHolder).binding
                    val n = row.notification
                    b.tvNotificationTitle.text = n.title
                    b.tvNotificationBody.text = n.body
                    b.tvNotificationTime.text = b.root.context.relativeTime(n.createdAt)
                    b.vNotificationUnreadDot.isVisible = !n.isRead
                    b.root.alpha = if (n.isRead) READ_ALPHA else 1f
                    b.root.setOnClickListener { if (!n.isRead) onClick(n) }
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
        // Khung chứa Fragment chuẩn Jetpack (Lecture 7): FragmentContainerView thay cho FrameLayout.
        val container = FragmentContainerView(this).apply { id = R.id.notifications_container }
        setContentView(container)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .setReorderingAllowed(true)
                .replace(R.id.notifications_container, NotificationsFragment.newInstance(showBack = true))
                .commit()
        }
    }

    companion object {
        fun newIntent(context: Context) = Intent(context, NotificationsActivity::class.java)
    }
}
