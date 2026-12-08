# Hướng dẫn tổ chức code AdMob cho app Flashlight (theo chuẩn công ty)

> Dựa trên 2 tài liệu của công ty:
> - **Tutorial_AdMob_Android_Kotlin** (cách viết code, cách tổ chức source)
> - **Kb ads** (kịch bản: màn nào đặt quảng cáo gì)
>
> SDK: Legacy `com.google.android.gms.ads`, bản `play-services-ads:25.5.0`. Không trộn API của Next-Gen SDK.
>
> **Giai đoạn học: toàn bộ hướng dẫn CHỈ dùng TEST ID của Google** (cả App ID lẫn Ad Unit ID).
> Không dùng ID thật trong sheet, không cần tài khoản AdMob, không cần tách debug/release.

---

## Mục lục

0. [Bức tranh tổng thể: vì sao phải tổ chức lại](#0-bức-tranh-tổng-thể)
1. [Gradle: thêm thư viện](#bước-1--gradle)
2. [AndroidManifest: App ID test](#bước-2--androidmanifest)
3. [AdIds.kt: placement + test ID](#bước-3--adidskt)
4. [AdConfig.kt: các "núm vặn" cấu hình](#bước-4--adconfigkt)
5. [ConsentManager.kt (UMP): làm sau, xem Phụ lục](#bước-5--consentmanagerkt-ump--làm-sau)
6. [AdsManager.kt: bộ não load/show](#bước-6--adsmanagerkt)
7. [Layout native theo checklist công ty + NativeAdBinder.kt](#bước-7--layout-native-theo-checklist-của-công-ty--nativeadbinderkt)
8. [AdRevenueTracker.kt: đo doanh thu](#bước-8--adrevenuetrackerkt)
9. [Gắn vào từng màn theo kịch bản](#bước-9--gắn-vào-từng-màn-theo-kịch-bản)
10. [Kiểm thử](#bước-10--kiểm-thử)
11. [Lỗi thường gặp](#11-lỗi-thường-gặp)
12. [Bảng đối chiếu sheet "Kb ads" với code](#12-bảng-đối-chiếu-sheet-kb-ads--code)
13. [Phụ lục: ConsentManager (UMP), làm khi tới màn Splash](#phụ-lục--consentmanagerkt-ump)

---

## 0. Bức tranh tổng thể

### Code hiện tại của bạn đang có vấn đề gì?

| Hiện tại | Vấn đề |
|---|---|
| `MobileAds.initialize` gọi thẳng trong `App.kt` | Không kiểm soát được "đã init chưa". Sau này thêm bước consent thì phải dời đi |
| Banner viết thẳng trong `HomeActivity` | Màn nào cũng phải copy lại khoảng 30 dòng. Đổi một chỗ phải sửa N chỗ |
| `InterAds.kt` gộp ID, cooldown và logic show vào một file | Muốn đổi cooldown hay thêm vị trí mới (`inter_back`) đều phải sửa logic |
| ID viết dạng chuỗi rải rác | Gõ sai một ký tự là quảng cáo không load. Không biết quảng cáo nào thuộc vị trí nào trong kịch bản |

### Cấu trúc mới (theo mục 02, bước 4 của tài liệu công ty)

```
app/src/main/java/com/example/flashlight/
└── core/
    └── ads/
        ├── AdIds.kt            ① Placement (vị trí trong kịch bản) + test ID
        ├── AdConfig.kt         ② Cấu hình: bật/tắt, giãn cách, timeout (sau này nối Remote Config)
        ├── ConsentManager.kt   ③ UMP: hỏi đồng ý. ⏳ LÀM SAU, khi làm màn Splash (xem Phụ lục)
        ├── AdsManager.kt       ④ Init 1 lần + load/show Banner, Inter, Reward, Native
        ├── AppOpenManager.kt   ④b App Open: tự hiện khi app quay lại từ nền (file BUOC_APP_OPEN_VIET_TAY.md)
        ├── NativeAdBinder.kt   ⑤ Đổ dữ liệu NativeAd vào layout
        └── AdRevenueTracker.kt ⑥ Log doanh thu mỗi lần hiển thị

app/src/main/res/layout/
└── native_ad_medium.xml        Layout native dùng chung
```

### Nguyên tắc quan trọng nhất: màn hình không biết gì về AdMob

Màn hình chỉ được nói một câu kiểu: *"Tôi muốn hiện inter ở vị trí `inter_home`, xong thì mở màn LED"*:

```kotlin
AdsManager.showInterThen(this, AdPlacement.INTER_HOME) { openLed() }
```

Còn hiện hay không, ID nào, đã đủ 30 giây chưa, đã consent chưa... là việc của `AdsManager`.

**Lợi ích:** sau này sếp bảo *"tắt inter_home đi"* hoặc *"đổi giãn cách thành 45 giây"* thì bạn không phải mở file Activity nào cả.

### Luồng chạy khi mở app (giai đoạn học)

```
Mở app → màn đầu tiên (Home)
  │
  ▼
AdsManager.initOnce()  ── MobileAds.initialize (chỉ 1 lần, ở background thread)
  │
  ▼
Load banner, preload inter...
```

Khi làm tới màn Splash, ta chèn thêm bước hỏi consent **trước** `initOnce` (xem Phụ lục):

```
ConsentManager.gather() → canRequestAds = true → AdsManager.initOnce() → load ads
```

### 5 nguyên tắc cốt lõi của tài liệu (phải nhớ)

1. Luôn dùng **test ads** khi phát triển. **Không bao giờ click quảng cáo thật.**
2. **Lỗi quảng cáo không được chặn tính năng chính.** Không có quảng cáo thì vẫn mở màn tiếp theo.
3. **Không giữ Activity trong singleton** (`object`), nếu không sẽ rò bộ nhớ.
4. **Không hiện quảng cáo toàn màn bất ngờ.** Chỉ hiện ở điểm chuyển màn tự nhiên.
5. Mỗi quảng cáo toàn màn (inter, reward, app open) **chỉ dùng một lần**, show xong là bỏ, load cái mới.

---

## Bước 1 — Gradle

### 1.1. Thêm thư viện

Mở `app/build.gradle.kts`, trong khối `dependencies { }`:

```kotlin
dependencies {
    // AdMob (Legacy SDK). Ghi phiên bản cố định, không dùng dấu "+"
    implementation("com.google.android.gms:play-services-ads:25.5.0")

    // UMP (form consent): CHƯA cần. Khi làm Phụ lục mới thêm dòng này:
    // implementation("com.google.android.ump:user-messaging-platform:3.2.0")

    // Lifecycle: AdsManager tự pause/resume/destroy banner theo vòng đời màn.
    // Thường appcompat đã kéo sẵn; nếu báo thiếu DefaultLifecycleObserver thì thêm:
    // implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
}
```

> **Vì sao không dùng `25.+`?** Mỗi lần build có thể kéo về một bản khác nhau. Hôm nay chạy được, mai lỗi mà không ai biết vì sao. Tài liệu công ty cấm cách này.

Nếu project dùng `libs.versions.toml`, khai báo trong file đó rồi gọi `implementation(libs.play.services.ads)`. Cách nào cũng được, miễn là cả team thống nhất.

### 1.2. Phần `android { }`: không phải thêm gì

Vì chỉ dùng test ID nên **không cần**:
- `buildConfig = true` (không dùng `BuildConfig.DEBUG` để chọn ID);
- `manifestPlaceholders` (không tách App ID giữa debug và release).

Giữ nguyên `viewBinding = true` như hiện tại. Bấm **Sync Now**.

> 💡 **Sau này có ID thật thì sao?** Lúc đó mới thêm `buildConfig = true` và `manifestPlaceholders` để bản debug dùng test ID, bản release dùng ID thật. Nhờ cách tổ chức bằng `AdPlacement`, việc này chỉ phải sửa trong `build.gradle.kts`, `AndroidManifest.xml` và `AdIds.kt`, các màn không phải đổi gì.

---

## Bước 2 — AndroidManifest

Mở `AndroidManifest.xml`:

```xml
<manifest ...>

    <uses-permission android:name="android.permission.INTERNET" />
    <!-- Kiểm tra lại: lúc trước file của bạn khai báo POST_NOTIFICATIONS 2 lần, xóa bớt 1 dòng -->

    <application
        android:name=".App"
        ...>

        <!-- App ID MẪU (test) của Google: giữ nguyên như bạn đang có -->
        <meta-data
            android:name="com.google.android.gms.ads.APPLICATION_ID"
            android:value="ca-app-pub-3940256099942544~3347511713" />

        ...
    </application>
</manifest>
```

> ⚠️ Thiếu dòng `meta-data` này thì app **crash ngay lúc mở**. Đây là dòng đầu tiên trong bảng debug của tài liệu (mục 10).
>
> App ID (có dấu `~`) đại diện cho **cả app**. Ad Unit ID (có dấu `/`) đại diện cho **từng vị trí quảng cáo**. Test App ID đi chung được với mọi test Ad Unit ID.

---

## Bước 3 — `AdIds.kt`

### Hai khái niệm: Format và Placement

| | Ý nghĩa | Ví dụ |
|---|---|---|
| **Format** (loại) | Quảng cáo trông như thế nào | Interstitial |
| **Placement** (vị trí) | Quảng cáo nằm ở đâu, khi nào hiện = **một dòng trong sheet** | `inter_home` (bấm tính năng ở Home), `inter_back` (bấm Cancel ở Play LED) |

Với test ID, `inter_home` và `inter_back` **dùng chung một ID**. Nhưng đó vẫn là **2 vị trí khác nhau**, và code cần phân biệt chúng vì:

1. **Mỗi vị trí giữ một quảng cáo load sẵn riêng.** Nếu chỉ có chung một biến, `inter_home` có thể dùng mất quảng cáo đã preload cho `inter_back`.
2. **Logcat ghi rõ vị trí nào lỗi:** `skip inter_back: chưa đủ interval`, thay vì chỉ ghi "Interstitial lỗi".
3. **Sau này có ID thật** (mỗi vị trí một ID khác nhau) thì chỉ sửa file này, các màn không phải đổi gì.
4. **Tránh gõ sai chuỗi:** màn hình không bao giờ phải gõ `"ca-app-pub-..."`, chỉ chọn `AdPlacement.XXX`. Gõ sai tên thì báo lỗi ngay lúc compile.

### Tạo file `core/ads/AdIds.kt`

```kotlin
package com.example.flashlight.core.ads

/** Loại quảng cáo + test ID chính thức của Google */
enum class AdFormat(val testId: String) {
    BANNER("ca-app-pub-3940256099942544/9214589741"),
    INTERSTITIAL("ca-app-pub-3940256099942544/1033173712"),
    REWARDED("ca-app-pub-3940256099942544/5224354917"),
    NATIVE("ca-app-pub-3940256099942544/2247696110"),
    APP_OPEN("ca-app-pub-3940256099942544/9257395921"),
}

/**
 * Mỗi hằng số = 1 dòng trong sheet "Kb ads".
 * key    = cột "Ad Unit Name" (dùng để log, gửi doanh thu, Remote Config)
 * format = cột "Ad Type"
 */
enum class AdPlacement(val key: String, val format: AdFormat) {
    BANNER_ALL("banner_all", AdFormat.BANNER),
    INTER_HOME("inter_home", AdFormat.INTERSTITIAL),
    INTER_BACK("inter_back", AdFormat.INTERSTITIAL),
    NATIVE_CUSTOM("native_custom", AdFormat.NATIVE),
    REWARD_FUNCTION("reward_function", AdFormat.REWARDED),
    // ... làm tới màn nào thì thêm placement của màn đó (bảng tra ở dưới)
    ;

    /** ID dùng khi load. Giai đoạn học: luôn là test ID theo loại quảng cáo */
    val unitId: String get() = format.testId
}
```

### Giải thích từng chỗ

- **`unitId` là getter:** mọi chỗ trong code chỉ gọi `placement.unitId`. Sau này có ID thật thì chỉ sửa đúng dòng này, ví dụ thêm `releaseId` rồi chọn theo `BuildConfig.DEBUG`.
- **`key`:** copy y nguyên từ sheet. Khi đọc Logcat thấy `inter_home` là biết ngay quảng cáo nằm ở đâu trong kịch bản.
- **Thêm dần:** chưa làm màn Onboarding thì chưa cần thêm `NATIVE_OBD1`. Code chỉ nên có những gì đang dùng.

**Cách dùng:** màn hình chỉ truyền `AdPlacement.INTER_HOME` vào `AdsManager`. `AdsManager` tự gọi `unitId`.

### Bảng tra: placement trong sheet (thêm khi làm tới màn đó)

| Màn | Dòng thêm vào enum |
|---|---|
| Splash | `BANNER_SPLASH("banner_splash", AdFormat.BANNER)` |
| | `INTER_SPLASH("inter_splash", AdFormat.INTERSTITIAL)` |
| | `NATIVE_FULL_SPLASH("native_full_splash", AdFormat.NATIVE)` |
| Mọi màn | `APP_OPEN_RESUME("app_open_resume", AdFormat.APP_OPEN)` |
| Language | `NATIVE_LANGUAGE("native_language", AdFormat.NATIVE)` |
| | `NATIVE_LANGUAGE_SELECT("native_language_select", AdFormat.NATIVE)` |
| | `NATIVE_LANGUAGE_SELECT_2F("native_language_select_2f", AdFormat.NATIVE)` |
| OBD | `NATIVE_OBD1("native_obd1", AdFormat.NATIVE)` |
| | `NATIVE_OBD12_FULL("native_obd12_full", AdFormat.NATIVE)` |
| | `NATIVE_OBD34_FULL("native_obd34_full", AdFormat.NATIVE)` |
| | `NATIVE_OBD3("native_obd3", AdFormat.NATIVE)` |
| | `NATIVE_OBD3_2F("native_obd3_2f", AdFormat.NATIVE)` |
| Permission | `NATIVE_PERMISSION("native_permission", AdFormat.NATIVE)` |
| Sau inter | `NATIVE_FULL_AFTER_INTER("native_full_after_inter", AdFormat.NATIVE)` |
| Edge | `NATIVE_COLLAPSE("native_collapse", AdFormat.NATIVE)` |

---

## Bước 4 — `AdConfig.kt`

### Vì sao cần file này?

Sheet có một bảng **Remote config**:

| Key | Default | Ý nghĩa |
|---|---|---|
| `config_ads` | TRUE | TRUE = bật toàn bộ quảng cáo, FALSE = tắt hết |
| `interval_between_interstitial` | 30000 | Số ms tối thiểu giữa 2 lần inter, tính từ lúc **đóng** quảng cáo gần nhất |

Ngoài ra phần mô tả trong sheet còn nhắc tới các con số khác:
- timeout 25 giây ở Splash;
- 3 giây mới hiện nút X ở native full;
- 15 giây reload native collapse.

**Remote Config** là gì: giá trị nằm trên server Firebase. Team kinh doanh đổi giá trị trên web, app tự nhận khi mở lần sau, **không cần phát hành bản mới**.

Giai đoạn học **chưa có Firebase**, vì Firebase cần file `google-services.json` của dự án thật. Vì vậy ta làm theo 2 tầng:
1. **Bây giờ:** `AdConfig` giữ giá trị **mặc định**, lấy đúng theo sheet.
2. **Sau này:** thêm Firebase, chỉ cần đổ giá trị từ server vào `AdConfig`. `AdsManager` và các màn **không phải sửa gì**.

### Tạo file `core/ads/AdConfig.kt`

```kotlin
package com.example.flashlight.core.ads

import android.util.Log

object AdConfig {

    // ===== Key: copy y nguyên từ sheet =====
    const val KEY_CONFIG_ADS = "config_ads"
    const val KEY_INTERVAL_INTER = "interval_between_interstitial"
    // Key cho các con số trong phần mô tả (thống nhất tên với team trước khi tạo trên Firebase)
    const val KEY_SPLASH_TIMEOUT_MS = "splash_inter_timeout_ms"
    const val KEY_COLLAPSE_RELOAD_SEC = "native_collapse_reload_sec"

    // ===== Giá trị mặc định = cột "Default Value" trong sheet =====
    private val DEFAULTS: Map<String, Any> = mapOf(
        KEY_CONFIG_ADS to true,
        KEY_INTERVAL_INTER to 30_000L,
        KEY_SPLASH_TIMEOUT_MS to 25_000L,
        KEY_COLLAPSE_RELOAD_SEC to 15L,
    )

    private val values = DEFAULTS.toMutableMap()

    // ===== Bên ngoài chỉ ĐỌC qua các thuộc tính này =====
    val adsEnabled: Boolean get() = values[KEY_CONFIG_ADS] as Boolean
    val interIntervalMs: Long get() = values[KEY_INTERVAL_INTER] as Long
    val splashTimeoutMs: Long get() = values[KEY_SPLASH_TIMEOUT_MS] as Long
    val collapseReloadSec: Long get() = values[KEY_COLLAPSE_RELOAD_SEC] as Long

    /** Dùng khi test: ví dụ rút interval xuống 5s để test nhanh */
    fun overrideForDebug(key: String, value: Any) {
        values[key] = value
        Log.d("Ads", "AdConfig override $key = $value")
    }

    // ===== Dành cho Remote Config sau này =====
    fun defaultsForRemoteConfig(): Map<String, Any> = DEFAULTS

    fun applyRemote(getBoolean: (String) -> Boolean, getLong: (String) -> Long) {
        DEFAULTS.forEach { (key, default) ->
            values[key] = when (default) {
                is Boolean -> getBoolean(key)
                is Long -> getLong(key)
                else -> default
            }
        }
        Log.d("Ads", "AdConfig từ Remote Config: $values")
    }
}
```

### Giải thích

- **Tên key giống hệt sheet:** khi tạo key trên Firebase Console, bạn copy đúng tên đó vào. Không phải dịch qua dịch lại.
- **Dùng `Long` cho số:** Remote Config trả số dưới dạng `Long`. Dùng luôn kiểu này ngay từ đầu để sau không phải đổi.
- **`applyRemote` nhận hàm (lambda)** thay vì nhận trực tiếp `FirebaseRemoteConfig`. Nhờ vậy `AdConfig` **không phụ thuộc Firebase**: bây giờ chưa cài Firebase thì file vẫn compile được.

### Sau này nối Firebase (chỉ để biết, chưa cần làm)

Gọi **một lần** ở Splash hoặc App, **không** gọi ở mỗi màn hay trong `onResume` (tài liệu mục 09):

```kotlin
val rc = FirebaseRemoteConfig.getInstance()
rc.setConfigSettingsAsync(
    FirebaseRemoteConfigSettings.Builder()
        .setMinimumFetchIntervalInSeconds(0L) // đang học: 0 để thấy thay đổi ngay; app thật thường 43_200 (12h)
        .build()
)
rc.setDefaultsAsync(AdConfig.defaultsForRemoteConfig())
rc.fetchAndActivate().addOnCompleteListener {
    AdConfig.applyRemote(getBoolean = { rc.getBoolean(it) }, getLong = { rc.getLong(it) })
}
```

---

## Bước 5 — `ConsentManager.kt` (UMP) ⏳ LÀM SAU

**Bây giờ bỏ qua bước này.** Giai đoạn học dùng test ID thì quảng cáo vẫn hiện bình thường khi chưa có consent.

- Consent **không phải** xin quyền Android: không khai báo gì trong Manifest, không có hộp thoại "Allow".
- Đây là form của Google hỏi người dùng **châu Âu** có cho quảng cáo dùng dữ liệu không (luật GDPR). Người dùng Việt Nam thường không thấy form này.
- Tài liệu công ty viết phần này ở **mục 02, bước 4** (file `ConsentManager.kt`) và **mục 03** (luồng consent → init).
- App thật thì **bắt buộc**. Khi làm tới **màn Splash** thì làm theo [Phụ lục](#phụ-lục--consentmanagerkt-ump).

Vì chưa có consent, trong `AdsManager` (Bước 6), hàm `canRequest` **chỉ kiểm tra config**.

---

## Bước 6 — `AdsManager.kt`

> 📘 **Bản viết tay chi tiết** (từng đoạn nhỏ, có giải thích và điểm kiểm tra) nằm ở file riêng **`BUOC_6_ADSMANAGER_VIET_TAY.md`**. Nên code theo file đó. Phần dưới đây chỉ là bản tóm tắt.

Đây là file lớn nhất, nên mình chia thành 5 phần. Bạn gõ lần lượt vào cùng một file.

### 6.0. Khung file và import

```kotlin
package com.example.flashlight.core.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.annotation.LayoutRes
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.example.flashlight.R
import com.google.android.gms.ads.*
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

object AdsManager {

    private const val TAG = "Ads"
    private const val AD_EXPIRE_MS = 60 * 60 * 1000L   // inter/reward hết hạn sau 1 giờ
    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * Đủ điều kiện request quảng cáo.
     * Giai đoạn học: chỉ kiểm tra config. Khi làm Phụ lục (consent) thì thêm
     * "&& ConsentManager.canRequestAds(context)".
     */
    fun canRequest(context: Context): Boolean = AdConfig.adsEnabled

    // Phần 6.1 → 6.5 viết tiếp vào đây
}
```

> **Vì sao `AdsManager` là `object`?** Cả app chỉ cần một bộ quản lý, và inter đã load sẵn phải dùng được ở mọi màn. Nhưng vì là `object` nên **tuyệt đối không lưu Activity hay View làm biến** (nguyên tắc 3). Activity chỉ được truyền vào lúc gọi hàm, dùng xong là thôi.

---

### 6.1. Init SDK một lần (theo `initAdsOnce` của tài liệu mục 03)

```kotlin
    private val initStarted = AtomicBoolean(false)
    @Volatile private var initialized = false
    private val pendingReady = mutableListOf<() -> Unit>()

    /**
     * Gọi ở màn đầu tiên (sau này: sau khi consent xong). Gọi bao nhiêu lần cũng chỉ init 1 lần.
     * onReady chạy trên main thread khi SDK sẵn sàng.
     */
    fun initOnce(context: Context, onReady: () -> Unit = {}) {
        if (initialized) { onReady(); return }
        synchronized(pendingReady) { pendingReady += onReady }

        if (!initStarted.compareAndSet(false, true)) return   // đã có người gọi init rồi

        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            MobileAds.initialize(appContext) {
                mainHandler.post {
                    initialized = true
                    Log.d(TAG, "SDK khởi động xong")
                    val callbacks = synchronized(pendingReady) {
                        pendingReady.toList().also { pendingReady.clear() }
                    }
                    callbacks.forEach { it() }
                }
            }
        }
    }
```

**Giải thích:**
- **`AtomicBoolean.compareAndSet(false, true)`:** "nếu đang là false thì đổi thành true và trả về true". Thao tác này nguyên tử: 2 luồng gọi cùng lúc thì chỉ một luồng thắng. Đây chính là cờ `started` trong `AdsInit` của tài liệu, nhưng an toàn hơn khi có nhiều luồng.
- **`pendingReady`:** màn A và màn B cùng gọi `initOnce` trong lúc SDK chưa init xong. Cả hai callback được xếp hàng, init xong thì gọi hết.
- **`Dispatchers.IO`:** Google khuyên chạy `initialize` ở background để không làm chậm lúc mở app.
- **`mainHandler.post`:** load quảng cáo phải chạy trên **main thread**, nên chuyển về main trước khi gọi callback.
- **`applicationContext`:** không giữ Activity (nguyên tắc 3).

---

### 6.2. Banner (theo mục 04 của tài liệu)

```kotlin
    /**
     * Load banner vào container. Tự pause/resume/destroy theo vòng đời Activity.
     * Container phải VISIBLE hoặc INVISIBLE (không được GONE) để đo được chiều rộng.
     */
    fun loadBanner(activity: ComponentActivity, container: FrameLayout, placement: AdPlacement) {
        if (!canRequest(activity)) { container.visibility = View.GONE; return }

        container.post {
            // --- các guard theo tài liệu ---
            if (activity.isFinishing || activity.isDestroyed) return@post
            if (container.width <= 0 || container.childCount > 0) return@post

            val widthDp = (container.width / activity.resources.displayMetrics.density).toInt()

            val adView = AdView(activity).apply {
                adUnitId = placement.unitId
                setAdSize(AdSize.getLargeAnchoredAdaptiveBannerAdSize(activity, widthDp))
                adListener = object : AdListener() {
                    override fun onAdLoaded() {
                        container.visibility = View.VISIBLE
                    }
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        Log.w(TAG, "${placement.key} lỗi: $error")
                        container.visibility = View.GONE
                    }
                }
            }
            adView.onPaidEventListener = AdRevenueTracker.listener(placement) { adView.responseInfo }
            container.addView(adView)

            // Tự gắn vòng đời → Activity không cần viết onPause/onResume/onDestroy cho banner nữa
            activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onResume(owner: LifecycleOwner) = adView.resume()
                override fun onPause(owner: LifecycleOwner) = adView.pause()
                override fun onDestroy(owner: LifecycleOwner) {
                    adView.destroy()
                    container.removeAllViews()
                }
            })

            adView.loadAd(AdRequest.Builder().build())
        }
    }
```

**So sánh với code bạn đang có:**

| Chỗ | Code cũ của bạn | Code mới | Vì sao |
|---|---|---|---|
| Chiều rộng | `widthPixels` của **màn hình** | `container.width` | Banner vừa khít với container, kể cả khi container có padding/margin |
| `container.post { }` | Không có | Có | Lúc `onCreate` view chưa được đo nên width = 0. `post` chờ đến khi layout đo xong |
| Guard | Không có | `isFinishing`, `childCount > 0` | Tránh load vào màn đang đóng, tránh load 2 banner chồng nhau |
| Hàm lấy size | `getLargeAnchored...` | Giữ `getLargeAnchored...` | Tài liệu công ty dùng `getCurrentOrientationAnchored...`, nhưng hàm đó **đã deprecated ở SDK 25**. Hai hàm cùng mục đích, nên dùng bản mới. Báo lead biết để cập nhật tài liệu |
| pause/resume/destroy | Viết tay trong Activity | `LifecycleObserver` tự làm | Không bao giờ quên `destroy()`, tránh rò bộ nhớ |

> **`DefaultLifecycleObserver` là gì?** Một "người theo dõi" gắn vào Activity: Activity vào `onPause` thì người này cũng nhận được `onPause`. Nhờ vậy `AdsManager` tự xử lý vòng đời mà không cần giữ tham chiếu tới Activity.

> **Không load lại ở mỗi `onResume`** (tài liệu mục 04, phần Kiểm thử). Nếu đã bật auto-refresh trong AdMob Console thì SDK tự làm mới, đừng tự tạo timer.

---

### 6.3. Fullscreen lock + Interstitial (theo mục 05 và 09)

#### Fullscreen lock là gì?

Interstitial, Rewarded và App Open đều là quảng cáo **toàn màn hình**. Nếu không có khóa chung, có thể xảy ra tình huống:
- người dùng bấm nút → inter hiện; inter vừa đóng thì App Open lại hiện tiếp;
- bấm nút 2 lần thật nhanh → 2 inter chồng nhau.

Tài liệu mục 09 yêu cầu: **"Dùng một fullscreen lock chung cho interstitial/rewarded/app open."**

```kotlin
    /** true khi đang có 1 quảng cáo toàn màn trên màn hình */
    @Volatile var isFullscreenShowing = false
        private set
```

#### Biến lưu trạng thái inter

```kotlin
    private val interAds = mutableMapOf<AdPlacement, InterstitialAd>()
    private val interLoadedAt = mutableMapOf<AdPlacement, Long>()
    private val interLoading = mutableSetOf<AdPlacement>()
    private var lastInterClosedAt = 0L       // dùng cho interval_between_interstitial

    private fun isInterFresh(p: AdPlacement): Boolean {
        val loadedAt = interLoadedAt[p] ?: return false
        return interAds[p] != null && SystemClock.elapsedRealtime() - loadedAt < AD_EXPIRE_MS
    }
```

> **Vì sao dùng `Map` theo placement?** `inter_home` và `inter_back` là hai Ad Unit khác nhau. Mỗi cái cần một quảng cáo load sẵn riêng.

> **Vì sao dùng `SystemClock.elapsedRealtime()` thay vì `System.currentTimeMillis()`?** Người dùng có thể đổi giờ điện thoại, khi đó `currentTimeMillis` nhảy lung tung. `elapsedRealtime` đếm từ lúc bật máy nên không bị ảnh hưởng.

#### Preload (load trước)

```kotlin
    fun preloadInter(context: Context, placement: AdPlacement) {
        if (!canRequest(context)) return
        if (placement in interLoading || isInterFresh(placement)) return   // đang load / đã có
        interLoading += placement

        InterstitialAd.load(
            context.applicationContext,
            placement.unitId,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interLoading -= placement
                    ad.onPaidEventListener = AdRevenueTracker.listener(placement) { ad.responseInfo }
                    interAds[placement] = ad
                    interLoadedAt[placement] = SystemClock.elapsedRealtime()
                    Log.d(TAG, "${placement.key} loaded")
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    interLoading -= placement
                    interAds.remove(placement)
                    Log.w(TAG, "${placement.key} lỗi: $error")   // log đủ domain/code/message/responseInfo
                }
            }
        )
    }
```

> **Không tự show trong `onAdLoaded`** (tài liệu mục 05). Lúc quảng cáo load xong, người dùng có thể đã sang màn khác. Hiện bất ngờ sẽ vi phạm chính sách.

#### Show rồi đi tiếp (`showInterThen`, đúng tên trong tài liệu)

```kotlin
    /**
     * Hiện inter nếu đủ điều kiện, sau đó LUÔN gọi next().
     * Không đủ điều kiện → gọi next() ngay. Quảng cáo không bao giờ chặn người dùng.
     */
    fun showInterThen(activity: Activity, placement: AdPlacement, next: () -> Unit) {
        // Chống double-click: đang có quảng cáo toàn màn thì bỏ qua cú click này
        if (isFullscreenShowing) return

        val now = SystemClock.elapsedRealtime()
        val resumed = (activity as? LifecycleOwner)
            ?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) ?: true

        val skipReason = when {
            !canRequest(activity) -> "ads đang tắt (config_ads = false)"
            activity.isFinishing || activity.isDestroyed -> "activity đang đóng"
            !resumed -> "activity chưa RESUMED"
            !isInterFresh(placement) -> "chưa load / hết hạn"
            lastInterClosedAt != 0L && now - lastInterClosedAt < AdConfig.interIntervalMs ->
                "chưa đủ interval ${AdConfig.interIntervalMs}ms"
            else -> null
        }

        if (skipReason != null) {
            Log.d(TAG, "skip ${placement.key}: $skipReason")   // tài liệu: "Log lý do skip"
            preloadInter(activity, placement)                    // chuẩn bị cho lần sau
            next()
            return
        }

        val ad = interAds.remove(placement)!!   // ← lấy ra và XÓA luôn: mỗi ad chỉ dùng 1 lần
        isFullscreenShowing = true

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                isFullscreenShowing = false
                lastInterClosedAt = SystemClock.elapsedRealtime()   // interval tính từ lúc CLOSE
                next()
                preloadInter(activity.applicationContext, placement)
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                isFullscreenShowing = false
                Log.w(TAG, "${placement.key} show lỗi: $error")
                next()
                preloadInter(activity.applicationContext, placement)
            }
        }
        ad.show(activity)
    }
```

**Những điểm khác so với `InterAds.kt` cũ của bạn:**

| | `InterAds` cũ | `showInterThen` mới | Vì sao |
|---|---|---|---|
| Xóa ad | Trong `onDismiss` | **Trước** `show()` | Tài liệu mục 05: "chỉ sử dụng một lần". Bấm 2 lần nhanh không show được 2 lần |
| Cooldown | 60s cố định, tính từ lúc **show** | `AdConfig.interIntervalMs` (30s), tính từ lúc **close** | Đúng mô tả trong sheet: "tính từ lúc close ads gần nhất" |
| Check lifecycle | Không | `isFinishing`, `RESUMED` | Tài liệu mục 05: "kiểm tra lifecycle RESUMED ở bản production" |
| Double-click | Không | `isFullscreenShowing` | Fullscreen lock chung |
| Log | Ít | Log **lý do skip** | Tài liệu mục 09: dễ debug khi "load được mà không show" |
| Nhiều vị trí | Một ID | Một map cho mỗi placement | `inter_home` và `inter_back` riêng biệt |

> **Interval áp dụng chung cho mọi inter** (sheet ghi "áp dụng cho tất cả các ads inter"), nên `lastInterClosedAt` là một biến chung, không tách theo placement.

---

### 6.4. Rewarded (theo mục 06)

```kotlin
    private val rewardAds = mutableMapOf<AdPlacement, RewardedAd>()
    private val rewardLoading = mutableSetOf<AdPlacement>()

    fun isRewardedReady(placement: AdPlacement) = rewardAds[placement] != null

    fun preloadRewarded(context: Context, placement: AdPlacement) {
        if (!canRequest(context)) return
        if (placement in rewardLoading || rewardAds[placement] != null) return
        rewardLoading += placement

        RewardedAd.load(
            context.applicationContext,
            placement.unitId,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardLoading -= placement
                    ad.onPaidEventListener = AdRevenueTracker.listener(placement) { ad.responseInfo }
                    rewardAds[placement] = ad
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    rewardLoading -= placement
                    rewardAds.remove(placement)
                    Log.w(TAG, "${placement.key} lỗi: $error")
                }
            }
        )
    }

    /**
     * onRewarded: CHỈ gọi khi SDK xác nhận người dùng xem đủ → mới được trao thưởng.
     * onUnavailable: không có quảng cáo → báo UI ("Chưa có quảng cáo, thử lại sau").
     */
    fun showRewarded(
        activity: Activity,
        placement: AdPlacement,
        onRewarded: () -> Unit,
        onUnavailable: () -> Unit,
        onClosed: () -> Unit = {},
    ) {
        if (isFullscreenShowing) return
        val ad = rewardAds[placement]
        if (ad == null || !canRequest(activity) || activity.isFinishing || activity.isDestroyed) {
            onUnavailable()
            preloadRewarded(activity, placement)
            return
        }

        rewardAds.remove(placement)
        isFullscreenShowing = true
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                isFullscreenShowing = false
                onClosed()                                   // KHÔNG trao thưởng ở đây
                preloadRewarded(activity.applicationContext, placement)
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                isFullscreenShowing = false
                Log.w(TAG, "${placement.key} show lỗi: $error")
                onUnavailable()
                preloadRewarded(activity.applicationContext, placement)
            }
        }
        ad.show(activity) { reward ->
            Log.d(TAG, "${placement.key} thưởng: ${reward.amount} ${reward.type}")
            onRewarded()                                     // ✅ trao thưởng ở ĐÂY
        }
    }
```

**Quy tắc vàng của Rewarded (tài liệu mục 06):**
- Trao thưởng **chỉ trong callback `show(activity) { reward -> }`**, tức khi SDK xác nhận người dùng đã xem đủ.
- **Không** trao thưởng trong `onAdDismissed`. Người dùng tắt sớm thì không được thưởng.
- Mất mạng hoặc không có quảng cáo thì **không trừ** gì của người dùng, chỉ báo "thử lại sau".

---

### 6.5. Native (theo mục 07 + checklist Native của công ty) + 2 tầng ads (`_2f`)

> 📘 Bản viết tay từng đoạn nằm ở **Phần G** của file `BUOC_6_ADSMANAGER_VIET_TAY.md`. Các quy định về giao diện native (nền, nhãn AD, MediaView, loading) nằm ở **Bước 7**.

Theo checklist Native của công ty, luồng đúng là:

```
Mở màn ──► khung native hiện NGAY với layout LOADING (cùng kích thước ad thật)
              │
              ├─ load thành công ──► thay loading bằng ad thật (chỉ 1 lần)
              │
              └─ load lỗi ──► có tầng 2? ──yes──► load tầng 2 (loading vẫn giữ nguyên)
                                      │
                                      no ──► ẩn khung
```

```kotlin
    /**
     * - Hiện layout LOADING ngay lập tức (công ty: "trước khi show ads cần hiển thị ads loading").
     * - Mỗi khung chỉ load 1 lần (công ty: không show 2 view ad liên tiếp).
     * - fallback = tầng 2: load _2f trước, lỗi thì load bản thường.
     */
    fun loadNative(
        activity: ComponentActivity,
        container: FrameLayout,
        placement: AdPlacement,
        @LayoutRes layoutRes: Int = R.layout.native_ad_medium,
        @LayoutRes loadingRes: Int = R.layout.native_loading_medium,
        fallback: AdPlacement? = null,
    ) {
        if (!canRequest(activity)) { container.visibility = View.GONE; return }

        // Khung này đã load / đang load rồi → không load lần 2
        if (container.tag != null) return
        container.tag = placement.key

        // Hiện loading ngay (nếu XML chưa include sẵn)
        if (container.childCount == 0) {
            activity.layoutInflater.inflate(loadingRes, container, true)
        }
        container.visibility = View.VISIBLE

        var current: NativeAd? = null
        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                current?.destroy()
                current = null
            }
        })

        requestNative(activity, container, placement, layoutRes, fallback) { ad -> current = ad }
    }

    private fun requestNative(
        activity: ComponentActivity,
        container: FrameLayout,
        placement: AdPlacement,
        @LayoutRes layoutRes: Int,
        fallback: AdPlacement?,
        onLoaded: (NativeAd) -> Unit,
    ) {
        val options = NativeAdOptions.Builder()
            .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)  // chữ i ở góc phải trên, trong khung
            .build()

        AdLoader.Builder(activity, placement.unitId)
            .forNativeAd { ad ->
                if (activity.isFinishing || activity.isDestroyed) { ad.destroy(); return@forNativeAd }
                ad.setOnPaidEventListener(AdRevenueTracker.listener(placement) { ad.responseInfo })
                onLoaded(ad)

                val adView = activity.layoutInflater.inflate(layoutRes, container, false) as NativeAdView
                NativeAdBinder.bind(ad, adView)
                container.removeAllViews()      // bỏ loading
                container.addView(adView)       // hiện ad thật
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "${placement.key} lỗi: $error")
                    if (fallback != null) {
                        requestNative(activity, container, fallback, layoutRes, null, onLoaded)
                    } else {
                        container.removeAllViews()
                        container.visibility = View.GONE
                    }
                }
            })
            .withNativeAdOptions(options)
            .build()
            .loadAd(AdRequest.Builder().build())
    }
```

Import thêm: `com.google.android.gms.ads.nativead.NativeAdOptions`.

---

## Bước 7 — Layout native theo checklist của công ty + `NativeAdBinder.kt`

### 7.1. Checklist Native của công ty (phải đạt hết)

**Giao diện ad**

| # | Quy định | Làm ở đâu |
|---|---|---|
| 1 | Bố cục rõ ràng, không bị cắt, không đè nhau. App có tiếng Ả Rập thì bố cục không được vỡ khi đổi ngôn ngữ | Dùng `start`/`end` (không dùng `left`/`right`), test RTL ở 7.7 |
| 2 | **Nền ad khác nền app** | `bg_native_ad.xml` |
| 3 | **Chữ i (AdChoices) nằm trong khung ad** | `NativeAdOptions.ADCHOICES_TOP_RIGHT` + tiêu đề chừa chỗ ở góc phải |
| 4 | **Nhãn "AD" nổi bật**, cao/rộng tối thiểu 15px | `minWidth` / `minHeight` = 16dp |
| 5 | Tiêu đề **được phép cắt** sau khoảng 25 ký tự | `maxLines="1"` + `ellipsize="end"` |
| 7 | **MediaView tối thiểu 120×120dp** | `layout_height="140dp"` + `minHeight="120dp"` |

**Ads loading**

| Quy định | Case sai |
|---|---|
| Trước khi show ad phải hiện **ads loading** | Không có loading |
| Kích thước loading ≈ ad thật | Loading nhỏ hơn 3/4 ad thật |
| Vị trí ad phải được giữ **ngay từ đầu**, không bất ngờ hiện ra | Khung trống rồi đột ngột hiện loading và ad (chấp nhận được nếu loading hiện dưới 1 giây) |
| Mỗi vị trí chỉ hiện 1 ad | Hiện loading rồi hiện 2 view ad liên tiếp. Không phải lỗi policy nhưng làm sai thống kê của MKT: **bug mức High** |

**Vì sao có quy định loading?** Nếu khung native trống rồi ad đột ngột chen vào, nội dung bên dưới bị đẩy xuống, người dùng đang định bấm nút khác lại **bấm nhầm vào quảng cáo**. Google coi đây là click không hợp lệ. Giữ chỗ bằng loading cùng kích thước thì bố cục không nhảy.

### 7.2. File cần tạo

```
res/drawable/bg_native_ad.xml          ← nền khung ad (khác nền app)
res/drawable/bg_native_ad_label.xml    ← nền nhãn "Ad"
res/drawable/bg_native_skeleton.xml    ← khối xám cho layout loading
res/layout/native_ad_medium.xml        ← ad thật
res/layout/native_loading_medium.xml   ← loading, CÙNG khung với ad thật
core/ads/NativeAdBinder.kt             ← đổ dữ liệu vào ad thật
```

### 7.3. Drawable

**`bg_native_ad.xml`:** nền khung ad. App của bạn nền tối, nên ad dùng nền **sáng** để khác hẳn (quy định 2).

```xml
<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="#F2F5FA" />
    <corners android:radius="12dp" />
    <stroke android:width="1dp" android:color="#D5DCE8" />
</shape>
```

**`bg_native_ad_label.xml`:** nền nhãn "Ad", màu đậm nổi trên nền sáng (quy định 4).

```xml
<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="#F5A623" />
    <corners android:radius="4dp" />
</shape>
```

**`bg_native_skeleton.xml`:** khối xám giả nội dung trong layout loading.

```xml
<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="#DDE3EC" />
    <corners android:radius="6dp" />
</shape>
```

Màu lấy theo Figma nếu đã có thiết kế. Chỉ cần đảm bảo **nền ad khác nền app** và **nhãn Ad nổi bật**.

### 7.4. Layout ad thật: `res/layout/native_ad_medium.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<com.google.android.gms.ads.nativead.NativeAdView
    xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:background="@drawable/bg_native_ad">

    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:orientation="vertical"
        android:padding="10dp">

        <!-- Hàng trên: nhãn Ad + icon + tiêu đề -->
        <LinearLayout
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:gravity="center_vertical"
            android:orientation="horizontal">

            <!-- (4) Nhãn Ad: tối thiểu 16dp, màu nổi -->
            <TextView
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:minWidth="22dp"
                android:minHeight="16dp"
                android:gravity="center"
                android:paddingHorizontal="4dp"
                android:background="@drawable/bg_native_ad_label"
                android:text="Ad"
                android:textColor="#FFFFFF"
                android:textSize="11sp"
                android:textStyle="bold" />

            <ImageView
                android:id="@+id/ad_icon"
                android:layout_width="36dp"
                android:layout_height="36dp"
                android:layout_marginStart="8dp" />

            <!-- (5) Tiêu đề 1 dòng, dài thì "…"
                 (3) marginEnd 20dp: chừa góc phải trên cho chữ i (AdChoices) -->
            <TextView
                android:id="@+id/ad_headline"
                android:layout_width="0dp"
                android:layout_height="wrap_content"
                android:layout_weight="1"
                android:layout_marginStart="8dp"
                android:layout_marginEnd="20dp"
                android:maxLines="1"
                android:ellipsize="end"
                android:textAlignment="viewStart"
                android:textColor="#1A1A1A"
                android:textSize="14sp"
                android:textStyle="bold" />
        </LinearLayout>

        <TextView
            android:id="@+id/ad_body"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginTop="6dp"
            android:maxLines="2"
            android:ellipsize="end"
            android:textAlignment="viewStart"
            android:textColor="#4A4A4A"
            android:textSize="12sp" />

        <!-- (7) MediaView: tối thiểu 120x120dp -->
        <com.google.android.gms.ads.nativead.MediaView
            android:id="@+id/ad_media"
            android:layout_width="match_parent"
            android:layout_height="140dp"
            android:minHeight="120dp"
            android:layout_marginTop="8dp" />

        <Button
            android:id="@+id/ad_call_to_action"
            android:layout_width="match_parent"
            android:layout_height="44dp"
            android:layout_marginTop="8dp"
            android:textAllCaps="false" />
    </LinearLayout>
</com.google.android.gms.ads.nativead.NativeAdView>
```

Giải thích theo từng quy định:
- **(1) Không cắt, không đè, đúng RTL:**
  - Mọi khoảng cách dùng `marginStart`/`marginEnd`/`paddingHorizontal`, không dùng `Left`/`Right`. Khi đổi sang tiếng Ả Rập, Android tự lật trái/phải, bố cục vẫn đúng.
  - `textAlignment="viewStart"`: chữ căn theo hướng đọc của ngôn ngữ.
  - Body tối đa 2 dòng, tiêu đề 1 dòng, nên chữ dài không đẩy vỡ bố cục.
- **(2) Nền khác app:** nền đặt trên **`NativeAdView`** (khung ngoài cùng). Như vậy chữ i của SDK cũng nằm trong vùng nền này, đúng quy định 3.
- **(3) Chữ i trong khung:** SDK tự vẽ chữ i **bên trong `NativeAdView`**. Ta ép nó về góc phải trên bằng `ADCHOICES_TOP_RIGHT` (đã có trong `requestNative`), và cho tiêu đề `marginEnd="20dp"` để chữ dài không chạy vào dưới chữ i. **Không đặt view nào của mình ở góc phải trên.** Theo checklist, điểm này chỉ kiểm tra được chính xác trên ad thật.
- **(4) Nhãn Ad:** `minWidth="22dp"` và `minHeight="16dp"` đảm bảo luôn ≥ 15px kể cả trên máy màn nhỏ. Màu cam đậm, chữ trắng in đậm nên nổi trên nền sáng.
- **(5) Tiêu đề:** `maxLines="1"` + `ellipsize="end"`: dài quá thì hiện `…`. Checklist cho phép cắt nên không cần tự đếm 25 ký tự.
- **(7) MediaView:** rộng `match_parent` (luôn > 120dp), cao 140dp, khóa tối thiểu 120dp.

### 7.5. Layout loading: `res/layout/native_loading_medium.xml`

**Nguyên tắc:** **cùng khung, cùng padding, cùng chiều cao từng phần** với ad thật. Chỉ thay nội dung bằng khối xám. Nhờ vậy loading và ad thật gần như bằng nhau (≥ 3/4), lúc thay không bị nhảy bố cục.

```xml
<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:background="@drawable/bg_native_ad"
    android:orientation="vertical"
    android:padding="10dp">

    <!-- Hàng trên: nhãn Ad + ô icon + vạch tiêu đề -->
    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:gravity="center_vertical"
        android:orientation="horizontal">

        <TextView
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:minWidth="22dp"
            android:minHeight="16dp"
            android:gravity="center"
            android:paddingHorizontal="4dp"
            android:background="@drawable/bg_native_ad_label"
            android:text="Ad"
            android:textColor="#FFFFFF"
            android:textSize="11sp"
            android:textStyle="bold" />

        <View
            android:layout_width="36dp"
            android:layout_height="36dp"
            android:layout_marginStart="8dp"
            android:background="@drawable/bg_native_skeleton" />

        <View
            android:layout_width="0dp"
            android:layout_height="14dp"
            android:layout_weight="1"
            android:layout_marginStart="8dp"
            android:layout_marginEnd="20dp"
            android:background="@drawable/bg_native_skeleton" />
    </LinearLayout>

    <!-- Vạch body (giả 2 dòng) -->
    <View
        android:layout_width="match_parent"
        android:layout_height="12dp"
        android:layout_marginTop="8dp"
        android:background="@drawable/bg_native_skeleton" />

    <View
        android:layout_width="match_parent"
        android:layout_height="12dp"
        android:layout_marginTop="4dp"
        android:layout_marginEnd="60dp"
        android:background="@drawable/bg_native_skeleton" />

    <!-- Ô media: CÙNG 140dp với MediaView -->
    <FrameLayout
        android:layout_width="match_parent"
        android:layout_height="140dp"
        android:layout_marginTop="8dp"
        android:background="@drawable/bg_native_skeleton">

        <TextView
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:layout_gravity="center"
            android:text="@string/ad_loading"
            android:textColor="#8A94A6"
            android:textSize="12sp" />
    </FrameLayout>

    <!-- Nút: CÙNG 44dp với nút CTA -->
    <View
        android:layout_width="match_parent"
        android:layout_height="44dp"
        android:layout_marginTop="8dp"
        android:background="@drawable/bg_native_skeleton" />
</LinearLayout>
```

Thêm vào `strings.xml`:

```xml
<string name="ad_loading">Loading ad…</string>
```

So sánh để thấy hai layout cùng khung:

| Phần | Ad thật | Loading |
|---|---|---|
| Nền, padding | `bg_native_ad`, 10dp | `bg_native_ad`, 10dp |
| Hàng trên | Nhãn Ad + icon 36dp + tiêu đề | Nhãn Ad + ô 36dp + vạch xám |
| Body | Tối đa 2 dòng | 2 vạch xám |
| Media | 140dp | 140dp |
| Nút | 44dp | 44dp |

> 💡 Muốn có hiệu ứng "lấp lánh" (shimmer) như nhiều app khác thì sau này thêm thư viện Shimmer của Facebook và bọc layout loading trong `ShimmerFrameLayout`. Không bắt buộc, khối xám tĩnh đã đạt checklist.

### 7.6. Khung chứa native trong màn hình: giữ chỗ ngay từ đầu

Để loading **có mặt ngay từ khung hình đầu tiên** (không "bất thình lình xuất hiện"), `include` sẵn layout loading vào khung trong XML của màn:

```xml
<FrameLayout
    android:id="@+id/adContainer"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:layout_marginTop="16dp">

    <include layout="@layout/native_loading_medium" />
</FrameLayout>
```

- Khung **không** để `gone`. Mở màn là đã thấy loading ở đúng vị trí.
- `AdsManager.loadNative` thấy khung đã có con (`childCount > 0`) nên không inflate loading lần nữa. Load xong thì thay bằng ad thật. Lỗi thì ẩn khung.
- Bonus: trong màn Preview của Android Studio cũng thấy được vị trí ad.

### 7.7. `NativeAdBinder.kt`

Giữ nguyên như bản trước. Việc cắt tiêu đề, giới hạn dòng đã nằm ở XML.

```kotlin
package com.example.flashlight.core.ads

import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import com.example.flashlight.R
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView

object NativeAdBinder {

    fun bind(ad: NativeAd, adView: NativeAdView) {
        val headline = adView.findViewById<TextView>(R.id.ad_headline)
        val body = adView.findViewById<TextView?>(R.id.ad_body)
        val media = adView.findViewById<MediaView?>(R.id.ad_media)
        val icon = adView.findViewById<ImageView?>(R.id.ad_icon)
        val cta = adView.findViewById<Button?>(R.id.ad_call_to_action)

        // 1) ĐĂNG KÝ view với SDK (để SDK tự xử lý click + đo hiển thị)
        adView.headlineView = headline
        adView.bodyView = body
        adView.mediaView = media
        adView.iconView = icon
        adView.callToActionView = cta

        // 2) ĐỔ dữ liệu. Asset nào null thì ẩn
        headline.text = ad.headline
        body?.apply {
            text = ad.body
            visibility = if (ad.body == null) View.GONE else View.VISIBLE
        }
        media?.mediaContent = ad.mediaContent
        icon?.apply {
            setImageDrawable(ad.icon?.drawable)
            visibility = if (ad.icon == null) View.GONE else View.VISIBLE
        }
        cta?.apply {
            text = ad.callToAction
            visibility = if (ad.callToAction == null) View.GONE else View.VISIBLE
        }

        // 3) GẮN ad vào view. Bước cuối, bắt buộc
        adView.setNativeAd(ad)
    }
}
```

**Ba bước luôn theo đúng thứ tự: đăng ký, đổ dữ liệu, `setNativeAd`.**

> ⚠️ **Không tự `setOnClickListener`** cho các view này (tài liệu mục 07). SDK đã tự xử lý click.

> ⚠️ Khi `ad.icon == null` mà ẩn icon thì tiêu đề dịch sang trái một chút. Điều này bình thường, không vỡ bố cục. **Không ẩn MediaView**: nếu ẩn, ad thật sẽ thấp hơn loading rất nhiều.

### 7.8. Cách test checklist

| Quy định | Cách kiểm tra |
|---|---|
| (1) RTL | Bật **Tùy chọn nhà phát triển → Force RTL layout direction** (Buộc hướng bố cục từ phải sang trái), mở lại màn: nhãn Ad sang phải, chữ căn phải, không có gì đè nhau |
| (2) Nền | Nhìn bằng mắt: khung ad tách biệt rõ với nền app |
| (3) Chữ i | Test ad thường hiện chữ i ở góc phải trên. Checklist ghi chỉ kiểm tra chính xác được trên ad thật, khi đó báo QA kiểm tra |
| (4) Nhãn Ad | **Developer options → Show layout bounds**: nhãn không nhỏ hơn khung 16dp |
| (5) Tiêu đề | Tiêu đề dài kết thúc bằng `…`, không xuống dòng |
| (7) MediaView | Show layout bounds: ô media ≥ 120dp chiều cao |
| Loading | Mở màn: thấy loading **ngay**, cùng vị trí và gần bằng kích thước ad thật. Bật mạng chậm (emulator → **Extended controls → Cellular → Network type: EDGE**) để nhìn rõ |
| Không 2 ad liên tiếp | Logcat chỉ có **một** lần load cho mỗi khung, ad không bị thay lần 2 khi ở yên trong màn |

---

## Bước 8 — `AdRevenueTracker.kt`

### Vì sao cần?

Tài liệu mục 10, phần ILRD (Impression-level ad revenue): mỗi lần quảng cáo hiển thị, SDK báo lại **lần đó kiếm được bao nhiêu tiền**. Team dùng số này để tính ARPDAU và so sánh hiệu quả giữa các vị trí.

```kotlin
package com.example.flashlight.core.ads

import android.util.Log
import com.google.android.gms.ads.OnPaidEventListener
import com.google.android.gms.ads.ResponseInfo

object AdRevenueTracker {

    fun listener(placement: AdPlacement, responseInfo: () -> ResponseInfo?) =
        OnPaidEventListener { value ->
            val revenue = value.valueMicros / 1_000_000.0
            val source = responseInfo()?.loadedAdapterResponseInfo?.adSourceName ?: "unknown"
            Log.d(
                "AdRevenue",
                "placement=${placement.key} format=${placement.format} " +
                    "revenue=$revenue ${value.currencyCode} precision=${value.precisionType} source=$source"
            )
            // TODO: gửi lên Firebase Analytics / MMP khi team chốt schema
        }
}
```

**Giải thích:**
- **`valueMicros`** là phần triệu. Ví dụ `1500` micros = 0.0015 đơn vị tiền tệ. Tiền tệ **không mặc định là USD**, phải đọc `currencyCode`.
- **Gắn listener ngay sau khi load, trước khi show.** Trong `AdsManager` đã gắn sẵn ở mọi chỗ.
- **`responseInfo: () -> ResponseInfo?` là một lambda** để lấy thông tin **tại thời điểm có doanh thu**, không phải lúc tạo listener.
- Với test ads, giá trị thường là 0. Điều đó bình thường, mục đích chỉ là kiểm tra luồng chạy đúng.

---

## Bước 9 — Gắn vào từng màn theo kịch bản

### 9.1. `App.kt`: bỏ init cũ

**Xóa** đoạn này:

```kotlin
// ❌ XÓA: init chuyển sang AdsManager.initOnce
CoroutineScope(Dispatchers.IO).launch {
    MobileAds.initialize(this@App) { ... }
}
```

**Vì sao?**
- `AdsManager.initOnce` đảm bảo chỉ init **một lần** và cho biết **lúc nào init xong**, để load quảng cáo đúng lúc.
- Sau này thêm consent (Phụ lục), tài liệu yêu cầu consent xong mới init. Consent cần Activity để hiện form, mà `App.onCreate` lại chạy trước mọi Activity. Vì vậy chuyển init sang màn đầu tiên ngay từ bây giờ, sau này chỉ cần chèn thêm consent phía trước.

### 9.2. Màn đầu tiên (hiện là `HomeActivity`, sau này có Splash thì chuyển sang Splash)

```kotlin
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = ActivityHomeBinding.inflate(layoutInflater)
    setContentView(binding.root)

    // --- Bước A: init → load (sau này chèn consent phía trước, xem Phụ lục) ---
    AdsManager.initOnce(this) {
        AdsManager.loadBanner(this, binding.bannerContainer, AdPlacement.BANNER_ALL)
        AdsManager.preloadInter(this, AdPlacement.INTER_HOME)
    }

    // --- Bước B: kịch bản "inter_home: click vào các tính năng" ---
    binding.btnPlayNow.setOnClickListener {
        AdsManager.showInterThen(this, AdPlacement.INTER_HOME) { openLed() }
    }
    // Tương tự cho Flashlight, Screenlight, Flash Alert, Edge Lighting, Camera:
    // binding.btnEdge.setOnClickListener {
    //     AdsManager.showInterThen(this, AdPlacement.INTER_HOME) { openEdge() }
    // }
}

// ❌ XÓA hàm setupBanner(), bannerWidthDp(), và các dòng adView?.pause()/resume()/destroy()
//    trong onPause/onResume/onDestroy: AdsManager đã tự lo.
```

**Chú ý `bannerContainer` trong `activity_home.xml`:** để `visibility` là `visible` (mặc định) với `minHeight="50dp"`. **Đừng để `gone`**, vì khi đó `container.width = 0` và banner không load. `AdsManager` sẽ tự ẩn container nếu load lỗi.

### 9.3. Màn LED: `native_custom` + `banner_all`

Theo sheet: *native_custom hiển thị xen kẽ giữa Font Size và Text (LED)*. Vậy `adContainer` bạn đã thêm trong `activity_led.xml` **nên dùng native** chứ không phải inline banner như lúc trước mình hướng dẫn.

Và theo sheet: banner_all không hiện ở *"màn có native dưới"*. Màn LED đã có native ở giữa chứ không phải ở dưới, nên vẫn có thể có banner. **Hỏi lại lead** cho chắc, vì sheet không ghi rõ trường hợp này.

```kotlin
// LedActivity.onCreate
AdsManager.loadNative(this, binding.adContainer, AdPlacement.NATIVE_CUSTOM)
AdsManager.preloadInter(this, AdPlacement.INTER_BACK)   // chuẩn bị cho màn Play LED

binding.btnFullscreen.setOnClickListener {
    // Kịch bản KHÔNG có inter khi đi từ LED sang Play LED → mở thẳng
    startActivity(Intent(this, LedPlayActivity::class.java))
}
```

> ⚠️ **Sửa lại hướng dẫn cũ:** lúc trước mình bảo gắn inter ở nút `btnFullscreen` (LED sang Play LED). Theo sheet thì **không có** inter ở chỗ này. Inter nằm ở chiều **ngược lại**: bấm Cancel từ Play LED quay ra (`inter_back`).

Đổi `adContainer` trong `activity_led.xml` thành khung **có sẵn loading** (checklist Native: loading phải có mặt ngay từ đầu, xem Bước 7.6):

```xml
<FrameLayout
    android:id="@+id/adContainer"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:layout_marginTop="16dp">

    <include layout="@layout/native_loading_medium" />
</FrameLayout>
```

⚠️ **Không** để khung `gone` lúc đầu. Nếu để `gone`, ad sẽ "bất thình lình" chen vào, vi phạm checklist của công ty.

### 9.4. Màn Play LED / Play ScreenLight: `inter_back`

Kịch bản: *inter hiển thị khi user click Cancel từ màn Play Led và Play ScreenLight*.

```kotlin
// LedPlayActivity.onCreate
binding.btnCancel.setOnClickListener { exitWithAd() }

// Bấm nút Back của hệ thống cũng tính là thoát
onBackPressedDispatcher.addCallback(this) { exitWithAd() }

private fun exitWithAd() {
    AdsManager.showInterThen(this, AdPlacement.INTER_BACK) { finish() }
}
```

> `onBackPressedDispatcher.addCallback(this) { }` là cách mới thay cho `onBackPressed()` (đã deprecated). Cần import `androidx.activity.addCallback`.

### 9.5. Màn Edge Lighting: Reward

Kịch bản có 2 kiểu khóa khác nhau:

| Kiểu | Mở khóa | Lưu ở đâu |
|---|---|---|
| Nút **Apply** (có icon ads) | Xem quảng cáo được dùng **1 lần**, lần sau khóa lại | Không lưu, chỉ chạy hàm apply |
| **Style thứ 3 trở đi** mỗi danh mục (border, run style) | Xem quảng cáo một lần là mở **vĩnh viễn** | Lưu vào **DataStore** (ví dụ set `unlockedStyleIds`) |

```kotlin
// EdgeActivity.onCreate
AdsManager.preloadRewarded(this, AdPlacement.REWARD_FUNCTION)

binding.btnApply.setOnClickListener {
    AdsManager.showRewarded(
        activity = this,
        placement = AdPlacement.REWARD_FUNCTION,
        onRewarded = { applyEdgeLighting() },     // xem đủ → apply 1 lần
        onUnavailable = {
            Toast.makeText(this, "Chưa có quảng cáo, thử lại sau", Toast.LENGTH_SHORT).show()
        },
    )
}

// Style bị khóa:
private fun onLockedStyleClick(styleId: Int) {
    AdsManager.showRewarded(
        activity = this,
        placement = AdPlacement.REWARD_FUNCTION,
        onRewarded = { viewModel.unlockStyleForever(styleId) },  // ghi DataStore
        onUnavailable = { /* toast */ },
    )
}
```

**Idempotent** (tài liệu mục 06): `unlockStyleForever` ghi vào một **Set**. Gọi 2 lần với cùng id thì kết quả vẫn y như gọi 1 lần, không bị cộng trùng.

> Lưu ý kịch bản: *"không hiển thị ở màn pop up"*. Đừng gọi reward khi đang mở dialog. Đóng dialog trước rồi mới show.

### 9.6. Màn Setting

Kịch bản: banner_all **không** hiện ở màn Setting, nên màn này **không gọi gì** của `AdsManager`.

(Nút "Quyền riêng tư" cho consent sẽ thêm khi làm Phụ lục.)

### 9.7. Các màn khác (chỉ cần banner)

```kotlin
AdsManager.loadBanner(this, binding.bannerContainer, AdPlacement.BANNER_ALL)
```

Chỉ một dòng. Không cần viết `onPause`/`onResume`/`onDestroy`.

---

## Bước 10 — Kiểm thử

### 10.1. Lọc Logcat

Trong Android Studio, mở Logcat và lọc theo: `tag:Ads | tag:AdRevenue`

Luồng log mong đợi khi mở app:

```
D/Ads: SDK khởi động xong
D/Ads: inter_home loaded
D/AdRevenue: placement=banner_all format=BANNER revenue=0.0 USD ...
```

### 10.2. Checklist kiểm tra

**Banner**
- [ ] Banner có chữ **"Test Ad"**.
- [ ] Xoay ngang và dọc, màn nhỏ, có navigation bar: banner không bị che, không tràn.
- [ ] Bật chế độ máy bay rồi mở lại màn: container tự ẩn, app không crash.

**Interstitial**
- [ ] Bấm Play Now thì inter hiện, đóng inter thì vào màn LED.
- [ ] Quay lại bấm tiếp trong vòng 30 giây: **không** có inter, vào thẳng màn LED, Logcat ghi `skip inter_home: chưa đủ interval`.
- [ ] Muốn test nhanh thì đặt `AdConfig.overrideForDebug(AdConfig.KEY_INTERVAL_INTER, 5_000L)` trong `onCreate` (nhớ xóa sau khi test).
- [ ] Bấm 2 lần thật nhanh: chỉ một inter, chỉ mở một màn LED.
- [ ] Bật chế độ máy bay: bấm nút vẫn vào màn LED ngay.

**Tắt toàn bộ ads**
- [ ] `AdConfig.overrideForDebug(AdConfig.KEY_CONFIG_ADS, false)`: không có bất kỳ quảng cáo nào, app chạy bình thường.

**Rewarded**
- [ ] Xem hết thì nhận thưởng **đúng 1 lần**.
- [ ] Tắt sớm thì **không** được thưởng.
- [ ] Mất mạng thì hiện toast, không mất gì.

**Native** (chi tiết ở Bước 7.8)
- [ ] Mở màn: loading hiện **ngay**, đúng vị trí, gần bằng kích thước ad thật.
- [ ] Load xong: loading được thay bằng ad, bố cục không nhảy, **không** đổi sang ad thứ hai.
- [ ] Nền ad khác nền app; nhãn "Ad" nổi bật (≥ 16dp); chữ i nằm trong khung; tiêu đề dài có `…`; MediaView ≥ 120dp.
- [ ] Bật Force RTL: bố cục lật đúng, không đè nhau.
- [ ] Chế độ máy bay: loading biến mất, khung ẩn.
- [ ] Thoát màn rồi vào lại nhiều lần: RAM không tăng mãi (kiểm tra bằng Profiler).

### 10.3. Ad Inspector

Công cụ của Google giúp xem từng Ad Unit load ra sao. Chỉ để test, **xóa nút này trước khi phát hành**:

```kotlin
binding.btnDebugAds.setOnClickListener {
    MobileAds.openAdInspector(this) { error ->
        error?.let { Log.w("Ads", "Inspector: ${it.message}") }
    }
}
```

---

## 11. Lỗi thường gặp

| Triệu chứng | Nguyên nhân | Cách sửa |
|---|---|---|
| Crash ngay khi mở app, log có `APPLICATION_ID` | Thiếu `meta-data` App ID hoặc gõ sai | Kiểm tra Bước 2 |
| Banner không bao giờ hiện, không có log lỗi | Container đang `GONE` nên `width = 0` và `post` thoát sớm | Để container `visible` với `minHeight="50dp"` |
| `onAdFailedToLoad` code **3** (No fill) | Không có quảng cáo phù hợp | Với test ID thì hiếm gặp: kiểm tra mạng và kiểm tra có đang dùng đúng test ID không |
| Không có quảng cáo nào, Logcat có `skip ...: ads đang tắt` | `config_ads` = false | Kiểm tra `AdConfig.adsEnabled`, xóa dòng `overrideForDebug` nếu còn |
| Inter load được nhưng không bao giờ show | Interval, lock, hoặc Activity chưa RESUMED | Đọc dòng `skip inter_xxx: <lý do>` trong Logcat |
| `ClassCastException ... NativeAdView` | Root layout native không phải `NativeAdView` | Sửa root của `native_ad_medium.xml` |
| Doanh thu luôn = 0 | Đang dùng test ads | Bình thường |

---

## 12. Bảng đối chiếu sheet "Kb ads" ↔ code

| Sheet: màn | Ad Unit Name | Gọi hàm nào | Ở đâu |
|---|---|---|---|
| Home | `inter_home` | `showInterThen(this, INTER_HOME) { openXxx() }` | Mọi nút vào tính năng (Flashlight, Screenlight, LED, Flash Alert, Edge, Camera) |
| Play LED, Play ScreenLight | `inter_back` | `showInterThen(this, INTER_BACK) { finish() }` | Nút Cancel và nút Back |
| Flash Alert | `inter_back` | như trên | Back ở cuối luồng Incoming Calls / SMS / Notification |
| All | `banner_all` | `loadBanner(this, container, BANNER_ALL)` | Mọi màn **trừ** Setting, màn có native ở dưới, màn có collapse |
| LED, ScreenLight, Flash | `native_custom` | `loadNative(this, container, NATIVE_CUSTOM)` | Giữa Font Size và Text (LED), giữa Brightness và Color (ScreenLight), dưới các mode (Flashlight) |
| Edge Lighting | `reward_function` | `showRewarded(...)` | Nút Apply và các style bị khóa |
| Language | `native_language_select_2f` → `native_language_select` | `loadNative(..., NATIVE_LANGUAGE_SELECT_2F, fallback = NATIVE_LANGUAGE_SELECT)` | Khi người dùng chọn ngôn ngữ |
| Setting | không có | không gọi gì | Kịch bản không đặt banner ở màn Setting |

### Phần chưa có trong hướng dẫn này (bài sau)

- ~~App Open~~ → **đã có**: xem file **`BUOC_APP_OPEN_VIET_TAY.md`**.
- **Splash** (`inter_splash` + timeout 25s + dòng chữ "This action may contain advertising").
- **Native full** giữa các màn onboarding (nút X đếm ngược theo config).
- **Native collapse** ở màn Edge (tắt thì 15s sau reload).
- **`native_full_after_inter`** hiện ngay sau inter.
- **Nối Firebase Remote Config** thật.

---

## Thứ tự làm đề xuất

1. Bước 1, 2 (Gradle, Manifest), Sync, chạy thử: app không crash.
2. `AdIds.kt`, `AdConfig.kt`: compile được.
3. `AdRevenueTracker.kt` + phần 6.0, 6.1, 6.2 của `AdsManager`: banner Home chạy, xóa init trong `App.kt` và code banner cũ.
4. Phần 6.3: chuyển `inter_home` sang `AdsManager`, **xóa `InterAds.kt`**.
5. `inter_back` ở Play LED.
6. Bước 7 (layout ad + loading) rồi phần 6.5: `native_custom` ở màn LED.
7. Phần 6.4: Reward ở Edge.
8. Chạy hết checklist ở Bước 10.
9. Khi làm màn Splash: làm Phụ lục (consent).

Mỗi bước nên **commit một lần**, để nếu bước sau hỏng thì dễ quay lại.

---

## Phụ lục — `ConsentManager.kt` (UMP)

> ⏳ **Làm phần này khi làm tới màn Splash.** Khi làm, phải thêm 3 việc:
> 1. Bỏ comment dòng UMP trong Gradle (Bước 1.1), rồi Sync.
> 2. Tạo file `ConsentManager.kt` như bên dưới.
> 3. Sửa `AdsManager.canRequest` và màn đầu tiên như ở [cuối phụ lục](#gắn-consent-vào-app).

### UMP là gì và vì sao phải có?

Luật GDPR (châu Âu) bắt buộc app **hỏi người dùng có đồng ý** cho quảng cáo dùng dữ liệu cá nhân không. Google cung cấp **UMP (User Messaging Platform)** để làm việc này. UMP tự biết người dùng ở đâu:
- **Ở EU/UK:** hiện form hỏi (lần đầu).
- **Ở Việt Nam và nơi khác:** thường không cần hỏi, UMP báo xong ngay, không hiện gì.

Quy tắc của tài liệu công ty: **xong consent rồi mới init SDK và request quảng cáo.**

### 3 hàm UMP cần hiểu

| Hàm | Việc nó làm |
|---|---|
| `requestConsentInfoUpdate(...)` | Hỏi server Google: "người dùng này có cần consent không, đã consent chưa?" |
| `loadAndShowConsentFormIfRequired(...)` | Nếu cần thì hiện form. Không cần thì gọi callback luôn |
| `canRequestAds()` | `true` nghĩa là được phép request quảng cáo |

### Tạo file `core/ads/ConsentManager.kt`

```kotlin
package com.example.flashlight.core.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

object ConsentManager {

    private const val TAG = "Ads"

    private fun info(context: Context): ConsentInformation =
        UserMessagingPlatform.getConsentInformation(context)

    fun canRequestAds(context: Context): Boolean = info(context).canRequestAds()

    /** Gọi 1 lần ở màn ĐẦU TIÊN. Cần Activity vì form phải hiện lên màn */
    fun gather(activity: Activity, onDone: (canRequestAds: Boolean) -> Unit) {
        // Đang học: LUÔN giả lập EEA để thấy form.
        // Khi phát hành app thật phải bỏ setConsentDebugSettings.
        val params = ConsentRequestParameters.Builder()
            .setConsentDebugSettings(debugSettings(activity))
            .build()

        val consentInfo = info(activity)
        consentInfo.requestConsentInfoUpdate(
            activity,
            params,
            {   // ✅ cập nhật thành công
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    formError?.let { Log.w(TAG, "Consent form: ${it.errorCode} ${it.message}") }
                    onDone(consentInfo.canRequestAds())
                }
            },
            { requestError ->   // ❌ lỗi (mất mạng...) → dùng trạng thái lần trước, KHÔNG chặn app
                Log.w(TAG, "Consent update lỗi: ${requestError.errorCode} ${requestError.message}")
                onDone(consentInfo.canRequestAds())
            }
        )
    }

    /** Giả lập đang ở EU để form hiện ra khi test */
    private fun debugSettings(activity: Activity) =
        ConsentDebugSettings.Builder(activity)
            .setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
            // Máy thật: dán mã hash lấy từ Logcat (emulator thì không cần)
            // .addTestDeviceHashedId("MA_HASH_TU_LOGCAT")
            .build()

    // ===== Cho nút "Quyền riêng tư" trong màn Setting =====
    fun isPrivacyOptionsRequired(context: Context): Boolean =
        info(context).privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity, onDone: () -> Unit = {}) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            formError?.let { Log.w(TAG, "Privacy form: ${it.message}") }
            onDone()
        }
    }

    /** CHỈ khi test: xóa lựa chọn cũ để lần mở sau form hiện lại */
    fun resetForTesting(context: Context) {
        info(context).reset()
    }
}
```

### Giải thích những chỗ dễ thắc mắc

**1. Vì sao lỗi thì vẫn gọi `onDone(...)`?**
Nguyên tắc số 2: lỗi quảng cáo không được chặn app. Mất mạng thì vẫn cho người dùng vào app. Còn có được load quảng cáo hay không thì dựa vào lựa chọn họ đã đưa ra lần trước.

**2. `DEBUG_GEOGRAPHY_EEA` để làm gì?**
Bạn đang ở Việt Nam nên bình thường form không bao giờ hiện, và bạn không test được. Dòng này **giả lập** máy bạn đang ở châu Âu để form hiện ra. Khi phát hành app thật phải **bỏ** dòng `setConsentDebugSettings`, nếu không người dùng ở mọi nơi đều bị coi là ở châu Âu.

**3. Emulator và máy thật khác nhau thế nào?**
- **Emulator** mặc định đã là test device, không cần làm gì thêm.
- **Máy thật:** chạy app một lần, mở Logcat, tìm dòng có chữ `addTestDeviceHashedId("...")`. Copy mã trong ngoặc, dán vào chỗ comment rồi bỏ comment.

**4. Form hiện một lần rồi không hiện nữa, muốn test lại thì sao?**
Gọi `ConsentManager.resetForTesting(this)` trước `gather(...)` (chỉ tạm thời khi test), hoặc **xóa data app** trong Settings của máy.

**5. Nút "Quyền riêng tư" là gì?**
Người dùng EU có quyền **đổi ý** sau này. Màn Setting phải có một nút để mở lại form, nhưng **chỉ hiện nút khi `isPrivacyOptionsRequired` = true**. Người dùng Việt Nam sẽ không thấy nút này.

**6. Vì sao `gather` cần Activity mà không dùng Context?**
Vì form là một giao diện, phải có màn hình để hiện lên.

### Gắn consent vào app

**1. `AdsManager.canRequest`:** thêm điều kiện đã consent.

```kotlin
fun canRequest(context: Context): Boolean =
    AdConfig.adsEnabled && ConsentManager.canRequestAds(context)
```

**2. Màn đầu tiên (Splash):** hỏi consent trước, xong mới init.

```kotlin
ConsentManager.gather(this) { canRequest ->
    if (!canRequest) return@gather
    AdsManager.initOnce(this) {
        // load / preload quảng cáo của màn này
    }
}
```

**3. Màn Setting:** nút Quyền riêng tư (tài liệu mục 03 yêu cầu).

```kotlin
binding.btnPrivacy.isVisible = ConsentManager.isPrivacyOptionsRequired(this)
binding.btnPrivacy.setOnClickListener { ConsentManager.showPrivacyOptions(this) }
```

### Kiểm thử consent
- [ ] Mở app lần đầu thì form consent hiện ra (nhờ giả lập EEA).
- [ ] Bấm "Đồng ý" thì quảng cáo hiện.
- [ ] Gọi `resetForTesting` hoặc xóa data app thì form hiện lại.
- [ ] Màn Setting có nút Quyền riêng tư (vì đang giả lập EEA).

