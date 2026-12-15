# Audit đặt quảng cáo Flashlight — Normal và Paid

Đối chiếu tĩnh trên `af-ads` theo [Luật đặt quảng cáo v2](Luật%20đặt%20quảng%20cáo%20AdMob%20–%20App%20Flashlight.md). Normal theo checklist công ty. Paid đối chiếu các biến thể bố cục và luồng trong kịch bản, gồm nền, border, CTA và luồng Edge qua hai màn. Trạng thái ĐẠT trong báo cáo chỉ xác nhận bằng chứng từ code. Các mục phụ thuộc creative, backend và thiết bị được ghi CẦN TEST TAY.

## Tổng hợp các kiểm tra

| Chế độ | ĐẠT | KHÔNG ĐẠT | THIẾU | CẦN TEST TAY |
|---|---:|---:|---:|---:|
| Normal | 19 | 2 | 1 | 7 |
| Paid | 16 | 2 | 2 | 9 |

Ma trận 29 placement ở cuối kiểm tra riêng tuyến gọi và key, không cộng vào số luật phía trên.

## Phát hiện theo mức độ

**Cao**

- Cần kiểm tra khi Activity ra nền trong khoảng chờ của helper Inter/App Open và lúc hai fullscreen nối tiếp. Kiểm tra lifecycle lại ở thời điểm SDK show nếu tái hiện được. [InterstitialAdsHelper](../ads/src/main/java/com/ads/admob/helper/interstitial/InterstitialAdsHelper.kt#L296) · [AppResumeAdHelper](../ads/src/main/java/com/ads/admob/helper/appoppen/AppResumeAdHelper.kt#L201)

**Trung bình**

- Hai luồng xin quyền Camera chưa đặt guard skip App Open rõ ràng. Cần kiểm tra khi hệ thống chuyển focus rồi quay lại app. [CameraActivity](../app/src/main/java/com/example/flashlight/ui/camera/CameraActivity.kt#L68) · [PermissionActivity](../app/src/main/java/com/example/flashlight/ui/permission/PermissionActivity.kt#L126)
- Chưa có bằng chứng Firebase Remote Config cho cohort Full trả interval 15 giây. Fallback của app là 20 giây. [AdConfig](../app/src/main/java/com/example/flashlight/core/ads/AdConfig.kt#L20)
- SMALL Paid có view AdChoices tùy chỉnh nhưng app chỉ bind custom AdChoices cho FULL. Vị trí thực tế phải kiểm tra cùng creative phù hợp. [NativeAdsUtils](../app/src/main/java/com/example/flashlight/core/ads/utils/NativeAdsUtils.kt#L57) · [layout/native_small_paid](../app/src/main/res/layout/native_small_paid.xml#L45)
- Native slot có giữ View trong singleton đến cleanup. Checklist yêu cầu quyền sở hữu theo lifecycle màn hoặc view. [NativeAdsUtils](../app/src/main/java/com/example/flashlight/core/ads/utils/NativeAdsUtils.kt#L75)

**Thấp**

- Headline Normal cắt theo độ rộng màn bằng ellipsis. Chưa thấy giới hạn đúng 25 ký tự trong layout đã kiểm tra. [layout/native_medium_180_normal](../app/src/main/res/layout/native_medium_180_normal.xml#L58)

## Chi tiết theo nhóm luật

| Nhóm | Kiểm tra | Normal | Paid | Bằng chứng hoặc cách test |
|---|---|---|---|---|
| Nguyên tắc chung | Placement qua mode, flag riêng và consent | ĐẠT | ĐẠT | [AdConfig](../app/src/main/java/com/example/flashlight/core/ads/AdConfig.kt#L35) |
| Nguyên tắc chung | Test ID ở bản appDebug | ĐẠT | ĐẠT | Khai báo flavor trong [app/build.gradle.kts](../app/build.gradle.kts). Kiểm tra riêng flavor trước khi chạy test ads. |
| Nguyên tắc chung | Fullscreen dùng chung trạng thái và chặn bấm lặp | ĐẠT | ĐẠT | [FullscreenAds](../app/src/main/java/com/example/flashlight/core/ads/utils/FullscreenAds.kt#L7) · [InterAdsUtils](../app/src/main/java/com/example/flashlight/core/ads/utils/InterAdsUtils.kt#L81) · [EdgeSetWallpaperActivity](../app/src/main/java/com/example/flashlight/ui/edge/EdgeSetWallpaperActivity.kt#L114). Kiểm tra đua callback ở dòng dưới. |
| Nguyên tắc chung | Resume hoặc đổi lifecycle giữa loading và show | CẦN TEST TAY | CẦN TEST TAY | Ra nền trong thời gian loading rồi mở lại. Quan sát nếu vẫn hiện quảng cáo từ lượt cũ. Helper có khoảng chờ 800 ms. [InterstitialAdsHelper](../ads/src/main/java/com/ads/admob/helper/interstitial/InterstitialAdsHelper.kt#L296) · [AppResumeAdHelper](../ads/src/main/java/com/ads/admob/helper/appoppen/AppResumeAdHelper.kt#L201) |
| Nguyên tắc chung | Singleton giữ view của native | KHÔNG ĐẠT | KHÔNG ĐẠT | `slots` dùng khóa là FrameLayout. Có cleanup onDestroy và unbind, nhưng vẫn giữ View và context trong singleton trong thời gian khung còn sống. Chuyển quyền sở hữu slot về màn hoặc view lifecycle. [NativeAdsUtils](../app/src/main/java/com/example/flashlight/core/ads/utils/NativeAdsUtils.kt#L75) · [NativeAdsUtils](../app/src/main/java/com/example/flashlight/core/ads/utils/NativeAdsUtils.kt#L164) |
| Kiến trúc | Init và UMP | ĐẠT | ĐẠT | [SplashActivity](../app/src/main/java/com/example/flashlight/ui/splash/SplashActivity.kt#L131) · [AdsInitializer](../app/src/main/java/com/example/flashlight/core/ads/AdsInitializer.kt#L45). Consent và việc hiển thị Privacy options theo khu vực vẫn cần kiểm tra trên máy. |
| Kiến trúc | Fetch, cache và retry Remote Config | ĐẠT | ĐẠT | [RemoteConfigLoader](../app/src/main/java/com/example/flashlight/core/ads/RemoteConfigLoader.kt#L29) |
| Kiến trúc | Một nguồn request SDK và paid listener | ĐẠT | ĐẠT | [AdmobFactoryImpl](../ads/src/main/java/com/ads/admob/admob/AdmobFactoryImpl.kt#L224) · [AdmobFactoryImpl](../ads/src/main/java/com/ads/admob/admob/AdmobFactoryImpl.kt#L673). Rà mã sau khi dọn legacy, tách với kiểm thử sự kiện bên dưới. |
| Kiến trúc | Một sự kiện doanh thu cho mỗi paid callback | CẦN TEST TAY | CẦN TEST TAY | Dùng DebugView, đối chiếu `ad_placement`, `ad_format`, giá trị và thời điểm. Xác nhận Adjust SANDBOX qua log/Testing Console. [FirebaseTrackingManager](../ads/src/main/java/com/ads/admob/event/FirebaseTrackingManager.kt#L48) |
| Banner | Placement LED/Edge và dọn shimmer khi lỗi | ĐẠT | ĐẠT | [LedActivity](../app/src/main/java/com/example/flashlight/ui/led/LedActivity.kt#L84) · [EdgeLightingActivity](../app/src/main/java/com/example/flashlight/ui/edge/EdgeLightingActivity.kt#L128) · [BannerAdsUtils](../app/src/main/java/com/example/flashlight/core/ads/utils/BannerAdsUtils.kt#L50). Normal tắt placement. |
| Banner | Ảnh thực tế vùng bấm, insets và khả năng bung rộng | ĐẠT | CẦN TEST TAY | Normal tắt. Full kiểm thử LED/Edge, thanh điều hướng cử chỉ và ba nút. Creative có thể ở trạng thái thu gọn. |
| Interstitial | Show theo hành động, tiếp tục một lần ở nhánh lỗi/skip | ĐẠT | ĐẠT | [InterAdsUtils](../app/src/main/java/com/example/flashlight/core/ads/utils/InterAdsUtils.kt#L71) |
| Interstitial | Interval 20s Normal và 15s Paid | ĐẠT | THIẾU | App dự phòng 20s và chuyển giá trị remote vào SDK khi init. Cần cấu hình `interval_between_interstitial=15000` cho cohort Paid và kiểm tra log cold start trên máy. [AdConfig](../app/src/main/java/com/example/flashlight/core/ads/AdConfig.kt#L20) · [AdsInitializer](../app/src/main/java/com/example/flashlight/core/ads/AdsInitializer.kt#L40) |
| Interstitial | Splash timeout và thứ tự native, inter, native full | ĐẠT | ĐẠT | [SplashAdsFlow](../app/src/main/java/com/example/flashlight/core/ads/utils/SplashAdsFlow.kt#L57) · [SplashActivity](../app/src/main/java/com/example/flashlight/ui/splash/SplashActivity.kt#L217). Kiểm thử riêng trường hợp timeout/no fill trên thiết bị. |
| Interstitial | Loading, không lộ lại màn cũ và thời gian X của SDK | CẦN TEST TAY | CẦN TEST TAY | Quay video khi chuyển màn, rung/ra nền giữa loading và show. Quan sát X của mẫu quảng cáo và lộ màn cũ. [InterstitialAdsHelper](../ads/src/main/java/com/ads/admob/helper/interstitial/InterstitialAdsHelper.kt#L305) |
| Reward | Hai điểm quảng cáo riêng, popup/Preview/Back và nhãn Ad | ĐẠT | ĐẠT | [EdgeLightingActivity](../app/src/main/java/com/example/flashlight/ui/edge/EdgeLightingActivity.kt#L142) · [EdgeSetWallpaperActivity](../app/src/main/java/com/example/flashlight/ui/edge/EdgeSetWallpaperActivity.kt#L108) · [layout/activity_edge_set_wallpaper](../app/src/main/res/layout/activity_edge_set_wallpaper.xml#L85) |
| Reward | Earned, callback đóng/lỗi, lưu DataStore và chống bấm lặp | ĐẠT | ĐẠT | [RewardAdsUtils](../app/src/main/java/com/example/flashlight/core/ads/utils/RewardAdsUtils.kt#L68) · [AdmobFactoryImpl](../ads/src/main/java/com/ads/admob/admob/AdmobFactoryImpl.kt#L737) · [EdgeSetWallpaperActivity](../app/src/main/java/com/example/flashlight/ui/edge/EdgeSetWallpaperActivity.kt#L133) |
| Reward | Âm thanh, gesture đóng sớm, bấm liên tục và no fill trên máy | CẦN TEST TAY | CẦN TEST TAY | Chạy cùng placement trên test ID, làm từng trường hợp. Xác nhận chỉ một dialog fullscreen và áp dụng đúng một lần. |
| Native | Tầng ưu tiên, đổi đúng một lần, hủy theo lifecycle hoặc recycle | ĐẠT | ĐẠT | [NativeAdsUtils](../app/src/main/java/com/example/flashlight/core/ads/utils/NativeAdsUtils.kt#L145) · [NativeAdsUtils](../app/src/main/java/com/example/flashlight/core/ads/utils/NativeAdsUtils.kt#L250) · [PermissionActivity](../app/src/main/java/com/example/flashlight/ui/permission/PermissionActivity.kt#L131) · [SelectAppActivity](../app/src/main/java/com/example/flashlight/ui/alert/SelectAppActivity.kt#L176) |
| Native | Body/headline dùng ellipsis khi vượt khung | ĐẠT | ĐẠT | [layout/native_medium_180_normal](../app/src/main/res/layout/native_medium_180_normal.xml#L58) |
| Native | Checklist 25 ký tự của headline Normal | KHÔNG ĐẠT | CẦN TEST TAY | Layout Normal giới hạn một dòng và ellipsis theo chiều rộng. Chưa cắt ở đúng ngưỡng 25 ký tự. Kiểm tra yêu cầu độ dài Paid theo thiết kế riêng. [layout/native_medium_180_normal](../app/src/main/res/layout/native_medium_180_normal.xml#L58) |
| Native | Nhãn Ad, RTL, 120×120dp cho mẫu có MediaView | CẦN TEST TAY | CẦN TEST TAY | Xác nhận ảnh thực ở các chiều rộng và font scale, bao gồm RTL. Dòng ROW không có MediaView theo thiết kế. |
| Native | AdChoices theo vị trí thiết kế | CẦN TEST TAY | KHÔNG ĐẠT | SMALL Paid có `ad_choices` riêng nhưng renderer chỉ gán `adChoicesView` cho FULL. Cần gắn đúng asset, sau đó kiểm thử creative có biểu tượng. Normal vẫn cần quan sát vị trí SDK thực tế. [layout/native_small_paid](../app/src/main/res/layout/native_small_paid.xml#L45) · [NativeAdsUtils](../app/src/main/java/com/example/flashlight/core/ads/utils/NativeAdsUtils.kt#L57) |
| App Open | Warm start, bỏ Splash và chặn Native Full | ĐẠT | ĐẠT | [AppOpenResume](../app/src/main/java/com/example/flashlight/core/ads/utils/AppOpenResume.kt#L67) · [NativeFullDialog](../app/src/main/java/com/example/flashlight/ui/ads/NativeFullDialog.kt#L82) · [AppOpenAdManager](../ads/src/main/java/com/ads/admob/helper/appoppen/AppOpenAdManager.kt#L139) |
| App Open | Xin quyền Camera và mở màn ngoài | THIẾU | THIẾU | Link ngoài/chọn ảnh có cơ chế skip. Hai launcher xin quyền Camera chưa gọi skip rõ ràng. Bổ sung guard và kiểm tra OS có báo app trở lại từ nền. [OutsideAppNavigation](../app/src/main/java/com/example/flashlight/core/ads/OutsideAppNavigation.kt#L12) · [CameraActivity](../app/src/main/java/com/example/flashlight/ui/camera/CameraActivity.kt#L68) · [PermissionActivity](../app/src/main/java/com/example/flashlight/ui/permission/PermissionActivity.kt#L126) |
| App Open | Cover và quảng cáo chồng khi trở về từ nền | CẦN TEST TAY | CẦN TEST TAY | Kiểm tra ảnh/video trước khi show, khi inter/reward mở và trong 800 ms loading. Helper tự quản lý dialog. [AppResumeAdHelper](../ads/src/main/java/com/ads/admob/helper/appoppen/AppResumeAdHelper.kt#L173) |
| Native full | X 3s/5s, clamp 15s, OBD tự chuyển 7s | ĐẠT | ĐẠT | [AdConfig](../app/src/main/java/com/example/flashlight/core/ads/AdConfig.kt#L64) · [NativeFullDialog](../app/src/main/java/com/example/flashlight/ui/ads/NativeFullDialog.kt#L157) · [NativeFullPageFragment](../app/src/main/java/com/example/flashlight/ui/onboarding/NativeFullPageFragment.kt#L62). Normal tắt các placement native full. |
| Native full | Insets, X, Back và auto-skip trên máy | ĐẠT | CẦN TEST TAY | Normal tắt. Full kiểm thử riêng Splash, sau inter và ba trang OBD, Back trước và sau khi X xuất hiện. |
| Select App | Một hàng ad sau app thứ 4, click theo package | ĐẠT | ĐẠT | [SelectAppActivity](../app/src/main/java/com/example/flashlight/ui/alert/SelectAppActivity.kt#L120). Kiểm thử dữ liệu 3, 4 và 5+ app trên máy, kể cả khi quay vòng view. |

## Đối chiếu placement

Các key khớp enum trong [AdIds](../app/src/main/java/com/example/flashlight/core/ads/AdIds.kt#L21). Các mục ĐẠT ở bảng này xác nhận đúng tuyến gọi trong code. Điều kiện consent, config và lifecycle vẫn quyết định request và show thực tế.

| Placement | Điểm kích hoạt | Kết quả tĩnh | Bằng chứng |
|---|---|---|---|
| `native_splash` | Splash | ĐẠT | [SplashAdsFlow](../app/src/main/java/com/example/flashlight/core/ads/utils/SplashAdsFlow.kt#L58) |
| `inter_splash` | Splash | ĐẠT | [SplashAdsFlow](../app/src/main/java/com/example/flashlight/core/ads/utils/SplashAdsFlow.kt#L57) |
| `native_full_splash` | Sau inter Splash | ĐẠT | [SplashActivity](../app/src/main/java/com/example/flashlight/ui/splash/SplashActivity.kt#L217) |
| `app_open_resume` | Quay về từ nền | ĐẠT | [AppOpenResume](../app/src/main/java/com/example/flashlight/core/ads/utils/AppOpenResume.kt#L15) |
| `native_language` | Language lần đầu | ĐẠT | [LanguageActivity](../app/src/main/java/com/example/flashlight/ui/language/LanguageActivity.kt#L54) |
| `native_language_select` | Chọn lần đầu trong luồng Language | ĐẠT | [LanguageActivity](../app/src/main/java/com/example/flashlight/ui/language/LanguageActivity.kt#L109) |
| `native_obd1` | OBD1 | ĐẠT | [OnboardingActivity](../app/src/main/java/com/example/flashlight/ui/onboarding/OnboardingActivity.kt#L142) |
| `native_obd2` | OBD2 | ĐẠT | [OnboardingActivity](../app/src/main/java/com/example/flashlight/ui/onboarding/OnboardingActivity.kt#L142) |
| `native_obd3` | OBD3 | ĐẠT | [OnboardingActivity](../app/src/main/java/com/example/flashlight/ui/onboarding/OnboardingActivity.kt#L143) |
| `native_obd4` | OBD4 | ĐẠT | [OnboardingActivity](../app/src/main/java/com/example/flashlight/ui/onboarding/OnboardingActivity.kt#L143) |
| `native_obd12_full` | Giữa OBD1 và OBD2 | ĐẠT | [OnboardingActivity](../app/src/main/java/com/example/flashlight/ui/onboarding/OnboardingActivity.kt#L151) |
| `native_obd23_full` | Giữa OBD2 và OBD3 | ĐẠT | [OnboardingActivity](../app/src/main/java/com/example/flashlight/ui/onboarding/OnboardingActivity.kt#L152) |
| `native_obd34_full` | Giữa OBD3 và OBD4 | ĐẠT | [OnboardingActivity](../app/src/main/java/com/example/flashlight/ui/onboarding/OnboardingActivity.kt#L153) |
| `inter_start` | Get Started OBD4 | ĐẠT | [OnboardingActivity](../app/src/main/java/com/example/flashlight/ui/onboarding/OnboardingActivity.kt#L202) |
| `native_permission` | Permission | ĐẠT | [PermissionActivity](../app/src/main/java/com/example/flashlight/ui/permission/PermissionActivity.kt#L67) |
| `native_permission_select` | Lần đầu quyền chuyển sang đã cấp | ĐẠT | [PermissionActivity](../app/src/main/java/com/example/flashlight/ui/permission/PermissionActivity.kt#L131) |
| `inter_home` | Home sang màn tính năng | ĐẠT | [HomeActivity](../app/src/main/java/com/example/flashlight/ui/home/HomeActivity.kt#L116) |
| `native_custom` | Giữa nhóm Flash/Flash Alert và ScreenLight | ĐẠT | [HomeActivity](../app/src/main/java/com/example/flashlight/ui/home/HomeActivity.kt#L56) |
| `native_feature` | Flash và ScreenLight | ĐẠT | [FlashActivity](../app/src/main/java/com/example/flashlight/ui/flash/FlashActivity.kt#L48) · [ScreenLightActivity](../app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightActivity.kt#L59) |
| `native_card_select_app` | Sau app thứ tư | ĐẠT | [SelectAppActivity](../app/src/main/java/com/example/flashlight/ui/alert/SelectAppActivity.kt#L120) |
| `native_all` | Flash Alert, Settings, Choose Language | ĐẠT | [FlashAlertActivity](../app/src/main/java/com/example/flashlight/ui/alert/FlashAlertActivity.kt#L35) · [SettingsActivity](../app/src/main/java/com/example/flashlight/ui/settings/SettingsActivity.kt#L64) · [LanguageActivity](../app/src/main/java/com/example/flashlight/ui/language/LanguageActivity.kt#L55) |
| `banner_collap_edit` | Đáy LED và Edge | ĐẠT | [LedActivity](../app/src/main/java/com/example/flashlight/ui/led/LedActivity.kt#L84) · [EdgeLightingActivity](../app/src/main/java/com/example/flashlight/ui/edge/EdgeLightingActivity.kt#L128) |
| `inter_back` | Back về Home | ĐẠT | [BackToHomeAds](../app/src/main/java/com/example/flashlight/core/ads/utils/BackToHomeAds.kt#L8) |
| `native_full_after_inter` | Sau inter_home hoặc inter_back khi native đã sẵn | ĐẠT | [InterAdsUtils](../app/src/main/java/com/example/flashlight/core/ads/utils/InterAdsUtils.kt#L114) |
| `reward_function` | Set Wallpaper | ĐẠT | [EdgeSetWallpaperActivity](../app/src/main/java/com/example/flashlight/ui/edge/EdgeSetWallpaperActivity.kt#L122) |
| `inter_play` | Phóng to ở LED hoặc ScreenLight | ĐẠT | [LedActivity](../app/src/main/java/com/example/flashlight/ui/led/LedActivity.kt#L90) · [ScreenLightActivity](../app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightActivity.kt#L69) |
| `inter_apply` | Nút Apply trên Edge | ĐẠT | [EdgeLightingActivity](../app/src/main/java/com/example/flashlight/ui/edge/EdgeLightingActivity.kt#L190) |
| `inter_click` | Chọn loại Flash Alert | ĐẠT | [FlashAlertActivity](../app/src/main/java/com/example/flashlight/ui/alert/FlashAlertActivity.kt#L54) |
| `inter_setting` | Chọn Language từ Settings | ĐẠT | [SettingsActivity](../app/src/main/java/com/example/flashlight/ui/settings/SettingsActivity.kt#L118) |

## Kịch bản chạy tay

1. Dùng bản appDebug với ID test. Chạy Normal và Paid riêng, kiểm tra lần đầu qua Splash, Language, OBD và Permission. Ghi lại placement, mode và màn đích.
2. Mở hai màn tính năng rồi Back về Home. Kiểm tra interval Normal 20 giây và Paid 15 giây cùng đường đi khi đóng native full hoặc thiếu cache.
3. Kiểm tra Edge Cancel và Back trước Apply, nhãn Ad khi bật/tắt placement, đóng reward sớm, mất mạng và bấm hai lần. Xác nhận chỉ Set Wallpaper ghi cấu hình.
4. Kiểm tra banner ở LED và Edge, native ROW ở Select App với danh sách 3, 4 và từ 5 app, RTL và font scale. Kiểm tra AdChoices và X ở Splash, sau inter, OBD và Home.
5. Thử ra nền ở loading hoặc đang xem fullscreen, quay lại sau khi xin quyền/mở link/chọn ảnh. Quan sát đầu vào App Open và nền phía sau.
6. Bật Firebase DebugView cho app debug, đối chiếu từng `admob_revenue` với lượt hiển thị được kiểm tra. Ghi riêng giá trị 0, lỗi mạng, trạng thái consent và log Adjust SANDBOX. Chỉ dùng điều khiển app/hệ thống khi đóng ad test.

## Kết quả xác minh

- Build `:app:assembleAppDebugDebug` thành công sau khi xóa mã legacy. `git diff --check` không báo lỗi whitespace.
- Rà `:app` không còn lời gọi trực tiếp `MobileAds`, `InterstitialAd.load`, `AdLoader.Builder`, `AppOpenAd.load`, `RewardedAd.load` hay `OnPaidEventListener`. Reward tải/hiện qua factory và giữ callback kiếm thưởng. [RewardAdsUtils](../app/src/main/java/com/example/flashlight/core/ads/utils/RewardAdsUtils.kt#L39)
- Trên emulator với bản `appDebugDebug` ở `FORCE_FULL`, log ghi native Splash đã hiện và inter Splash được show, sau đó app tới Home. Log cùng lượt ghi `intervalMs=20000`. Chưa xác nhận được cấu hình Paid 15 giây trên server.
- Firebase Analytics debug logging có hoạt động trong lượt thử. Không thấy sự kiện `admob_revenue` trong Logcat của lượt này. Chưa xác nhận tỷ lệ một event cho mỗi lượt trên Firebase DebugView hoặc kết quả trong Adjust Testing Console.
- Lượt này kiểm tra build, migration tĩnh và smoke test Splash. Ma trận runtime Normal/Paid vẫn cần chạy đủ.
