package com.group29.eventapp.common

import com.google.android.material.button.MaterialButton
import com.group29.eventapp.R

/**
 * Tiện ích quản lý trạng thái Loading trên MaterialButton khi thực hiện các tác vụ
 * như Đăng ký, Nhận chỗ, Lưu nháp, Xác nhận mà không gây double click.
 */
object ButtonLoadingHelper {

    private val originalTextMap = mutableMapOf<Int, CharSequence>()

    fun showLoading(button: MaterialButton, loadingText: String = "Đang xử lý...") {
        if (!originalTextMap.containsKey(button.id)) {
            originalTextMap[button.id] = button.text
        }
        button.isEnabled = false
        button.text = loadingText
        button.alpha = 0.85f
    }

    fun hideLoading(button: MaterialButton, restoreText: CharSequence? = null) {
        val targetText = restoreText ?: originalTextMap[button.id] ?: button.text
        button.text = targetText
        button.isEnabled = true
        button.alpha = 1.0f
        originalTextMap.remove(button.id)
    }
}
