# Bước 6 chi tiết: Viết tay `AdsManager.kt`

> Đây là phần mở rộng của Bước 6 trong file `HUONG_DAN_ADMOB_THEO_CHUAN_CONG_TY.md`.
> Cách đọc: **đọc giải thích, gõ đoạn code nhỏ đó, đọc tiếp**. Đừng copy cả file một lần.
> Mỗi phần kết thúc bằng một **✅ Điểm kiểm tra**: build và chạy được thì mới sang phần sau.
>
> Giai đoạn học: chỉ dùng **test ID**, **chưa có consent**.

---

## Mục lục

- [Phần A — AdsManager chịu trách nhiệm gì?](#phần-a--adsmanager-chịu-trách-nhiệm-gì)
- [Phần B — Khung file](#phần-b--khung-file)
- [Phần C — `initOnce`: khởi động SDK một lần](#phần-c--initonce-khởi-động-sdk-một-lần)
- [Phần D — `loadBanner`](#phần-d--loadbanner)
- [Phần E — Fullscreen lock + Interstitial](#phần-e--fullscreen-lock--interstitial)
- [Phần F — Rewarded](#phần-f--rewarded)
- [Phần G — Native](#phần-g--native)
- [Phần H — Bảng tra các hàm của AdsManager](#phần-h--bảng-tra-các-hàm-của-adsmanager)

---

## Phần A — AdsManager chịu trách nhiệm gì?

### Câu trả lời ngắn

**Đúng: mọi việc load và hiện quảng cáo đều đi qua `AdsManager`.** Màn hình không bao giờ gọi `InterstitialAd.load(...)` hay `AdView(...)` trực tiếp.

Nhưng `AdsManager` **không tự làm mọi thứ**. Nó nhờ các file khác:

```
                    ┌──────────────────────────┐
  Màn hình  ───────►│       AdsManager         │  "Hiện inter_home rồi mở màn LED"
  (Activity)        │  init / load / show      │
                    └───┬──────┬──────┬────────┘
                        │      │      │
         hỏi ID ────────┘      │      └──────── nhờ đổ dữ liệu native
            ▼                  ▼                       ▼
        AdIds.kt          AdConfig.kt           NativeAdBinder.kt
     (placement →       (bật/tắt? interval?)   (NativeAd → View)
       test ID)
                        │
                        └──── báo doanh thu ──► AdRevenueTracker.kt
```

| Việc | Ai làm |
|---|---|
| Biết ID của từng vị trí | `AdIds.kt` |
| Biết đang bật hay tắt quảng cáo, interval bao nhiêu | `AdConfig.kt` |
| **Init SDK, load, preload, show, quản lý vòng đời, chặn hiện chồng** | **`AdsManager.kt`** |
| Đổ headline, ảnh, nút vào layout native | `NativeAdBinder.kt` |
| Ghi doanh thu | `AdRevenueTracker.kt` |
| **Quyết định LÚC NÀO hiện** (bấm nút nào, mở màn nào) | **Màn hình (Activity)**, theo kịch bản |

**Ý quan trọng nhất:** màn hình quyết định **khi nào** (ví dụ: bấm Play Now). `AdsManager` quyết định **có hiện được không và hiện thế nào** (đã load chưa, đủ 30 giây chưa, đang có quảng cáo khác không).

### Danh sách hàm sẽ viết

| Hàm | Màn hình gọi khi nào |
|---|---|
| `initOnce(context) { }` | Một lần ở màn đầu tiên |
| `loadBanner(activity, container, placement)` | `onCreate` của màn có banner |
| `preloadInter(context, placement)` | Trước khi cần, thường trong `onCreate` |
| `showInterThen(activity, placement) { next }` | Khi người dùng bấm nút chuyển màn |
| `preloadRewarded(context, placement)` | `onCreate` của màn có reward |
| `showRewarded(activity, placement, onRewarded, onUnavailable)` | Khi bấm nút có icon ads |
| `loadNative(activity, container, placement)` | `onCreate` của màn có native |

Chỉ 7 hàm. Phần còn lại là biến và hàm `private` dùng nội bộ.

---

## Phần B — Khung file

### B.1. Tạo file

Chuột phải vào package `core/ads`, chọn **New → Kotlin Class/File**, chọn **Object**, đặt tên `AdsManager`.

Android Studio sẽ sinh ra:

```kotlin
package com.example.flashlight.core.ads

object AdsManager {
}
```

### B.2. Vì sao dùng `object` mà không dùng `class`?

- `object` trong Kotlin là **singleton**: cả app chỉ có **một** AdsManager.
- Cần singleton vì quảng cáo inter **load ở màn LED** nhưng **hiện ở màn Play LED**. Nếu mỗi màn tạo một AdsManager riêng thì màn sau không thấy quảng cáo màn trước đã load.

⚠️ **Hệ quả:** `object` sống suốt vòng đời app. Nếu bạn lưu một Activity vào biến của nó, Activity đó **không bao giờ được giải phóng**, gây rò bộ nhớ. Vì vậy quy tắc là:

> **Trong `AdsManager` không bao giờ có biến kiểu `Activity`, `View` hay `AdView`.**
> Activity chỉ được truyền vào **tham số hàm**, dùng xong là thôi.

### B.3. Gõ các hằng số

Gõ vào trong `object AdsManager { }`:

```kotlin
    private const val TAG = "Ads"
```

→ Tag dùng cho Logcat. Tất cả log quảng cáo dùng chung tag này, nên lọc `tag:Ads` là thấy hết.

```kotlin
    private const val AD_EXPIRE_MS = 60 * 60 * 1000L
```

→ 1 giờ tính bằng mili giây. Google quy định inter và reward **hết hạn sau 1 giờ** kể từ lúc load. Hiện quảng cáo đã hết hạn thì không tính tiền.
→ Chữ `L` ở cuối nghĩa là kiểu `Long`, vì thời gian dạng mili giây luôn dùng `Long`.

```kotlin
    private val mainHandler = Handler(Looper.getMainLooper())
```

→ `Handler` gắn với **main thread** (luồng giao diện). Dùng để "gửi việc về main thread" khi đang ở luồng khác. Phần C sẽ dùng tới.
→ Import: `android.os.Handler`, `android.os.Looper`.

### B.4. Hàm kiểm tra "có được phép request quảng cáo không"

```kotlin
    fun canRequest(context: Context): Boolean = AdConfig.adsEnabled
```

→ Mọi hàm load đều hỏi hàm này đầu tiên. Bây giờ nó chỉ kiểm tra `config_ads` trong `AdConfig`.
→ **Vì sao tách thành hàm riêng** khi chỉ có một dòng? Vì sau này thêm consent chỉ cần sửa **đúng chỗ này** thành `AdConfig.adsEnabled && ConsentManager.canRequestAds(context)`. Cả 7 hàm tự động theo.
→ Viết dạng `= ...` (expression body) là cách viết gọn của hàm chỉ có một dòng `return`.

### B.5. Về import

Đừng gõ import bằng tay. Khi một chữ hiện màu đỏ, đặt con trỏ vào chữ đó và bấm **Alt + Enter**, chọn **Import**.

⚠️ Khi có nhiều lựa chọn, chọn đúng package:
- `AdView`, `AdRequest`, `AdSize`, `AdListener`, `LoadAdError`, `AdError`, `FullScreenContentCallback`, `MobileAds`: chọn `com.google.android.gms.ads`.
- `Lifecycle`, `DefaultLifecycleObserver`, `LifecycleOwner`: chọn `androidx.lifecycle`.

### ✅ Điểm kiểm tra B

File của bạn lúc này:

```kotlin
package com.example.flashlight.core.ads

import android.content.Context
import android.os.Handler
import android.os.Looper

object AdsManager {

    private const val TAG = "Ads"
    private const val AD_EXPIRE_MS = 60 * 60 * 1000L
    private val mainHandler = Handler(Looper.getMainLooper())

    fun canRequest(context: Context): Boolean = AdConfig.adsEnabled
}
```

Bấm **Build → Make Project**. Không lỗi thì sang Phần C.

---

## Phần C — `initOnce`: khởi động SDK một lần

### C.1. Bài toán

- `MobileAds.initialize` phải gọi **đúng một lần** trong suốt đời app.
- Nhưng màn Home có thể bị tạo lại (xoay màn hình, quay lại từ màn khác), nên `onCreate` chạy nhiều lần. Cần một cái **cờ** ghi nhớ "đã init rồi".
- Load quảng cáo **sau khi** init xong thì ổn định nhất. Nên cần một **callback** báo "xong rồi".

Tài liệu công ty (mục 03) viết:

```kotlin
object AdsInit { var started = false }
```

Ta làm giống ý đó nhưng chắc chắn hơn.

### C.2. Gõ 3 biến trạng thái

Gõ vào trong `object AdsManager`, dưới `canRequest`:

```kotlin
    private val initStarted = AtomicBoolean(false)
```

→ Cờ "đã bắt đầu init chưa".
→ **Vì sao không dùng `var started = false` như tài liệu?** Nếu 2 luồng cùng đọc `started == false` một lúc thì cả hai đều init. `AtomicBoolean` có hàm `compareAndSet` đảm bảo **chỉ một luồng thắng**. Import: `java.util.concurrent.atomic.AtomicBoolean`.

```kotlin
    @Volatile private var initialized = false
```

→ Cờ "đã init **xong** chưa". Khác với `initStarted`: bắt đầu rồi nhưng có thể chưa xong.
→ `@Volatile`: báo cho Kotlin biết biến này được đọc/ghi từ nhiều luồng, nên luôn đọc giá trị mới nhất, không đọc bản lưu tạm.

```kotlin
    private val pendingReady = mutableListOf<() -> Unit>()
```

→ Danh sách các việc **đang chờ** init xong.
→ `() -> Unit` là **kiểu hàm**: một hàm không nhận gì, không trả gì. Vậy đây là "danh sách các hàm".
→ **Vì sao cần danh sách?** Màn Home gọi `initOnce { load banner }`, ngay sau đó màn khác gọi `initOnce { preload inter }` trong khi SDK chưa init xong. Cả hai việc phải được xếp hàng chờ, không được mất việc nào.

### C.3. Gõ hàm `initOnce` từng đoạn

**Đoạn 1: chữ ký hàm**

```kotlin
    fun initOnce(context: Context, onReady: () -> Unit = {}) {

    }
```

→ `onReady: () -> Unit = {}`: tham số là một hàm, mặc định là hàm rỗng. Nhờ có giá trị mặc định nên gọi `AdsManager.initOnce(this)` không truyền gì cũng được.
→ Vì tham số cuối cùng là hàm nên khi gọi có thể viết dạng `initOnce(this) { ... }`. Đây là **trailing lambda** của Kotlin.

**Đoạn 2: nếu đã init xong thì chạy luôn**

Gõ vào trong hàm:

```kotlin
        if (initialized) {
            onReady()
            return
        }
```

→ Lần gọi thứ 2 trở đi, khi SDK đã sẵn sàng, chạy việc ngay, không phải chờ.

**Đoạn 3: chưa xong thì xếp hàng**

```kotlin
        synchronized(pendingReady) {
            pendingReady += onReady
        }
```

→ Thêm việc vào danh sách chờ.
→ `synchronized(x) { }`: trong lúc một luồng đang ở trong khối này, luồng khác **phải đợi**. Tránh 2 luồng sửa danh sách cùng lúc làm hỏng nó.

**Đoạn 4: chỉ người đầu tiên được bắt đầu init**

```kotlin
        if (!initStarted.compareAndSet(false, true)) return
```

→ `compareAndSet(false, true)` nghĩa là: "nếu đang là `false` thì đổi thành `true` và trả về `true`; nếu đã là `true` thì không đổi gì và trả về `false`".
→ Lần gọi đầu tiên: trả về `true`, đi tiếp xuống init.
→ Các lần sau: trả về `false`, `return` luôn. Việc của họ đã nằm trong `pendingReady` ở đoạn 3, sẽ được chạy khi init xong.

**Đoạn 5: init ở background**

```kotlin
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            MobileAds.initialize(appContext) {
                // đoạn 6 viết vào đây
            }
        }
```

→ `applicationContext`: Context của cả app, sống suốt đời app nên giữ không bị rò bộ nhớ. **Không truyền Activity** vào SDK.
→ `Dispatchers.IO`: chạy ở luồng nền. Google khuyên init ở background để không làm giật lúc mở app.
→ `MobileAds.initialize(context) { }`: khối `{ }` chạy khi SDK init xong.

**Đoạn 6: init xong thì về main thread và chạy các việc đang chờ**

Gõ vào trong khối `{ }` của `initialize`:

```kotlin
                mainHandler.post {
                    initialized = true
                    Log.d(TAG, "SDK khởi động xong")

                    val callbacks = synchronized(pendingReady) {
                        pendingReady.toList().also { pendingReady.clear() }
                    }
                    callbacks.forEach { it() }
                }
```

→ `mainHandler.post { }`: đưa đoạn code về **main thread**. Bắt buộc, vì load quảng cáo phải chạy trên main thread.
→ `pendingReady.toList().also { pendingReady.clear() }`: **sao chép** danh sách ra, rồi xóa danh sách gốc. Chạy trên bản sao để nếu một callback lại gọi `initOnce` cũng không bị lỗi "sửa danh sách khi đang duyệt".
→ `callbacks.forEach { it() }`: gọi lần lượt từng hàm. `it` là phần tử hiện tại (một hàm), `it()` là gọi hàm đó.

### C.4. Hàm hoàn chỉnh (để đối chiếu)

```kotlin
    private val initStarted = AtomicBoolean(false)
    @Volatile private var initialized = false
    private val pendingReady = mutableListOf<() -> Unit>()

    fun initOnce(context: Context, onReady: () -> Unit = {}) {
        if (initialized) {
            onReady()
            return
        }
        synchronized(pendingReady) {
            pendingReady += onReady
        }
        if (!initStarted.compareAndSet(false, true)) return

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

### C.5. Dùng thử

1. **Xóa** đoạn `MobileAds.initialize` trong `App.kt`.
2. Trong `HomeActivity.onCreate`, sau `setContentView`:

```kotlin
AdsManager.initOnce(this) {
    Log.d("Ads", "Home: SDK sẵn sàng")
}
```

### ✅ Điểm kiểm tra C

Chạy app, lọc Logcat `tag:Ads`. Phải thấy:

```
D/Ads: SDK khởi động xong
D/Ads: Home: SDK sẵn sàng
```

Xoay ngang màn hình (Activity bị tạo lại): chỉ thấy thêm `Home: SDK sẵn sàng`, **không** thấy `SDK khởi động xong` lần 2. Vậy là init đúng một lần.

---

## Phần D — `loadBanner`

### D.1. Bài toán

Code banner hiện tại nằm trong `HomeActivity` (`setupBanner`, `bannerWidthDp`, `adView?.pause()`...). Màn nào cần banner cũng phải copy lại. Mục tiêu:

```kotlin
// Màn hình chỉ cần 1 dòng:
AdsManager.loadBanner(this, binding.bannerContainer, AdPlacement.BANNER_ALL)
```

Hàm này phải tự làm hết: tính chiều rộng, tạo `AdView`, load, ẩn khi lỗi, và **tự pause/resume/destroy** theo vòng đời màn.

### D.2. Chữ ký hàm

```kotlin
    fun loadBanner(activity: ComponentActivity, container: FrameLayout, placement: AdPlacement) {

    }
```

→ **Vì sao `ComponentActivity` mà không phải `Activity`?** Cần `activity.lifecycle` để tự gắn vòng đời (đoạn 7). `AppCompatActivity` của bạn kế thừa `ComponentActivity`, nên truyền `this` là được.
→ `container: FrameLayout`: chính là `bannerContainer` trong XML.

### D.3. Gõ từng đoạn

**Đoạn 1: không được phép thì ẩn và thoát**

```kotlin
        if (!canRequest(activity)) {
            container.visibility = View.GONE
            return
        }
```

→ `config_ads = false` thì ẩn luôn khung banner, không để lại khoảng trống 50dp.

**Đoạn 2: chờ layout đo xong**

```kotlin
        container.post {
            // đoạn 3 → 8 viết vào đây
        }
```

→ Trong `onCreate`, view **chưa được đo** nên `container.width` bằng 0.
→ `view.post { }` đặt đoạn code vào **cuối hàng đợi** của main thread. Khi nó chạy thì layout đã đo xong và `width` có giá trị thật.
→ Đây là cách tài liệu công ty làm (mục 04).

**Đoạn 3: các guard**

Gõ vào trong `post { }`:

```kotlin
            if (activity.isFinishing || activity.isDestroyed) return@post
            if (container.width <= 0 || container.childCount > 0) return@post
```

→ `isFinishing || isDestroyed`: người dùng có thể đã thoát màn trước khi `post` kịp chạy. Tạo `AdView` cho một màn đã chết sẽ gây rò bộ nhớ.
→ `width <= 0`: container đang `GONE` thì không đo được. Xem lỗi thường gặp ở cuối phần.
→ `childCount > 0`: container đã có banner rồi, tránh gọi 2 lần sinh ra 2 banner chồng nhau.
→ `return@post`: thoát khỏi **khối `post`**, không phải thoát khỏi hàm `loadBanner`. Trong lambda của Kotlin phải ghi rõ nhãn như vậy.

**Đoạn 4: tính chiều rộng theo dp**

```kotlin
            val density = activity.resources.displayMetrics.density
            val widthDp = (container.width / density).toInt()
```

→ `container.width` tính bằng **pixel**, mà AdMob cần **dp**. Đổi: `dp = px / density`.
→ Khác với code cũ: dùng chiều rộng của **container** chứ không phải của **màn hình**. Container có padding/margin thì banner vẫn vừa khít.

**Đoạn 5: tạo AdView**

```kotlin
            val adView = AdView(activity)
            adView.adUnitId = placement.unitId
            adView.setAdSize(AdSize.getLargeAnchoredAdaptiveBannerAdSize(activity, widthDp))
```

→ `placement.unitId`: lấy test ID banner từ `AdIds.kt`. Màn hình không cần biết ID.
→ `getLargeAnchoredAdaptiveBannerAdSize`: hàm của SDK 25. Tài liệu công ty dùng `getCurrentOrientationAnchored...`, nhưng hàm đó đã bị gạch (deprecated).
→ Phải `setAdSize` **trước** `loadAd`. Đặt sau là lỗi.

**Đoạn 6: lắng nghe kết quả load**

```kotlin
            adView.adListener = object : AdListener() {
                override fun onAdLoaded() {
                    container.visibility = View.VISIBLE
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "${placement.key} lỗi: $error")
                    container.visibility = View.GONE
                }
            }
```

→ `object : AdListener() { }`: tạo một **object ẩn danh** kế thừa `AdListener` và ghi đè 2 hàm cần dùng. `AdListener` còn các hàm khác như `onAdClicked`, `onAdOpened`, nhưng không bắt buộc ghi đè.
→ Lỗi thì **ẩn khung**: theo nguyên tắc "lỗi quảng cáo không được ảnh hưởng giao diện".
→ `$error`: `LoadAdError.toString()` đã in đủ domain, code, message và responseInfo, đúng yêu cầu tài liệu mục 10.
→ `${placement.key}`: log ra `banner_all`, nhìn là biết vị trí nào.

**Đoạn 7: doanh thu và gắn vào màn hình**

```kotlin
            adView.onPaidEventListener = AdRevenueTracker.listener(placement) { adView.responseInfo }
            container.addView(adView)
```

→ Gắn listener doanh thu **trước khi load** (tài liệu mục 10). Nếu chưa tạo `AdRevenueTracker.kt` thì tạm comment dòng này.
→ `addView`: đưa `AdView` vào khung.

**Đoạn 8: tự động theo vòng đời màn**

```kotlin
            activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onResume(owner: LifecycleOwner) {
                    adView.resume()
                }
                override fun onPause(owner: LifecycleOwner) {
                    adView.pause()
                }
                override fun onDestroy(owner: LifecycleOwner) {
                    adView.destroy()
                    container.removeAllViews()
                }
            })
```

→ `lifecycle.addObserver(...)`: đăng ký một "người theo dõi". Activity vào `onResume`/`onPause`/`onDestroy` thì người này cũng được gọi theo.
→ **Kết quả:** Activity **không cần viết** `adView?.pause()` trong `onPause` nữa. Không bao giờ quên `destroy()`.
→ **Vì sao không bị rò bộ nhớ?** Observer nằm trong `lifecycle` **của Activity**, không nằm trong `AdsManager`. Activity chết thì observer chết theo. `AdsManager` không giữ gì cả.
→ Thêm observer khi Activity đã ở trạng thái RESUMED thì Android tự gọi bù `onResume`. Gọi `resume()` trước khi load không gây hại gì.

**Đoạn 9: load**

```kotlin
            adView.loadAd(AdRequest.Builder().build())
```

→ Dòng cuối cùng, sau khi đã cài đặt xong mọi thứ.
→ **Không gọi lại hàm này ở mỗi `onResume`** (tài liệu mục 04). Banner tự làm mới nếu đã bật refresh trong AdMob.

### D.4. Hàm hoàn chỉnh (để đối chiếu)

```kotlin
    fun loadBanner(activity: ComponentActivity, container: FrameLayout, placement: AdPlacement) {
        if (!canRequest(activity)) {
            container.visibility = View.GONE
            return
        }
        container.post {
            if (activity.isFinishing || activity.isDestroyed) return@post
            if (container.width <= 0 || container.childCount > 0) return@post

            val density = activity.resources.displayMetrics.density
            val widthDp = (container.width / density).toInt()

            val adView = AdView(activity)
            adView.adUnitId = placement.unitId
            adView.setAdSize(AdSize.getLargeAnchoredAdaptiveBannerAdSize(activity, widthDp))

            adView.adListener = object : AdListener() {
                override fun onAdLoaded() {
                    container.visibility = View.VISIBLE
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "${placement.key} lỗi: $error")
                    container.visibility = View.GONE
                }
            }

            adView.onPaidEventListener = AdRevenueTracker.listener(placement) { adView.responseInfo }
            container.addView(adView)

            activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onResume(owner: LifecycleOwner) { adView.resume() }
                override fun onPause(owner: LifecycleOwner) { adView.pause() }
                override fun onDestroy(owner: LifecycleOwner) {
                    adView.destroy()
                    container.removeAllViews()
                }
            })

            adView.loadAd(AdRequest.Builder().build())
        }
    }
```

### D.5. Dùng thử và dọn code cũ

1. Trong `HomeActivity`, sửa đoạn đã viết ở Phần C:

```kotlin
AdsManager.initOnce(this) {
    AdsManager.loadBanner(this, binding.bannerContainer, AdPlacement.BANNER_ALL)
}
```

2. **Xóa** trong `HomeActivity`: biến `adView`, hàm `setupBanner()`, `bannerWidthDp()`, `destroyBanner()`, và các dòng `adView?.pause()` / `resume()` / `destroy()` trong `onPause` / `onResume` / `onDestroy`.
3. Kiểm tra `activity_home.xml`: `bannerContainer` **không** có `android:visibility="gone"`, có `android:minHeight="50dp"`.

### ✅ Điểm kiểm tra D

- Banner có chữ **"Test Ad"** hiện ở dưới màn Home.
- Xoay ngang: banner tải lại theo chiều rộng mới, không bị 2 banner chồng nhau.
- Bật chế độ máy bay rồi mở lại app: không có banner, **không còn khoảng trống**, Logcat có `banner_all lỗi: ...`.

> ❗ Banner không hiện mà **không có log gì**: gần như chắc chắn `bannerContainer` đang `GONE`, nên `width = 0` và đoạn 3 thoát sớm.

---

## Phần E — Fullscreen lock + Interstitial

### E.1. Bài toán

Kịch bản có 2 vị trí inter:
- `inter_home`: bấm vào tính năng ở Home.
- `inter_back`: bấm Cancel ở Play LED / Play ScreenLight.

Yêu cầu, gom từ tài liệu và sheet:
1. **Load trước** (preload). Lúc bấm nút mới load thì người dùng phải chờ.
2. Không có quảng cáo thì **đi tiếp luôn**, không bắt người dùng chờ.
3. Giữa 2 lần inter phải cách **30 giây**, tính từ lúc **đóng** inter trước. Áp dụng **chung** cho mọi inter.
4. Mỗi quảng cáo **chỉ hiện một lần**.
5. Quảng cáo quá **1 giờ** thì bỏ.
6. **Không hiện 2 quảng cáo toàn màn chồng nhau**, kể cả khi bấm 2 lần thật nhanh.
7. Log **lý do** không hiện.

Ta chia thành 4 mảnh: **lock → biến lưu trữ → preload → show**.

### E.2. Mảnh 1: Fullscreen lock

```kotlin
    @Volatile var isFullscreenShowing = false
        private set
```

→ Một cờ duy nhất: "đang có quảng cáo toàn màn trên màn hình".
→ Inter, Reward và App Open (sau này) **đều kiểm tra và bật cờ này**. Đây là "fullscreen lock chung" của tài liệu mục 09.
→ `private set`: bên ngoài **đọc** được (`AdsManager.isFullscreenShowing`) nhưng **không sửa** được. Chỉ `AdsManager` mới được bật/tắt.

### E.3. Mảnh 2: Biến lưu trữ

```kotlin
    private val interAds = mutableMapOf<AdPlacement, InterstitialAd>()
```

→ "Kho" chứa inter đã load xong. Khóa là vị trí, giá trị là quảng cáo.
→ Ví dụ: `{ INTER_HOME → quảngCáoA, INTER_BACK → quảngCáoB }`.
→ **Vì sao dùng `Map`?** Mỗi vị trí giữ quảng cáo riêng. `inter_home` không lấy mất quảng cáo đã chuẩn bị cho `inter_back`.

```kotlin
    private val interLoadedAt = mutableMapOf<AdPlacement, Long>()
```

→ Thời điểm load xong của từng vị trí, dùng để kiểm tra hết hạn 1 giờ.

```kotlin
    private val interLoading = mutableSetOf<AdPlacement>()
```

→ Các vị trí **đang load dở**. Tránh gọi load 2 lần cho cùng một vị trí.
→ Dùng `Set` vì chỉ cần biết "có hay không", không cần giá trị.

```kotlin
    private var lastInterClosedAt = 0L
```

→ Thời điểm người dùng **đóng** inter gần nhất. Giá trị 0 nghĩa là chưa có lần nào.
→ Chỉ có **một biến chung**, không tách theo vị trí, vì sheet ghi interval "áp dụng cho tất cả các ads inter".

### E.4. Mảnh 3: Hàm phụ `isInterFresh`

```kotlin
    private fun isInterFresh(placement: AdPlacement): Boolean {
        val loadedAt = interLoadedAt[placement] ?: return false
        val age = SystemClock.elapsedRealtime() - loadedAt
        return interAds[placement] != null && age < AD_EXPIRE_MS
    }
```

→ Trả lời câu hỏi: "vị trí này có quảng cáo **dùng được** không?" (đã load và chưa quá 1 giờ).
→ `?: return false`: toán tử Elvis. Nếu vế trái là `null` (chưa load bao giờ) thì trả về `false` luôn.
→ `SystemClock.elapsedRealtime()`: số mili giây từ lúc bật máy. **Không dùng `System.currentTimeMillis()`** vì người dùng có thể đổi giờ điện thoại, làm phép trừ sai.
→ `private`: chỉ dùng trong `AdsManager`.

### E.5. Mảnh 4: `preloadInter`, từng đoạn

**Chữ ký**

```kotlin
    fun preloadInter(context: Context, placement: AdPlacement) {

    }
```

→ Nhận `Context` chứ không cần `Activity`, vì load không cần màn hình.

**Đoạn 1: 3 lý do không load**

```kotlin
        if (!canRequest(context)) return
        if (placement in interLoading) return
        if (isInterFresh(placement)) return
```

→ Quảng cáo đang tắt, **hoặc** đang load dở, **hoặc** đã có sẵn quảng cáo còn hạn thì không load nữa.
→ `placement in interLoading` là cách viết Kotlin của `interLoading.contains(placement)`.

**Đoạn 2: đánh dấu đang load**

```kotlin
        interLoading += placement
```

**Đoạn 3: gọi load**

```kotlin
        InterstitialAd.load(
            context.applicationContext,
            placement.unitId,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                // đoạn 4 và 5 viết vào đây
            }
        )
```

→ `applicationContext`: không giữ Activity.
→ Tham số thứ 4 là callback nhận kết quả. Load mất vài giây và chạy bất đồng bộ.

**Đoạn 4: load thành công thì cất vào kho**

```kotlin
                override fun onAdLoaded(ad: InterstitialAd) {
                    interLoading -= placement
                    ad.onPaidEventListener = AdRevenueTracker.listener(placement) { ad.responseInfo }
                    interAds[placement] = ad
                    interLoadedAt[placement] = SystemClock.elapsedRealtime()
                    Log.d(TAG, "${placement.key} loaded")
                }
```

→ Bỏ khỏi danh sách "đang load", gắn listener doanh thu, cất vào kho, ghi thời điểm.
→ ⚠️ **Tuyệt đối không gọi `ad.show()` ở đây** (tài liệu mục 05). Lúc load xong, người dùng có thể đang làm việc khác. Hiện bất ngờ là vi phạm chính sách.

**Đoạn 5: load lỗi**

```kotlin
                override fun onAdFailedToLoad(error: LoadAdError) {
                    interLoading -= placement
                    interAds.remove(placement)
                    Log.w(TAG, "${placement.key} lỗi: $error")
                }
```

→ Chỉ log, **không tự load lại ngay**. Tài liệu mục 09: "Retry có backoff, không loop liên tục". Lần sau người dùng bấm nút, `showInterThen` sẽ gọi preload lại.

### E.6. Mảnh 5: `showInterThen`, từng đoạn

Đây là hàm quan trọng nhất. Tên hàm lấy đúng theo tài liệu mục 05.

**Chữ ký**

```kotlin
    fun showInterThen(activity: Activity, placement: AdPlacement, next: () -> Unit) {

    }
```

→ `next: () -> Unit`: việc phải làm **sau** quảng cáo, ví dụ mở màn LED. Là tham số cuối nên khi gọi viết được:

```kotlin
AdsManager.showInterThen(this, AdPlacement.INTER_HOME) { openLed() }
```

→ **Lời hứa của hàm này:** dù có hiện quảng cáo hay không, `next()` **luôn được gọi đúng một lần**. Chỉ có một ngoại lệ ở đoạn 1.

**Đoạn 1: chống double-click**

```kotlin
        if (isFullscreenShowing) return
```

→ Đang có quảng cáo toàn màn mà người dùng vẫn bấm được (bấm 2 lần thật nhanh trước khi quảng cáo kịp phủ màn) thì **bỏ qua cú bấm thứ 2**. Không gọi `next()`, vì nếu gọi thì màn LED sẽ mở 2 lần.

**Đoạn 2: kiểm tra Activity đã RESUMED chưa**

```kotlin
        val resumed = (activity as? LifecycleOwner)
            ?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) ?: true
```

→ RESUMED nghĩa là màn hình đang hiển thị và người dùng đang tương tác. Màn đang chạy nền mà hiện quảng cáo lên là sai (tài liệu mục 05: "kiểm tra lifecycle RESUMED").
→ `as?` là **ép kiểu an toàn**: ép được thì ra `LifecycleOwner`, không được thì ra `null`.
→ Chuỗi `?.` nối tiếp: chỗ nào `null` thì cả biểu thức là `null`, và `?: true` lấy mặc định `true`.

**Đoạn 3: tìm lý do không hiện**

```kotlin
        val now = SystemClock.elapsedRealtime()
        val skipReason = when {
            !canRequest(activity) -> "ads đang tắt"
            activity.isFinishing || activity.isDestroyed -> "activity đang đóng"
            !resumed -> "activity chưa RESUMED"
            !isInterFresh(placement) -> "chưa load hoặc hết hạn"
            lastInterClosedAt != 0L && now - lastInterClosedAt < AdConfig.interIntervalMs ->
                "chưa đủ interval ${AdConfig.interIntervalMs}ms"
            else -> null
        }
```

→ `when { }` không có đối số: kiểm tra từng điều kiện **từ trên xuống**, gặp điều kiện đúng đầu tiên thì lấy giá trị bên phải `->`.
→ Kết quả là **chuỗi lý do** nếu không được hiện, hoặc `null` nếu được hiện.
→ **Vì sao viết kiểu này thay vì nhiều `if`?** Mọi điều kiện nằm cùng một chỗ, dễ đọc, và có sẵn lý do để log. Tài liệu mục 09 yêu cầu "Log lý do skip".
→ Điều kiện interval: `lastInterClosedAt != 0L` nghĩa là đã từng đóng inter, **và** khoảng cách từ lúc đó đến giờ nhỏ hơn 30 giây.

**Đoạn 4: không hiện được thì đi tiếp luôn**

```kotlin
        if (skipReason != null) {
            Log.d(TAG, "skip ${placement.key}: $skipReason")
            preloadInter(activity, placement)
            next()
            return
        }
```

→ Log lý do, chuẩn bị quảng cáo cho lần sau, rồi gọi `next()` để **mở màn tiếp theo ngay**.
→ `preloadInter` đã tự kiểm tra "đang load / đã có", nên gọi thoải mái, không bị load trùng.

**Đoạn 5: lấy quảng cáo ra khỏi kho**

```kotlin
        val ad = interAds.remove(placement) ?: run {
            next()
            return
        }
```

→ `map.remove(key)` vừa **xóa** khỏi Map vừa **trả về** giá trị vừa xóa.
→ **Đây là chỗ "mỗi quảng cáo chỉ dùng một lần"** (tài liệu mục 05: `inter = null // chỉ sử dụng một lần`). Xóa **trước khi show**, không phải sau khi đóng như `InterAds` cũ.
→ `?: run { next(); return }`: về lý thuyết ở đoạn 3 đã kiểm tra là có quảng cáo, nhưng viết phòng hờ. Nếu `null` thì vẫn đi tiếp. Không dùng `!!`, vì `!!` gặp `null` là crash.

**Đoạn 6: khóa lại**

```kotlin
        isFullscreenShowing = true
```

→ Từ giờ mọi lệnh show khác (inter, reward, app open) đều bị chặn cho tới khi quảng cáo này đóng.

**Đoạn 7: lắng nghe quảng cáo đóng hoặc lỗi**

```kotlin
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {

            override fun onAdDismissedFullScreenContent() {
                isFullscreenShowing = false
                lastInterClosedAt = SystemClock.elapsedRealtime()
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
```

→ Phải gán callback **trước** `show()`, nếu không có thể lỡ sự kiện.
→ **Đóng quảng cáo** (`Dismissed`): mở khóa, **ghi thời điểm đóng** (interval tính từ đây), đi tiếp, load quảng cáo mới cho lần sau.
→ **Hiện lỗi** (`FailedToShow`): mở khóa, log, vẫn đi tiếp. Không ghi `lastInterClosedAt` vì người dùng chưa thực sự xem quảng cáo.
→ Cả hai nhánh đều mở khóa. **Nếu quên mở khóa ở một nhánh thì app sẽ không bao giờ hiện quảng cáo toàn màn nào nữa.**
→ Preload dùng `applicationContext` vì đoạn này có thể chạy khi Activity đã chuyển đi.

**Đoạn 8: hiện**

```kotlin
        ad.show(activity)
```

### E.7. Hàm hoàn chỉnh (để đối chiếu)

```kotlin
    // ===== Fullscreen lock =====
    @Volatile var isFullscreenShowing = false
        private set

    // ===== Interstitial =====
    private val interAds = mutableMapOf<AdPlacement, InterstitialAd>()
    private val interLoadedAt = mutableMapOf<AdPlacement, Long>()
    private val interLoading = mutableSetOf<AdPlacement>()
    private var lastInterClosedAt = 0L

    private fun isInterFresh(placement: AdPlacement): Boolean {
        val loadedAt = interLoadedAt[placement] ?: return false
        val age = SystemClock.elapsedRealtime() - loadedAt
        return interAds[placement] != null && age < AD_EXPIRE_MS
    }

    fun preloadInter(context: Context, placement: AdPlacement) {
        if (!canRequest(context)) return
        if (placement in interLoading) return
        if (isInterFresh(placement)) return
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
                    Log.w(TAG, "${placement.key} lỗi: $error")
                }
            }
        )
    }

    fun showInterThen(activity: Activity, placement: AdPlacement, next: () -> Unit) {
        if (isFullscreenShowing) return

        val resumed = (activity as? LifecycleOwner)
            ?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) ?: true

        val now = SystemClock.elapsedRealtime()
        val skipReason = when {
            !canRequest(activity) -> "ads đang tắt"
            activity.isFinishing || activity.isDestroyed -> "activity đang đóng"
            !resumed -> "activity chưa RESUMED"
            !isInterFresh(placement) -> "chưa load hoặc hết hạn"
            lastInterClosedAt != 0L && now - lastInterClosedAt < AdConfig.interIntervalMs ->
                "chưa đủ interval ${AdConfig.interIntervalMs}ms"
            else -> null
        }

        if (skipReason != null) {
            Log.d(TAG, "skip ${placement.key}: $skipReason")
            preloadInter(activity, placement)
            next()
            return
        }

        val ad = interAds.remove(placement) ?: run {
            next()
            return
        }
        isFullscreenShowing = true

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                isFullscreenShowing = false
                lastInterClosedAt = SystemClock.elapsedRealtime()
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

### E.8. Sơ đồ khi người dùng bấm Play Now

```
Bấm Play Now
   │
   ▼
isFullscreenShowing? ──yes──► bỏ qua (double-click)
   │ no
   ▼
Có lý do skip? ──yes──► log lý do → preload → next() → mở màn LED
   │ no
   ▼
Lấy ad ra khỏi kho → khóa → gắn callback → show
   │
   ▼
Người dùng đóng quảng cáo
   │
   ▼
mở khóa → ghi giờ đóng → next() → mở màn LED → preload quảng cáo mới
```

### E.9. Dùng thử và dọn code cũ

`HomeActivity`:

```kotlin
AdsManager.initOnce(this) {
    AdsManager.loadBanner(this, binding.bannerContainer, AdPlacement.BANNER_ALL)
    AdsManager.preloadInter(this, AdPlacement.INTER_HOME)
}

binding.btnPlayNow.setOnClickListener {
    AdsManager.showInterThen(this, AdPlacement.INTER_HOME) { openLed() }
}
```

**Xóa file `InterAds.kt`** và các chỗ gọi `InterAds.load` / `InterAds.showThen`.

### ✅ Điểm kiểm tra E

| Làm gì | Kết quả đúng |
|---|---|
| Mở app, đợi 3–5 giây | Logcat: `inter_home loaded` |
| Bấm Play Now | Inter "Test Ad" hiện. Đóng thì vào màn LED |
| Back về Home, bấm Play Now ngay | Không có inter, vào thẳng LED. Log: `skip inter_home: chưa đủ interval 30000ms` |
| Đợi hơn 30 giây rồi bấm | Inter hiện lại |
| Bấm Play Now 2 lần thật nhanh | Một inter, màn LED chỉ mở **một lần** |
| Chế độ máy bay, mở app, bấm | Vào LED ngay. Log: `skip inter_home: chưa load hoặc hết hạn` |

> 💡 Để test interval nhanh, tạm thêm `AdConfig.overrideForDebug(AdConfig.KEY_INTERVAL_INTER, 5_000L)` vào `onCreate` của Home. Nhớ xóa sau khi test.

---

## Phần F — Rewarded

### F.1. Khác gì Interstitial?

Cấu trúc **gần giống hệt** Phần E (kho, preload, show, lock). Chỉ khác 4 điểm:

| | Interstitial | Rewarded |
|---|---|---|
| Ai muốn xem? | App tự hiện ở điểm chuyển màn | **Người dùng tự bấm** để đổi lấy phần thưởng |
| Không có quảng cáo | Đi tiếp luôn (`next()`) | Báo cho người dùng biết (`onUnavailable()`), **không** cho phần thưởng |
| Kết quả | Một callback `next` | 3 callback: `onRewarded`, `onUnavailable`, `onClosed` |
| Interval | 30 giây | Không có, vì người dùng chủ động muốn xem |

Kịch bản Edge Lighting: bấm **Apply** (có icon ads) thì xem quảng cáo và được dùng **một lần**.

### F.2. Biến lưu trữ

```kotlin
    private val rewardAds = mutableMapOf<AdPlacement, RewardedAd>()
    private val rewardLoading = mutableSetOf<AdPlacement>()
```

→ Giống inter. Bỏ qua kiểm tra hết hạn cho đơn giản. Muốn chặt chẽ thì thêm `rewardLoadedAt` giống Phần E.

### F.3. Hàm phụ cho UI

```kotlin
    fun isRewardedReady(placement: AdPlacement): Boolean = rewardAds[placement] != null
```

→ Màn hình có thể dùng để làm mờ nút khi chưa có quảng cáo (tài liệu mục 06: "chỉ bật khi có ad").

### F.4. `preloadRewarded`

Viết giống hệt `preloadInter`, chỉ đổi 3 chỗ: `InterstitialAd` → `RewardedAd`, `InterstitialAdLoadCallback` → `RewardedAdLoadCallback`, và các biến `inter...` → `reward...`.

```kotlin
    fun preloadRewarded(context: Context, placement: AdPlacement) {
        if (!canRequest(context)) return
        if (placement in rewardLoading) return
        if (rewardAds[placement] != null) return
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
                    Log.d(TAG, "${placement.key} loaded")
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    rewardLoading -= placement
                    rewardAds.remove(placement)
                    Log.w(TAG, "${placement.key} lỗi: $error")
                }
            }
        )
    }
```

> 💡 Bài tập: tự gõ hàm này bằng cách nhìn `preloadInter` rồi sửa. Đừng copy, như vậy mới nhớ cấu trúc.

### F.5. `showRewarded`, từng đoạn

**Chữ ký**

```kotlin
    fun showRewarded(
        activity: Activity,
        placement: AdPlacement,
        onRewarded: () -> Unit,
        onUnavailable: () -> Unit,
        onClosed: () -> Unit = {},
    ) {

    }
```

→ `onRewarded`: **chỉ** gọi khi SDK xác nhận người dùng đã xem đủ. Ví dụ: apply edge.
→ `onUnavailable`: không có quảng cáo hoặc hiện lỗi. Ví dụ: hiện toast "Thử lại sau".
→ `onClosed`: quảng cáo đóng, dù được thưởng hay không. Có giá trị mặc định `{}` nên thường không cần truyền.
→ Có 3 tham số kiểu hàm nên khi gọi phải **ghi tên tham số** cho dễ đọc (xem F.7).

**Đoạn 1: chống double-click**

```kotlin
        if (isFullscreenShowing) return
```

→ Dùng **chung lock** với inter.

**Đoạn 2: không đủ điều kiện thì báo không có**

```kotlin
        val ad = rewardAds[placement]
        if (ad == null || !canRequest(activity) || activity.isFinishing || activity.isDestroyed) {
            onUnavailable()
            preloadRewarded(activity, placement)
            return
        }
```

→ Khác inter: gọi `onUnavailable()` chứ **không** cho đi tiếp, vì phần thưởng chỉ được trao khi đã xem quảng cáo.

**Đoạn 3: lấy ra khỏi kho và khóa**

```kotlin
        rewardAds.remove(placement)
        isFullscreenShowing = true
```

**Đoạn 4: callback đóng hoặc lỗi**

```kotlin
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                isFullscreenShowing = false
                onClosed()
                preloadRewarded(activity.applicationContext, placement)
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                isFullscreenShowing = false
                Log.w(TAG, "${placement.key} show lỗi: $error")
                onUnavailable()
                preloadRewarded(activity.applicationContext, placement)
            }
        }
```

→ ⚠️ **Trong `onAdDismissed` KHÔNG trao thưởng.** Người dùng có thể đóng quảng cáo sớm, và đóng không có nghĩa là xem đủ.

**Đoạn 5: show và trao thưởng ĐÚNG CHỖ**

```kotlin
        ad.show(activity) { reward ->
            Log.d(TAG, "${placement.key} thưởng: ${reward.amount} ${reward.type}")
            onRewarded()
        }
```

→ Khối `{ reward -> }` chính là `OnUserEarnedRewardListener`. SDK **chỉ** gọi khối này khi người dùng xem đủ thời gian.
→ **Đây là chỗ duy nhất được gọi `onRewarded()`** (tài liệu mục 06: "chỉ thưởng khi SDK xác nhận").

### F.6. Hàm hoàn chỉnh (để đối chiếu)

```kotlin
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
                onClosed()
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
            onRewarded()
        }
    }
```

### F.7. Dùng thử ở màn Edge

```kotlin
// onCreate
AdsManager.preloadRewarded(this, AdPlacement.REWARD_FUNCTION)

binding.btnApply.setOnClickListener {
    AdsManager.showRewarded(
        activity = this,
        placement = AdPlacement.REWARD_FUNCTION,
        onRewarded = { applyEdgeLighting() },
        onUnavailable = {
            Toast.makeText(this, "Chưa có quảng cáo, thử lại sau", Toast.LENGTH_SHORT).show()
        },
    )
}
```

### ✅ Điểm kiểm tra F

| Làm gì | Kết quả đúng |
|---|---|
| Vào Edge, đợi vài giây, bấm Apply | Quảng cáo reward "Test Ad" hiện |
| Xem hết (có chữ "Reward granted") rồi đóng | Edge được apply. Log có dòng `thưởng: ...` |
| Bấm Apply lần nữa, đóng ngay khi chưa được thưởng | **Không** apply |
| Chế độ máy bay, bấm Apply | Toast "Chưa có quảng cáo". Không apply, không crash |

---

## Phần G — Native

> Làm Phần G **sau khi** đã tạo xong các layout ở **Bước 7** của file hướng dẫn chính: `native_ad_medium.xml`, `native_loading_medium.xml`, và các drawable. Nếu chưa có, `R.layout.native_...` sẽ báo đỏ.

### G.1. Khác gì banner?

| | Banner | Native |
|---|---|---|
| Giao diện | SDK vẽ sẵn | **Mình tự vẽ** bằng layout XML, SDK chỉ đưa dữ liệu (tiêu đề, ảnh, nút) |
| Đối tượng | `AdView` | `NativeAd` (dữ liệu) + `NativeAdView` (layout) |
| Load bằng | `adView.loadAd` | `AdLoader` |
| Dọn dẹp | `adView.destroy()` | `nativeAd.destroy()` |
| Loading | Không bắt buộc | **Bắt buộc** theo checklist công ty |

### G.2. Ba quy định của công ty ảnh hưởng tới code

Checklist Native của công ty có 3 điều phải xử lý **trong code**. Các điều còn lại (nền, nhãn AD, MediaView) nằm ở XML.

1. **Phải hiện ads loading trước**, và loading có mặt **ngay từ đầu** ở đúng vị trí.
   → Mở màn là khung đã có layout loading. Load xong mới thay bằng ad thật.
2. **Không hiện 2 view ad liên tiếp** trong một khung (làm sai thống kê, bug mức High).
   → Mỗi khung chỉ được load **một lần**.
3. **Chữ i (AdChoices) phải nằm trong khung ad.**
   → Ép vị trí chữ i về góc phải trên bằng `NativeAdOptions`.

Ngoài ra còn **2 tầng** (`_2f`): load tầng 1 trước, lỗi thì **tự** load tầng 2. Trong lúc chuyển tầng, loading **vẫn giữ nguyên**, người dùng không thấy gì thay đổi.

### G.3. Sơ đồ

```
loadNative(...)                          ← màn gọi 1 lần trong onCreate
   │
   ├─ ads tắt? ──► ẩn khung, xong
   ├─ khung đã load rồi (tag != null)? ──► bỏ qua      (quy định 2)
   │
   ├─ đánh dấu khung (tag = placement.key)
   ├─ hiện LOADING                                       (quy định 1)
   ├─ đăng ký destroy theo vòng đời
   │
   └─ requestNative(tầng 1)
          │
          ├─ thành công ──► bỏ loading, hiện ad thật
          │
          └─ lỗi ──► có tầng 2? ──yes──► requestNative(tầng 2)  (loading vẫn giữ)
                              └─no──► bỏ loading, ẩn khung
```

Ta chia thành **2 hàm**:
- `loadNative` (public): chuẩn bị khung (chặn load lần 2, hiện loading, đăng ký destroy). **Chỉ chạy một lần.**
- `requestNative` (private): gửi request và xử lý kết quả. **Có thể chạy 2 lần** (tầng 1, rồi tầng 2).

**Vì sao tách?** Nếu tầng 2 gọi lại `loadNative`, nó sẽ bị chính phần chặn "khung đã load rồi" chặn lại, và lại đăng ký destroy thêm lần nữa. Tách ra thì phần chuẩn bị chỉ chạy một lần, phần request mới lặp.

### G.4. Gõ hàm `loadNative` từng đoạn

**Chữ ký**

```kotlin
    fun loadNative(
        activity: ComponentActivity,
        container: FrameLayout,
        placement: AdPlacement,
        @LayoutRes layoutRes: Int = R.layout.native_ad_medium,
        @LayoutRes loadingRes: Int = R.layout.native_loading_medium,
        fallback: AdPlacement? = null,
    ) {

    }
```

→ `layoutRes`: layout ad thật. `loadingRes`: layout loading. Cả hai có giá trị mặc định nên thường không cần truyền.
→ `@LayoutRes`: chú thích để Android Studio báo lỗi nếu truyền nhầm loại id, ví dụ `R.id...` thay vì `R.layout...`.
→ `fallback: AdPlacement? = null`: tầng 2. Dấu `?` cho phép `null` (không có tầng 2).

**Đoạn 1: không được phép thì ẩn**

```kotlin
        if (!canRequest(activity)) {
            container.visibility = View.GONE
            return
        }
```

→ Hàm này được gọi trong `onCreate`, trước khi màn hiện lên lần đầu, nên khung bị ẩn trước khi người dùng kịp thấy loading.

**Đoạn 2: chặn load lần 2 (quy định 2)**

```kotlin
        if (container.tag != null) return
        container.tag = placement.key
```

→ `tag` là một "ô ghi chú" có sẵn trên **mọi View** của Android, chứa được bất kỳ giá trị nào. Ta dùng nó để đánh dấu "khung này đã được giao cho một ad".
→ Lần gọi đầu: `tag` đang `null` nên đi tiếp, và ghi `"native_custom"` vào.
→ Lỡ gọi lần 2 (ví dụ có ai đó gọi trong `onResume`): `tag` đã có giá trị nên `return`. Khung không bị thay bằng ad thứ hai.
→ Khi xoay màn hình, Activity tạo lại **toàn bộ view mới**, `tag` của khung mới là `null`, nên load lại bình thường.

**Đoạn 3: hiện loading (quy định 1)**

```kotlin
        if (container.childCount == 0) {
            activity.layoutInflater.inflate(loadingRes, container, true)
        }
        container.visibility = View.VISIBLE
```

→ Nếu XML của màn đã `include` sẵn layout loading trong khung (cách khuyên dùng ở Bước 7.6), thì `childCount > 0` và không làm gì thêm.
→ Nếu khung trống thì inflate loading vào. Tham số thứ 3 là `true` nghĩa là **gắn luôn** vào `container`, không cần `addView`.
→ `VISIBLE`: phòng trường hợp XML lỡ để `gone`.

**Đoạn 4: biến giữ ad và dọn dẹp theo vòng đời**

```kotlin
        var current: NativeAd? = null
        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                current?.destroy()
                current = null
            }
        })
```

→ `current` là biến **cục bộ** của lần gọi này, không phải biến của `AdsManager`, nên không rò bộ nhớ.
→ Đăng ký observer **ở đây** (chạy một lần) chứ không ở `requestNative` (có thể chạy 2 lần), nên không bị đăng ký trùng.
→ Tài liệu mục 07: destroy **kể cả khi ad đã load mà chưa kịp hiển thị**.

**Đoạn 5: gửi request tầng 1**

```kotlin
        requestNative(activity, container, placement, layoutRes, fallback) { ad ->
            current = ad
        }
```

→ Tham số cuối là lambda `{ ad -> current = ad }`: khi `requestNative` load được ad, nó gọi lambda này để **báo ngược lại** ad đó. Nhờ vậy observer ở đoạn 4 biết phải destroy cái nào.
→ Lambda được phép **sửa** biến `current` bên ngoài. Kotlin cho phép lambda sửa biến `var` cục bộ.

### G.5. Gõ hàm `requestNative` từng đoạn

**Chữ ký**

```kotlin
    private fun requestNative(
        activity: ComponentActivity,
        container: FrameLayout,
        placement: AdPlacement,
        @LayoutRes layoutRes: Int,
        fallback: AdPlacement?,
        onLoaded: (NativeAd) -> Unit,
    ) {

    }
```

→ `private`: màn hình không gọi trực tiếp, chỉ `loadNative` gọi.
→ `onLoaded: (NativeAd) -> Unit`: kiểu hàm **nhận một `NativeAd`**, không trả gì. Đây chính là lambda `{ ad -> current = ad }` ở G.4.

**Đoạn 1: vị trí chữ i (quy định 3)**

```kotlin
        val options = NativeAdOptions.Builder()
            .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
            .build()
```

→ Chữ i do **SDK tự vẽ** bên trong `NativeAdView`. Mặc định SDK tự chọn góc; ta ép về **góc phải trên** để khớp với layout (tiêu đề đã chừa `marginEnd="20dp"` cho chỗ này).
→ Các giá trị khác: `ADCHOICES_TOP_LEFT`, `ADCHOICES_BOTTOM_RIGHT`, `ADCHOICES_BOTTOM_LEFT`. Góc trái trên đã có nhãn "Ad" của mình, nên chọn phải trên.
→ Import: `com.google.android.gms.ads.nativead.NativeAdOptions`.

**Đoạn 2: tạo AdLoader**

```kotlin
        AdLoader.Builder(activity, placement.unitId)
            .forNativeAd { ad ->
                // đoạn 3
            }
            .withAdListener(object : AdListener() {
                // đoạn 4
            })
            .withNativeAdOptions(options)
            .build()
            .loadAd(AdRequest.Builder().build())
```

→ Kiểu **Builder**: gọi nối tiếp các hàm cài đặt, cuối cùng `.build()` tạo `AdLoader`, rồi `.loadAd(...)` gửi request luôn.
→ `forNativeAd { }`: chạy khi load **thành công**.
→ `withAdListener`: dùng để bắt **lỗi**.
→ `withNativeAdOptions(options)`: gắn tùy chọn chữ i ở đoạn 1.

**Đoạn 3: load thành công thì thay loading bằng ad thật**

```kotlin
                if (activity.isFinishing || activity.isDestroyed) {
                    ad.destroy()
                    return@forNativeAd
                }
                ad.setOnPaidEventListener(AdRevenueTracker.listener(placement) { ad.responseInfo })
                onLoaded(ad)

                val adView = activity.layoutInflater.inflate(layoutRes, container, false) as NativeAdView
                NativeAdBinder.bind(ad, adView)

                container.removeAllViews()
                container.addView(adView)
```

→ Màn đã đóng thì **hủy ngay**, không hiện.
→ `onLoaded(ad)`: báo cho `loadNative` biết để destroy khi thoát màn.
→ `inflate(layoutRes, container, false)`: tạo view ad thật từ XML. `false` nghĩa là **chưa** gắn vào khung, vì phải đổ dữ liệu xong mới gắn.
→ `as NativeAdView`: root của `native_ad_medium.xml` **phải** là `NativeAdView`, nếu không sẽ crash `ClassCastException`.
→ `removeAllViews()` rồi `addView(adView)`: **bỏ loading, đặt ad thật vào**. Hai layout cùng kích thước nên bố cục không nhảy.

**Đoạn 4: load lỗi thì thử tầng 2, hết tầng thì ẩn**

```kotlin
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "${placement.key} lỗi: $error")
                    if (fallback != null) {
                        requestNative(activity, container, fallback, layoutRes, null, onLoaded)
                    } else {
                        container.removeAllViews()
                        container.visibility = View.GONE
                    }
                }
```

→ **Có tầng 2:** gọi lại `requestNative` với placement tầng 2, truyền `fallback = null` để tầng 2 mà lỗi thì dừng, không lặp vô hạn. **Loading không bị đụng tới**, vẫn hiện trong lúc chờ tầng 2.
→ **Hết tầng:** bỏ loading và ẩn khung. Không để một khung loading treo mãi.
→ Truyền **cùng `onLoaded`** cho tầng 2, để ad tầng 2 cũng được destroy đúng lúc.

### G.6. Hai hàm hoàn chỉnh (để đối chiếu)

```kotlin
    // ===== Native =====
    fun loadNative(
        activity: ComponentActivity,
        container: FrameLayout,
        placement: AdPlacement,
        @LayoutRes layoutRes: Int = R.layout.native_ad_medium,
        @LayoutRes loadingRes: Int = R.layout.native_loading_medium,
        fallback: AdPlacement? = null,
    ) {
        if (!canRequest(activity)) {
            container.visibility = View.GONE
            return
        }
        if (container.tag != null) return
        container.tag = placement.key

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

        requestNative(activity, container, placement, layoutRes, fallback) { ad ->
            current = ad
        }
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
            .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
            .build()

        AdLoader.Builder(activity, placement.unitId)
            .forNativeAd { ad ->
                if (activity.isFinishing || activity.isDestroyed) {
                    ad.destroy()
                    return@forNativeAd
                }
                ad.setOnPaidEventListener(AdRevenueTracker.listener(placement) { ad.responseInfo })
                onLoaded(ad)

                val adView = activity.layoutInflater.inflate(layoutRes, container, false) as NativeAdView
                NativeAdBinder.bind(ad, adView)

                container.removeAllViews()
                container.addView(adView)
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

### G.7. Dùng thử ở màn LED

**XML `activity_led.xml`:** khung giữ chỗ và có sẵn loading (Bước 7.6 file chính):

```xml
<FrameLayout
    android:id="@+id/adContainer"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:layout_marginTop="16dp">

    <include layout="@layout/native_loading_medium" />
</FrameLayout>
```

**Code `LedActivity.onCreate`:**

```kotlin
AdsManager.loadNative(this, binding.adContainer, AdPlacement.NATIVE_CUSTOM)
```

Ví dụ có 2 tầng (màn Language sau này):

```kotlin
AdsManager.loadNative(
    activity = this,
    container = binding.nativeContainer,
    placement = AdPlacement.NATIVE_LANGUAGE_SELECT_2F,
    fallback = AdPlacement.NATIVE_LANGUAGE_SELECT,
)
```

> ⚠️ Kịch bản màn Language có `native_language_select`: **chọn ngôn ngữ thì đổi sang ad mới**. Đây là trường hợp **cố ý** thay ad do sheet quy định, nên khung sẽ bị phần chặn ở đoạn 2 chặn lại. Khi làm màn Language, ta sẽ viết thêm một hàm riêng (xóa `tag` rồi load lại). Hiện chưa cần.

### ✅ Điểm kiểm tra G

| Làm gì | Kết quả đúng |
|---|---|
| Mở màn LED | **Ngay lập tức** thấy khung loading (khối xám + "Loading ad…") ở giữa Font Size và Text |
| Đợi 1–3 giây | Loading được thay bằng ad "Test Ad". Bố cục **không nhảy**: các view bên dưới không bị đẩy xuống đáng kể |
| Nhìn ad | Nền sáng khác nền app; nhãn "Ad" cam ở góc trái; chữ i ở góc phải trên, trong khung; tiêu đề dài có `…` |
| Ngồi yên trong màn | Ad **không** tự đổi sang ad khác |
| Chế độ máy bay, mở màn LED | Loading hiện rồi **biến mất** (khung ẩn). Logcat có `native_custom lỗi: ...` |
| Mạng chậm (emulator: Extended controls → Cellular → EDGE) | Loading đứng đúng chỗ trong lúc chờ |
| Ra vào màn LED khoảng 10 lần, xem **Profiler** | Bộ nhớ không tăng mãi |

---

## Phần H — Bảng tra các hàm của AdsManager

### Các hàm màn hình được gọi (public)

| Hàm | Tham số | Gọi ở đâu | Ghi chú |
|---|---|---|---|
| `canRequest(context)` | | Ít khi gọi trực tiếp | `false` khi `config_ads` tắt |
| `initOnce(context) { }` | việc chạy khi init xong | Màn đầu tiên | Gọi bao nhiêu lần cũng chỉ init một lần |
| `loadBanner(activity, container, placement)` | | `onCreate` | Tự lo pause/resume/destroy |
| `preloadInter(context, placement)` | | `onCreate` của màn **trước** màn hiện inter | Không load trùng |
| `showInterThen(activity, placement) { next }` | việc làm sau quảng cáo | Click nút chuyển màn | `next` luôn được gọi |
| `preloadRewarded(context, placement)` | | `onCreate` | |
| `isRewardedReady(placement)` | | Làm mờ nút khi chưa có quảng cáo | Tùy chọn |
| `showRewarded(activity, placement, onRewarded, onUnavailable, onClosed)` | 3 callback | Click nút có icon ads | Trao thưởng **chỉ** trong `onRewarded` |
| `loadNative(activity, container, placement, layoutRes, loadingRes, fallback)` | | `onCreate` | Hiện loading ngay, mỗi khung chỉ load một lần, tự `destroy`, hỗ trợ 2 tầng |
| `isFullscreenShowing` | | Chỉ đọc | Lock chung |

### Các biến và hàm nội bộ (private)

| Tên | Dùng cho |
|---|---|
| `TAG`, `AD_EXPIRE_MS`, `mainHandler` | Hằng số chung |
| `initStarted`, `initialized`, `pendingReady` | `initOnce` |
| `interAds`, `interLoadedAt`, `interLoading`, `lastInterClosedAt`, `isInterFresh()` | Interstitial |
| `rewardAds`, `rewardLoading` | Rewarded |
| `requestNative()` | Native: gửi request, xử lý tầng 2 |

### Thứ tự sắp xếp trong file (khuyên dùng)

```kotlin
object AdsManager {
    // 1. Hằng số
    // 2. canRequest
    // 3. Init         (biến + initOnce)
    // 4. Banner       (loadBanner)
    // 5. Lock         (isFullscreenShowing)
    // 6. Interstitial (biến + isInterFresh + preloadInter + showInterThen)
    // 7. Rewarded     (biến + isRewardedReady + preloadRewarded + showRewarded)
    // 8. Native       (loadNative + requestNative)
}
```

Nên đặt một dòng comment `// ===== Interstitial =====` trước mỗi nhóm, để file dài vẫn dễ tìm.

### Những thứ AdsManager KHÔNG làm

- ❌ Quyết định **khi nào** hiện quảng cáo. Đó là việc của màn hình, theo kịch bản.
- ❌ Lưu trạng thái mở khóa vĩnh viễn của reward. Đó là việc của ViewModel/DataStore.
- ❌ Đổ dữ liệu vào layout native. Đó là việc của `NativeAdBinder`.
- ❌ Biết ID là gì. Đó là việc của `AdIds`.
- ❌ Giữ Activity/View làm biến. **Không bao giờ.**
