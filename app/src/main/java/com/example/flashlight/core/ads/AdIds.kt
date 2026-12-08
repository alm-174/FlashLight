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
    APP_OPEN_RESUME("app_open_resume", AdFormat.APP_OPEN),;

    val unitId: String get() = format.testId
}