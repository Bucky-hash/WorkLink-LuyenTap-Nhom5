package com.example.worklink.core.ui

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.core.content.res.use
import androidx.core.widget.ImageViewCompat
import android.content.res.ColorStateList
import com.example.worklink.R
import com.example.worklink.core.nav.NavTab
import com.example.worklink.databinding.ItemBottomNavTabBinding
import com.example.worklink.databinding.ViewBottomNavBinding

/**
 * Thanh điều hướng dưới: thẻ trắng bo 24, cao 72, cách mép 16 / 8 (Figma "Bottom Nav").
 * Tab đang chọn: icon + nhãn màu chủ đạo, nhãn SemiBold. Tab còn lại: xám, Medium.
 */
class WorklinkBottomNav @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    // view_bottom_nav.xml có gốc <merge> nên dùng inflate(inflater, parent).
    private val binding = ViewBottomNavBinding.inflate(LayoutInflater.from(context), this)
    private var tabs: List<NavTab> = emptyList()
    private val tabViews = LinkedHashMap<Int, ItemBottomNavTabBinding>()

    var selectedTabId: Int = View.NO_ID
        private set

    var onTabSelected: ((NavTab) -> Unit)? = null
    var onTabReselected: ((NavTab) -> Unit)? = null

    var activeColor: Int = ContextCompat.getColor(context, R.color.wl_primary)
        set(value) { field = value; render() }

    var inactiveColor: Int = ContextCompat.getColor(context, R.color.wl_text_secondary)
        set(value) { field = value; render() }

    init {
        val h = resources.getDimensionPixelSize(R.dimen.wl_nav_outer_padding_h)
        val v = resources.getDimensionPixelSize(R.dimen.wl_nav_outer_padding_v)
        setPadding(h, v, h, v)
        clipChildren = false
        clipToPadding = false

        context.obtainStyledAttributes(attrs, R.styleable.WorklinkBottomNav).use { a ->
            activeColor = a.getColor(R.styleable.WorklinkBottomNav_wlActiveColor, activeColor)
            inactiveColor = a.getColor(R.styleable.WorklinkBottomNav_wlInactiveColor, inactiveColor)
        }
    }

    /** Gán danh sách tab. Không gọi [onTabSelected]; Activity tự hiển thị màn đầu tiên. */
    fun setTabs(newTabs: List<NavTab>, selectedId: Int = newTabs.firstOrNull()?.id ?: View.NO_ID) {
        tabs = newTabs
        selectedTabId = selectedId
        tabViews.clear()
        binding.navTabs.removeAllViews()
        val inflater = LayoutInflater.from(context)
        newTabs.forEach { tab ->
            val item = ItemBottomNavTabBinding.inflate(inflater, binding.navTabs, false)
            item.navIcon.setImageResource(tab.icon)
            item.navLabel.setText(tab.label)
            item.root.contentDescription = context.getString(tab.label)
            item.root.setOnClickListener { select(tab.id) }
            binding.navTabs.addView(item.root)
            tabViews[tab.id] = item
        }
        render()
    }

    /** Chọn tab theo id. Đang ở tab đó rồi thì gọi [onTabReselected] (ví dụ để cuộn lên đầu). */
    fun select(tabId: Int, notify: Boolean = true) {
        val tab = tabs.firstOrNull { it.id == tabId } ?: return
        val changed = tabId != selectedTabId
        selectedTabId = tabId
        render()
        if (!notify) return
        if (changed) onTabSelected?.invoke(tab) else onTabReselected?.invoke(tab)
    }

    private fun render() {
        tabViews.forEach { (id, item) ->
            val active = id == selectedTabId
            val color = if (active) activeColor else inactiveColor
            ImageViewCompat.setImageTintList(item.navIcon, ColorStateList.valueOf(color))
            item.navLabel.setTextAppearance(
                if (active) R.style.TextAppearance_Worklink_TabLabel_Active
                else R.style.TextAppearance_Worklink_TabLabel
            )
            item.navLabel.setTextColor(color)
            item.root.isSelected = active
        }
    }
}
