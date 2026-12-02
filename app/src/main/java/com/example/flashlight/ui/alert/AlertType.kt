package com.example.flashlight.ui.alert

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.flashlight.R

enum class AlertType(
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    @DrawableRes val iconRes: Int,
    @ColorRes val colorRes: Int,
    val hasAppSelection: Boolean          // chỉ Notification có hàng "Select App"
) {
    CALL(R.string.alert_calls, R.string.alert_item_hint, R.drawable.ic_phone, R.color.alert_call, false),
    SMS(R.string.alert_sms, R.string.alert_item_hint, R.drawable.ic_mail, R.color.alert_sms, false),
    NOTIFICATION(R.string.alert_notification,R.string.alert_item_hint, R.drawable.ic_bell, R.color.alert_notification, true)
}