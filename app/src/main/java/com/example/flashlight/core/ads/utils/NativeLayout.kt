package com.example.flashlight.core.ads.utils

import androidx.annotation.LayoutRes
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdConfig

enum class NativeLayout(
    @LayoutRes val normal: Int?, @LayoutRes val normalShimmer: Int?,
    @LayoutRes val paid: Int, @LayoutRes val paidShimmer: Int,
) {
    MEDIUM_180(R.layout.native_medium_180_normal, R.layout.shimmer_medium_180_normal,
        R.layout.native_medium_180_paid, R.layout.shimmer_medium_180_paid),
    MEDIUM_148(R.layout.native_medium_148_normal, R.layout.shimmer_medium_148_normal,
        R.layout.native_medium_148_paid, R.layout.shimmer_medium_148_paid),
    SMALL(null, null, R.layout.native_small_paid, R.layout.native_small_paid_shimmer),
    ROW(null, null, R.layout.native_row_paid, R.layout.shimmer_row_paid),
    FULL(null, null, R.layout.native_full_paid, R.layout.native_full_paid_shimmer),
}

fun NativeLayout.layout() = if (AdConfig.isFullAds) paid else (normal ?: paid)
fun NativeLayout.shimmer() = if (AdConfig.isFullAds) paidShimmer else (normalShimmer ?: paidShimmer)