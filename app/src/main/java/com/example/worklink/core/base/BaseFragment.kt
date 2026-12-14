package com.example.worklink.core.base

import android.view.View
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import com.example.worklink.R
import com.example.worklink.core.ext.hideKeyboard
import com.example.worklink.core.ext.showSnackbar
import com.example.worklink.core.ext.toast

/**
 * Fragment gốc: các màn hình trong tab (Khám phá, Trang chủ, Hộp thư...) kế thừa lớp này.
 * Mỗi Fragment con tự quản lý ViewBinding theo mẫu Lecture 7:
 *   private var _binding: XxxBinding? = null
 *   private val binding get() = _binding!!
 *   onCreateView: _binding = XxxBinding.inflate(inflater, container, false)
 *   onDestroyView: _binding = null
 */
abstract class BaseFragment : Fragment() {

    protected fun toast(@StringRes resId: Int) = requireContext().toast(resId)

    protected fun toast(message: String) = requireContext().toast(message)

    /** Báo tính năng [featureName] chưa làm xong (dùng chung cho mọi nút chưa có màn đích). */
    protected fun notReady(featureName: String) {
        toast(getString(R.string.placeholder_screen, featureName))
    }

    /**
     * Snackbar thông báo kết quả thao tác (Lecture 5), có thể kèm nút hành động như HOÀN TÁC.
     * Nằm phía trên thanh điều hướng dưới nếu màn hình có thanh đó.
     */
    protected fun snack(message: String, @StringRes actionRes: Int? = null, action: (() -> Unit)? = null) {
        val root = view ?: return
        root.showSnackbar(message, (activity as? BaseActivity)?.snackbarAnchor, actionRes, action)
    }

    protected fun snack(@StringRes messageRes: Int, @StringRes actionRes: Int? = null, action: (() -> Unit)? = null) =
        snack(getString(messageRes), actionRes, action)

    /**
     * Mở màn chi tiết [detail] đè lên Fragment hiện tại và lưu vào Back Stack (Lecture 7, mục 4.2 - 4.3).
     * Dùng hide() + add() thay vì replace(): Fragment danh sách/tab giữ nguyên View (vị trí cuộn, ô tìm kiếm),
     * bấm Back thì FragmentManager pop giao dịch và hiện lại đúng màn trước.
     * Dữ liệu cho màn chi tiết gửi bằng Fragment Result API (setFragmentResult) trước khi gọi hàm này.
     */
    fun openOnTop(detail: Fragment) {
        val containerId = (requireView().parent as View).id
        parentFragmentManager.commit {
            setReorderingAllowed(true)
            hide(this@BaseFragment)
            add(containerId, detail)
            addToBackStack(null) // LƯU VÀO BACK STACK ĐỂ BẤM BACK QUAY LẠI
        }
    }

    /** Đóng màn chi tiết đang mở (pop Back Stack). */
    protected fun closeDetail() {
        parentFragmentManager.popBackStack()
    }

    protected fun hideKeyboard() {
        view?.hideKeyboard()
    }
}
