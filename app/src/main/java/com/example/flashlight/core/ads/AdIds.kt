package com.example.flashlight.core.ads

enum class AdFormat(val testId: String) {
    BANNER("ca-app-pub-3940256099942544/9214589741"),
    INTERSTITIAL("ca-app-pub-3940256099942544/1033173712"),
    REWARDED("ca-app-pub-3940256099942544/5224354917"),
    NATIVE("ca-app-pub-3940256099942544/2247696110"),
    APP_OPEN("ca-app-pub-3940256099942544/9257395921"),
}

enum class AdPlacement(val key: String, val format: AdFormat) {
    BANNER_ALL("banner_all", AdFormat.BANNER),
    INTER_HOME("inter_home", AdFormat.INTERSTITIAL),
    INTER_BACK("inter_back", AdFormat.INTERSTITIAL),
    NATIVE_CUSTOM("native_custom", AdFormat.NATIVE),
    REWARD_FUNCTION("reward_function", AdFormat.REWARDED),
    APP_OPEN_RESUME("app_open_resume", AdFormat.APP_OPEN),

    // Splash
    BANNER_SPLASH("banner_splash", AdFormat.BANNER),
    INTER_SPLASH("inter_splash", AdFormat.INTERSTITIAL),
    NATIVE_FULL_SPLASH("native_full_splash", AdFormat.NATIVE),

    // Language
    NATIVE_LANGUAGE("native_language", AdFormat.NATIVE),
    NATIVE_LANGUAGE_SELECT("native_language_select", AdFormat.NATIVE),
    NATIVE_LANGUAGE_SELECT_2F("native_language_select_2f", AdFormat.NATIVE),

    // Onboarding
    NATIVE_OBD1("native_obd1", AdFormat.NATIVE),
    NATIVE_OBD12_FULL("native_obd12_full", AdFormat.NATIVE),
    NATIVE_OBD34_FULL("native_obd34_full", AdFormat.NATIVE),
    NATIVE_OBD3("native_obd3", AdFormat.NATIVE),
    NATIVE_OBD3_2F("native_obd3_2f", AdFormat.NATIVE),

    // Permission
    NATIVE_PERMISSION("native_permission", AdFormat.NATIVE),

    // Sau inter, Edge
    NATIVE_FULL_AFTER_INTER("native_full_after_inter", AdFormat.NATIVE),
    NATIVE_COLLAPSE("native_collapse", AdFormat.NATIVE);

    val unitId: String get() = format.testId
}