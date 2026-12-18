
package com.example.flashlight.ui.onboarding

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter

class OnboardingPagerAdapter(
    activity: FragmentActivity,
    private val pages: List<ObdPage>
) : FragmentStateAdapter(activity) {

    fun isNativeFullPage(position: Int): Boolean = pages.getOrNull(position) is ObdPage.AdFull

    override fun getItemCount(): Int = pages.size

    override fun createFragment(position: Int): Fragment {
        return when (val page = pages[position]) {

            is ObdPage.Content -> {
                OnboardingPageFragment.newInstance(page.page)
            }

            is ObdPage.AdFull -> {
                NativeFullPageFragment.newInstance(page.placement, page.backwardDestination)
            }
        }
    }

    override fun getItemId(position: Int): Long =
        when (val page = pages[position]) {
            is ObdPage.Content -> page.index.toLong()
            is ObdPage.AdFull -> {
                val offset = if (page.backwardDestination == null) 100L else 200L
                offset + page.placement.ordinal
            }
        }

    override fun containsItem(itemId: Long): Boolean =
        pages.indices.any { getItemId(it) == itemId }
}
