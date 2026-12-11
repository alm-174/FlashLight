# Báo cáo Project Base ngoài module ads

Phân tích tĩnh bản giải nén AF_ProjectBase-ads_new_11 và FlashLight trong AndroidStudioProjects. Trong dẫn chứng, B là gốc Project Base, F là gốc FlashLight, S là B:app/src/main/java/com/afica/projectbase và FS là F:app/src/main/java/com/example/flashlight. Phạm vi loại thư mục ads/ của cả hai. Tên trường và placement được giữ để đối chiếu, giá trị ID, token và khóa bí mật được lược bỏ. Kết luận runtime chưa được kiểm thử.

## 1. Cây thư mục

Số liệu từ kiểm kê IDE. “Trực tiếp” là số file ở ngay trong thư mục, “tổng” gồm tất cả thư mục con. Cây gồm cache và metadata IDE hiện có. File nhị phân chỉ kiểm kê. Cây app/src/main/java cũng là cây package.

```text
AF_ProjectBase-ads_new_11/ (8 trực tiếp, 174 tổng ngoài ads/)
  .gitignore
  .gradle/ (1 trực tiếp, 6 tổng)
    8.13/ (1 trực tiếp, 3 tổng)
      fileChanges/ (1 trực tiếp, 1 tổng)
        last-build.bin
      fileHashes/ (1 trực tiếp, 1 tổng)
        fileHashes.lock
      gc.properties
    buildOutputCleanup/ (2 trực tiếp, 2 tổng)
      buildOutputCleanup.lock
      cache.properties
    config.properties
    vcs-1/ (0 trực tiếp, 0 tổng)
  .idea/ (11 trực tiếp, 11 tổng)
    .gitignore
    AndroidProjectSystem.xml
    compiler.xml
    deploymentTargetDropDown.xml
    deploymentTargetSelector.xml
    gradle.xml
    kotlinc.xml
    migrations.xml
    misc.xml
    runConfigurations.xml
    vcs.xml
  README.md
  app/ (4 trực tiếp, 147 tổng)
    .gitignore
    build.gradle.kts
    google-services.json
    key/ (1 trực tiếp, 1 tổng)
      projectbase.jks
    proguard-rules.pro
    src/ (0 trực tiếp, 142 tổng)
      androidTest/ (0 trực tiếp, 1 tổng)
        java/ (0 trực tiếp, 1 tổng)
          com/ (0 trực tiếp, 1 tổng)
            afica/ (0 trực tiếp, 1 tổng)
              projectbase/ (1 trực tiếp, 1 tổng)
                ExampleInstrumentedTest.kt
      main/ (1 trực tiếp, 140 tổng)
        AndroidManifest.xml
        assets/ (0 trực tiếp, 3 tổng)
          fonts/ (3 trực tiếp, 3 tổng)
            cabin_bold.ttf
            cabin_medium.ttf
            cabin_regular.ttf
        java/ (0 trực tiếp, 54 tổng)
          com/ (0 trực tiếp, 54 tổng)
            afica/ (0 trực tiếp, 54 tổng)
              projectbase/ (1 trực tiếp, 54 tổng)
                App.kt
                base/ (0 trực tiếp, 7 tổng)
                  activity/ (1 trực tiếp, 1 tổng)
                    BaseActivity.kt
                  adapter/ (2 trực tiếp, 2 tổng)
                    BaseAdapter.kt
                    BaseMultiTypeViewAdapter.kt
                  dialog/ (1 trực tiếp, 1 tổng)
                    BaseDialog.kt
                  fragment/ (1 trực tiếp, 1 tổng)
                    BaseFragment.kt
                  viewmodel/ (2 trực tiếp, 2 tổng)
                    BaseViewModel.kt
                    SingleLiveEvent.kt
                component/ (0 trực tiếp, 16 tổng)
                  language/ (3 trực tiếp, 3 tổng)
                    LanguageActivity.kt
                    LanguageAdapter.kt
                    LanguageViewModel.kt
                  main/ (4 trực tiếp, 4 tổng)
                    MainActivity.kt
                    MainViewModel.kt
                    TestNativeActivity.kt
                    TestNativeAdapter.kt
                  onboarding/ (3 trực tiếp, 3 tổng)
                    OnBoardingActivity.kt
                    OnBoardingAdapter.kt
                    OnBoardingViewModel.kt
                  permission/ (3 trực tiếp, 3 tổng)
                    PermissionActivity.kt
                    PermissionAdapter.kt
                    PermissionViewModel.kt
                  setting/ (1 trực tiếp, 1 tổng)
                    SettingActivity.kt
                  splash/ (2 trực tiếp, 2 tổng)
                    ForceUpdateDialog.kt
                    SplashActivity.kt
                data/ (0 trực tiếp, 8 tổng)
                  database/ (1 trực tiếp, 3 tổng)
                    AppDatabase.kt
                    dao/ (1 trực tiếp, 1 tổng)
                      TableTestDao.kt
                    table/ (1 trực tiếp, 1 tổng)
                      TableTest.kt
                  model/ (3 trực tiếp, 3 tổng)
                    Language.kt
                    OnBoarding.kt
                    PermissionModel.kt
                  repositories/ (1 trực tiếp, 1 tổng)
                    LocalRepository.kt
                  sources/ (1 trực tiếp, 1 tổng)
                    LocalDataSource.kt
                di/ (1 trực tiếp, 1 tổng)
                  AppModule.kt
                domain/ (0 trực tiếp, 7 tổng)
                  layer/ (2 trực tiếp, 2 tổng)
                    AdConfig.kt
                    FullscreenAdConfig.kt
                  usecase/ (5 trực tiếp, 5 tổng)
                    GetListLanguageUseCase.kt
                    GetListOnBoardingUseCase.kt
                    GetListPermissionUseCase.kt
                    GetListTableTestUseCase.kt
                    UseCase.kt
                utils/ (8 trực tiếp, 14 tổng)
                  Constant.kt
                  Ext.kt
                  FirebaseConfigManager.kt
                  LocaleHelper.kt
                  Logger.kt
                  PermissionUtils.kt
                  SpManager.kt
                  Utils.kt
                  ads/ (6 trực tiếp, 6 tổng)
                    AdPlacement.kt
                    AppOpenAdsUtils.kt
                    BannerAdsUtils.kt
                    InterAdsUtils.kt
                    NativeAdsUtils.kt
                    RewardAdsUtils.kt
        res/ (0 trực tiếp, 82 tổng)
          drawable-v24/ (1 trực tiếp, 1 tổng)
            ic_launcher_foreground.xml
          drawable/ (19 trực tiếp, 19 tổng)
            background_circle_button_selector.xml
            background_purple_button_selector.xml
            background_transparent_button_selector.xml
            background_white_radius.xml
            bg_search.xml
            dot_normal.xml
            dot_selected.xml
            dot_selector.xml
            ic_back.xml
            ic_close_2.xml
            ic_done.xml
            ic_english.xml
            ic_france.xml
            ic_hindi.xml
            ic_launcher_background.xml
            ic_portugal.xml
            ic_search.xml
            ic_spanish.xml
            ic_vietnamese.xml
          font/ (7 trực tiếp, 7 tổng)
            cabin.xml
            cabin_bold.ttf
            cabin_bold_italic.ttf
            cabin_italic.ttf
            cabin_medium.ttf
            cabin_medium_italic.ttf
            cabin_regular.ttf
          layout/ (14 trực tiếp, 14 tổng)
            activity_language.xml
            activity_main.xml
            activity_on_boarding.xml
            activity_permission.xml
            activity_setting.xml
            activity_splash.xml
            activity_test_native.xml
            dialog_force_update.xml
            item_language.xml
            item_native_ad.xml
            item_on_boarding.xml
            item_permission.xml
            item_test_native.xml
            tool_bar.xml
          mipmap-anydpi-v26/ (2 trực tiếp, 2 tổng)
            ic_launcher.xml
            ic_launcher_round.xml
          mipmap-hdpi/ (2 trực tiếp, 2 tổng)
            ic_launcher.webp
            ic_launcher_round.webp
          mipmap-mdpi/ (2 trực tiếp, 2 tổng)
            ic_launcher.webp
            ic_launcher_round.webp
          mipmap-xhdpi/ (2 trực tiếp, 2 tổng)
            ic_launcher.webp
            ic_launcher_round.webp
          mipmap-xxhdpi/ (2 trực tiếp, 2 tổng)
            ic_launcher.webp
            ic_launcher_round.webp
          mipmap-xxxhdpi/ (2 trực tiếp, 2 tổng)
            ic_launcher.webp
            ic_launcher_round.webp
          values-sw1024dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw1280dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw1365dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw384dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw392dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw400dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw410dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw411dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw432dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw480dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw533dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw592dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw600dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw640dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw662dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw720dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw768dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw800dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw811dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw820dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw960dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values-sw961dp/ (1 trực tiếp, 1 tổng)
            dimens.xml
          values/ (5 trực tiếp, 5 tổng)
            colors.xml
            dimens.xml
            strings.xml
            styles.xml
            themes.xml
          xml/ (2 trực tiếp, 2 tổng)
            backup_rules.xml
            data_extraction_rules.xml
      test/ (0 trực tiếp, 1 tổng)
        java/ (0 trực tiếp, 1 tổng)
          com/ (0 trực tiếp, 1 tổng)
            afica/ (0 trực tiếp, 1 tổng)
              projectbase/ (1 trực tiếp, 1 tổng)
                ExampleUnitTest.kt
  build.gradle.kts
  gradle.properties
  gradle/ (0 trực tiếp, 2 tổng)
    wrapper/ (2 trực tiếp, 2 tổng)
      gradle-wrapper.jar
      gradle-wrapper.properties
  gradlew
  gradlew.bat
  local.properties
  settings.gradle.kts
```

Không tìm thấy main/ độc lập, gradle/libs.versions.toml hoặc remote_config_defaults.xml ở Base trong cây trên.

## 2. Gradle và cấu hình

| Hạng mục | Project Base | Flashlight và khuyến nghị |
|---|---|---|
| AGP, Kotlin, Gradle | AGP 8.12.3, plugin Kotlin Android 2.3.0, wrapper 8.13 (B:build.gradle.kts:2–3, B:gradle/wrapper/gradle-wrapper.properties:3). | AGP 9.5.2, wrapper 9.6.0 có SHA256. Không tìm thấy phiên bản Kotlin độc lập được khai báo. Chú thích compiler 2.2 trong catalog chưa phải giá trị resolved. Giữ toolchain Flashlight (F:gradle/libs.versions.toml:2,20, F:gradle/wrapper/gradle-wrapper.properties:4–5, F:app/build.gradle.kts:1–6). |
| SDK và Java | compile/min/target 36/23/36, Java source/target 17 và Kotlin JVM 17 (B:app/build.gradle.kts:19–24,75–83). | 37/26/37, Java 17, không tìm thấy Kotlin JVM target riêng ở app. Cùng Java target, giữ SDK hiện tại (F:app/build.gradle.kts:10–17,32–38). |
| Plugin và compiler | Google Services 4.4.4, Crashlytics 3.0.6, Hilt 2.57.2, KSP 1.8.10-1.0.9 chỉ khai báo root. App apply parcelize, hai ID kapt và hai ID Hilt, dùng kapt cho Hilt/Room (B:build.gradle.kts:4–7, B:app/build.gradle.kts:5–15,172–186). | Google Services 4.4.2, Hilt 2.60.1 + KSP 2.3.9, không tìm thấy Crashlytics/kapt ở root/app. Giữ KSP, cân nhắc Crashlytics riêng khi có yêu cầu (F:build.gradle.kts:2–6, F:gradle/libs.versions.toml:14–16, F:app/build.gradle.kts:1–6,55–57). |
| UI, bundle | ViewBinding/BuildConfig bật, Compose tắt. Multidex, vector support, đặt tên archive theo ngày, tắt language split và một loạt lint (B:app/build.gradle.kts:30–37,69–109). | ViewBinding bật. Cùng XML và Hilt. Chỉ lấy cấu hình language split nếu có yêu cầu đóng gói bản dịch, giữ lint để không che lỗi accessibility/lifecycle (F:app/build.gradle.kts:36–38,55–57, B:app/build.gradle.kts:86–103). |
| Build type, signing, R8 | Debug tắt minify, release bật minify. Cả hai khai báo proguard-android-optimize và app rules. Release dùng keystore trong app/key và thông tin ký ghi trực tiếp. Không tìm thấy shrinkResources. Rules riêng chỉ còn keep cho Language ngoài phần comment (B:app/build.gradle.kts:41–67, B:app/proguard-rules.pro:22). | Release dùng optimization.enable và packageScope androidx/kotlin/kotlinx. Không tìm thấy signingConfig/proguardFiles riêng trong app script. Giữ quy trình ký và tối ưu của Flashlight, không lấy keystore mẫu (F:app/build.gradle.kts:24–30). |
| Flavor và biến | Dimension default, appDebug/appProduct. ad_app_id là manifest placeholder. Hai flavor dùng bộ ad unit mẫu giống nhau và build_debug khác nhau. Không tìm thấy resValue (B:app/build.gradle.kts:111–147). | Không tìm thấy flavor, buildConfigField hoặc resValue trong app Gradle. Có thể lấy cách tách theo variant nếu lead muốn quản lý test/release riêng (F:app/build.gradle.kts:8–39). |
| Ads và Firebase | GMS Ads 24.9.0, UMP 4.0.0, Firebase BOM 34.7.0 với config/crashlytics/analytics. Facebook SDK 18.1.3. Có Room, Rx, Dexter và lifecycle-extensions (B:app/build.gradle.kts:175–215). | GMS Ads Legacy 25.5.0, cùng UMP 4.0.0, BOM 33.7.0 + config và DataStore. Giữ stack hiện tại, kiểm tra dependency resolved trước khi đổi SDK/BOM (F:app/build.gradle.kts:57,71–82). |

Cả hai settings dùng google, Maven Central, Gradle Plugin Portal và FAIL_ON_PROJECT_REPOS, include app và ads. Base thêm kho Mintegral/Pangle, Flashlight thêm foojay và filter repositories cho plugin Google. Chỉ thêm kho khi dependency yêu cầu (B:settings.gradle.kts:1–24, F:settings.gradle.kts:1–28).

Hai gradle.properties cùng heap 2GB và Kotlin official. Base bật AndroidX/nonTransitiveRClass, Flashlight bật configuration-cache. Base local.properties trỏ SDK, .gradle/config.properties trỏ JBR. IDE có JBR21/bytecode21/Kotlin JPS2.1.0, khác target và plugin Gradle. Không sao chép đường dẫn môi trường máy (B:gradle.properties:9,17–23, F:gradle.properties:9,17–19, B:local.properties:8, B:.gradle/config.properties:2, B:.idea/misc.xml:3, B:.idea/compiler.xml:4, B:.idea/kotlinc.xml:4). IDE báo lần sync Base gần nhất thất bại. Không chạy sync/build để xác định nguyên nhân.

## 3. Luồng source

### Application

1. App Hilt gán instance/context rồi gọi initAdmob, FirebaseApp.initializeApp, FirebaseConfigManager.fetch, cuối cùng đăng ký ActivityLifecycleCallbacks. Billing chỉ có code comment (S/App.kt:38–82,165–217).
2. initAdmob dựng AfAdjustConfig với token ghi trong source, adRevenueKey rỗng, environmentProduct=true. AfAdConfig đặt interval 1000, buildVariantProduce=false, mediation AdMob, test devices, rồi gọi AdmobFactory.INSTANCE.initAdmob. Không tìm thấy lời gọi MobileAds.initialize hoặc Adjust init trực tiếp trong app. Thứ tự thật bên trong factory chưa xác minh vì nằm ngoài phạm vi (S/App.kt:111–129).
3. Facebook cấu hình bằng manifest, bật AutoInit, AutoLogAppEvents và AdvertiserIDCollection. ID/client token đi qua strings. Không tìm thấy lệnh init trực tiếp trong App, nên không xếp thứ tự runtime Facebook với factory/Firebase (B:app/src/main/AndroidManifest.xml:31–49, B:app/src/main/res/values/strings.xml:3–4).
4. Splash bắt đầu consent sau khi có mạng. onResponse chỉ log canRequestAds, luôn gọi initOpenResume rồi action. onPolicyRequired lưu cờ hiển thị Privacy Options (S/App.kt:95–108, S/component/splash/SplashActivity.kt:62–82).
5. AppResumeAdHelper dùng ProcessLifecycleOwner, bật cứng canShowAds và loại Splash/AdActivity. Main gọi requestAppOpenResume, Main destroy thì App hủy helper. Cold start vào activity khác Splash có đường gọi initAdmob lần nữa, dù App.onCreate đã gọi. Chưa xác nhận factory có tự chống init lặp hay không (S/App.kt:55–92,132–163,219–252, S/component/main/MainActivity.kt:30–38).

Flashlight đã init AppOpenManager và fetchOnce RC ở App, còn MobileAds.initialize qua AdsManager.initOnce sau consent trong Splash. Chỉ cần một owner điều phối (FS/App.kt:10–13, FS/ui/splash/SplashActivity.kt:67–76, FS/core/ads/AdsManager.kt:90–105).

### Splash và timeout

| Bước | Luồng thật |
|---|---|
| Kết nối | setFullscreen rồi checkConnection. Offline chỉ Retry/Exit, không thấy đường đi tiếp offline (S/component/splash/SplashActivity.kt:57–98). |
| Consent | Online gọi initConsentManager, callback vào doAfterFetch. Không tìm thấy timeout riêng hoặc nhánh canRequestAds=false ở tầng Splash/App (S/component/splash/SplashActivity.kt:62–82, S/App.kt:95–108). |
| RC | Fetch khởi động ở App nên có thể song song consent. doAfterFetch chạy ngay nếu đã xong hoặc lưu callback. Cache fetch 15 phút, tối đa 5 lần khi lỗi/rỗng/parse lỗi, không thấy backoff hay timeout tổng. Hết lượt flush callback với trạng thái đang có. activate() không được chờ trước khi đọc, có nguy cơ đọc config cũ (S/App.kt:80–82, S/utils/FirebaseConfigManager.kt:21–82). |
| Attribution | Không tìm thấy bước chờ organic/paid, phân nhánh organic/paid hoặc timeout attribution trong Splash. Adjust chỉ được truyền ở tầng App (S/component/splash/SplashActivity.kt:62–82, S/App.kt:113–125). |
| Force update | Cờ bật và versionName khác versionForce thì dùng Play IMMEDIATE. Lỗi/không có update/cancel mở fallback dialog. Không tìm thấy timeout riêng. So khác chuỗi có thể kích cả khi bản đang chạy mới hơn bản yêu cầu (S/component/splash/SplashActivity.kt:101–140). |
| Inter | Nếu không force-update, lần lượt gọi load inter, load native Splash, preload Language. Inter đặt holdShow=true trước request, timeDelay=2000ms, timeOut=20000ms, showReady=true, retry lần lỗi đầu. Tham số helper chưa chứng minh timeout toàn luồng (S/component/splash/SplashActivity.kt:69–74,202–225,250–252). |
| Native Splash | Tắt config/lỗi load thì release hold ngay. Request native không retry. Timer release sau 3000ms khi còn chờ. Load thành công hủy timer đó và đợi thêm 2000ms. Release hold không phải hủy request (S/component/splash/SplashActivity.kt:150–199). |
| Điều hướng | Cả onNextAction và onAdClose gọi goToMainScreen. Nếu đã chọn language thì Main, nếu chưa thì Language(fromSplash=true), rồi finish. Không thấy guard điều hướng một lần tại Splash. Khả năng lặp phụ thuộc helper phát callback (S/component/splash/SplashActivity.kt:228–260). |

Flashlight dùng banner đợi tối đa 10s rồi inter theo timeout AdConfig. Splash tối thiểu 1,5s. Native full Splash chỉ có cơ hội mở nếu inter đã hiện và native đủ điều kiện. Route lấy bước DataStore LANGUAGE/INTRO/PERMISSION/DONE. RC nền dùng fetchAndActivate, tối đa 3 lần với backoff 2/4 giây, cache release 12h và dừng nếu throttle (FS/ui/splash/SplashActivity.kt:67–96,117–158, FS/core/ads/RemoteConfigLoader.kt:15–80).

### Language, OBD, Permission và Home

- **Language** gắn helper preload từ Splash qua updateActivity, setNativeContentView và setShimmerLayoutView. Không thấy request mới trong initNativeLanguage. Chọn dòng chỉ đổi trạng thái UI. Done lưu locale và luôn sang OBD. Chỉ khi vào từ Splash mới preload native OBD và Full thứ nhất. Không tìm thấy inter hoặc native_language_select trong màn này (S/component/language/LanguageActivity.kt:42–87).
- **OBD** có ba trang mẫu. Trang launcher_round gắn Native thường, trang launcher ẩn slot. Full helper Loaded mới chèn sau trang nội dung thứ nhất hoặc thứ hai nếu người dùng chưa đi qua và tag chưa tồn tại. Adapter dùng imageId=0 để nhận diện trang Full và gắn container. Trang Full ẩn Next/dots, hiện X sau 2 giây. X/Next tiến trang, hết thì mở Permission và finish. Có helper Full thứ hai nhưng không tìm thấy lời gọi preloadNativeFullscreen2 từ app (S/data/sources/LocalDataSource.kt:25–30, S/component/onboarding/OnBoardingActivity.kt:54–60,76–159, S/component/onboarding/OnBoardingAdapter.kt:21–51, S/utils/ads/NativeAdsUtils.kt:144, S/component/language/LanguageActivity.kt:83–87).
- **Permission** xin quyền qua runWithPermissionChecker, cập nhật kết quả lên ViewModel, Next mở Main dù chưa cấp quyền và không gọi finish tại đó. Không tìm thấy gọi ads. Danh sách mẫu gồm thông báo API33+, microphone, camera (S/component/permission/PermissionActivity.kt:26–72, S/data/sources/LocalDataSource.kt:43–73).
- **Home mẫu** là MainActivity. Main đánh dấu languageChosen, request resume, gọi BannerAdsUtils.initBannerMain và NativeAdsUtils.loadAndShowNativeMain. Nút demo gọi loadAndShow inter/reward/app-open với isEnable=true, khác những method load riêng đọc RC. Banner/Native Main lấy cờ config. TestNativeActivity dùng AdmobNativeAdAdapter với lưới 2 cột, vị trí đầu 0, interval 4 và repeat (S/component/main/MainActivity.kt:30–127, S/utils/ads/BannerAdsUtils.kt:23–35, S/utils/ads/NativeAdsUtils.kt:198–212, S/component/main/TestNativeActivity.kt:22–35,50–53).
- **Wrapper** InterAdsUtils gọi InterstitialAdsHelper.requestInterAds/forceShowInterstitial. RewardAdsUtils dùng requestRewardAds/forceShowRewardAd và AppOpenAdsUtils dùng requestAppOpenAds/forceShowAppOpen. Reward gọi action cả khi close và khi show lỗi, vì vậy action không chứng minh người dùng đã nhận thưởng (S/utils/ads/InterAdsUtils.kt:16–42,82–101, S/utils/ads/RewardAdsUtils.kt:18–37,48–85, S/utils/ads/AppOpenAdsUtils.kt:17–37,80–91).

### Base class, insets, ngôn ngữ, loading

BaseActivity gắn locale từ SharedPreferences ở attachBaseContext. onCreate inflate binding, setContentView, hideSystemUI, initViews/initData/initObserver rồi gắn Back callback. hideSystemUI dùng cờ immersive/hide navigation và setFitsSystemWindows đệ quy. setFullscreen tắt decorFits và làm status bar trong suốt. Không tìm thấy xử lý IME/insets theo từng loại ở base (S/base/activity/BaseActivity.kt:29–49,84–105, S/utils/SpManager.kt:69–85, S/utils/LocaleHelper.kt:10–42).

BaseFragment inflate binding và chuyển tiện ích sang Activity. Không tìm thấy onDestroyView dọn binding. showLoading/hideLoading/showInterAd/showRewardAd ở Activity rỗng, những hàm ads không gọi action. BaseDialog chỉ inflate và gọi hook, không thấy loading dialog thực (S/base/fragment/BaseFragment.kt:12–65, S/base/activity/BaseActivity.kt:114–132, S/base/dialog/BaseDialog.kt:9–27). Flashlight có ViewBindingDelegate và xử lý inset banner riêng (FS/core/ui/ViewBindingDelegate.kt:1, FS/ui/splash/SplashActivity.kt:102–108).

### Placement, ID và Remote Config

BuildConfig chứa inter_splash, native_splash, inter_main, appopen_resume, app_open, native_main, native_language, native_onboarding, native_onboarding_fullscreen, native_onboarding_fullscreen_2f, reward_unlock, banner_main, native_test và build_debug. ad_app_id qua manifest placeholder. Placement dùng chung AdPlacement và một số literal, ví dụ native_home là placement cho unit native_main. Full có ID chuẩn và ID ưu tiên từ BuildConfig (B:app/build.gradle.kts:113–146, B:app/src/main/AndroidManifest.xml:25–27, S/utils/ads/AdPlacement.kt:3, S/utils/ads/NativeAdsUtils.kt:121–128,204–209).

Base dùng parameter **ad_config** và hai parameter force-update, parse 11 cờ placement mặc định true trong AdConfig. enableOpenApp tồn tại nhưng helper resume đặt true. Flashlight dùng parameter **ads_config**. Tài liệu nội bộ nhắc **config_ads**, cần chốt schema và phân biệt parameter với field JSON (S/utils/FirebaseConfigManager.kt:11–13,47–54, S/domain/layer/AdConfig.kt:6–17, S/App.kt:62, FS/core/ads/RemoteConfigLoader.kt:15, F:docs/SUA_THEO_AUDIT_VIET_TAY (1).md:38).

Adjust token ở App. Facebook ID/client token ở strings. Hai flag cấu hình môi trường trong App không đọc build_debug (S/App.kt:113–124, B:app/src/main/res/values/strings.xml:3–4, B:app/build.gradle.kts:129,145).

## 4. Resource

- Theme MaterialComponents.Light.NoActionBar, font Cabin, nền sáng và màu chính tím. Có SwitchTheme, dialog Light 90% chiều rộng và style nút mẫu. Có nhóm dimens theo sw384dp đến sw1365dp, không suy ra UI đã được kiểm thử ở mọi kích cỡ (B:app/src/main/res/values/themes.xml:5–16, B:app/src/main/res/values/colors.xml:3–13, B:app/src/main/res/values/styles.xml:3–33, cây mục 1).
- Splash/Language/OBD khai báo container và include shimmer loading_native_ad_view_type1. Normal trỏ layout_native_ad_view_type1 trong namespace thư viện. Full trỏ layout_native_fullscreen_view, square dùng trong demo lưới. Không tìm thấy định nghĩa nội dung các native XML ngoài ads/, chưa thể kết luận CTA/nhãn AD/MediaView đạt checklist (B:app/src/main/res/layout/activity_splash.xml:39–50, B:app/src/main/res/layout/activity_language.xml:31–41, B:app/src/main/res/layout/activity_on_boarding.xml:61–71, B:app/src/main/res/layout/item_native_ad.xml:2–10, S/utils/ads/NativeAdsUtils.kt:63,126, S/component/main/TestNativeActivity.kt:30).
- Strings cần điền theo app thật gồm tên app, thông tin Facebook, thông báo network/update và mô tả quyền phù hợp tính năng. Trang onboarding dùng app_name/launcher mẫu. Không tìm thấy values theo locale ngoài values mặc định dù danh sách có sáu ngôn ngữ (B:app/src/main/res/values/strings.xml:2–34, S/data/sources/LocalDataSource.kt:14–30, cây mục 1).
- google-services.json **có** theo kiểm kê. remote_config_defaults.xml **không tìm thấy**. Base có default Kotlin. Backup XML là template với ví dụ include/exclude trong comment (S/domain/layer/AdConfig.kt:6–17, B:app/src/main/res/xml/backup_rules.xml:8–13, B:app/src/main/res/xml/data_extraction_rules.xml:6–19).

## 5. Áp dụng cho Flashlight

### (a) NÊN LẤY THEO

- Tách ID theo variant và truyền App ID qua manifest placeholder nếu cần quản lý test/release. Dùng dữ liệu riêng của Flashlight (B:app/build.gradle.kts:111–147).
- Preload native màn kế tiếp rồi bind đúng container tại màn đích. Dùng owner/cache đang có trong Flashlight để tránh hai hệ thống (S/component/splash/SplashActivity.kt:250–252, S/component/language/LanguageActivity.kt:73–87, FS/core/ads/AdsManager.kt:576–612).
- Giữ Privacy Options theo trạng thái UMP và hiển thị form khi bấm. Giữ XML/ViewBinding, Hilt và Java 17 đã phù hợp cả hai bên (S/component/setting/SettingActivity.kt:25–39, B:app/build.gradle.kts:69–83, F:app/build.gradle.kts:32–38,55–57).

### (b) THAM KHẢO

- Hold inter có giới hạn để native có cơ hội hiển thị. Dùng ý tưởng giới hạn thời gian nếu kịch bản yêu cầu, giữ thứ tự banner/inter hiện tại đến khi lead chốt (S/component/splash/SplashActivity.kt:150–218, FS/ui/splash/SplashActivity.kt:77–94).
- Chỉ chèn Full OBD khi sẵn sàng và người dùng chưa đi qua. Xác định trước hành vi swipe, close và Full thứ hai (S/component/onboarding/OnBoardingActivity.kt:98–154).
- Force update có Play IMMEDIATE và fallback. Nếu áp dụng, cần quy tắc so phiên bản rõ ràng. Room mẫu chỉ phù hợp khi có dữ liệu quan hệ cần lưu (S/component/splash/SplashActivity.kt:101–140, S/data/database/AppDatabase.kt:9–15).

### (c) KHÔNG NÊN LẤY

- Không thay root/app Gradle bằng Base. AGP, Gradle, SDK, KSP và Ads khác version. Không thêm kapt, Rx/Dexter/lifecycle-extensions hoặc hạ GMS Ads theo mẫu (B:build.gradle.kts:2–7, B:app/build.gradle.kts:175–212, F:gradle/libs.versions.toml:2–18, F:app/build.gradle.kts:71).
- Không mang init trước consent, AppOpen manager thứ hai hoặc RC activate không chờ. Flashlight đã có initOnce, fetchAndActivate/backoff và lock fullscreen (S/App.kt:78,95–101,132, S/utils/FirebaseConfigManager.kt:39–81, FS/core/ads/AdsManager.kt:90–105, FS/core/ads/RemoteConfigLoader.kt:34–80, FS/core/ads/AppOpenManager.kt:140–158).
- Không thay DataStore/BindingDelegate/insets bằng SharedPreferences/base stub/immersive. Không lấy signing credentials hay danh sách tắt lint (S/utils/SpManager.kt:11, S/base/activity/BaseActivity.kt:91–132, S/base/fragment/BaseFragment.kt:12–65, FS/core/data/PrefsStore.kt:15–28, B:app/build.gradle.kts:41–47,86–103).

## 6. Rủi ro và checklist

| Rủi ro | Dẫn chứng và cách đọc |
|---|---|
| Hai lần init hoặc hai owner fullscreen | Base có đường init từ App và cold start không qua Splash. Ghép AppResume helper với AppOpenManager sẽ thêm lifecycle/cache độc lập, có thể gây double show. Chưa xác nhận nội bộ factory (S/App.kt:78–92,132, FS/App.kt:12, FS/core/ads/AppOpenManager.kt:85,140–158). |
| Tắt config nhưng vẫn request/show | Nút demo Main truyền true, resume hardcode true. Checklist yêu cầu tắt thì ẩn ads và dấu AD. RC mẫu có thể đọc giá trị cũ vì chưa đợi activate (S/component/main/MainActivity.kt:99–116, S/App.kt:62, S/utils/FirebaseConfigManager.kt:41–54, F:docs/SUA_THEO_AUDIT_VIET_TAY (1).md:19–38). |
| Điều hướng trùng hoặc kẹt | Hai callback inter cùng gọi navigate, chưa có chốt một lần trong app. Offline chỉ Retry/Exit, không có đường vào tính năng offline. Không thấy timeout tổng cho consent và RC (S/component/splash/SplashActivity.kt:62–98,228–260, S/utils/FirebaseConfigManager.kt:39–82). |
| App Open đè Full OBD/hiện khi quay lại | App resume loại Splash/AdActivity nhưng không thấy chặn theo trang Full trong app Base. Một số Settings/links mở trực tiếp không thấy gọi skip. Flashlight có blockedByScreen, skipNext và fullscreen lock. Cần test thực tế helper Base mới chốt được (S/App.kt:55–65, S/component/onboarding/OnBoardingActivity.kt:135–154, S/utils/PermissionUtils.kt:298–313, FS/core/ads/AppOpenManager.kt:118–158, F:docs/SUA_THEO_AUDIT_VIET_TAY (1).md:42–60,101–112). |
| Thiếu ad khi chọn language | Base không reload select. Flashlight audit A12 cần native_language_select, tránh callback cũ thay quảng cáo mới và dọn native cũ (S/component/language/LanguageActivity.kt:50–55, F:docs/SUA_THEO_AUDIT_VIET_TAY (1).md:142–173). |
| Reward mở khóa nhầm | Wrapper action chạy cả khi show fail. Tách callback nhận thưởng khỏi callback đóng/tiếp tục (S/utils/ads/RewardAdsUtils.kt:48–58). |
| Native giữ activity hoặc callback muộn | Helper static dùng ProcessLifecycleOwner, có destroyAll nhưng không tìm thấy call site trong source app. Native Main gọi request qua Dispatchers.IO. Cần xác minh contract helper và dọn cache, chưa khẳng định leak runtime (S/utils/ads/NativeAdsUtils.kt:21–48,68–76,189–194). |
| Consent, môi trường và version | Factory gọi trước consent, app không rẽ nhánh theo canRequestAds ở callback, Facebook auto events/advertiser ID bật. Flag môi trường hardcode và hai flavor dùng unit mẫu. Chênh GMS/BOM/AGP có thể đổi dependency resolution. Cần kiểm tra manifest merge, policy nội bộ và artifact thực tế (S/App.kt:78,95–125, B:app/src/main/AndroidManifest.xml:31–45, B:app/build.gradle.kts:111–147,191–206, F:app/build.gradle.kts:71–82). |

Chưa xác minh vị trí/nhãn AD, kích thước MediaView, CTA, khoảng cách banner với nút và hành vi RTL của layout thư viện. Hai test app mẫu chỉ kiểm phép cộng và packageName (S/utils/ads/NativeAdsUtils.kt:63,126, B:app/src/test/java/com/afica/projectbase/ExampleUnitTest.kt:12–16, B:app/src/androidTest/java/com/afica/projectbase/ExampleInstrumentedTest.kt:16–23).

## 7. Danh mục lớp và tệp tiện ích theo cây package

- **App** — Application Hilt, init Firebase và ads resume. (B:app/src/main/java/com/afica/projectbase/App.kt:40).
- **AppModule** — Cấp SharedPreferences, SpManager và Room qua Hilt. (B:app/src/main/java/com/afica/projectbase/di/AppModule.kt:18).
- **BaseDialog** — Khung Dialog dùng ViewBinding và hook init. (B:app/src/main/java/com/afica/projectbase/base/dialog/BaseDialog.kt:9).
- **BaseAdapter** — Adapter generic với binding, dataset; BaseViewHolder giữ binding. (B:app/src/main/java/com/afica/projectbase/base/adapter/BaseAdapter.kt:7).
- **BaseMultiTypeViewAdapter** — Adapter nhiều loại ViewHolder. (B:app/src/main/java/com/afica/projectbase/base/adapter/BaseMultiTypeViewAdapter.kt:7).
- **BaseActivity** — Khung Activity binding, locale, system bars và hook init. (B:app/src/main/java/com/afica/projectbase/base/activity/BaseActivity.kt:21).
- **BaseFragment** — Khung Fragment binding và tiện ích chuyển tiếp Activity. (B:app/src/main/java/com/afica/projectbase/base/fragment/BaseFragment.kt:12).
- **BaseViewModel** — Quản lý loading và xử lý tác vụ usecase. (B:app/src/main/java/com/afica/projectbase/base/viewmodel/BaseViewModel.kt:7).
- **SingleLiveEvent** — LiveData sự kiện có cờ pending. (B:app/src/main/java/com/afica/projectbase/base/viewmodel/SingleLiveEvent.kt:23).
- **Language** — Model ngôn ngữ, icon, tên và trạng thái chọn. (B:app/src/main/java/com/afica/projectbase/data/model/Language.kt:3).
- **OnBoarding** — Model trang giới thiệu với ảnh, tên và tag. (B:app/src/main/java/com/afica/projectbase/data/model/OnBoarding.kt:3).
- **PermissionModel** — Model quyền, nội dung và trạng thái cho phép. (B:app/src/main/java/com/afica/projectbase/data/model/PermissionModel.kt:9).
- **LocalDataSource** — Lấy dữ liệu language/OBD/quyền mẫu và thao tác DAO. (B:app/src/main/java/com/afica/projectbase/data/sources/LocalDataSource.kt:13).
- **TableTestDao** — DAO insert/delete và Flow danh sách. (B:app/src/main/java/com/afica/projectbase/data/database/dao/TableTestDao.kt:12).
- **TableTest** — Entity Room mẫu id/title. (B:app/src/main/java/com/afica/projectbase/data/database/table/TableTest.kt:7).
- **AppDatabase** — Room database version 1. (B:app/src/main/java/com/afica/projectbase/data/database/AppDatabase.kt:10).
- **LocalRepository** — Điều phối dữ liệu mẫu và thao tác DAO. (B:app/src/main/java/com/afica/projectbase/data/repositories/LocalRepository.kt:10).
- **AdPlacement** — Constants placement ads. (B:app/src/main/java/com/afica/projectbase/utils/ads/AdPlacement.kt:3).
- **InterAdsUtils** — Wrapper cấu hình, load/show/reload inter. (B:app/src/main/java/com/afica/projectbase/utils/ads/InterAdsUtils.kt:14).
- **BannerAdsUtils** — Wrapper banner Main. (B:app/src/main/java/com/afica/projectbase/utils/ads/BannerAdsUtils.kt:13).
- **NativeAdsUtils** — Preload native Language/OBD/Full và bind Main. (B:app/src/main/java/com/afica/projectbase/utils/ads/NativeAdsUtils.kt:22).
- **RewardAdsUtils** — Wrapper rewarded và callback tiếp tục. (B:app/src/main/java/com/afica/projectbase/utils/ads/RewardAdsUtils.kt:16).
- **AppOpenAdsUtils** — Wrapper load/show app-open chủ động. (B:app/src/main/java/com/afica/projectbase/utils/ads/AppOpenAdsUtils.kt:15).
- **Ext** — Extension locale, JSON, thời gian, Parcelable và mở app ngoài. (B:app/src/main/java/com/afica/projectbase/utils/Ext.kt:29).
- **Utils** — Tiện ích kết nối, dialog, immersive, quyền và định dạng. (B:app/src/main/java/com/afica/projectbase/utils/Utils.kt:24).
- **Logger** — Log kèm thông tin vị trí. (B:app/src/main/java/com/afica/projectbase/utils/Logger.kt:6).
- **Constant** — Constants preference/intent. (B:app/src/main/java/com/afica/projectbase/utils/Constant.kt:3).
- **SpManager** — SharedPreferences cho locale và cờ trạng thái. (B:app/src/main/java/com/afica/projectbase/utils/SpManager.kt:11).
- **LocaleHelper** — Tạo Context theo locale. (B:app/src/main/java/com/afica/projectbase/utils/LocaleHelper.kt:8).
- **PermissionUtils** — Enum Permission và tiện ích xin quyền/mở Settings. (B:app/src/main/java/com/afica/projectbase/utils/PermissionUtils.kt:36).
- **FirebaseConfigManager** — Fetch/retry/parse RC và hàng đợi callback. (B:app/src/main/java/com/afica/projectbase/utils/FirebaseConfigManager.kt:8).
- **AdConfig** — Model cờ bật từng ad. (B:app/src/main/java/com/afica/projectbase/domain/layer/AdConfig.kt:6).
- **FullscreenAdConfig** — Model tag, vị trí chèn và helper Full. (B:app/src/main/java/com/afica/projectbase/domain/layer/FullscreenAdConfig.kt:5).
- **UseCase** — Hợp đồng usecase suspend và lớp Param. (B:app/src/main/java/com/afica/projectbase/domain/usecase/UseCase.kt:3).
- **GetListLanguageUseCase** — Lấy language qua repository trên IO; Param rỗng. (B:app/src/main/java/com/afica/projectbase/domain/usecase/GetListLanguageUseCase.kt:9).
- **GetListTableTestUseCase** — Lấy Flow bảng mẫu trên IO; Param rỗng. (B:app/src/main/java/com/afica/projectbase/domain/usecase/GetListTableTestUseCase.kt:10).
- **GetListOnBoardingUseCase** — Lấy danh sách OBD trên IO; Param rỗng. (B:app/src/main/java/com/afica/projectbase/domain/usecase/GetListOnBoardingUseCase.kt:9).
- **GetListPermissionUseCase** — Lấy danh sách quyền; Param rỗng. (B:app/src/main/java/com/afica/projectbase/domain/usecase/GetListPermissionUseCase.kt:9).
- **MainActivity** — Demo banner/native/inter/reward/app-open. (B:app/src/main/java/com/afica/projectbase/component/main/MainActivity.kt:23).
- **MainViewModel** — Lấy dữ liệu TableTest. (B:app/src/main/java/com/afica/projectbase/component/main/MainViewModel.kt:13).
- **TestNativeAdapter** — Bind ảnh mẫu trong lưới test. (B:app/src/main/java/com/afica/projectbase/component/main/TestNativeAdapter.kt:9).
- **TestNativeActivity** — Demo chèn native vào lưới. (B:app/src/main/java/com/afica/projectbase/component/main/TestNativeActivity.kt:14).
- **SplashActivity** — Điều phối consent, RC, cập nhật và quảng cáo khởi động. (B:app/src/main/java/com/afica/projectbase/component/splash/SplashActivity.kt:41).
- **ForceUpdateDialog** — Nhắc cập nhật, mở Play Store hoặc thoát. (B:app/src/main/java/com/afica/projectbase/component/splash/ForceUpdateDialog.kt:10).
- **SettingActivity** — Hiển thị Privacy Options và mở UMP form. (B:app/src/main/java/com/afica/projectbase/component/setting/SettingActivity.kt:16).
- **LanguageAdapter** — Bind language và đánh dấu dòng đang chọn. (B:app/src/main/java/com/afica/projectbase/component/language/LanguageAdapter.kt:10).
- **LanguageActivity** — Chọn locale, gắn native và mở OBD. (B:app/src/main/java/com/afica/projectbase/component/language/LanguageActivity.kt:30).
- **LanguageViewModel** — Nạp danh sách language. (B:app/src/main/java/com/afica/projectbase/component/language/LanguageViewModel.kt:16).
- **OnBoardingAdapter** — Bind trang thường/Full và tính vị trí chèn. (B:app/src/main/java/com/afica/projectbase/component/onboarding/OnBoardingAdapter.kt:11).
- **OnBoardingActivity** — Điều phối ViewPager, native thường/Full và Next/X. (B:app/src/main/java/com/afica/projectbase/component/onboarding/OnBoardingActivity.kt:28).
- **OnBoardingViewModel** — Giữ vị trí và dữ liệu trang OBD. (B:app/src/main/java/com/afica/projectbase/component/onboarding/OnBoardingViewModel.kt:14).
- **PermissionAdapter** — ListAdapter quyền; PermissionViewHolder bind switch. (B:app/src/main/java/com/afica/projectbase/component/permission/PermissionAdapter.kt:13).
- **PermissionActivity** — Xin quyền và chuyển Main. (B:app/src/main/java/com/afica/projectbase/component/permission/PermissionActivity.kt:18).
- **PermissionViewModel** — Nạp/cập nhật danh sách quyền. (B:app/src/main/java/com/afica/projectbase/component/permission/PermissionViewModel.kt:21).
- **ExampleUnitTest** — Test phép cộng mẫu. (B:app/src/test/java/com/afica/projectbase/ExampleUnitTest.kt:12).
- **ExampleInstrumentedTest** — Test packageName mẫu. (B:app/src/androidTest/java/com/afica/projectbase/ExampleInstrumentedTest.kt:16).

## Danh sách file đã đọc

Project Base. File nhị phân và google-services.json chỉ kiểm kê.

- B:.gitignore
- B:.gradle/8.13/gc.properties
- B:.gradle/buildOutputCleanup/cache.properties
- B:.gradle/config.properties
- B:.idea/.gitignore
- B:.idea/AndroidProjectSystem.xml
- B:.idea/compiler.xml
- B:.idea/deploymentTargetDropDown.xml
- B:.idea/deploymentTargetSelector.xml
- B:.idea/gradle.xml
- B:.idea/kotlinc.xml
- B:.idea/migrations.xml
- B:.idea/misc.xml
- B:.idea/runConfigurations.xml
- B:.idea/vcs.xml
- B:README.md
- B:app/.gitignore
- B:app/build.gradle.kts
- B:app/proguard-rules.pro
- B:app/src/androidTest/java/com/afica/projectbase/ExampleInstrumentedTest.kt
- B:app/src/main/AndroidManifest.xml
- B:app/src/main/java/com/afica/projectbase/App.kt
- B:app/src/main/java/com/afica/projectbase/base/activity/BaseActivity.kt
- B:app/src/main/java/com/afica/projectbase/base/adapter/BaseAdapter.kt
- B:app/src/main/java/com/afica/projectbase/base/adapter/BaseMultiTypeViewAdapter.kt
- B:app/src/main/java/com/afica/projectbase/base/dialog/BaseDialog.kt
- B:app/src/main/java/com/afica/projectbase/base/fragment/BaseFragment.kt
- B:app/src/main/java/com/afica/projectbase/base/viewmodel/BaseViewModel.kt
- B:app/src/main/java/com/afica/projectbase/base/viewmodel/SingleLiveEvent.kt
- B:app/src/main/java/com/afica/projectbase/component/language/LanguageActivity.kt
- B:app/src/main/java/com/afica/projectbase/component/language/LanguageAdapter.kt
- B:app/src/main/java/com/afica/projectbase/component/language/LanguageViewModel.kt
- B:app/src/main/java/com/afica/projectbase/component/main/MainActivity.kt
- B:app/src/main/java/com/afica/projectbase/component/main/MainViewModel.kt
- B:app/src/main/java/com/afica/projectbase/component/main/TestNativeActivity.kt
- B:app/src/main/java/com/afica/projectbase/component/main/TestNativeAdapter.kt
- B:app/src/main/java/com/afica/projectbase/component/onboarding/OnBoardingActivity.kt
- B:app/src/main/java/com/afica/projectbase/component/onboarding/OnBoardingAdapter.kt
- B:app/src/main/java/com/afica/projectbase/component/onboarding/OnBoardingViewModel.kt
- B:app/src/main/java/com/afica/projectbase/component/permission/PermissionActivity.kt
- B:app/src/main/java/com/afica/projectbase/component/permission/PermissionAdapter.kt
- B:app/src/main/java/com/afica/projectbase/component/permission/PermissionViewModel.kt
- B:app/src/main/java/com/afica/projectbase/component/setting/SettingActivity.kt
- B:app/src/main/java/com/afica/projectbase/component/splash/ForceUpdateDialog.kt
- B:app/src/main/java/com/afica/projectbase/component/splash/SplashActivity.kt
- B:app/src/main/java/com/afica/projectbase/data/database/AppDatabase.kt
- B:app/src/main/java/com/afica/projectbase/data/database/dao/TableTestDao.kt
- B:app/src/main/java/com/afica/projectbase/data/database/table/TableTest.kt
- B:app/src/main/java/com/afica/projectbase/data/model/Language.kt
- B:app/src/main/java/com/afica/projectbase/data/model/OnBoarding.kt
- B:app/src/main/java/com/afica/projectbase/data/model/PermissionModel.kt
- B:app/src/main/java/com/afica/projectbase/data/repositories/LocalRepository.kt
- B:app/src/main/java/com/afica/projectbase/data/sources/LocalDataSource.kt
- B:app/src/main/java/com/afica/projectbase/di/AppModule.kt
- B:app/src/main/java/com/afica/projectbase/domain/layer/AdConfig.kt
- B:app/src/main/java/com/afica/projectbase/domain/layer/FullscreenAdConfig.kt
- B:app/src/main/java/com/afica/projectbase/domain/usecase/GetListLanguageUseCase.kt
- B:app/src/main/java/com/afica/projectbase/domain/usecase/GetListOnBoardingUseCase.kt
- B:app/src/main/java/com/afica/projectbase/domain/usecase/GetListPermissionUseCase.kt
- B:app/src/main/java/com/afica/projectbase/domain/usecase/GetListTableTestUseCase.kt
- B:app/src/main/java/com/afica/projectbase/domain/usecase/UseCase.kt
- B:app/src/main/java/com/afica/projectbase/utils/Constant.kt
- B:app/src/main/java/com/afica/projectbase/utils/Ext.kt
- B:app/src/main/java/com/afica/projectbase/utils/FirebaseConfigManager.kt
- B:app/src/main/java/com/afica/projectbase/utils/LocaleHelper.kt
- B:app/src/main/java/com/afica/projectbase/utils/Logger.kt
- B:app/src/main/java/com/afica/projectbase/utils/PermissionUtils.kt
- B:app/src/main/java/com/afica/projectbase/utils/SpManager.kt
- B:app/src/main/java/com/afica/projectbase/utils/Utils.kt
- B:app/src/main/java/com/afica/projectbase/utils/ads/AdPlacement.kt
- B:app/src/main/java/com/afica/projectbase/utils/ads/AppOpenAdsUtils.kt
- B:app/src/main/java/com/afica/projectbase/utils/ads/BannerAdsUtils.kt
- B:app/src/main/java/com/afica/projectbase/utils/ads/InterAdsUtils.kt
- B:app/src/main/java/com/afica/projectbase/utils/ads/NativeAdsUtils.kt
- B:app/src/main/java/com/afica/projectbase/utils/ads/RewardAdsUtils.kt
- B:app/src/main/res/drawable-v24/ic_launcher_foreground.xml
- B:app/src/main/res/drawable/background_circle_button_selector.xml
- B:app/src/main/res/drawable/background_purple_button_selector.xml
- B:app/src/main/res/drawable/background_transparent_button_selector.xml
- B:app/src/main/res/drawable/background_white_radius.xml
- B:app/src/main/res/drawable/bg_search.xml
- B:app/src/main/res/drawable/dot_normal.xml
- B:app/src/main/res/drawable/dot_selected.xml
- B:app/src/main/res/drawable/dot_selector.xml
- B:app/src/main/res/drawable/ic_back.xml
- B:app/src/main/res/drawable/ic_close_2.xml
- B:app/src/main/res/drawable/ic_done.xml
- B:app/src/main/res/drawable/ic_english.xml
- B:app/src/main/res/drawable/ic_france.xml
- B:app/src/main/res/drawable/ic_hindi.xml
- B:app/src/main/res/drawable/ic_launcher_background.xml
- B:app/src/main/res/drawable/ic_portugal.xml
- B:app/src/main/res/drawable/ic_search.xml
- B:app/src/main/res/drawable/ic_spanish.xml
- B:app/src/main/res/drawable/ic_vietnamese.xml
- B:app/src/main/res/font/cabin.xml
- B:app/src/main/res/layout/activity_language.xml
- B:app/src/main/res/layout/activity_main.xml
- B:app/src/main/res/layout/activity_on_boarding.xml
- B:app/src/main/res/layout/activity_permission.xml
- B:app/src/main/res/layout/activity_setting.xml
- B:app/src/main/res/layout/activity_splash.xml
- B:app/src/main/res/layout/activity_test_native.xml
- B:app/src/main/res/layout/dialog_force_update.xml
- B:app/src/main/res/layout/item_language.xml
- B:app/src/main/res/layout/item_native_ad.xml
- B:app/src/main/res/layout/item_on_boarding.xml
- B:app/src/main/res/layout/item_permission.xml
- B:app/src/main/res/layout/item_test_native.xml
- B:app/src/main/res/layout/tool_bar.xml
- B:app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml
- B:app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml
- B:app/src/main/res/values-sw1024dp/dimens.xml
- B:app/src/main/res/values-sw1280dp/dimens.xml
- B:app/src/main/res/values-sw1365dp/dimens.xml
- B:app/src/main/res/values-sw384dp/dimens.xml
- B:app/src/main/res/values-sw392dp/dimens.xml
- B:app/src/main/res/values-sw400dp/dimens.xml
- B:app/src/main/res/values-sw410dp/dimens.xml
- B:app/src/main/res/values-sw411dp/dimens.xml
- B:app/src/main/res/values-sw432dp/dimens.xml
- B:app/src/main/res/values-sw480dp/dimens.xml
- B:app/src/main/res/values-sw533dp/dimens.xml
- B:app/src/main/res/values-sw592dp/dimens.xml
- B:app/src/main/res/values-sw600dp/dimens.xml
- B:app/src/main/res/values-sw640dp/dimens.xml
- B:app/src/main/res/values-sw662dp/dimens.xml
- B:app/src/main/res/values-sw720dp/dimens.xml
- B:app/src/main/res/values-sw768dp/dimens.xml
- B:app/src/main/res/values-sw800dp/dimens.xml
- B:app/src/main/res/values-sw811dp/dimens.xml
- B:app/src/main/res/values-sw820dp/dimens.xml
- B:app/src/main/res/values-sw960dp/dimens.xml
- B:app/src/main/res/values-sw961dp/dimens.xml
- B:app/src/main/res/values/colors.xml
- B:app/src/main/res/values/dimens.xml
- B:app/src/main/res/values/strings.xml
- B:app/src/main/res/values/styles.xml
- B:app/src/main/res/values/themes.xml
- B:app/src/main/res/xml/backup_rules.xml
- B:app/src/main/res/xml/data_extraction_rules.xml
- B:app/src/test/java/com/afica/projectbase/ExampleUnitTest.kt
- B:build.gradle.kts
- B:gradle.properties
- B:gradle/wrapper/gradle-wrapper.properties
- B:gradlew
- B:gradlew.bat
- B:local.properties
- B:settings.gradle.kts

Flashlight.

- F:build.gradle.kts
- F:settings.gradle.kts
- F:gradle.properties
- F:app/build.gradle.kts
- F:gradle/libs.versions.toml
- F:gradle/wrapper/gradle-wrapper.properties
- F:app/src/main/java/com/example/flashlight/App.kt
- F:app/src/main/java/com/example/flashlight/ui/splash/SplashActivity.kt
- F:app/src/main/java/com/example/flashlight/core/ads/RemoteConfigLoader.kt
- F:app/src/main/java/com/example/flashlight/core/ads/ConsentManager.kt
- F:app/src/main/java/com/example/flashlight/core/ads/AppOpenManager.kt
- F:app/src/main/java/com/example/flashlight/core/ads/AdsManager.kt
- F:app/src/main/java/com/example/flashlight/core/data/PrefsStore.kt
- F:app/src/main/java/com/example/flashlight/core/ui/ViewBindingDelegate.kt
- F:docs/Luật đặt quảng cáo AdMob – App Flashlight.md
- F:docs/SUA_THEO_AUDIT_VIET_TAY (1).md

## Chưa rõ / cần hỏi lead

- Có bắt buộc phân nhánh organic/paid không, ai sở hữu callback Adjust và timeout chuẩn là bao nhiêu? (S/App.kt:113–125, S/component/splash/SplashActivity.kt:62–82).
- Parameter và schema RC chính thức là gì, có cần fallback của kill switch hay migration giữa app cũ/mới không? (S/utils/FirebaseConfigManager.kt:11–13, FS/core/ads/RemoteConfigLoader.kt:15, F:docs/SUA_THEO_AUDIT_VIET_TAY (1).md:38).
- Luồng Splash chính thức của Flashlight, thời gian tổng, chính sách offline và điều kiện show Native Full sau inter là gì? (FS/ui/splash/SplashActivity.kt:77–96,117–158, S/component/splash/SplashActivity.kt:83–98,150–218).
- Cần preload Full OBD thứ hai và đổi ad Language ở lần chọn đầu hay mọi lần? (S/component/language/LanguageActivity.kt:50–55,83–87, S/utils/ads/NativeAdsUtils.kt:144, F:docs/SUA_THEO_AUDIT_VIET_TAY (1).md:142–173).
- Factory đã chống init lặp, kiểm consent và bảo đảm callback navigation đúng một lần chưa? Khi tích hợp, chọn một owner cho SDK/consent/AppOpen/fullscreen lock (S/App.kt:78–101, S/component/splash/SplashActivity.kt:228–235, FS/core/ads/AdsManager.kt:90).
- Xin bộ cấu hình variant/credentials/signing chính thức và ma trận tương thích AGP/Kotlin/GMS Ads Legacy của thư viện. Chưa xác nhận dependency resolved hay JVM Kotlin thực tế của Flashlight (B:app/build.gradle.kts:41–47,111–147, F:gradle/libs.versions.toml:2,20, F:app/build.gradle.kts:71).
- Xin kịch bản ads/checklist chuẩn của lead và kết quả test CTA, nhãn AD, MediaView trên Normal/Full. Phần XML thư viện không nằm trong phạm vi đọc (S/utils/ads/NativeAdsUtils.kt:63,126).
