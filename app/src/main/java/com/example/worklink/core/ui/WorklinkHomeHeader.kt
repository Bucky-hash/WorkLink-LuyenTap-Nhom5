package com.example.worklink.core.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import androidx.annotation.DrawableRes
import com.example.worklink.R
import com.example.worklink.databinding.ViewHomeHeaderBinding

/** Header trang chủ: avatar tròn + "Xin chào, <tên>." + chuông thông báo có chấm xanh (Figma). */
class WorklinkHomeHeader @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    // view_home_header.xml có gốc <merge> nên dùng inflate(inflater, parent).
    private val binding = ViewHomeHeaderBinding.inflate(LayoutInflater.from(context), this)

    var onAvatarClick: (() -> Unit)? = null
    var onNotificationClick: (() -> Unit)? = null

    init {
        binding.headerAvatar.setOnClickListener { onAvatarClick?.invoke() }
        binding.headerBell.setOnClickListener { onNotificationClick?.invoke() }
    }

    fun setUserName(name: String) {
        binding.headerGreeting.text = context.getString(R.string.home_greeting, name)
    }

    fun setNotificationDotVisible(visible: Boolean) {
        binding.headerBellDot.visibility = if (visible) View.VISIBLE else View.GONE
    }

    fun setAvatar(@DrawableRes resId: Int) = applyAvatar { binding.headerAvatar.setImageResource(resId) }

    fun setAvatar(drawable: Drawable?) = applyAvatar { binding.headerAvatar.setImageDrawable(drawable) }

    fun setAvatar(bitmap: Bitmap?) = applyAvatar { binding.headerAvatar.setImageBitmap(bitmap) }

    /** Ảnh thật phủ kín khung, bỏ đệm và màu tint của ảnh mặc định. */
    private fun applyAvatar(set: () -> Unit) {
        binding.headerAvatar.setPadding(0, 0, 0, 0)
        binding.headerAvatar.imageTintList = null
        set()
    }
}
