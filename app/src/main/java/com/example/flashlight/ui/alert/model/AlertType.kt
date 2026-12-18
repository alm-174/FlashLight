package com.example.flashlight.ui.alert.model

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.flashlight.R

enum class AlertType(
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    @DrawableRes val iconRes: Int,
    @DrawableRes val detailIconRes: Int,
    @ColorRes val colorRes: Int,
    val hasAppSelection: Boolean          // chỉ Notification có hàng "Select App"
) {
    CALL(R.string.alert_calls, R.string.alert_item_hint, R.drawable.ic_phone, R.drawable.ic_calling, R.color.alert_call, false),
    SMS(R.string.alert_sms, R.string.alert_item_hint, R.drawable.ic_mail, R.drawable.ic_message, R.color.alert_sms, false),
    NOTIFICATION(R.string.alert_notification, R.string.alert_item_hint, R.drawable.ic_bell, R.drawable.ic_notification, R.color.alert_notification, true)
}