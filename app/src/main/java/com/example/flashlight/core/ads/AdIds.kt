package com.example.flashlight.core.ads

import com.example.flashlight.BuildConfig
import com.example.flashlight.core.ads.utils.NativeLayout

private const val LEGACY_BANNER_TEST_ID = "ca-app-pub-3940256099942544/9214589741"
private const val LEGACY_NATIVE_TEST_ID = "ca-app-pub-3940256099942544/2247696110"

enum class AdFormat {
    INTER,
    NATIVE,
    NATIVE_FULL,
    OPEN,
    BANNER_COLLAP,
    REWARD,
    BANNER, // Banner thường của luồng cũ.
}

enum class AdPlacement(
    val key: String,
    val format: AdFormat,
    val normalOn: Boolean,
    val unitId: String,
    val priorityId: String? = null,
    val layout: NativeLayout? = null,
) {
    NATIVE_SPLASH(
        "native_splash", AdFormat.NATIVE, false,
        BuildConfig.native_splash, BuildConfig.native_splash_2f,
    ),
    INTER_SPLASH(
        "inter_splash", AdFormat.INTER, true,
        BuildConfig.inter_splash, BuildConfig.inter_splash_2f,
    ),
    NATIVE_FULL_SPLASH(
        "native_full_splash", AdFormat.NATIVE_FULL, false,
        BuildConfig.native_full_splash, BuildConfig.native_full_splash_2f, layout = NativeLayout.FULL,
    ),
    APP_OPEN_RESUME("app_open_resume", AdFormat.OPEN, true, BuildConfig.app_open_resume),
    NATIVE_LANGUAGE(
        "native_language", AdFormat.NATIVE, true,
        BuildConfig.native_language, BuildConfig.native_language_2f,NativeLayout.MEDIUM_180
    ),
    NATIVE_LANGUAGE_SELECT(
        "native_language_select", AdFormat.NATIVE, true,
        BuildConfig.native_language_select, BuildConfig.native_language_select_2f, NativeLayout.MEDIUM_180
    ),
    NATIVE_OBD1(
        "native_obd1", AdFormat.NATIVE, true,
        BuildConfig.native_obd1, BuildConfig.native_obd1_2f,
    ),
    NATIVE_OBD2(
        "native_obd2", AdFormat.NATIVE, false,
        BuildConfig.native_obd2, BuildConfig.native_obd2_2f,
    ),
    NATIVE_OBD3(
        "native_obd3", AdFormat.NATIVE, true,
        BuildConfig.native_obd3, BuildConfig.native_obd3_2f,
    ),
    NATIVE_OBD4(
        "native_obd4", AdFormat.NATIVE, true,
        BuildConfig.native_obd4, BuildConfig.native_obd4_2f,
    ),
    NATIVE_OBD12_FULL(
        "native_obd12_full", AdFormat.NATIVE_FULL, false,
        BuildConfig.native_obd12_full, BuildConfig.native_obd12_full_2f, layout = NativeLayout.MEDIUM_148
    ),
    NATIVE_OBD23_FULL(
        "native_obd23_full", AdFormat.NATIVE_FULL, false,
        BuildConfig.native_obd23_full, BuildConfig.native_obd23_full_2f, layout = NativeLayout.MEDIUM_148
    ),
    NATIVE_OBD34_FULL(
        "native_obd34_full", AdFormat.NATIVE_FULL, false,
        BuildConfig.native_obd34_full, BuildConfig.native_obd34_full_2f, layout = NativeLayout.MEDIUM_148
    ),
    INTER_START(
        "inter_start", AdFormat.INTER, false,
        BuildConfig.inter_start, BuildConfig.inter_start_2f,
    ),
    NATIVE_PERMISSION("native_permission", AdFormat.NATIVE, true, BuildConfig.native_permission),
    NATIVE_PERMISSION_SELECT("native_permission_select", AdFormat.NATIVE, true, BuildConfig.native_permission_select),
    INTER_HOME(
        "inter_home", AdFormat.INTER, false,
        BuildConfig.inter_home, BuildConfig.inter_home_2f,
    ),
    NATIVE_CUSTOM("native_custom", AdFormat.NATIVE, false, BuildConfig.native_custom),
    NATIVE_FEATURE("native_feature", AdFormat.NATIVE, false, BuildConfig.native_feature),
    NATIVE_CARD_SELECT_APP("native_card_select_app", AdFormat.NATIVE, false, BuildConfig.native_card_select_app),
    NATIVE_ALL("native_all", AdFormat.NATIVE, false, BuildConfig.native_all),
    BANNER_COLLAP_EDIT("banner_collap_edit", AdFormat.BANNER_COLLAP, false, BuildConfig.banner_collap_edit),
    INTER_BACK("inter_back", AdFormat.INTER, true, BuildConfig.inter_back),
    NATIVE_FULL_AFTER_INTER("native_full_after_inter", AdFormat.NATIVE_FULL, false, BuildConfig.native_full_after_inter, layout = NativeLayout.FULL,),
    REWARD_FUNCTION(
        "reward_function", AdFormat.REWARD, true,
        BuildConfig.reward_function, BuildConfig.reward_function_2f,
    ),
    INTER_PLAY("inter_play", AdFormat.INTER, false, BuildConfig.inter_play),
    INTER_APPLY(
        "inter_apply", AdFormat.INTER, false,
        BuildConfig.inter_apply, BuildConfig.inter_apply_2f,
    ),
    INTER_CLICK("inter_click", AdFormat.INTER, false, BuildConfig.inter_click),
    INTER_SETTING("inter_setting", AdFormat.INTER, false, BuildConfig.inter_setting),

    // TODO xóa ở Bước 6 khi các màn đã chuyển sang thư viện ads.
    BANNER_ALL("banner_all", AdFormat.BANNER, true, LEGACY_BANNER_TEST_ID),
    BANNER_SPLASH("banner_splash", AdFormat.BANNER, true, LEGACY_BANNER_TEST_ID),
    NATIVE_COLLAPSE("native_collapse", AdFormat.NATIVE, true, LEGACY_NATIVE_TEST_ID),
    NATIVE_LANGUAGE_SELECT_2F(
        "native_language_select_2f", AdFormat.NATIVE, true, BuildConfig.native_language_select_2f,
    ),
    NATIVE_OBD3_2F("native_obd3_2f", AdFormat.NATIVE, true, BuildConfig.native_obd3_2f),
}