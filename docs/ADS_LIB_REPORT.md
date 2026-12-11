# Báo cáo thư viện AF Ads trong FlashLight

**Kết luận:** `:ads` là thư viện Android dùng chung, có API cho các định dạng quảng cáo nhưng **chưa tự triển khai kịch bản placement, Paid/Organic hay Remote Config của FlashLight**. `:app` đã thêm dependency, còn mã khởi tạo và các màn đang dùng `com.example.flashlight.core.ads`. Chỉ thêm dependency có thể đưa manifest và SDK transitive vào app khi build thành công, chưa làm các màn tự đổi sang thư viện. `settings.gradle.kts:25–27`; `app/build.gradle.kts:42–43`; `App.kt:9–13`; `SplashActivity.kt:68–94`; `AdmobFactory.kt:21–78`.

**Cách đọc bằng chứng.** Các tên file Kotlin rút gọn của thư viện nằm dưới `ads/src/main/java/com/ads/admob/`, theo cây ở phụ lục; file có ghi “app” nằm dưới `app/src/main/`. Số đoạn của DOCX là thứ tự đoạn văn XML, tính cả đoạn trống, vì DOCX không có số dòng ổn định. Đọc tĩnh source, không sync/build/chạy SDK hoặc truy cập dashboard. Phiên bản bên dưới là **phiên bản khai báo**, không phải graph đã resolve.

## 1. Tài liệu Setup Ads.docx yêu cầu gì?

| Bước | Hướng dẫn trong tài liệu | Chênh lệch với bản code hiện tại |
| --- | --- | --- |
| 1. Application / init | Giữ Application instance, inject `SpManager`, init network và Firebase, fetch qua `FirebaseConfigManager`; dựng config provider AdMob, test devices, non-production và interval mẫu 1.000 ms; init factory; xử lý locale qua `attachBaseContext/onConfigurationChanged`. `ads/Setup Ads.docx:¶2–11` | Ví dụ viết `AdConfig.Builder()` và init hai đối số; source dùng `AfAdConfig.Builder` cần `AfAdjustConfig`, `AdmobFactory.initAdmob` nhận thêm callback. `AfAdConfig.kt:5–54`; `AdmobFactory.kt:21–22`. |
| 2. App Open resume | Tạo một `AppResumeAdHelper` bằng `AppResumeAdConfig`, app ID quảng cáo từ BuildConfig, loại Splash và AdActivity, lifecycle `ProcessLifecycleOwner`, đăng ký callback. MainActivity gọi `requestAppOpenResume()`. `ads/Setup Ads.docx:¶7,10,12` | `requestAppOpenResume()` đặt cờ; source tải ở pause hoặc lúc resume theo chế độ, không nhất thiết gửi request ngay khi gọi. `AppResumeAdHelper.kt:79–88,197–227`. |
| 3. Inter Splash | Lấy ID thường và ID ưu tiên `inter_splash_2f` từ BuildConfig, bỏ ID ưu tiên nếu thiếu. Lấy cờ bật từ config app, dựng helper, đăng ký callback chuyển Main và gọi `requestAds(Request)`. Ví dụ `timeDelay=5000L`, `timeOut=30000L`, `showReady=true`. `ads/Setup Ads.docx:¶15–17` | Đây là giá trị mẫu. Kịch bản FlashLight trong yêu cầu dùng 25.000 ms. Gom callback kết thúc về một hàm điều hướng idempotent thay vì chép mẫu gọi từ nhiều callback. `InterstitialAdSplashHelper.kt:129–159,284–344`. |
| 4. Native tải trước | Tạo `NativeAdsUtils` phía app, giữ helper Language dùng lifecycle đã chọn, chọn ID/placement 1a hoặc 2a theo ví dụ và cờ `enableNativeLanguage`; request trước. Tới màn thì bind FrameLayout và shimmer, truyền trạng thái `Loaded` để hiện ad đã có. `ads/Setup Ads.docx:¶20–28` | `NativeAdsUtils`, các ID 1a/2a và cờ là ví dụ phía app. Source thư viện dùng helper/config tổng quát. Ví dụ tài liệu đặt tham chiếu về null; khi tích hợp nên gọi API `destroy()` của helper để giải phóng ad. `NativeAdHelper.kt:111–159,435–461`. |
| 5. Native tải và hiện tại chỗ | Tạo config `native_home` với cờ app và layout type1, chọn `AdOptionVisibility.GONE`, gắn native content + shimmer rồi request. Layout host chứa FrameLayout và include shimmer `loading_native_ad_view_type1`. `ads/Setup Ads.docx:¶29–33` | Đây là ví dụ `native_home`, không phải quy tắc tự sinh placement. Khi gắn view và điều phối request, tôn trọng lifecycle và luồng UI. `NativeAdConfig.kt:12–20`; `NativeAdHelper.kt:111–159,331–359`. |
| 6. Inter thường | Tạo `InterAdsUtils` phía app. Cấu hình helper theo placement, preload, sau đó force show khi có hành động. Ví dụ reload nếu muốn khi close/show fail, rồi chạy action; tách từng placement bằng chuỗi. `ads/Setup Ads.docx:¶36–44` | Mẫu để `onNextAction` rỗng, nhưng helper thực dùng callback này ở một số nhánh skip; FlashLight phải nối nhánh skip/failed/close để hành động vẫn đi tiếp đúng một lần. `InterstitialAdsHelper.kt:272–339,352–391`. |
| 7. Banner | Tạo `BannerAdsUtils`, truyền ID và cờ banner, gắn container, gọi Request. Chỉ đặt `collapsibleGravity = BOTTOM` cho banner cần thu gọn. Layout host include `layout_banner_control`. `ads/Setup Ads.docx:¶46–53` | Banner collapsible là cơ chế extras của AdMob, không phải Native Collapse của Edge. `AdmobExtension.kt:19–33`; `AdmobBannerFactoryImpl.kt:53–63`. |
| 8. Placement | Tạo object hằng bên app để phân biệt placement; tài liệu minh họa `inter_splash`, `inter_permission`, `inter_function`. `ads/Setup Ads.docx:¶55–56` | Dùng tên kịch bản FlashLight thay vì lấy ví dụ làm danh sách mặc định. `AdsHelper.kt:113–119`; app `AdIds.kt:11–39`. |
| 9. CMP / UMP | Application có hàm tiếp nhận Activity; release dùng `initReleaseConsent`, debug dùng `initDebugConsent`. Callback tiếp tục init/loading Splash, ghi cờ show Privacy Setting vào SharedPreferences qua constant bên app. Settings dùng cờ để ẩn/hiện nút, click gọi `launchPrivacyForm`. `ads/Setup Ads.docx:¶58–70` | Constant `KEY_SP_IS_SHOW_UMP_SETTING` là ví dụ UI phía app, không phải key Paid/Remote Config. Với source này, `onPolicyRequired` chỉ được gọi từ nhánh đóng form thành công; nếu cần cập nhật cả lần không hiện form thì app phải dùng trạng thái UMP trực tiếp. `ConsentManager.kt:78–121`; app `SettingsActivity.kt:98–106`. |

Không tìm thấy trong DOCX này các bước cụ thể về phân loại Organic/Paid, Native Full auto-skip, bảng FlashLight hoặc khóa API; tài liệu dừng ở ví dụ CMP/Setting. `ads/Setup Ads.docx:¶55–70`.

## 2. Gradle, manifest và R8

| Nhóm | Khai báo trong thư viện | Đối chiếu với app |
| --- | --- | --- |
| Google Mobile Ads Legacy | `play-services-ads:24.9.0`, `play-services-ads-identifier:18.2.0`, App Set `16.1.0`, Basement `18.9.0`. `ads/build.gradle:70–83` | App yêu cầu **25.5.0** cho cùng artifact Legacy; đây là lệch phiên bản khai báo, chưa phải bằng chứng lỗi runtime. Cần xem phiên bản được Gradle chọn ở compile/runtime và tương thích adapter trước khi thống nhất baseline 25.5.0. `app/build.gradle.kts:71` |
| Google mediation | Meta Audience Network `facebook:6.21.0.3`, AppLovin `13.6.2.0`, Vungle/Liftoff `7.7.4.0`, Pangle `8.0.0.5.0`, Mintegral `17.1.61.0`, Unity adapter `4.18.0.0`; Unity Ads SDK khai báo trực tiếp `4.18.1`. `ads/build.gradle:74–80` | App không khai báo các adapter này trực tiếp. Đặc biệt kiểm tra Unity SDK khai báo trực tiếp với phiên bản adapter mà Gradle thực sự resolve. `app/build.gradle.kts:42–82` |
| Adjust / Meta App Events | `adjust-android:5.5.0`, Install Referrer `2.2`, `facebook-android-sdk:18.1.3`. `ads/build.gradle:86–90` | App chưa khai báo trực tiếp. Meta App Events SDK là artifact riêng với adapter Meta Audience Network. `app/build.gradle.kts:42–82` |
| Firebase / UMP | Firebase BoM `34.7.0`, Analytics và Messaging do BoM quản lý; UMP `4.0.0`. Hai dòng Messaging/Core sau cùng là comment. `ads/build.gradle:65–67,99–103` | App dùng BoM `33.7.0` cho Remote Config và UMP **cùng 4.0.0**. Có hai BoM khác phiên bản; không suy ra phiên bản Analytics/Messaging/Config thực tế mà chưa resolve. `app/build.gradle.kts:80–82` |
| AndroidX/UI | AppCompat `1.7.1`, ConstraintLayout `2.2.1`, Material `1.13.0`, RecyclerView `1.4.0` (khai hai lần), CardView `1.0.0`, Shimmer `0.5.0`, SDP `1.1.1`, Lottie `6.7.1`. `ads/build.gradle:45–51,92–94` | Shimmer trùng `0.5.0`. Catalog app dùng AppCompat `1.8.0`, ConstraintLayout `2.2.2`, Material `1.14.0`. `app/build.gradle.kts:45–50,72`; `gradle/libs.versions.toml:7–10,29–31` |
| Lifecycle, Kotlin, Billing | Lifecycle Process/Runtime/ViewModel/Compiler `2.10.0`, Extensions `2.2.0`, Kotlin stdlib-jdk7 `2.2.10`, Arrow `2.2.0` và Coroutines Core `1.10.2` ở scope `api`, Billing KTX `8.2.1`, Multidex `2.0.1`. `ads/build.gradle:52–63,100` | App dùng Lifecycle `2.11.1`, Coroutines Android `1.11.0`; Core và Android là hai artifact liên quan, cần xem graph để thống nhất. `app/build.gradle.kts:48,52–54`; `gradle/libs.versions.toml:12–13,25` |
| HTTP và thư viện local | Retrofit, converter Gson, adapter RxJava2 đều `3.0.0`, OkHttp Logging Interceptor `5.3.2`, và `libs/*.jar` nếu có. `ads/build.gradle:44,95–98` | Không thấy app khai báo trực tiếp các artifact này. `app/build.gradle.kts:42–82` |

**Plugin và SDK.** Root đã include hai module; app đã thêm dependency project, dùng Android application, Hilt, KSP, Google Services (plugin root `4.4.2`). Library tự áp dụng `com.android.library`, `kotlin-android`, `maven-publish`; không chép ba plugin đó vào `:app`. Phần cần xử lý nếu sync lỗi là **cấu hình plugin của chính `:ads`**: root chỉ khai báo alias Android application, catalog không có alias Android library/Kotlin Android, trong khi script Groovy còn import `JvmTarget` và áp dụng `kotlin-android`. App dùng AGP `9.5.2`; báo cáo không kết luận đây là nguyên nhân lỗi sync, cũng không xác nhận Pangle resolve được chỉ với Google/Maven Central. `settings.gradle.kts:1–24,26–27`; `build.gradle.kts:2–6`; `gradle/libs.versions.toml:2,55–58`; `ads/build.gradle:1–39`; `app/build.gradle.kts:1–5,43`. Library compile/target 36, min 23, JVM 17, bật ViewBinding/DataBinding; app compile/target 37, min 26, JVM 17 và ViewBinding. `ads/build.gradle:7–38`; `app/build.gradle.kts:8–39`.

**Manifest thư viện.** Quyền: `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `com.google.android.gms.permission.AD_ID`. Application đặt `@xml/network_security_config` (cho cleartext riêng `127.0.0.1`). Meta-data Google: `OPTIMIZE_INITIALIZATION=true`, `OPTIMIZE_AD_LOADING=true`, `AD_MANAGER_APP=true`, `NATIVE_AD_DEBUGGER_ENABLED=false`. Khai báo `MyFirebaseMessagingService` (`exported=false`, action `com.google.firebase.MESSAGING_EVENT`) và truy vấn package Gmail; **không khai báo Activity**. `SampleActivity` có mã nhưng chưa đăng ký. Không tìm thấy AdMob Application ID hay Meta App ID/ClientToken trong manifest thư viện; app đã có AdMob App ID mẫu. Đây là manifest nguồn, chưa đối chiếu merged manifest của dependencies. `ads/src/main/AndroidManifest.xml:1–37`; `ads/src/main/res/xml/network_security_config.xml:1–8`; `ads/src/main/java/com/ads/admob/SampleActivity.kt:8–17`; `app/src/main/AndroidManifest.xml:167–170`.

**R8.** Release của module bật minify và nhận `proguard-rules.pro` bằng `proguardFiles`; không tìm thấy `consumerProguardFiles` nên chưa có bằng chứng các rule được xuất cho app tiêu thụ AAR. File giữ metadata chữ ký/annotation, rule cho GMS/Firebase, Adjust/Advertising ID/Install Referrer, Pangle, AppsFlyer, Mintegral, AndroidX, Billing và các lớp/member của library; có `dontwarn` GMS/MBridge. Một rule AppsFlyer không chứng minh có SDK AppsFlyer trong artifact. `ads/build.gradle:16–20,43–104`; `ads/proguard-rules.pro:17–73`.

## 3. API và hành vi thực tế

Các tên Kotlin rút gọn trong phần này trỏ vào cây package ở phụ lục. Hai tầng luôn cần **hai ad-unit ID do app truyền**, tức `idAdsPriority` → nếu lỗi thử `idAds`. `reloadIfFirstFail` là tùy chọn thử lại, không tự đọc placement có hậu tố `_2f`. Xem `InterstitialAdConfig.kt:5–14`, `NativeAdConfig.kt:12–20`, `RewardAdConfig.kt:5–14`.

| Tính năng | API và lưu ý tích hợp |
| --- | --- |
| Init | `AdmobFactory.INSTANCE.initAdmob(application, AfAdConfig, callback)`. Factory khởi tạo Firebase/Meta, gọi MobileAds, đặt test devices, init Adjust và mediation. `initialized()` được gọi ở cuối coroutine, **ngoài callback** `MobileAds.initialize`; chưa có chốt init-once toàn factory. App cần một điểm init và không diễn giải callback thành mọi adapter đã sẵn sàng. `AdmobFactory.kt:21–22,76–78`; `AdmobFactoryImpl.kt:57–105`. |
| UMP | `ConsentManager.getInstance(activity).initDebugConsent()/initReleaseConsent()`, `OnConsentResponse`, `launchPrivacyForm()`. Debug ép EEA và reset consent. Có hai cách đọc: getter `canRequestAds` của UMP và `getConsentResult()` đọc Purpose 1 từ IAB prefs, chuỗi rỗng trả true. Helper gọi cách thứ hai, nên cần một chính sách consent thống nhất trước request. `ConsentManager.kt:20–41,52–121`; `AdsHelper.kt:57–78`. |
| Inter thường | `InterstitialAdsHelper.getInstance(key)` → `setInterstitialAdConfig` → `requestInterAds` để tải trước → `forceShowInterstitial` và xử lý `onNextAction`. Có hai tầng, loading dialog, khóa/callback, `showByTime/currentTime` và khoảng cách giữa Inter. Factory lấy thời điểm đóng bằng wall clock, so với `AfAdConfig.intervalBetweenInterstitial` mặc định **10.000 ms**. Helper force show có nhánh chờ ad khoảng 1,2s và delay 800ms; kiểm hành vi trước khi thay lớp hiện tại. `InterstitialAdsHelper.kt:26,54–121,146–209,256–339,430–464`; `AdmobFactoryImpl.kt:456–464,783–785`; `AfAdConfig.kt:12,39`. |
| Inter Splash | `InterstitialAdSplashHelper(activity, owner, InterstitialAdSplashConfig)`, `registerAdListener`, `requestAds(InterstitialAdParam.Request)`; có `holdShow/releaseHoldShow`, hai tầng và `onNextAction`. `timeOut=25_000L` do app truyền; helper dùng dialog riêng, delay show 1.500ms, không tìm thấy cơ chế đổi chuỗi theo placement. Dòng thông báo đúng yêu cầu có thể giữ ở Splash của app. `InterstitialAdSplashConfig.kt:5–15`; `InterstitialAdSplashHelper.kt:27–36,54–105,121–159,164–229,267–289`; `dialog_prepair_loading_ads.xml:13–27`. |
| Native | `NativeAdHelper` với `NativeAdConfig(idAds,idAdsPriority,layoutId,adPlacement,canShowAds,canReloadAds,…)`; dùng `bindViews` hoặc `setNativeContentView/setShimmerLayoutView`, `requestAds(NativeAdParam.Request/Ready)`, theo dõi state và `destroy()`. Có ưu tiên/fallback, refresh bằng giây và chọn layout theo adapter mediation. Binder yêu cầu `NativeAdView`, headline kiểu TextView, CTA kiểu AppCompatButton và icon theo ID `ad_app_icon`; nhiều layout app hiện có CTA kiểu Button và ID icon khác, nên không truyền nguyên xi. `NativeAdConfig.kt:12–20,34–67`; `NativeAdHelper.kt:100–159,181–249,331–368,435–461`; `AdmobNativeFactoryImpl.kt:67–102`; `app/src/main/res/layout/native_ad_medium.xml:2–18,74–81`. |
| Native full / collapse / danh sách | Có XML full và shimmer full, nhưng không có Activity/Fragment điều phối Native Full, không tìm thấy lịch X 3–5s, tự bỏ qua 7s hoặc xếp bản full sau Inter. Native collapsible có `btnDown` để ẩn media, khác **Banner** collapsible. Danh sách có `AdmobNativeAdAdapter` + `NativeAdapterConfig.Builder`; vị trí chèn là chỉ số adapter, cần kiểm phần tính tổng item và khoảng lặp. `layout_native_fullscreen_view.xml:2–96`; `loading_native_fullscreen_view.xml:2–93`; `AdmobNativeFactoryImpl.kt:85–98`; `NativeAdapterConfig.kt:7–45`; `AdmobNativeAdAdapter.kt:50–83,177–184`; `ads/src/main/AndroidManifest.xml:10–31`. |
| Banner collapsible | `BannerAdHelper` + `BannerAdConfig`, đặt `collapsibleGravity` là `BannerCollapsibleGravity.BOTTOM` hoặc `TOP`, bind view rồi `requestAds(BannerAdParam.Request)`. Factory dùng extras `collapsible` của AdMob và size adaptive; khả năng có creative tự thu gọn vẫn phụ thuộc SDK/nguồn ad. `BannerAdConfig.kt:8–19`; `BannerAdHelper.kt:134–149,178–231,274–292`; `AdmobBannerFactoryImpl.kt:18–50`; `AdmobExtension.kt:19–33,79–85`. |
| Rewarded | `RewardAdHelper.getInstance(key)`, `setRewardAdConfig`, `requestRewardAds`, `forceShowRewardAd`. Có hai tầng, dialog và callback `onUserEarnedReward`, `onAdClose`, `onAdFailedToShow`. App quyết định đi tiếp khi no-fill và phân biệt đi tiếp với cấp thưởng; helper không lưu unlock Edge. Chữ ký Rewarded Interstitial tồn tại nhưng implementation phải kiểm riêng, không dùng như Rewarded thường. `RewardAdHelper.kt:31,70–130,164–230,302–404`; `RewardAdShowCallBack.kt:6–13`; `AdmobRewardAdFactoryImpl.kt:17–71` & `AdUnlockRepository.kt` của app. |
| App Open / resume | `AppResumeAdHelper(application, lifecycleOwner, AppResumeAdConfig)` → `requestAppOpenResume()`; `listClassInValid`, `setDisableAppResumeByClickAction`, `setDisableAppResumeOnScreen/setEnableAppResumeOnScreen`, `setRequestAppResumeValid`, `destroyAds`. Manager có TTL 4 giờ. Trigger ở `onActivityStarted`, nên phải nghiệm thu cả chuyển Activity nội bộ; `loadOnResume=true` có thể tải rồi show sau callback, khác policy chỉ dùng cache của app. App Open gọi chủ động là helper khác `AppOpenAdsHelper.getInstance(key)`. `AppResumeAdHelper.kt:44–88,101–110,151–174,195–227`; `AppResumeAdConfig.kt:7–19`; `AppOpenAdManager.kt:127–139`; `AppOpenAdsHelper.kt:135,255,417`. |
| Revenue | Factory gắn `OnPaidEventListener` khi tải ad, gửi Firebase `admob_revenue` (placement, source, ad unit, format, currency, value) và có nhánh Adjust/Meta; App Open resume gắn listener riêng. App hiện chỉ log debug. `AdmobFactoryImpl.kt:224–245,292–313,401–423,537–559,673–695`; `AppOpenAdManager.kt:86–113`; `FirebaseTrackingManager.kt:44–59`; `AdjustTrackingManager.kt:152–196`; `FacebookTrackingManager.kt:59–67`; app `AdRevenueTracker.kt:9–17`. |

## 4. Organic/Paid, Remote Config và placement

- **Không tìm thấy bộ phân loại Organic/Paid trong thư viện.** Callback Adjust `setOnAttributionChangedListener` chỉ ghi log toàn đối tượng. Không tìm thấy trường/giá trị tracker/network dùng làm tiêu chí, key/cache trạng thái Paid, chờ attribution ở Splash hoặc xử lý hết hạn chờ. `timeOut` của `InterstitialAdSplashConfig` là timeout **ad Inter**, không phải attribution. Trạng thái mua Billing dùng để tắt ads là khái niệm khác paid acquisition. `AdmobFactoryImpl.kt:111–124,166–167`; `InterstitialAdSplashHelper.kt:121–159`; `AdsHelper.kt:57–78`; `IapFactoryImpl.kt:403–405`.
- **Không tìm thấy client Remote Config, key Remote Config hoặc logic chọn Normal/Full trong mã `:ads`.** Firebase của module chỉ khai báo Analytics/Messaging; `AfAdConfig` nhận interval từ caller; Native chọn layout theo loại mediation hoặc `layoutId` được truyền, không theo attribution. `ads/build.gradle:65–67`; `AfAdConfig.kt:5–13,39–51`; `NativeAdConfig.kt:12–20,57–71`.
- **Cấu hình hiện có ở `:app`.** Firebase đọc **`ads_config` kiểu String chứa JSON**. Các field trong JSON gồm `config_ads` Boolean mặc định true; placement Boolean mặc định true theo enum app; `interval_between_interstitial` Long ms mặc định 30.000; `splash_inter_timeout_ms` Long ms mặc định 25.000; `native_collapse_reload_sec` và `native_full_close_delay_sec` Long **giây**, mặc định 15 và 3. `time_close_native_full` không tìm thấy trong reader này. Schema `config_ads` hiện là cờ bật chung, không phải lựa bộ Normal/Full. app `RemoteConfigLoader.kt:15,28–51`; `AdConfig.kt:9–45,52–76`.
- **Placement trong thư viện là chuỗi do app truyền** qua `adPlacement`; ad unit là `idAds` và `idAdsPriority` ở helper có hai tầng. Helper Inter/Reward/App Open chủ động quản lý instance theo chuỗi placement. Không tìm thấy enum/JSON danh mục placement công ty trong thư viện; `NetworkProvider` và `AdNativeMediation` là loại provider/adapter, `billing/test.json` là dữ liệu mua hàng mẫu. **Có cờ từng config** `canShowAds` và `canReloadAds`, ngoài cờ hủy chung và kiểm mua hàng; app phải ánh xạ ON/OFF từ nguồn riêng. `IAdsConfig` tại `AdsHelper.kt:27–30,57–78,113–119`; `NativeAdConfig.kt:12–20`; `InterstitialAdsHelper.kt:456–468`; `RewardAdHelper.kt:453–465`; `AppOpenAdsHelper.kt:409–421`; `AdmobFactoryImpl.kt:54,107–109`.

## 5. Đối chiếu từng placement của FlashLight

**Cách gọi chuẩn dùng trong bảng.** Thư viện cung cấp API theo định dạng; không tìm thấy các placement FlashLight được lập trình sẵn trong `ads/src/main/java`. “Có” dưới đây nghĩa là có cơ chế để app cấp key, ID, cờ và gọi đúng lúc.

- **N/N2:** `NativeAdConfig` + `NativeAdHelper`, bind FrameLayout/shimmer, gọi `requestAds(NativeAdParam.Request)`; N2 gán ID tầng ưu tiên vào `idAdsPriority`. `NativeAdConfig.kt:12–20`; `NativeAdHelper.kt:111–159,181–249,331–356`.
- **NF2:** N2 + layout fullscreen, host Activity/Fragment và logic timer/điều hướng do app cung cấp. `layout_native_fullscreen_view.xml:2–96`; `NativeFullActivity.kt:43–89`; `NativeFullPageFragment.kt:60–101`.
- **I/I2:** `InterstitialAdsHelper.getInstance(key)`, set config, `requestInterAds`, `forceShowInterstitial`; I2 cấp `idAdsPriority`. **IS2:** dùng biến thể `InterstitialAdSplashHelper` và timeout riêng. `InterstitialAdsHelper.kt:26,146–209,272–339`; `InterstitialAdSplashHelper.kt:54–80,129–159`.
- **R2:** `RewardAdHelper` với config hai ID, request và force show. **AR:** `AppResumeAdHelper`. **B:** Banner helper với `collapsibleGravity`. **LIST:** wrapper adapter Native. `RewardAdHelper.kt:31,164–230,302–354`; `AppResumeAdHelper.kt:79–88,151–174`; `BannerAdConfig.kt:8–19`; `AdmobNativeAdAdapter.kt:50–83`.

| Màn | Placement | Có cơ chế nào và app phải nối gì |
| --- | --- | --- |
| Splash | `native_splash (+_2f)` | N2. Gắn slot Native Splash; điều phối cùng Inter. App hiện đang tải banner và preload Native Full, chưa có Native inline Splash. `SplashActivity.kt:76–94`. |
| Splash | `inter_splash (+_2f)` | IS2. Truyền timeOut=25.000 ms, giữ câu cảnh báo ở giao diện Splash; không lấy 30.000 ms của ví dụ DOCX. `ads/Setup Ads.docx:¶16–17`; `InterstitialAdSplashHelper.kt:129–159`; app `activity_splash.xml:67–73`. |
| Splash | `native_full_splash (+_2f)` | NF2. Tải trước rồi chuyển sang host toàn màn khi đủ điều kiện. App có host hiện tại nhưng cần hai tầng và timer riêng theo kịch bản. `SplashActivity.kt:80,129–136`; `NativeFullActivity.kt:43–89`. |
| All | `app_open_resume` | AR. Cấu hình key, danh sách màn loại trừ, cho hoạt động sau Splash; chỉ giữ một bộ theo dõi vòng đời. `AppResumeAdHelper.kt:79–88,151–174`. |
| All | `inter_back` | I. Gọi từ thao tác Back về Home, điều hướng khi close/skip/fail đúng một lần; lib không nhận biết đích Home. `InterstitialAdsHelper.kt:272–339,352–391`. |
| All | `native_full_after_inter` | NF2 nếu có hai ID, hoặc một tầng. App tự nối từ callback đóng Inter, host riêng và X 5s; không tìm thấy chuỗi tự động trong thư viện. App `AdsManager.kt:247–255`; `InterstitialAdsHelper.kt:352–391`. |
| Language | `native_language (+_2f)` | N2. Tải vào ô Language khi mở; thay vì lấy key ví dụ 1a/2a trong DOCX, truyền key kịch bản. `NativeAdHelper.kt:181–249`; `ads/Setup Ads.docx:¶23–28`. |
| Language | `native_language_select (+_2f)` | N2. App tự bắt sự kiện chọn, giữ slot ổn định và xử lý callback cũ. Luồng A12 hiện có thể làm mẫu cho lớp bọc. `LanguageActivity.kt:116–126`; app `AdsManager.kt:395–456`. |
| OBD | `native_obd1 (+_2f)` | N2, ô trang 1. App đã có vị trí trang 1 ở `OnboardingActivity.kt:140–156`. |
| OBD | `native_obd2 (+_2f)` | N2, app phải tạo và điều phối ô trang 2. `NativeAdConfig.kt:12–20`; app `OnboardingActivity.kt:140–156`. |
| OBD | `native_obd3 (+_2f)` | N2, ô trang 3. `NativeAdHelper.kt:181–249`; app `OnboardingActivity.kt:140–156`. |
| OBD | `native_obd4 (+_2f)` | N2, app phải tạo và điều phối ô trang 4. `NativeAdConfig.kt:12–20`; app `OnboardingActivity.kt:140–156`. |
| OBD | `native_obd12_full (+_2f)` | NF2, giữa 1→2. Host ViewPager tự hiện X sau 3s và auto-skip 7s. `OnboardingActivity.kt:70–79`; `NativeFullPageFragment.kt:60–101` (có X, chưa có auto-skip). |
| OBD | `native_obd23_full (+_2f)` | NF2, giữa 2→3. Thư viện chỉ có layout/helper; app chưa có page này trong buildPages. `layout_native_fullscreen_view.xml:2–96`; `OnboardingActivity.kt:70–79`. |
| OBD | `native_obd34_full (+_2f)` | NF2, giữa 3→4; app gắn X 3s và auto-skip 7s. `OnboardingActivity.kt:70–79`; `NativeFullPageFragment.kt:60–101`. |
| OBD | `inter_start (+_2f)` | I2. Preload trước, gắn vào nút Get Started; dùng callback điều hướng. App hiện gọi goNext/completeOnboarding. `InterstitialAdsHelper.kt:146–209,272–339`; `OnboardingActivity.kt:166–185`. |
| Permission | `native_permission` | N. Gắn slot khi mở, giữ ngoài khu xin quyền. `NativeAdHelper.kt:111–159,331–356`; app `PermissionActivity.kt:56`. |
| Permission | `native_permission_select` | N. App phải bắt sự kiện bật quyền, quyết định lấy mẫu quảng cáo mới và tránh reload trùng khi permission callback. `NativeAdConfig.kt:12–20`; `PermissionActivity.kt:93–115`. |
| Home | `inter_home (+_2f)` | I2, dùng khi mở tính năng. Kịch bản vào tính năng nằm ở app. `InterstitialAdsHelper.kt:146–209,272–339`; `HomeActivity.kt:114–149`. |
| Home | `native_custom` | N, bind vào slot Home hiện có. `NativeAdHelper.kt:111–159`; app `activity_home.xml:425–430`. |
| Flash / ScreenLight | `native_feature` | N. Hai màn có thể dùng cùng key, mỗi màn giữ helper/slot riêng theo vòng đời. App hiện tải `NATIVE_CUSTOM`. `NativeAdConfig.kt:12–20`; `FlashActivity.kt:46`; `ScreenLightActivity.kt:57`. |
| Select App | `native_card_select_app` | LIST. Bọc adapter, đặt chỉ số hàng ad là 4 sau bốn item nội dung (0–3), chốt không lặp thêm và test danh sách ngắn. App hiện dùng AppAdapter riêng. `AdmobNativeAdAdapter.kt:50–83`; `NativeAdapterConfig.kt:20–43`; `SelectAppActivity.kt:91,128–130`. |
| Flash Alert / Settings / Choose Language | `native_all` | N. Mỗi màn tạo/bind slot riêng và truyền key; không có cơ chế tự áp placement lên các Activity này. Chốt phân biệt Choose Language với màn Language dùng chung class. `NativeAdHelper.kt:111–159`; `LanguageActivity.kt:38–60`. |
| LED / Edge | `banner_collap_edit` | B. Chọn BOTTOM, cấp container Banner và tách khỏi slot Native Collapse hiện tại nếu kịch bản chỉ giữ một ad. `BannerAdConfig.kt:8–19`; `AdmobBannerFactoryImpl.kt:53–63`; `EdgeLightingActivity.kt:152–158`. |
| Edge | `reward_function (+_2f)` | R2. Xử lý cả onAdClose/onAdFailedToShow; đi tiếp nếu không fill theo kịch bản mới nhưng chỉ ghi thưởng mở khóa trong onUserEarnedReward khi có reward thật, trừ khi lead định nghĩa khác. App hiện ở nhánh A1 vẫn báo Toast khi reward bật nhưng không tải được. `RewardAdHelper.kt:302–354`; `RewardAdShowCallBack.kt:6–13`; `EdgeLightingActivity.kt:229–247,446–460`. |
| Edge | `inter_apply (+_2f)` | I2. App tự điều phối Apply và Reward để không show hai fullscreen cùng lúc. Không tìm thấy thứ tự riêng cho hai placement trong thư viện. `InterstitialAdsHelper.kt:272–339`; `RewardAdHelper.kt:302–354`; `EdgeLightingActivity.kt:229–247`. |
| ScreenLight / LED | `inter_play` | I, preload và nối vào thao tác Play. Không có routing từ helper đến màn play. `InterstitialAdsHelper.kt:146–153,272–339`. |
| Flash Alert | `inter_click` | I, ở sự kiện click mà kịch bản quy định. Cần xác nhận click nào; helper không phân biệt row/feature. `InterstitialAdsHelper.kt:146–153,272–339`; `FlashAlertActivity.kt:45–52`. |
| Settings | `inter_setting` | I, do app chọn sự kiện mở Settings hoặc thao tác cụ thể theo kịch bản. `InterstitialAdsHelper.kt:146–153,272–339`; `HomeActivity.kt:120–128`. |
| Remote Config | `config_ads; interval_between_interstitial; time_close_native_full` | Không có reader trong thư viện. App ánh xạ interval Long 20.000/15.000 ms vào builder; ánh xạ cờ vào config từng placement; app sở hữu X 3.000/5.000 ms và chuyển đơn vị rõ ràng. `AfAdConfig.kt:12,39`; `AdsHelper.kt:113–119`; app `AdConfig.kt:9–45`. |
| Paid / Full ads | `Native trùng nền, không viền, CTA ở trên` | Không tìm thấy layout dành riêng cho Paid hoặc luật chọn theo Paid. Layout mang tên fullscreen có nền `gnt_outline_shape` và CTA neo đáy; full ở đây là kích thước màn. App tự cung cấp layout Paid và truyền layoutId; không tìm thấy switch tự động. `layout_native_fullscreen_view.xml:2–8,39–53`; `NativeAdConfig.kt:12–20,57–71`. |

## 6. Nếu để hai bộ ads chạy song song

| Điểm chồng chéo | Điều xảy ra nếu nối thêm thư viện mà vẫn giữ đường gọi cũ | Đề xuất |
| --- | --- | --- |
| MobileAds.initialize | App gọi `AdsManager.initOnce()`; thư viện tự gọi MobileAds.initialize trong `initAdmob()`. Chốt ở app không bảo vệ init của thư viện. Native/Inter cũng có thể gửi request hai lần nếu cùng slot được nối vào cả hai. app `AdsManager.kt:90–107`; `SplashActivity.kt:68–94`; lib `AdmobFactoryImpl.kt:57–105`. | Một điểm khởi động, gọi thư viện sau consent và xác định rõ readiness trước khi tải. Chuyển từng slot theo một route duy nhất; bỏ init SDK cũ sau khi migration xong. |
| UMP | Nếu giữ `gather` rồi thêm `initReleaseConsent`, có hai đường cập nhật form; bản debug thư viện còn reset. Hai bộ có điều kiện cho phép request khác nhau. app `ConsentManager.kt:19,28–47`; lib `ConsentManager.kt:23–41,52–103`; `AdsHelper.kt:67–78`. | Chọn một controller UMP; giữ UI Privacy options và một nguồn `canRequestAds` chuẩn. Kiểm soát các API helper dùng Purpose 1 trước khi thay. |
| App Open và khóa fullscreen | `App.onCreate` đăng ký bộ cũ, helper resume đăng ký thêm lifecycle/Activity callbacks. Khóa app `isFullscreenShowing` và khóa lib `isShowAdsFullScreen` độc lập; có thể tranh hiển thị, cờ skip không đồng bộ. Native Full của app cũng cần báo cho bộ resume mới lúc trang OBD đang hiện. app `App.kt:9–13`, `AppOpenManager.kt:81–85,119–155`, `AdsManager.kt:48–66`; lib `AppResumeAdHelper.kt:83–88,151–174`, `AdmobManager.kt:3–21`; app `OnboardingActivity.kt:99–106`. | Chỉ đăng ký một App Open controller. Nếu migrate từng phần, dùng cổng phối hợp chung trước mọi show và nối lại `startOutsideApp`, skip, loại trừ Native Full; sau cùng bỏ manager cũ. |
| Remote Config | Thêm dependency **không** tạo fetch thứ hai. Chỉ bị lặp nếu app chép thêm `FirebaseConfigManager.fetch()` trong ví dụ DOCX bên cạnh loader đang chạy. Có thể lệch snapshot nếu hai nơi cùng tra cờ. app `App.kt:13`, `RemoteConfigLoader.kt:15,24–51`; lib `ads/build.gradle:65–67`; DOCX ¶8. | Giữ reader app, mở rộng schema sau khi chốt, rồi truyền snapshot/cờ/ID vào helper qua lớp bọc. |
| Doanh thu | SDK có listener trên đối tượng ad. Nếu gắn lại listener app lên ad của lib thì có thể thay callback lib; nếu tự gọi thêm tracker cho cùng lượt, có thể ghi trùng sự kiện. Khi hai pipeline cùng request/show, mỗi pipeline sẽ track lượt riêng. app `AdRevenueTracker.kt:9–17`; lib `AdmobFactoryImpl.kt:224–245,401–423,673–695`; `FirebaseTrackingManager.kt:44–59`. | Chọn một đường phát sự kiện và một quy ước placement; chỉ giữ log cũ cho slot chưa migrate hoặc chuyển nó thành log bổ sung trong chính listener duy nhất. |

**Phần nên giữ ở app.** Giữ `AdIds/AdConfig/RemoteConfigLoader` làm chính sách và bảng placement, giữ điều hướng, X/auto-skip Native Full, onboarding, quyền lưu trong `AdUnlockRepository`, và điều kiện đi tiếp khi không có quảng cáo. Bọc library trong lớp tích hợp theo từng định dạng, truyền đúng layout/cờ/callback. Sau khi từng luồng dùng library, bỏ phần request SDK và cache tương ứng của `AdsManager`, binder trùng và overlay trùng nếu helper mới đã đáp ứng hành vi UX. Giữ các lớp giao diện còn cần, ví dụ host Native Full và bố cục cảnh báo Splash. app `AdsManager.kt:211–294,382–512,606–690`; `AdConfig.kt:9–45`; `AdUnlockRepository.kt:19–29`; `NativeFullActivity.kt:43–89`; `SplashActivity.kt:68–94`; lib `AdmobFactory.kt:21–78`, `AdmobNativeFactoryImpl.kt:67–161`.

## 7. App phải tự cung cấp

- **Application/context/lifecycle.** Dùng `App : Application` hiện có ở manifest, truyền Application vào factory, Activity còn sống và đúng LifecycleOwner cho helper. Đăng ký/dọn listener và resume controller đúng một lần. app `AndroidManifest.xml:41`, `App.kt:9–13`; lib `AdmobFactory.kt:22`, `NativeAdHelper.kt:35–39,359–377,430–461`, `AppResumeAdHelper.kt:65–88,151–152`.
- **AdMob App ID và ad unit ID test** theo từng định dạng; app hiện có App ID mẫu trong manifest và ID test trong `AdIds`. Tài liệu minh họa cấp qua BuildConfig, source factory nhận chuỗi nên app tự chọn nơi lưu và map hai ID. Với Ad Unit thử nghiệm công khai, hai tầng có thể dùng cùng test ID để thử đường code, nhưng cần cách mô phỏng tầng đầu fail để xác nhận thật sự rơi xuống tầng sau. app `AndroidManifest.xml:167–170`, `AdIds.kt:3–9,39`; lib `AdmobFactory.kt:25–64`; DOCX ¶7,16–17.
- **Adjust token thật của môi trường test do công ty cấp**; đặt `AfAdjustConfig.Build(...).environmentProduct(false)` để dùng SANDBOX, vì builder mặc định true. Xác nhận token sự kiện doanh thu nếu cần. Thư viện không kèm token mặc định dùng được cho project. `AfAdjustConfig.kt:3–19`; `AdmobFactoryImpl.kt:111–124,166–167`.
- **Meta Facebook App ID và client token** cho App Events, cấp trong cấu hình app theo tài khoản công ty. Không tìm thấy giá trị tương ứng trong hai manifest nguồn đã đọc; factory cố init Meta và nuốt exception. Facebook App Events là cấu hình khác với Meta mediation. `ads/src/main/AndroidManifest.xml:10–31`; `app/src/main/AndroidManifest.xml:39–51,167–171`; `AdmobFactoryImpl.kt:75–83`; `FacebookTrackingManager.kt:35–39`; `ads/build.gradle:74,90`.
- **Firebase và cấu hình server.** App quản lý Google Services, file cấu hình Firebase ứng với applicationId, schema RC, flags và ID; khi dùng SDK thực cần chuẩn bị message UMP cho App ID phù hợp. Docx gọi `FirebaseConfigManager` và `SpManager` như thành phần của app mẫu; không nên giả định library export hai lớp đó. app `build.gradle.kts:1–5,14,80–82`, `RemoteConfigLoader.kt:15,28–51`; `ads/Setup Ads.docx:¶5,8,17,59–68`; lib `ConsentManager.kt:78–111`.
- **Layout, theme và host.** Cấp FrameLayout, shimmer, layout Native tương thích binder, UI riêng cho Paid nếu yêu cầu, X và auto-skip qua host, cùng theme tương thích AppCompat cho dialog. Có thể dùng các resource thư viện làm điểm bắt đầu; thử asset dài, RTL và giao diện tối trước khi chốt. Thư viện không khai báo Activity mẫu trong manifest. `AdmobNativeFactoryImpl.kt:67–102`; `LoadingAdsDialog.kt:9–19`; `ads/src/main/res/values/styles.xml:3–28,233`; `ads/src/main/AndroidManifest.xml:10–31`.
- **Mediation/Billing nếu dùng.** Chốt bộ adapter, cung cấp cấu hình network tương ứng; Billing nhận danh sách sản phẩm qua `IapFactory.initialize` và helper đọc quyền mua. Không dùng `isProductPurchased()` để phân loại paid acquisition. `ads/build.gradle:74–80`; `AdmobFactoryImpl.kt:795–811`; `IapFactory.kt:31–45`; `AdsHelper.kt:57–78`.

## Phụ lục — Cây package của thư viện

Gốc `ads/src/main/java/com/ads/admob/`. Có 90 file Kotlin/Java và một JSON mẫu. Số dòng trỏ tới khai báo chính hoặc đầu file tiện ích. Các kiểu con/tên phụ liệt kê tiếp bên dưới; bỏ qua companion object và callback ẩn danh.

- `AdmobExtension.kt:71` — Tạo AdRequest, size adaptive, extras collapsible, nhận diện ID và quy đổi lỗi MAX.
- `AdmobManager.kt:3` — Cờ SDK đang fullscreen và đã click quảng cáo.
- `SampleActivity.kt:8` — Ví dụ gọi khởi tạo Billing; không có entry trong manifest module.
- **admob/**
  - `AdmobFactory.kt:21` — Giao diện công khai khởi tạo, request, bind và show các định dạng.
  - `AdmobFactoryImpl.kt:50` — Triển khai SDK, mediation, tracking, doanh thu và mốc đóng Inter.
- **billing/**
  - **factory/**
    - `IapFactory.kt:11` — Giao diện và điểm khởi tạo API mua hàng.
    - `IapFactoryImpl.kt:36` — Quản lý kết nối Billing, giá, mua, xác minh, acknowledge và quyền mua.
  - `test.json:1` — JSON mẫu Billing, không phải bảng ID quảng cáo.
- **cmp/**
  - `ConsentManager.kt:17` — Chạy UMP debug/release, đọc cờ consent, mở form quyền riêng tư.
  - **interfaces/**
    - `OnConsentResponse.kt:3` — Callback kết quả consent và trạng thái cần nút quyền riêng tư.
- **config/**
  - `AfAdConfig.kt:5` — Cấu hình khởi tạo quảng cáo, test devices, provider và interval; EventConfig quy đổi tiền.
  - `AfAdjustConfig.kt:3` — Token Adjust, môi trường và token doanh thu.
  - `NetworkProvider.kt:6` — IntDef phân biệt provider AdMob/MAX.
- **data/**
  - `ContentAd.kt:17` — Các kiểu bọc đối tượng quảng cáo Google bàn giao cho helper/callback.
  - `IapItem.kt:3` — Dữ liệu sản phẩm mua trong app.
  - `ReponseInfo.kt:5` — Model giải mã thông tin adapter, nguồn quảng cáo và phản hồi mediation.
- **dialog/**
  - `IapDialog.kt:19` — Dialog lựa chọn/mua gói Billing.
  - `LoadingAdsDialog.kt:9` — Dialog toàn màn dùng lúc chuẩn bị quảng cáo.
- **event/**
  - `AdjustTrackingManager.kt:11` — Gửi sự kiện và doanh thu qua Adjust.
  - `FacebookTrackingManager.kt:15` — Khởi tạo Meta SDK và ghi purchase/impression.
  - `FirebaseTrackingManager.kt:9` — Ghi screen, event và admob_revenue vào Analytics.
  - `MyFirebaseMessagingService.kt:6` — FirebaseMessagingService nhận callback FCM.
- **helper/**
  - `AdsHelper.kt:21` — Lớp cơ sở quản lý lifecycle, cổng request/show và cấu hình reload.
  - **adnative/**
    - `AdmobNativeAdAdapter.kt:21` — Bọc adapter để chèn hàng Native theo vị trí và khoảng cách.
    - `NativeAdAdapterHelper.kt:3` — Lớp rỗng; không có logic chèn quảng cáo.
    - `NativeAdConfig.kt:12` — ID chính/ưu tiên, placement, layout, mediation và thời gian refresh.
    - `NativeAdHelper.kt:35` — Tải và bind Native, shimmer, refresh, state và giải phóng đối tượng.
    - `NativeAdapterConfig.kt:7` — Builder cấu hình Native trong RecyclerView và layout/slot.
    - **factory/**
      - **admob/**
        - `AdmobNativeFactory.kt:11` — Giao diện request và populate Native AdMob.
        - `AdmobNativeFactoryImpl.kt:31` — AdLoader và binder asset NativeAdView.
    - **params/**
      - `AdNativeMediation.kt:16` — Enum nhận diện adapter/source mediation Native.
      - `AdNativeState.kt:7` — Trạng thái None, Loading, Loaded, Fail, Cancel.
      - `NativeAdAdapterParam.kt:9` — Tham số dùng cho adapter Native.
      - `NativeAdParam.kt:8` — Lệnh tải Native hoặc nhận quảng cáo đã có.
      - `NativeLayoutMediation.kt:10` — Ghép một loại mediation với layout resource.
  - **appoppen/**
    - `AppOpenAdConfig.kt:6` — ID chính/ưu tiên và cờ cho App Open gọi chủ động.
    - `AppOpenAdManager.kt:21` — Load, cache 4 giờ, show và callback App Open resume.
    - `AppOpenAdsHelper.kt:23` — Request/show App Open chủ động theo placement.
    - `AppResumeAdConfig.kt:7` — ID resume, màn loại trừ, cờ show/reload và chế độ load lúc resume.
    - `AppResumeAdHelper.kt:23` — Đăng ký callback Activity và điều phối App Open khi Activity bắt đầu.
    - **factory/**
      - `AdmobAppOpenAdFactory.kt:7` — Giao diện thấp cấp load/show App Open.
      - `AdmobAppOpenAdFactoryImpl.kt:18` — Triển khai AppOpenAd.load/show và callback SDK.
    - **params/**
      - `AdAppOpenState.kt:4` — Các trạng thái request/show App Open.
      - `AppOpenAdParam.kt:6` — Lệnh request/show/click cho App Open.
  - **banner/**
    - `BannerAdConfig.kt:8` — ID, placement, adaptive và cạnh thu gọn.
    - `BannerAdHelper.kt:36` — Quản lý load hai tầng, shimmer, view và trạng thái Banner.
    - **factory/**
      - **admob/**
        - `AdmobBannerFactory.kt:9` — Giao diện tạo và tải AdView.
        - `AdmobBannerFactoryImpl.kt:17` — Tạo AdView, cấu hình size/extras và nhận callback.
    - **params/**
      - `AdBannerState.kt:6` — Các trạng thái trước và sau khi tải Banner.
      - `BannerAdParam.kt:7` — Lệnh request, ready và click cho Banner.
  - **interstitial/**
    - `InterstitialAdConfig.kt:5` — ID, cờ và điều kiện hiển thị Inter theo placement.
    - `InterstitialAdSplashConfig.kt:5` — ID, timeout, delay và chế độ show Inter Splash.
    - `InterstitialAdSplashHelper.kt:27` — Tải hai tầng Splash, điều phối timeout/delay và callback chuyển bước.
    - `InterstitialAdsHelper.kt:22` — Helper Inter thường theo placement, preload/force show/dialog/interval.
    - **factory/**
      - **admob/**
        - `AdmobInterstitialAdFactory.kt:7` — Giao diện Inter dùng SDK thấp cấp.
        - `AdmobInterstitialAdFactoryImpl.kt:16` — Gọi InterstitialAd.load/show, chuyển tiếp callback fullscreen.
    - **params/**
      - `AdInterstitialState.kt:6` — Trạng thái tải/show Inter.
      - `InterstitialAdParam.kt:8` — Lệnh request/show/click dùng với helper Inter.
  - **params/**
    - `IAdsParam.kt:3` — Interface chung của tham số điều khiển helper.
  - **reward/**
    - `RewardAdConfig.kt:5` — Cấu hình ID ưu tiên, cờ và điều kiện hiển thị Reward.
    - `RewardAdHelper.kt:25` — Tải/hiện Reward hai tầng, dialog và callback thưởng.
    - **factory/**
      - **admob/**
        - `AdmobRewardAdFactory.kt:9` — Giao diện Rewarded và chữ ký Rewarded Interstitial.
        - `AdmobRewardAdFactoryImpl.kt:16` — Triển khai Rewarded thông thường và chuyển callback SDK.
    - **params/**
      - `AdRewardState.kt:6` — Trạng thái tải/show Reward.
      - `RewardAdParam.kt:8` — Tham số request, show và click của Reward.
- **listener/**
  - `AdCallback.kt:7` — Callback tải thành công, lỗi, click và impression dùng chung.
  - `AdmobCallBack.kt:3` — Báo luồng init của factory đã gọi xong.
  - `AppOpenAdCallBack.kt:6` — Callback tổng hợp cho load/show/close App Open.
  - `AppOpenAdRequestCallBack.kt:6` — Callback riêng giai đoạn request App Open.
  - `AppOpenAdShowCallBack.kt:5` — Callback điều phối khâu show và tiếp tục App Open.
  - `BannerAdCallBack.kt:6` — Callback Banner dựa trên AdCallback chung.
  - `BillingClientConnectionListener.kt:3` — Báo trạng thái kết nối Billing.
  - `BillingListener.java:3` — Interface callback Billing Java.
  - `BillingServiceListener.kt:5` — Callback tầng Billing service.
  - `InterstitialAdCallback.kt:6` — Callback tổng hợp Inter và tín hiệu next action.
  - `InterstitialAdRequestCallBack.kt:6` — Thông báo kết quả request Inter.
  - `InterstitialAdShowCallBack.kt:7` — Thông báo show, lỗi và thao tác tiếp theo của Inter.
  - `NativeAdCallback.kt:6` — Callback load Native và populate view.
  - `PurchaseListener.kt:5` — Kết quả thành công, lỗi hoặc hủy mua.
  - `PurchaseServiceListener.kt:5` — Callback mua hàng ở tầng service.
  - `RewardAdCallBack.kt:6` — Callback tải/show Reward và quyền nhận thưởng.
  - `RewardAdRequestCallBack.kt:6` — Callback chuyên cho kết quả tải Reward.
  - `RewardAdShowCallBack.kt:6` — Callback đóng, lỗi, show và đã nhận thưởng.
  - `RewardInterAdCallBack.kt:5` — Kiểu callback bọc Rewarded Interstitial.
  - `UpdatePurchaseListener.java:3` — Interface Java thông báo cập nhật mua hàng.
- **widget/**
  - `AppUtil.java:5` — Hằng số/tiện ích sự kiện doanh thu và log.
  - `DataWrappers.kt:5` — Model dữ liệu sản phẩm và kết quả mua hàng.
  - `NativeTemplateStyle.kt:20` — Builder cấu hình màu và kiểu chữ của mẫu Native.
  - `RecyclerViewAdapterWrapper.kt:9` — Chuyển tiếp adapter và thông báo cập nhật RecyclerView.
  - `Security.kt:20` — Tiện ích kiểm tra chữ ký giao dịch Billing.
  - `TemplateView.kt:39` — View template Native, gắn asset và tùy chỉnh style.

### Các kiểu con và kiểu bổ sung trong cùng file

- `AdmobExtension.kt:71` **BannerInlineStyle** — Khai báo kiểu kích thước inline của Banner.
- `AdmobExtension.kt:79` **BannerCollapsibleGravity** — Khai báo cạnh Banner thu gọn.
- `AdmobExtension.kt:87` **RewardType** — Hằng chọn loại Reward.
- `AdmobFactoryImpl.kt:170` **AdjustLifecycleCallbacks** — Đăng ký sự kiện resume/pause cho Adjust.
- `AdmobFactoryImpl.kt:820` **BannerInlineStyle** — Khai báo kiểu kích thước inline của Banner.
- `IapFactory.kt:50` **IapType** — Hằng phân loại sản phẩm IAP.
- `AfAdConfig.kt:16` **Builder** — Dựng cấu hình cho lớp chứa.
- `AfAdConfig.kt:64` **EventConfig** — Thông số quy đổi doanh thu.
- `AfAdjustConfig.kt:9` **Build** — Dựng cấu hình Adjust.
- `ContentAd.kt:18` **AdmobAd** — Kiểu cơ sở cho các wrapper AdMob.
- `ContentAd.kt:19` **ApNativeAd** — Bọc NativeAd.
- `ContentAd.kt:20` **ApRewardAd** — Bọc RewardedAd.
- `ContentAd.kt:21` **ApRewardInterAd** — Bọc RewardedInterstitialAd.
- `ContentAd.kt:22` **ApInterstitialAd** — Bọc InterstitialAd.
- `ContentAd.kt:23` **ApAppOpenAd** — Bọc AppOpenAd.
- `ContentAd.kt:24` **ApAppResumeAd** — Wrapper AppOpenAd cho resume.
- `ContentAd.kt:25` **ApBannerAd** — Bọc AdView.
- `ReponseInfo.kt:18` **AdapterResponse** — Model một phản hồi adapter.
- `ReponseInfo.kt:37` **LoadedAdapterResponse** — Model adapter đã cung cấp ad.
- `ReponseInfo.kt:56` **ResponseExtras** — Model thông tin bổ sung của response.
- `ReponseInfo.kt:61` **Credentials** — Kiểu thông tin credentials trong response.
- `AdsHelper.kt:113` **IAdsConfig** — Hợp đồng chung của cấu hình placement.
- `AdsHelper.kt:124` **AdOptionVisibility** — Các lựa chọn ẩn/hiện vùng ad.
- `AdmobNativeAdAdapter.kt:184` **AdViewHolder** — ViewHolder riêng cho hàng Native.
- `NativeAdapterConfig.kt:20` **Builder** — Dựng cấu hình cho lớp chứa.
- `AdNativeState.kt:8` **None** — Trạng thái hoặc tham số rỗng.
- `AdNativeState.kt:9` **Fail** — Tải không thành công.
- `AdNativeState.kt:10` **Loading** — Đang tải.
- `AdNativeState.kt:11` **Cancel** — Đã hủy.
- `AdNativeState.kt:12` **Loaded** — Quảng cáo đã tải.
- `NativeAdParam.kt:9` **Ready** — Nhận đối tượng quảng cáo đã tải.
- `NativeAdParam.kt:10` **Request** — Bắt đầu yêu cầu tải.
- `AdAppOpenState.kt:5` **None** — Trạng thái hoặc tham số rỗng.
- `AdAppOpenState.kt:6` **Fail** — Tải không thành công.
- `AdAppOpenState.kt:7` **Loading** — Đang tải.
- `AdAppOpenState.kt:8` **Loaded** — Quảng cáo đã tải.
- `AdAppOpenState.kt:9` **ShowFail** — Hiển thị lỗi.
- `AdAppOpenState.kt:10` **Showed** — Đã hiển thị.
- `AdAppOpenState.kt:11` **Cancel** — Đã hủy.
- `AppOpenAdParam.kt:7` **Show** — Lệnh hoặc trạng thái hiển thị theo file chứa.
- `AppOpenAdParam.kt:8` **Request** — Bắt đầu yêu cầu tải.
- `AppOpenAdParam.kt:15` **Clickable** — Tham số gắn xử lý khi bấm.
- `AdBannerState.kt:7` **None** — Trạng thái hoặc tham số rỗng.
- `AdBannerState.kt:8` **Fail** — Tải không thành công.
- `AdBannerState.kt:9` **Loading** — Đang tải.
- `AdBannerState.kt:10` **Cancel** — Đã hủy.
- `AdBannerState.kt:11` **Loaded** — Quảng cáo đã tải.
- `BannerAdParam.kt:8` **Ready** — Nhận đối tượng quảng cáo đã tải.
- `BannerAdParam.kt:9` **Request** — Bắt đầu yêu cầu tải.
- `BannerAdParam.kt:16` **Clickable** — Tham số gắn xử lý khi bấm.
- `AdInterstitialState.kt:7` **None** — Trạng thái hoặc tham số rỗng.
- `AdInterstitialState.kt:8` **Fail** — Tải không thành công.
- `AdInterstitialState.kt:9` **Loading** — Đang tải.
- `AdInterstitialState.kt:10` **Loaded** — Quảng cáo đã tải.
- `AdInterstitialState.kt:11` **ShowFail** — Hiển thị lỗi.
- `AdInterstitialState.kt:12` **Showed** — Đã hiển thị.
- `AdInterstitialState.kt:13` **Cancel** — Đã hủy.
- `AdInterstitialState.kt:14` **Show** — Lệnh hoặc trạng thái hiển thị theo file chứa.
- `InterstitialAdParam.kt:9` **Show** — Lệnh hoặc trạng thái hiển thị theo file chứa.
- `InterstitialAdParam.kt:10` **ShowAd** — Lệnh hiện quảng cáo hiện có.
- `InterstitialAdParam.kt:11` **Request** — Bắt đầu yêu cầu tải.
- `InterstitialAdParam.kt:18` **Clickable** — Tham số gắn xử lý khi bấm.
- `IAdsParam.kt:4` **None** — Trạng thái hoặc tham số rỗng.
- `AdRewardState.kt:7` **None** — Trạng thái hoặc tham số rỗng.
- `AdRewardState.kt:8` **Fail** — Tải không thành công.
- `AdRewardState.kt:9` **Loading** — Đang tải.
- `AdRewardState.kt:10` **Loaded** — Quảng cáo đã tải.
- `AdRewardState.kt:11` **ShowFail** — Hiển thị lỗi.
- `AdRewardState.kt:12` **Showed** — Đã hiển thị.
- `AdRewardState.kt:13` **Cancel** — Đã hủy.
- `AdRewardState.kt:14` **Show** — Lệnh hoặc trạng thái hiển thị theo file chứa.
- `RewardAdParam.kt:9` **Show** — Lệnh hoặc trạng thái hiển thị theo file chứa.
- `RewardAdParam.kt:10` **ShowAd** — Lệnh hiện quảng cáo hiện có.
- `RewardAdParam.kt:11` **Request** — Bắt đầu yêu cầu tải.
- `RewardAdParam.kt:18` **Clickable** — Tham số gắn xử lý khi bấm.
- `DataWrappers.kt:7` **ProductDetails** — Dữ liệu chi tiết sản phẩm Billing.
- `DataWrappers.kt:18` **PurchaseInfo** — Dữ liệu giao dịch mua.
- `NativeTemplateStyle.kt:96` **Builder** — Dựng cấu hình cho lớp chứa.

## Chưa rõ / cần hỏi lead

1. **Paid là gì và có chờ trong Splash không?** Cần quy tắc chính thức về trường Adjust nào, giá trị organic/unknown, chính sách reinstall/re-attribution, cache và TTL, thời gian đợi, fallback khi hết thời gian hoặc mất mạng. Source hiện chỉ ghi callback. `AdmobFactoryImpl.kt:111–124`.
2. **Schema Normal/Full.** Tên key và kiểu chính xác cho bảng ID/cờ theo mode, `config_ads` bật tổng hay chọn mode, và `time_close_native_full` là một giá trị ms hay các giá trị theo màn. App hiện đọc chuỗi `ads_config` với close delay bằng giây. app `RemoteConfigLoader.kt:15,47–52`, `AdConfig.kt:9–45`.
3. **IDL/placement và các điểm chuyển màn.** Xin sheet ID hai tầng, thứ tự Banner/Native/Inter ở Splash, click nào ở Flash Alert/Settings, và ý nghĩa Choose Language. Xác nhận chỉ định Render X 3s/auto-skip 7s với Back/đổi trang, giữ skip App Open lúc click/quyền và thời điểm tính timer. `ads/Setup Ads.docx:¶15–17,55–56`; app `SplashActivity.kt:76–94`, `NativeFullPageFragment.kt:66–93`.
4. **Edge và Paid layout.** Xác nhận không fill Reward cho Apply đi tiếp hay mở khóa mục vĩnh viễn; ưu tiên giữa `reward_function` và `inter_apply`; thiết kế Paid CTA trên và nhận diện quảng cáo, có thay banner collapsible cho Native Collapse không. `RewardAdHelper.kt:302–354`; app `EdgeLightingActivity.kt:146–158,229–247,446–460`; `layout_native_fullscreen_view.xml:39–53`.
5. **Baseline build và môi trường test.** Ai sở hữu plugin/AGP cho module; chốt Google Mobile Ads Legacy 25.5.0 và phiên bản adapter đã được kiểm, BOM Firebase, nguồn artifact Pangle, consumer rules, thông tin Adjust SANDBOX/Meta/UMP test. Cần xem log sync và dependencyInsight trước khi chọn phiên bản cuối. `ads/build.gradle:1–39,65–100`; `settings.gradle.kts:17–22`; `app/build.gradle.kts:71–82`.
