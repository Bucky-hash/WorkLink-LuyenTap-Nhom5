package com.example.worklink.ui.candidate

import android.content.res.ColorStateList
import android.widget.ImageButton
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import com.example.worklink.R

/**
 * Vẽ nút lưu việc làm bằng icon ic_bookmark của dự án:
 * chưa lưu = viền xám, đã lưu = ic_bookmark_filled tô đặc màu xanh.
 */
fun ImageButton.renderBookmark(saved: Boolean) {
    setImageResource(if (saved) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark)
    val colorRes = if (saved) R.color.candidate_green_primary else R.color.candidate_text_secondary
    ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(ContextCompat.getColor(context, colorRes)))
    contentDescription = context.getString(
        if (saved) R.string.candidate_cd_bookmark_saved else R.string.candidate_cd_bookmark
    )
}
