package com.example.flashlight.ui.edge

import androidx.annotation.StringRes
import com.example.flashlight.R

enum class EdgeIconCategory(@StringRes val titleRes: Int, val icons: List<Int>) {
    WEATHER(R.string.edge_cat_weather, listOf(R.drawable.ic_butterfly, R.drawable.ic_acorn, R.drawable.ic_bolt)),
    // Tạm ẩn các danh mục chưa có icon vector:
    // ARROW(R.string.edge_cat_arrow, emptyList()),
    // COMMERCE(R.string.edge_cat_commerce, emptyList()),
    // GAMES(R.string.edge_cat_games, emptyList()),
    // FINANCE(R.string.edge_cat_finance, emptyList()),
    // OFFICE(R.string.edge_cat_office, emptyList()),
    // DEVICES(R.string.edge_cat_devices, emptyList()),
    // COMMUNICATION(R.string.edge_cat_communication, emptyList()),
    // EDUCATION(R.string.edge_cat_education, emptyList()),
    // HEALTH(R.string.edge_cat_health, emptyList()),
    // TRAVEL(R.string.edge_cat_travel, emptyList()),
    // MEDIA(R.string.edge_cat_media, emptyList()),
    // PEOPLE(R.string.edge_cat_people, emptyList()),
}
