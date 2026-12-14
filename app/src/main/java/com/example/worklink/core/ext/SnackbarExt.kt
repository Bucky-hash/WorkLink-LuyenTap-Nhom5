package com.example.worklink.core.ext

import android.view.View
import androidx.annotation.StringRes
import com.google.android.material.snackbar.Snackbar

/**
 * Snackbar theo Lecture 5: thông báo kết quả một thao tác, xuất hiện ở đáy màn hình,
 * có thể kèm nút hành động (ví dụ HOÀN TÁC). Toast chỉ dùng cho thông tin nhẹ không cần hành động.
 *
 * @param anchor view mà Snackbar nằm ngay phía trên (ví dụ thanh điều hướng dưới), null = đáy màn hình.
 */
fun View.showSnackbar(
    message: String,
    anchor: View? = null,
    @StringRes actionRes: Int? = null,
    action: (() -> Unit)? = null
) {
    Snackbar.make(this, message, Snackbar.LENGTH_LONG).apply {
        if (anchor != null && anchor.isShown) anchorView = anchor
        if (actionRes != null && action != null) setAction(actionRes) { action() }
    }.show()
}
