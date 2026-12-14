package com.example.worklink.core.ui

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import com.example.worklink.databinding.ViewChatFabBinding

/** Nút tròn "Mở tin nhắn" 52x52 màu #6CC51D kèm huy hiệu số tin chưa đọc (Figma). */
class ChatFab @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    // view_chat_fab.xml có gốc <merge>: inflate(inflater, parent) gắn thẳng các view con vào FrameLayout này.
    private val binding = ViewChatFabBinding.inflate(LayoutInflater.from(context), this)

    init {
        clipChildren = false
        clipToPadding = false
    }

    fun setUnreadCount(count: Int) {
        binding.fabBadge.visibility = if (count > 0) View.VISIBLE else View.GONE
        binding.fabBadge.text = if (count > 99) "99+" else count.toString()
    }

    override fun setOnClickListener(l: OnClickListener?) {
        binding.fabCircle.setOnClickListener(l)
    }
}
