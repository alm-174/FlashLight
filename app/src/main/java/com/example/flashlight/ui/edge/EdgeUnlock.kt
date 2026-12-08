package com.example.flashlight.ui.edge

import android.content.Context
import androidx.annotation.DrawableRes

object EdgeUnlock {

    /** Số mục miễn phí đầu mỗi danh sách. 2 = khóa từ mục thứ 3 */
    const val FREE_COUNT = 2

    fun borderKey(context: Context, @DrawableRes iconRes: Int): String =
        "border:" + context.resources.getResourceEntryName(iconRes)

    fun runKey(name: String): String = "run:$name"

    fun isLocked(indexInList: Int, key: String, unlocked: Set<String>): Boolean =
        indexInList >= FREE_COUNT && key !in unlocked
}