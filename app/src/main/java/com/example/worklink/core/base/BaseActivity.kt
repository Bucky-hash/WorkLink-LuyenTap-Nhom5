package com.example.worklink.core.base

import android.graphics.Color
import android.graphics.Rect
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.annotation.StringRes
import com.example.worklink.core.ext.hideKeyboard
import com.example.worklink.core.ext.showSnackbar

/**
 * Activity gốc của toàn app. Mọi màn hình nên kế thừa lớp này để có sẵn:
 *  - giao diện tràn viền, thanh trạng thái nền sáng/icon tối (giống Figma)
 *  - tự chừa chỗ cho status bar, thanh cử chỉ và bàn phím
 *  - chạm ra ngoài ô nhập thì ẩn bàn phím
 */
abstract class BaseActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
    }

    /**
     * Mọi màn hình gọi setContentView(binding.root) (ViewBinding, Lecture 2).
     * Sau khi gắn, cha của binding.root chính là khung nội dung của cửa sổ: chừa chỗ cho thanh hệ thống trên khung đó.
     */
    override fun setContentView(view: View?) {
        super.setContentView(view)
        contentRoot = view
        (view?.parent as? View)?.let(::installInsets)
    }

    /** View gốc của màn hình (binding.root), dùng làm chỗ gắn Snackbar. */
    private var contentRoot: View? = null

    /** View mà Snackbar nằm phía trên (màn có thanh điều hướng dưới thì trả về thanh đó). */
    open val snackbarAnchor: View? get() = null

    /** Snackbar thông báo kết quả thao tác (Lecture 5), có thể kèm nút hành động như HOÀN TÁC. */
    fun snack(message: String, @StringRes actionRes: Int? = null, action: (() -> Unit)? = null) {
        contentRoot?.showSnackbar(message, snackbarAnchor, actionRes, action)
    }

    fun snack(@StringRes messageRes: Int, @StringRes actionRes: Int? = null, action: (() -> Unit)? = null) =
        snack(getString(messageRes), actionRes, action)

    private fun installInsets(content: View) {
        ViewCompat.setOnApplyWindowInsetsListener(content) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
            WindowInsetsCompat.CONSUMED
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.action == MotionEvent.ACTION_DOWN) {
            val focused = currentFocus
            if (focused is EditText) {
                val rect = Rect()
                focused.getGlobalVisibleRect(rect)
                if (!rect.contains(ev.rawX.toInt(), ev.rawY.toInt())) {
                    focused.clearFocus()
                    focused.hideKeyboard()
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }
}
