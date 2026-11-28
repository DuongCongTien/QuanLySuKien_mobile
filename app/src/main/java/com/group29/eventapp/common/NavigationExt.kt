package com.group29.eventapp.common

import androidx.fragment.app.Fragment
import androidx.navigation.NavController
import androidx.navigation.fragment.findNavController

/**
 * Tiện ích hỗ trợ điều hướng quay lại an toàn, tránh vòng lặp hoặc lỗi stack trống.
 */
fun NavController.popBackOrNavigate(fallbackDestId: Int? = null) {
    if (!popBackStack()) {
        if (!navigateUp()) {
            if (fallbackDestId != null) {
                navigate(fallbackDestId)
            }
        }
    }
}

fun Fragment.navigateBack(fallbackDestId: Int? = null) {
    findNavController().popBackOrNavigate(fallbackDestId)
}
