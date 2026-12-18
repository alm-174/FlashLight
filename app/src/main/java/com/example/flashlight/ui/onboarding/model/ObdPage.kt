package com.example.flashlight.ui.onboarding.model

import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.ui.onboarding.viewmodel.OnboardingPage

sealed class ObdPage {
    /** Trang nội dung. index: 0..3 = OBD1..OBD4 */
    data class Content(val index: Int, val page: OnboardingPage) : ObdPage()

    /** Trang native full */
    data class AdFull(
        val placement: AdPlacement,
        val backwardDestination: Int? = null,
        val onDemandId: Long? = null,
    ) : ObdPage() {
        val loadFreshOnShow: Boolean get() = backwardDestination == null && onDemandId != null
        val pairName: String get() = placement.key.removePrefix("native_obd").removeSuffix("_full")
    }
}