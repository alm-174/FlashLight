package com.example.flashlight.ui.edge.util

import android.annotation.SuppressLint
import android.content.Context
import androidx.annotation.DrawableRes

/**
 * Quy đổi giữa @DrawableRes Int (dùng lúc chạy) và tên resource String (lưu DataStore),
 * vì ID số nguyên do R sinh ra có thể đổi giữa các bản build.
 */
object EdgeIconRes {

    fun nameOf(context: Context, @DrawableRes id: Int): String =
        context.resources.getResourceEntryName(id)

    @SuppressLint("DiscouragedApi")
    @DrawableRes
    fun idOf(context: Context, name: String?): Int {
        if (name.isNullOrBlank()) return 0
        // Trả về 0 nếu tên không tồn tại (vd dữ liệu emoji cũ) → coi như không có icon, không crash.
        return context.resources.getIdentifier(name, "drawable", context.packageName)
    }
}
