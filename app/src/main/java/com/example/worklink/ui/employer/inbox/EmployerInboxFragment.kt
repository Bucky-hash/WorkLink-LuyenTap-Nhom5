package com.example.worklink.ui.employer.inbox

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.example.worklink.R
import com.example.worklink.core.base.BaseFragment
import androidx.lifecycle.ViewModelProvider
import com.example.worklink.appContainer
import com.example.worklink.core.ext.dp
import com.example.worklink.core.ext.simpleViewModelFactory
import com.example.worklink.data.model.Conversation
import com.example.worklink.data.model.EmployerInboxState
import com.example.worklink.data.model.InboxFilter
import com.example.worklink.ui.employer.EmployerInboxViewModel
import android.view.ViewGroup
import com.example.worklink.databinding.FragmentEmployerInboxBinding
import com.example.worklink.databinding.ItemEmployerActiveContactBinding
import com.example.worklink.databinding.ItemEmployerConversationBinding

/**
 * Hộp thư Nhà tuyển dụng (Figma: "Nhà tuyển dụng - Hộp thư"):
 * tiêu đề + máy ảnh / cuộc trò chuyện mới, ô tìm kiếm, dải đang hoạt động,
 * bộ lọc Tất cả · Chưa đọc, danh sách cuộc trò chuyện (Woli AI nằm trong danh sách như một dòng).
 *
 * Màn này chỉ hiển thị. Dữ liệu qua [EmployerInboxViewModel] (LiveData); bộ lọc và từ khóa giữ trong ViewModel nên xoay màn hình không mất.
 * Màn chat chi tiết chưa làm nên bấm vào dòng hiện thông báo tạm.
 */
class EmployerInboxFragment : BaseFragment() {

    private var _binding: FragmentEmployerInboxBinding? = null
    private val binding get() = _binding!!

    private val viewModel by lazy {
        val repo = requireContext().appContainer.employerRepository
        ViewModelProvider(this, simpleViewModelFactory { EmployerInboxViewModel(repo) })[EmployerInboxViewModel::class.java]
    }

    private val state: EmployerInboxState get() = viewModel.state.value ?: EmployerInboxState(emptyList())
    private val filter: InboxFilter get() = viewModel.currentFilter
    private val query: String get() = viewModel.currentQuery

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentEmployerInboxBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        bindHeader()
        bindSearch()
        bindFilters()

        viewModel.state.observe(viewLifecycleOwner) {
            bindActiveContacts(binding.activeContactsContainer)
            updateUnreadCount()
        }
        viewModel.filter.observe(viewLifecycleOwner) { updateFilterChips() }
        viewModel.visible.observe(viewLifecycleOwner) { renderConversations(it) }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // BẮT BUỘC: giải phóng ViewBinding khi View bị hủy (Lecture 7)
    }

    // ------------------------------------------------------------------ Tiêu đề + 2 nút

    private fun bindHeader() {
        binding.actionCamera.setOnClickListener {
            notReady(getString(R.string.cd_inbox_camera))
        }
        binding.actionNewConversation.setOnClickListener {
            notReady(getString(R.string.cd_inbox_new_conversation))
        }
    }

    // ------------------------------------------------------------------ Tìm kiếm

    private fun bindSearch() {
        binding.searchInput.apply {
            // Gõ tới đâu lọc tới đó. Văn bản được hệ thống khôi phục sau xoay màn hình cũng đi qua đây.
            doAfterTextChanged {
                viewModel.setQuery(it?.toString().orEmpty())
            }
            setOnEditorActionListener { field, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    field.clearFocus()
                    ViewCompat.getWindowInsetsController(field)?.hide(WindowInsetsCompat.Type.ime())
                    true
                } else {
                    false
                }
            }
        }
    }

    // ------------------------------------------------------------------ Dải đang hoạt động

    private fun bindActiveContacts(container: LinearLayout) {
        val inflater = LayoutInflater.from(container.context)
        container.removeAllViews()

        state.conversations.filter { it.isOnline && !it.isAi }.forEachIndexed { index, contact ->
            val item = ItemEmployerActiveContactBinding.inflate(inflater, container, false)
            item.contactName.text = contact.name
            item.root.contentDescription = getString(R.string.employer_inbox_active_description, contact.name)
            bindAvatar(item.avatarContainer, item.avatarIcon, item.onlineDot, contact)
            item.root.setOnClickListener { openConversation(contact) }
            container.addView(
                item.root,
                LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                    if (index > 0) marginStart = container.context.dp(12)
                }
            )
        }
        // Không ai đang hoạt động thì ẩn cả dải, khỏi chừa khoảng trống.
        (container.parent as View).isVisible = container.childCount > 0
    }

    // ------------------------------------------------------------------ Bộ lọc

    private fun bindFilters() {
        binding.filterAll.setOnClickListener { viewModel.setFilter(InboxFilter.ALL) }
        binding.filterUnread.setOnClickListener { viewModel.setFilter(InboxFilter.UNREAD) }
    }

    private fun updateUnreadCount() {
        binding.filterUnreadCount.apply {
            isVisible = state.unreadTotal > 0
            text = if (state.unreadTotal > 99) {
                getString(R.string.employer_unread_overflow)
            } else {
                state.unreadTotal.toString()
            }
        }
    }

    private fun updateFilterChips() {
        binding.filterAll.isSelected = filter == InboxFilter.ALL
        binding.filterUnread.isSelected = filter == InboxFilter.UNREAD
    }

    // ------------------------------------------------------------------ Danh sách cuộc trò chuyện

    private fun renderConversations(items: List<Conversation>) {
        val container = binding.conversationContainer
        val empty = binding.inboxEmpty

        container.removeAllViews()
        empty.isVisible = items.isEmpty()
        empty.setText(emptyMessage())

        val inflater = LayoutInflater.from(container.context)
        items.forEachIndexed { index, conversation ->
            val row = ItemEmployerConversationBinding.inflate(inflater, container, false)
            bindConversation(row, conversation)
            container.addView(
                row.root,
                LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                    if (index > 0) topMargin = container.context.dp(7)
                }
            )
        }
    }

    @StringRes
    private fun emptyMessage(): Int = when {
        query.isNotBlank() -> R.string.employer_inbox_empty_search
        filter == InboxFilter.UNREAD -> R.string.employer_inbox_empty_unread
        else -> R.string.employer_inbox_empty
    }

    private fun bindConversation(row: ItemEmployerConversationBinding, conversation: Conversation) {
        row.conversationName.text = conversation.name

        row.conversationTime.apply {
            text = conversation.timeLabel
            isVisible = conversation.timeLabel.isNotEmpty()
            setTextAppearance(
                if (conversation.isUnread) R.style.TextAppearance_Worklink_Employer_InboxTime_Unread
                else R.style.TextAppearance_Worklink_Employer_InboxTime
            )
        }

        row.conversationPreview.apply {
            text = conversation.lastMessage
            setTextAppearance(
                if (conversation.isUnread) R.style.TextAppearance_Worklink_Employer_InboxPreview_Unread
                else R.style.TextAppearance_Worklink_Employer_InboxPreview
            )
        }

        row.conversationUnreadBadge.apply {
            isVisible = conversation.isUnread
            text = if (conversation.unreadCount > 99) {
                getString(R.string.employer_unread_overflow)
            } else {
                conversation.unreadCount.toString()
            }
        }

        // TalkBack đọc một cụm: tên, số tin chưa đọc, rồi tin nhắn cuối.
        row.root.contentDescription = if (conversation.isUnread) {
            getString(
                R.string.employer_inbox_row_unread_description,
                conversation.name, conversation.unreadCount, conversation.lastMessage
            )
        } else {
            getString(R.string.employer_inbox_row_description, conversation.name, conversation.lastMessage)
        }

        bindAvatar(row.avatarContainer, row.avatarIcon, onlineDot = null, conversation = conversation)
        row.root.setOnClickListener { openConversation(conversation) }
    }

    /**
     * Dùng chung cho dòng cuộc trò chuyện và dải đang hoạt động: hai layout khác nhau nên nhận
     * thẳng các view đã lấy từ ViewBinding. Dòng cuộc trò chuyện không có chấm online ([onlineDot] = null).
     */
    private fun bindAvatar(container: View, icon: ImageView, onlineDot: View?, conversation: Conversation) {

        when {
            conversation.isAi -> {
                container.setBackgroundResource(R.drawable.bg_inbox_ai_avatar)
                icon.imageTintList = null
                icon.setImageResource(R.drawable.ic_emp_ai)
            }
            conversation.avatarRes != null -> {
                // Có ảnh thật thì phủ kín khung, bỏ màu tint của biểu tượng mặc định.
                icon.imageTintList = null
                icon.scaleType = ImageView.ScaleType.CENTER_CROP
                icon.layoutParams = icon.layoutParams.apply { width = MATCH_PARENT; height = MATCH_PARENT }
                icon.setImageResource(conversation.avatarRes)
            }
        }

        onlineDot?.isVisible = conversation.isOnline && !conversation.isAi
    }

    private fun openConversation(conversation: Conversation) {
        // Chat chưa làm (giữ placeholder rõ ràng theo yêu cầu): báo đang phát triển.
        toast(R.string.chat_wip)
    }
}
