# App Open Ad: viết tay `AppOpenManager.kt`

> Dựa trên: **mục 08** tài liệu công ty ("App Open — quản lý ở cấp Application"), dòng **`app_open_resume`** trong sheet "Kb ads", và **policy** "không show 2 ads full màn liên tiếp / ads resume không hiển thị trên ads reward".
> Cách đọc giống file Bước 6: **đọc giải thích, gõ đoạn nhỏ, đọc tiếp**. Mỗi phần có **✅ Điểm kiểm tra**.
> Giai đoạn học: chỉ dùng **test ID**, chưa có consent.

---

## Mục lục

- [Phần 1 — App Open là gì, kịch bản yêu cầu gì](#phần-1--app-open-là-gì-kịch-bản-yêu-cầu-gì)
- [Phần 2 — Thiết kế: vì sao cần file riêng](#phần-2--thiết-kế-vì-sao-cần-file-riêng)
- [Phần 3 — Chuẩn bị: Gradle, AdIds, khóa chung](#phần-3--chuẩn-bị-gradle-adids-khóa-chung)
- [Phần 4 — Khung `AppOpenManager` + theo dõi Activity](#phần-4--khung-appopenmanager--theo-dõi-activity)
- [Phần 5 — `preload`: load trước và hết hạn 4 giờ](#phần-5--preload-load-trước-và-hết-hạn-4-giờ)
- [Phần 6 — Bắt sự kiện "app quay lại foreground"](#phần-6--bắt-sự-kiện-app-quay-lại-foreground)
- [Phần 7 — `showIfAvailable`: các điều kiện và show](#phần-7--showifavailable-các-điều-kiện-và-show)
- [Phần 7b — Màn che (cover): nền không được trong suốt](#phần-7b--màn-che-cover-nền-không-được-trong-suốt)
- [Phần 8 — `skipNext`: không show khi quay lại từ click ads / tính năng ngoài app](#phần-8--skipnext-không-show-khi-quay-lại-từ-click-ads--tính-năng-ngoài-app)
- [Phần 9 — Gắn vào app](#phần-9--gắn-vào-app)
- [Phần 10 — Kiểm thử](#phần-10--kiểm-thử)
- [Phụ lục — File hoàn chỉnh để đối chiếu](#phụ-lục--file-hoàn-chỉnh-để-đối-chiếu)

---

## Phần 1 — App Open là gì, kịch bản yêu cầu gì

### App Open là gì?

Quảng cáo **toàn màn hình**, giống Interstitial về giao diện, nhưng khác **thời điểm hiện**:

| | Interstitial | App Open |
|---|---|---|
| Hiện khi nào | Người dùng **bấm nút** chuyển màn (app biết rõ lúc nào) | Người dùng **quay lại app** từ nền (bấm Home rồi mở lại, chuyển app khác rồi quay về) |
| Ai gọi show | Màn hình gọi `showInterThen` | **Không màn nào gọi cả**: app tự phát hiện "vừa quay lại" rồi tự hiện |
| Hết hạn | 1 giờ | **4 giờ** |

Tài liệu công ty nhấn mạnh: App Open **không phải Interstitial đổi tên**. Nó gắn với vòng đời **cả app**, không gắn với một màn cụ thể.

### Kịch bản (sheet "Kb ads")

> **`app_open_resume`** — Màn: **All**
> Ứng dụng chạy ngầm, người dùng quay trở lại ứng dụng → show ads.
> Load ads khi user mở app. Sau khi ad resume show → reload lại ads.

Rút ra 3 yêu cầu:
1. **Lần mở app đầu tiên (cold start): không hiện** App Open. Sheet dùng `inter_splash` cho lúc mở app.
2. **Quay lại từ nền (warm start): hiện** nếu đã load sẵn.
3. **Load sẵn ngay khi mở app**, show xong thì **load lại**.

### Quy định thêm (tài liệu mục 08 + policy)

| Quy định | Nguồn |
|---|---|
| Ad còn hạn (dưới 4 giờ) | Mục 08 |
| Activity hợp lệ (không đang đóng) | Mục 08 |
| **Không có quảng cáo toàn màn khác** đang hiện (inter, reward) | Mục 08 + policy "ads resume không hiển thị trên ads reward" |
| Xóa ad khỏi cache **trước khi** show, mở khóa ở **cả** dismiss lẫn failed | Mục 08 |
| **Không show** khi người dùng quay lại từ: **click quảng cáo**, **màn cấp quyền / cài đặt**, màn thanh toán | Mục 08 ("Warm start: tránh show khi...") |
| **Nền không được trong suốt**: phía sau App Open không được lộ dữ liệu của app. Chấp nhận được ở màn không chứa ads | Checklist App Open của công ty |
| Rời app vì **tính năng không mang lại giá trị cho user, không phải nội dung app** (cài đặt quyền, chia sẻ, đánh giá, feedback, mở link...) thì quay lại **không** show | Checklist App Open của công ty |
| **Không hiển thị cùng lúc 2 ads full màn**, ví dụ App Open đè lên Inter | Checklist App Open của công ty |

Luồng tổng quát (mục 08):

```
Foreground → kiểm tra config → kiểm tra fullscreen lock → kiểm tra cache + thời hạn
           → show hoặc bỏ qua → callback → giải phóng lock → preload
```

---

## Phần 2 — Thiết kế: vì sao cần file riêng

### Vì sao không nhét vào `AdsManager`?

`AdsManager` chỉ **làm theo lệnh**: màn gọi hàm nào thì làm hàm đó. App Open thì **tự lắng nghe** cả app, tự quyết định lúc hiện. Nó phải:
- theo dõi **app** đi vào nền / quay lại (`ProcessLifecycleOwner`);
- biết **Activity nào đang ở trên cùng**, để có chỗ show (`ActivityLifecycleCallbacks`).

Hai việc này đều đăng ký **một lần ở `App.kt`** và sống suốt đời app. Tách ra **`core/ads/AppOpenManager.kt`** cho rõ ràng, đúng tinh thần "quản lý ở cấp Application" của tài liệu.

### Nó nói chuyện với `AdsManager` thế nào?

```
                ┌───────────────────┐
  App.kt ──init►│  AppOpenManager   │◄── ProcessLifecycleOwner: "app vừa quay lại"
                │                   │◄── ActivityLifecycleCallbacks: "Activity X đang trên cùng"
                └───┬───────────────┘
                    │ hỏi / dùng
                    ▼
                AdsManager: canRequest(), fullscreen lock (tryLock / release)
```

**Khóa chung** (`isFullscreenShowing`) vẫn nằm ở `AdsManager`. App Open **dùng chung** khóa đó với Inter và Reward. Đây chính là cách đảm bảo policy "không show 2 ads full màn liên tiếp".

---

## Phần 3 — Chuẩn bị: Gradle, AdIds, khóa chung

### 3.1. Gradle: thêm `lifecycle-process`

`ProcessLifecycleOwner` (theo dõi cả app) nằm trong một thư viện riêng. Mở `app/build.gradle.kts`:

```kotlin
dependencies {
    // ...
    implementation("androidx.lifecycle:lifecycle-process:2.8.7")
}
```

→ Nên dùng **cùng số phiên bản** với các thư viện `androidx.lifecycle` khác đang có trong project. Mở **File → Project Structure → Dependencies** để xem. Lệch phiên bản đôi khi gây lỗi build.
→ Sync.

### 3.2. `AdIds.kt`: thêm placement

Trong `enum class AdPlacement`, thêm một dòng:

```kotlin
    APP_OPEN_RESUME("app_open_resume", AdFormat.APP_OPEN),
```

→ `AdFormat.APP_OPEN` đã có sẵn test ID `ca-app-pub-3940256099942544/9257395921`.

### 3.3. `AdsManager.kt`: thêm 2 hàm khóa

Hiện tại `isFullscreenShowing` có `private set`, nên **chỉ `AdsManager` được đổi**. `AppOpenManager` là file khác nên không đổi được. Ta **không** bỏ `private set`, mà thêm 2 hàm có kiểm soát.

Gõ vào `AdsManager`, ngay dưới khai báo `isFullscreenShowing`:

```kotlin
    /** Khóa nếu đang rảnh. Trả về true = khóa thành công, được phép show */
    fun tryLockFullscreen(): Boolean {
        if (isFullscreenShowing) return false
        isFullscreenShowing = true
        return true
    }

    /** Mở khóa sau khi quảng cáo toàn màn đóng / lỗi */
    fun releaseFullscreenLock() {
        isFullscreenShowing = false
    }
```

**Vì sao không cho file khác ghi thẳng `isFullscreenShowing = true`?**
- `tryLockFullscreen` **vừa kiểm tra vừa khóa** trong một lần gọi. Nếu tách thành "đọc rồi ghi" ở file khác, rất dễ có chỗ quên kiểm tra, và 2 quảng cáo đè nhau.
- Đọc code dễ hiểu ý: `if (!AdsManager.tryLockFullscreen()) return` nghĩa là "khóa không được thì thôi".

### ✅ Điểm kiểm tra 3

Build không lỗi. Chưa có gì thay đổi khi chạy.

---

## Phần 4 — Khung `AppOpenManager` + theo dõi Activity

### 4.1. Tạo file

Chuột phải vào `core/ads`, chọn **New → Kotlin Class/File → Object**, đặt tên `AppOpenManager`.

### 4.2. Khai báo object và 2 interface

```kotlin
package com.example.flashlight.core.ads

object AppOpenManager : Application.ActivityLifecycleCallbacks, DefaultLifecycleObserver {

}
```

→ `object` vì cả app chỉ có một.
→ Kế thừa **2 interface**, mỗi cái để nghe một loại sự kiện:

| Interface | Nghe được gì | Dùng để |
|---|---|---|
| `Application.ActivityLifecycleCallbacks` | **Từng Activity** được tạo / start / stop / hủy | Biết Activity nào đang ở trên cùng, để show lên đó |
| `DefaultLifecycleObserver` (gắn vào `ProcessLifecycleOwner`) | **Cả app** vào nền / quay lại | Biết lúc nào "vừa quay lại" để show |

Import (Alt + Enter): `android.app.Application`, `androidx.lifecycle.DefaultLifecycleObserver`.

Android Studio sẽ báo đỏ vì chưa viết đủ các hàm của `ActivityLifecycleCallbacks`. Bước 4.5 sẽ thêm.

### 4.3. Hằng số và biến

Gõ vào trong object:

```kotlin
    private const val TAG = "Ads"
    private const val EXPIRE_MS = 4 * 60 * 60 * 1000L     // App Open hết hạn sau 4 giờ
    private val placement = AdPlacement.APP_OPEN_RESUME
```

→ 4 giờ theo tài liệu mục 08 (khác inter/reward là 1 giờ).

```kotlin
    private lateinit var app: Application
```

→ Lưu `Application` để load quảng cáo. **Giữ `Application` thì an toàn** vì nó sống suốt đời app, không bị rò bộ nhớ như Activity.
→ `lateinit`: "sẽ gán giá trị sau" (trong `init`). Dùng trước khi gán sẽ crash, nên phải gọi `init` ở `App.kt` trước tiên.

```kotlin
    private var currentActivity: WeakReference<Activity>? = null
```

→ Activity **đang ở trên cùng**, để có chỗ gọi `ad.show(activity)`.
→ ⚠️ Không lưu `Activity` trực tiếp (nguyên tắc 3 của tài liệu: không giữ Activity trong singleton). **`WeakReference`** là "tham chiếu yếu": Activity bị hủy thì Android vẫn dọn được, và `currentActivity?.get()` trả về `null`. Import: `java.lang.ref.WeakReference`.

```kotlin
    private var cachedAd: AppOpenAd? = null
    private var loadedAt = 0L
    private var isLoading = false
```

→ Giống inter: quảng cáo đã load, thời điểm load, cờ đang load. Đây là `cachedAd` và `loadedAt` mà tài liệu mục 08 nhắc tới. Import: `com.google.android.gms.ads.appopen.AppOpenAd`.

```kotlin
    private var isColdStart = true
    private var skipNext = false
```

→ `isColdStart`: đánh dấu "lần đầu mở app". Kịch bản không hiện App Open lúc này.
→ `skipNext`: "bỏ qua lần quay lại tiếp theo". Dùng khi người dùng quay lại từ click quảng cáo / màn cài đặt (Phần 8).

```kotlin
    private val excludedActivities: Set<Class<out Activity>> = setOf(
        // SplashActivity::class.java,   // thêm khi có Splash
    )
```

→ Danh sách màn **không bao giờ** hiện App Open lên. Ví dụ Splash: màn đó đã có `inter_splash` riêng.
→ `Class<out Activity>`: "class của một Activity bất kỳ". `SplashActivity::class.java` là cách lấy class đó.

### 4.4. Hàm `init`: đăng ký 2 bộ nghe

```kotlin
    fun init(application: Application) {
        app = application
        application.registerActivityLifecycleCallbacks(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }
```

→ `registerActivityLifecycleCallbacks(this)`: từ giờ mọi Activity start / stop / hủy đều báo cho `AppOpenManager`.
→ `ProcessLifecycleOwner.get().lifecycle.addObserver(this)`: từ giờ cả app vào nền / ra foreground đều báo cho `AppOpenManager`. Import: `androidx.lifecycle.ProcessLifecycleOwner`.
→ `this` ở đây chính là object `AppOpenManager`, vì nó đã kế thừa 2 interface ở 4.2.

### 4.5. Theo dõi Activity trên cùng (`ActivityLifecycleCallbacks`)

Interface này có **7 hàm bắt buộc**. Ta chỉ cần dùng 2, còn lại để trống:

```kotlin
    override fun onActivityStarted(activity: Activity) {
        if (!AdsManager.isFullscreenShowing) {
            currentActivity = WeakReference(activity)
        }
    }

    override fun onActivityDestroyed(activity: Activity) {
        if (currentActivity?.get() === activity) currentActivity = null
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityResumed(activity: Activity) {}
    override fun onActivityPaused(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
```

→ **`onActivityStarted`**: Activity nào vừa hiện lên thì nó là Activity trên cùng.
→ **`if (!AdsManager.isFullscreenShowing)`**: khi quảng cáo toàn màn hiện, SDK mở `AdActivity` của Google, và `onActivityStarted` cũng được gọi với `AdActivity`. Ta **không** muốn nhớ `AdActivity` (show App Open lên quảng cáo khác là sai). Nên lúc đang khóa thì không cập nhật.
→ **`onActivityDestroyed`**: Activity đang nhớ bị hủy thì xóa tham chiếu.
→ `===` là so sánh **cùng một đối tượng** (không phải "bằng nhau về nội dung").
→ 5 hàm còn lại: Kotlin bắt buộc phải viết vì đây là interface của Java. Để `{}` là được.

Import: `android.app.Activity`, `android.os.Bundle`.

### ✅ Điểm kiểm tra 4

Build không lỗi. Nếu còn đỏ ở tên object, kiểm tra đã đủ **7** hàm `onActivity...` chưa.

---

## Phần 5 — `preload`: load trước và hết hạn 4 giờ

Cấu trúc **giống hệt** `preloadInter` ở file Bước 6, chỉ khác tên class.

### 5.1. Hàm phụ kiểm tra còn hạn

```kotlin
    private fun isFresh(): Boolean =
        cachedAd != null && SystemClock.elapsedRealtime() - loadedAt < EXPIRE_MS
```

→ Có quảng cáo **và** chưa quá 4 giờ.
→ `elapsedRealtime` không bị ảnh hưởng khi người dùng đổi giờ máy (giải thích ở Phần E file Bước 6).

### 5.2. `preload`

```kotlin
    fun preload() {
        if (!::app.isInitialized) return
        if (!AdsManager.canRequest(app)) return
        if (isLoading || isFresh()) return
        isLoading = true

        AppOpenAd.load(
            app,
            placement.unitId,
            AdRequest.Builder().build(),
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) {
                    isLoading = false
                    ad.onPaidEventListener = AdRevenueTracker.listener(placement) { ad.responseInfo }
                    cachedAd = ad
                    loadedAt = SystemClock.elapsedRealtime()
                    Log.d(TAG, "${placement.key} loaded")
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    isLoading = false
                    cachedAd = null
                    Log.w(TAG, "${placement.key} lỗi: $error")
                }
            }
        )
    }
```

→ **`::app.isInitialized`**: kiểm tra `lateinit var app` đã được gán chưa. Lỡ quên gọi `init` thì không crash, chỉ không làm gì.
→ Load bằng `app` (Application), không cần Activity.
→ Callback là `AppOpenAd.AppOpenAdLoadCallback` (class lồng trong `AppOpenAd`).
→ ⚠️ Giống inter: **không show trong `onAdLoaded`**. Tài liệu mục 08: "load trước, không show trực tiếp khi load xong".

### ✅ Điểm kiểm tra 5

Tạm thời chưa kiểm tra được vì chưa ai gọi `preload`. Sẽ kiểm ở Phần 9.

---

## Phần 6 — Bắt sự kiện "app quay lại foreground"

### 6.1. `ProcessLifecycleOwner` báo gì?

`ProcessLifecycleOwner` coi **cả app** như một màn hình lớn:

| Sự kiện | Khi nào |
|---|---|
| `onStart` | Activity **đầu tiên** của app hiện lên. Gồm cả lần mở app đầu tiên và mỗi lần quay lại từ nền |
| `onStop` | Activity **cuối cùng** bị che đi (bấm Home, chuyển app khác). Có độ trễ khoảng 0,7 giây để xoay màn hình không bị tính là "vào nền" |

Vậy **`onStart` chính là "app vừa ra foreground"**. Đây là chỗ ta show App Open.

### 6.2. Gõ `onStart`

```kotlin
    override fun onStart(owner: LifecycleOwner) {
        // (1) Lần mở app đầu tiên: không hiện (kịch bản dùng inter_splash cho lúc này)
        if (isColdStart) {
            isColdStart = false
            return
        }
        // (2) Vừa quay lại từ click quảng cáo / màn cài đặt: bỏ qua 1 lần
        if (skipNext) {
            skipNext = false
            Log.d(TAG, "skip ${placement.key}: quay lại từ click ads / màn hệ thống")
            return
        }
        // (3) Có Activity để hiện lên thì thử show
        val activity = currentActivity?.get() ?: return
        showIfAvailable(activity)
    }
```

→ Hàm này đến từ `DefaultLifecycleObserver`, nên tham số là `owner: LifecycleOwner`. Import: `androidx.lifecycle.LifecycleOwner`.
→ **(1) Cold start:** lần đầu `onStart` chạy là lúc vừa mở app. Đánh dấu `false` rồi thoát. Từ lần thứ 2 trở đi mới là "quay lại".
→ **(2) skipNext:** dùng **một lần** rồi tự xóa (`= false`). Lần quay lại sau đó sẽ hiện bình thường.
→ **(3)** `?.get() ?: return`: lấy Activity từ `WeakReference`; nếu đã bị dọn (`null`) thì thôi.

---

## Phần 7 — `showIfAvailable`: các điều kiện và show

Hàm này **giống `showInterThen`** ở file Bước 6, nhưng **không có `next()`**, vì App Open không chặn việc gì của người dùng. Người dùng đóng quảng cáo là tiếp tục ở đúng màn họ đang đứng.

### 7.1. Chữ ký

```kotlin
    private fun showIfAvailable(activity: Activity) {

    }
```

→ `private`: chỉ `onStart` gọi. Không màn nào gọi App Open trực tiếp.

### 7.2. Đoạn 1: tìm lý do không hiện

```kotlin
        val skipReason = when {
            !AdsManager.canRequest(activity) -> "ads đang tắt"
            activity.isFinishing || activity.isDestroyed -> "activity đang đóng"
            activity::class.java in excludedActivities -> "màn ${activity::class.java.simpleName} bị loại trừ"
            AdsManager.isFullscreenShowing -> "đang có quảng cáo toàn màn khác"
            !isFresh() -> "chưa load hoặc hết hạn"
            else -> null
        }
```

→ Cùng kiểu `when` trả về lý do như `showInterThen` (tài liệu mục 09: "log lý do skip").
→ `activity::class.java in excludedActivities`: màn hiện tại có trong danh sách loại trừ không.
→ `AdsManager.isFullscreenShowing`: inter hoặc reward đang hiện thì **không** đè App Open lên (policy: "ads resume không hiển thị trên ads reward").

### 7.3. Đoạn 2: không hiện được thì chuẩn bị cho lần sau

```kotlin
        if (skipReason != null) {
            Log.d(TAG, "skip ${placement.key}: $skipReason")
            preload()
            return
        }
```

→ Chưa có hoặc hết hạn thì load ngay, để lần quay lại sau có cái mà hiện.

### 7.4. Đoạn 3: lấy ra khỏi cache và khóa

```kotlin
        val ad = cachedAd ?: return
        if (!AdsManager.tryLockFullscreen()) return
        cachedAd = null
```

→ Tài liệu mục 08: **"xóa cache trước khi show"**. Mỗi quảng cáo chỉ dùng một lần.
→ `tryLockFullscreen()`: khóa chung với inter/reward. Khóa không được (ai đó vừa khóa) thì thôi.

### 7.5. Đoạn 4: callback

```kotlin
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                hideCover()
                AdsManager.releaseFullscreenLock()
                preload()
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                hideCover()
                AdsManager.releaseFullscreenLock()
                Log.w(TAG, "${placement.key} show lỗi: $error")
                preload()
            }
            override fun onAdClicked() {
                skipNext()
            }
        }
```

→ **`hideCover()`**: gỡ màn che (Phần 7b). Có ở **cả hai** nhánh, giống mở khóa. Quên một nhánh thì màn che dính mãi trên app.
→ **Mở khóa ở cả hai** nhánh (tài liệu mục 08: "giải phóng trạng thái isShowing ở cả callback dismiss và failed-to-show"). Quên một nhánh là app không bao giờ hiện quảng cáo toàn màn nữa.
→ **`preload()`** sau khi đóng: kịch bản "sau khi ad resume show → reload lại ads".
→ **`onAdClicked` → `skipNext()`**: người dùng bấm vào App Open thì bị đưa ra trình duyệt hoặc Play Store. Khi họ quay lại, **không** được hiện App Open lần nữa (Phần 8).

### 7.6. Đoạn 5: che app rồi show

```kotlin
        showCover(activity)
        ad.show(activity)
```

→ `showCover` đặt một lớp nền đặc phủ kín màn app **trước** khi quảng cáo hiện. Giải thích ở Phần 7b.

### ✅ Điểm kiểm tra 7

Build không lỗi. Kiểm tra chạy ở Phần 10.

---

## Phần 7b — Màn che (cover): nền không được trong suốt

### 7b.1. Yêu cầu

Checklist App Open của công ty:

> Background không được trong suốt, nhìn thấy data của app phía dưới (có thể chấp nhận được ở các màn không chứa ads).

Trong ảnh ví dụ:
- ❌ **Sai:** phía trên quảng cáo vẫn lộ ra màn của app (thanh tiêu đề, danh sách ảnh...).
- ✅ **Đúng:** phía sau quảng cáo là nền trống/đặc, có thanh "Continue to app", không thấy dữ liệu nào của app.

**Vì sao có quy định này?**
- Một số mẫu App Open **không phủ kín** màn hình (chừa vùng trên cùng, hoặc có phần nền trong suốt). Khi đó màn app bên dưới lộ ra.
- Nếu màn bên dưới **có banner/native**, người dùng sẽ thấy **2 quảng cáo cùng lúc** (App Open và banner phía sau). Đây là lý do checklist ghi "chấp nhận được ở màn không chứa ads".
- Nhìn thấy app phía sau cũng dễ làm người dùng tưởng đã vào app rồi và bấm nhầm.

### 7b.2. Cách làm: đặt một "màn che" đặc trước khi show

```
Trước khi show:                   Khi App Open hiện:             Đóng quảng cáo:
┌─────────────────┐               ┌─────────────────┐            ┌─────────────────┐
│  Màn app        │  showCover()  │  ███ COVER ███  │            │  Màn app        │
│  (có banner…)   │ ────────────► │  Welcome back   │ hideCover()│  (như cũ)       │
│                 │               │  [App Open ad]  │ ─────────► │                 │
└─────────────────┘               └─────────────────┘            └─────────────────┘
```

- **Trước** `ad.show()`: thêm một View **nền đặc, phủ kín** lên trên cùng màn hiện tại.
- Quảng cáo hiện lên trên màn che. Chỗ nào quảng cáo không phủ thì người dùng chỉ thấy **màn che**, không thấy app.
- Quảng cáo đóng hoặc lỗi: **gỡ màn che**, app hiện lại như cũ.

Màn che **luôn** dùng, không phân biệt màn có ads hay không. Đơn giản và không bao giờ sai.

### 7b.3. Layout màn che: `res/layout/view_app_open_cover.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<FrameLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="@color/background"
    android:clickable="true"
    android:focusable="true">

    <LinearLayout
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_gravity="center"
        android:gravity="center_horizontal"
        android:orientation="vertical">

        <ImageView
            android:layout_width="72dp"
            android:layout_height="72dp"
            android:src="@mipmap/ic_launcher" />

        <TextView
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:layout_marginTop="12dp"
            android:text="@string/app_open_welcome_back"
            android:textColor="@color/text_primary"
            android:textSize="16sp" />
    </LinearLayout>
</FrameLayout>
```

Thêm vào `strings.xml`:

```xml
<string name="app_open_welcome_back">Welcome back</string>
```

→ **`android:background="@color/background"`**: màu nền **đặc** (không trong suốt) của app. Màu phải **không có độ trong suốt**: không dùng mã kiểu `#80000000`.
→ **`clickable="true"` + `focusable="true"`**: màn che "nuốt" mọi cú chạm. Trong khoảnh khắc trước khi quảng cáo kịp hiện, người dùng không bấm nhầm vào nút của app bên dưới.
→ Icon app + chữ "Welcome back": nhiều app hay làm vậy cho thân thiện. Có thể bỏ, chỉ để nền đặc cũng đạt yêu cầu.
→ Đây là **layout** (thẻ gốc `FrameLayout`), nên đặt trong `res/layout/`, không phải `res/drawable/`.

### 7b.4. Code: 2 hàm `showCover` / `hideCover`

Thêm biến vào phần khai báo của `AppOpenManager`:

```kotlin
    private var coverView: WeakReference<View>? = null
```

→ Nhớ màn che đang hiện để lát nữa gỡ. Dùng `WeakReference` vì View giữ tham chiếu tới Activity. Lưu thẳng vào `object` sẽ rò bộ nhớ.
→ Import: `android.view.View`.

**`showCover`**

```kotlin
    private fun showCover(activity: Activity) {
        val root = activity.window.decorView as? ViewGroup ?: return
        val cover = activity.layoutInflater.inflate(R.layout.view_app_open_cover, root, false)
        root.addView(cover)
        coverView = WeakReference(cover)
    }
```

→ **`activity.window.decorView`**: View **gốc nhất** của cửa sổ, nằm trên cả `setContentView`. Thêm vào đây thì màn che đè lên **mọi thứ** của màn, kể cả toolbar.
→ `as? ViewGroup ?: return`: `decorView` khai báo kiểu `View`, thực tế là `FrameLayout` (một `ViewGroup`). Ép kiểu an toàn; không ép được thì thôi.
→ `inflate(..., root, false)`: truyền `root` để layout nhận đúng `match_parent` từ XML, `false` để **chưa** gắn, rồi tự `addView`.
→ Import: `android.view.ViewGroup`, `com.example.flashlight.R`.

**`hideCover`**

```kotlin
    private fun hideCover() {
        val cover = coverView?.get() ?: return
        (cover.parent as? ViewGroup)?.removeView(cover)
        coverView = null
    }
```

→ Lấy màn che ra; không còn (đã bị dọn) thì thôi.
→ `cover.parent`: View cha đang chứa nó (chính là `decorView`). Gỡ màn che ra khỏi cha.

### ✅ Điểm kiểm tra 7b

Bấm Home rồi mở lại app. Khi App Open hiện, **không** thấy chút nào của màn app phía sau: chỗ nào quảng cáo không phủ thì là nền đặc và chữ "Welcome back". Đóng quảng cáo thì màn che biến mất ngay, app hiện như cũ và bấm được bình thường.

---

## Phần 8 — `skipNext`: không show khi quay lại từ click ads / tính năng ngoài app

### 8.1. Vấn đề

Hai nguồn cùng nói về việc này:
- Tài liệu mục 08: *"Warm start: tránh show khi user quay lại từ click quảng cáo, permission dialog hoặc màn thanh toán."*
- Checklist App Open: *"Các tính năng không mang lại giá trị cho user, không phải content app sau khi back → mở lại app sẽ không được show ads resume."*

Hiểu đơn giản: người dùng **rời app vì app bảo họ làm vậy** (cấp quyền, chia sẻ, đánh giá...), chứ không phải tự thoát. Khi họ quay lại để **tiếp tục việc đang làm**, hiện quảng cáo chặn ngang là phạt họ vì đã làm theo app.

Ví dụ trong app Flashlight:

| Tình huống | Chuyện gì xảy ra nếu không xử lý |
|---|---|
| Người dùng bấm vào **banner / native / inter / reward**, ra trình duyệt rồi quay lại | App Open hiện ngay, tức **2 quảng cáo liên tiếp**, trải nghiệm rất tệ |
| Màn **Edge** mở **Cài đặt hệ thống** để cấp quyền hiển thị trên app khác (overlay) hoặc Usage Access, người dùng bật xong quay lại | App Open hiện **đè lên** lúc họ đang thiết lập |
| Màn **Flash Alert** mở cài đặt **Notification Access** | Như trên |
| Màn Setting: **Share app**, **Rate app** (mở Play Store), **Feedback** (mở app email), **Privacy Policy** (mở trình duyệt) | Quay lại là thấy quảng cáo, vi phạm checklist |
| Tính năng **Camera** ở Home (nếu mở app Camera của máy) | Như trên |

**Không thuộc trường hợp này** (vẫn hiện App Open bình thường): người dùng **tự** bấm Home, tự chuyển sang app khác, tắt màn hình rồi mở lại. Đó là "quay lại app" đúng nghĩa của kịch bản `app_open_resume`.

Tất cả đều là **app vào nền rồi quay lại**, `onStart` chạy và App Open hiện. Ta cần báo trước: "lần quay lại tới thì đừng hiện".

### 8.2. Hàm `skipNext`

```kotlin
    /** Gọi TRƯỚC khi đưa người dùng ra khỏi app có chủ đích (cài đặt hệ thống, click ads...) */
    fun skipNext() {
        skipNext = true
    }
```

→ Hàm public và biến private trùng tên `skipNext` là được, Kotlin phân biệt được hàm với biến.

### 8.3. Gọi `skipNext` ở đâu?

**A. Khi người dùng click quảng cáo** (trong `AdsManager`, 4 chỗ):

| Loại | Chỗ thêm trong `AdsManager` |
|---|---|
| Banner | Trong `adView.adListener = object : AdListener() { ... }` |
| Native | Trong `.withAdListener(object : AdListener() { ... })` của `requestNative` |
| Interstitial | Trong `ad.fullScreenContentCallback = object : FullScreenContentCallback() { ... }` của `showInterThen` |
| Rewarded | Trong `fullScreenContentCallback` của `showRewarded` |

Ở **mỗi** chỗ trên, thêm hàm này vào trong `object : ... { }`:

```kotlin
                override fun onAdClicked() {
                    AppOpenManager.skipNext()
                }
```

→ `AdListener` (banner, native) và `FullScreenContentCallback` (inter, reward) đều có sẵn `onAdClicked()`. Ta chỉ ghi đè thêm.
→ App Open thì đã tự gọi ở Phần 7.5.

**B. Trước khi đưa người dùng ra ngoài app** (trong các màn của bạn):

Có rất nhiều chỗ như vậy, và quên một chỗ là vi phạm. Thay vì nhớ gõ `AppOpenManager.skipNext()` trước mỗi `startActivity`, ta viết **một hàm dùng chung** để không thể quên.

Tạo file `core/ads/OutsideAppNavigation.kt` (file Kotlin thường, chọn **File** thay vì Class/Object):

```kotlin
package com.example.flashlight.core.ads

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.util.Log

/**
 * Mở một màn NGOÀI app (cài đặt, chia sẻ, Play Store, email, trình duyệt...).
 * Tự báo AppOpenManager bỏ qua lần quay lại tới.
 */
fun Activity.startOutsideApp(intent: Intent) {
    AppOpenManager.skipNext()
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        AppOpenManager.cancelSkip()        // không mở được → người dùng không rời app
        Log.w("Ads", "Không mở được: $intent", e)
    }
}
```

→ **`fun Activity.startOutsideApp(...)`** là **extension function**: "gắn thêm" một hàm mới vào mọi Activity mà không phải sửa class Activity. Trong bất kỳ Activity nào bạn đều gọi được `startOutsideApp(intent)`, giống như gọi `startActivity(intent)`.
→ **`try / catch ActivityNotFoundException`**: máy không có app nào mở được Intent đó (ví dụ không có app email) thì `startActivity` sẽ crash. Bắt lỗi để không crash, và **hủy skip**, vì người dùng không rời app. Cách này cũng xử lý luôn "hạn chế" ở 8.4.

Thêm hàm `cancelSkip` vào `AppOpenManager`, ngay dưới `skipNext()`:

```kotlin
    fun cancelSkip() {
        skipNext = false
    }
```

**Dùng:** thay `startActivity(...)` bằng `startOutsideApp(...)` ở **mọi** chỗ mở ra ngoài app:

```kotlin
// Edge: xin quyền overlay
startOutsideApp(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))

// Edge: Usage Access
startOutsideApp(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))

// Flash Alert: Notification Access
startOutsideApp(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))

// Setting: Share app
startOutsideApp(Intent.createChooser(shareIntent, null))

// Setting: Rate app
startOutsideApp(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")))

// Setting: Privacy policy
startOutsideApp(Intent(Intent.ACTION_VIEW, Uri.parse(privacyUrl)))
```

Nếu chỗ đó dùng **`registerForActivityResult`** (mở cài đặt rồi chờ kết quả) thì gọi skip ngay trước `launch`:

```kotlin
AppOpenManager.skipNext()
overlayPermissionLauncher.launch(intent)
```

→ **Hộp thoại xin quyền runtime** (Camera, Notification qua `requestPermissions` hoặc `RequestPermission()`) thì **không cần**: nó là cửa sổ nhỏ đè lên, app không vào nền, `onStart` không chạy.

> 💡 **Tìm chỗ cần sửa:** **Edit → Find → Find in Files** (Ctrl + Shift + F), tìm lần lượt `Settings.ACTION_`, `Intent.ACTION_VIEW`, `ACTION_SEND`, `createChooser`, `market://`. Mỗi kết quả là một chỗ cần đổi sang `startOutsideApp`.

### 8.4. Hạn chế cần biết

`skipNext` chỉ xóa khi **có lần quay lại**. Trường hợp màn ngoài app **không mở được** đã được `startOutsideApp` xử lý bằng `cancelSkip()`. Trường hợp còn lại: người dùng click quảng cáo nhưng quảng cáo không mở được trang nào. Khi đó lần quay lại thật sự sau đó sẽ bị bỏ qua một lần. Chấp nhận được: chỉ mất một lượt quảng cáo, không vi phạm gì.

### 8.5. "Không hiển thị cùng lúc 2 ads full màn" đã được xử lý ở đâu?

Checklist lấy ví dụ: **App Open đè lên Inter**. Có 3 lớp bảo vệ:

| Lớp | Code | Chặn trường hợp |
|---|---|---|
| Khóa chung | `AdsManager.isFullscreenShowing` trong `showIfAvailable` (Phần 7.2) và `tryLockFullscreen()` (Phần 7.4) | Đang xem inter/reward thì bấm Home rồi quay lại: App Open **không** hiện đè |
| Không nhớ `AdActivity` | `if (!AdsManager.isFullscreenShowing)` trong `onActivityStarted` (Phần 4.5) | App Open không bao giờ chọn màn quảng cáo của Google làm chỗ hiện |
| Click quảng cáo | `onAdClicked → skipNext()` (Phần 8.3 A) | Bấm vào inter ra trình duyệt, quay lại: **không** hiện App Open ngay sau inter |

Ngược lại, khi App Open đang hiện thì Inter và Reward cũng bị chặn, vì `showInterThen` / `showRewarded` kiểm tra `isFullscreenShowing` ở dòng đầu tiên.

---

## Phần 9 — Gắn vào app

### 9.1. `App.kt`: khởi tạo

```kotlin
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        AppOpenManager.init(this)
    }
}
```

→ Phải ở `Application.onCreate`, vì nó chạy **trước mọi Activity**, nên `onActivityStarted` của màn đầu tiên cũng bắt được.
→ `init` chỉ **đăng ký nghe**, không load quảng cáo, không init SDK. Phù hợp với việc init SDK đã chuyển sang màn đầu tiên.

### 9.2. Màn đầu tiên (Home): load sẵn

Kịch bản: *"Load ads khi user mở app."* Thêm vào khối `initOnce` đã có:

```kotlin
AdsManager.initOnce(this) {
    AdsManager.loadBanner(this, binding.bannerContainer, AdPlacement.BANNER_ALL)
    AdsManager.preloadInter(this, AdPlacement.INTER_HOME)
    AppOpenManager.preload()          // ← thêm dòng này
}
```

→ Gọi **sau** khi SDK init xong. Lúc người dùng bấm Home rồi quay lại, quảng cáo đã sẵn sàng.

### 9.3. Thêm `skipNext()` ở các chỗ đã liệt kê

- 4 chỗ `onAdClicked` trong `AdsManager` (8.3 A).
- Trước mọi `startActivity` ra cài đặt hệ thống trong màn Edge và Flash Alert (8.3 B).

---

## Phần 10 — Kiểm thử

Lọc Logcat: `tag:Ads`.

| Làm gì | Kết quả đúng |
|---|---|
| Mở app lần đầu | **Không** có App Open. Logcat có `app_open_resume loaded` |
| Bấm **Home**, đợi 2 giây, mở lại app | App Open "Test Ad" hiện toàn màn. Đóng thì về đúng màn đang đứng. Logcat có `loaded` lại |
| Lặp lại ngay | Lần này có thể chưa load xong: log `skip app_open_resume: chưa load hoặc hết hạn`, không hiện. Đợi vài giây rồi thử lại thì hiện |
| **Xoay màn hình** | **Không** hiện (xoay không phải vào nền) |
| Bấm vào **banner**, ra trình duyệt, quay lại | **Không** hiện. Log `skip ...: quay lại từ click ads / màn hệ thống` |
| Đang xem **inter** thì bấm Home, mở lại | **Không** có App Open đè lên inter. Log `đang có quảng cáo toàn màn khác` |
| Màn Edge, mở cài đặt overlay, quay lại | **Không** hiện |
| Setting → Share / Rate / Privacy, rồi quay lại | **Không** hiện |
| Khi App Open đang hiện | **Không** thấy chút nào của màn app phía sau: chỉ có quảng cáo + nền "Welcome back" |
| Đóng App Open | Màn che biến mất, app bấm được bình thường |
| Đang xem **inter** thì bấm Home, mở lại | Chỉ có inter, **không** có App Open đè lên |
| Mở hộp thoại xin quyền Camera, chọn Cho phép | **Không** hiện (app không vào nền) |
| `AdConfig.overrideForDebug(AdConfig.KEY_CONFIG_ADS, false)` | Không bao giờ hiện |
| Chế độ máy bay, Home rồi mở lại | Không hiện, không crash |

> 💡 Chuyển app quá nhanh (dưới khoảng 0,7 giây) có thể không được tính là vào nền, do độ trễ của `ProcessLifecycleOwner`. Khi test, đợi 1–2 giây ngoài màn Home rồi mới mở lại.

### Câu hỏi nên hỏi lead

- Có màn nào **không được** hiện App Open không? Ví dụ màn đang **bật đèn flash / chạy LED** (Play LED), hay màn Splash sau này. Nếu có, thêm vào `excludedActivities`.
- Có cần **cooldown** giữa App Open và Inter không? Ví dụ vừa đóng inter 10 giây đã ra nền rồi quay lại thì có hiện App Open không. Sheet chưa ghi.

---

## Phụ lục — File hoàn chỉnh để đối chiếu

```kotlin
package com.example.flashlight.core.ads

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.example.flashlight.R
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.appopen.AppOpenAd
import java.lang.ref.WeakReference

object AppOpenManager : Application.ActivityLifecycleCallbacks, DefaultLifecycleObserver {

    private const val TAG = "Ads"
    private const val EXPIRE_MS = 4 * 60 * 60 * 1000L
    private val placement = AdPlacement.APP_OPEN_RESUME

    private lateinit var app: Application
    private var currentActivity: WeakReference<Activity>? = null

    private var cachedAd: AppOpenAd? = null
    private var loadedAt = 0L
    private var isLoading = false

    private var isColdStart = true
    private var skipNext = false
    private var coverView: WeakReference<View>? = null

    private val excludedActivities: Set<Class<out Activity>> = setOf(
        // SplashActivity::class.java,
    )

    // ===== Khởi tạo (gọi ở App.onCreate) =====
    fun init(application: Application) {
        app = application
        application.registerActivityLifecycleCallbacks(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    // ===== Bỏ qua lần quay lại tiếp theo =====
    fun skipNext() {
        skipNext = true
    }

    fun cancelSkip() {
        skipNext = false
    }

    // ===== Load =====
    private fun isFresh(): Boolean =
        cachedAd != null && SystemClock.elapsedRealtime() - loadedAt < EXPIRE_MS

    fun preload() {
        if (!::app.isInitialized) return
        if (!AdsManager.canRequest(app)) return
        if (isLoading || isFresh()) return
        isLoading = true

        AppOpenAd.load(
            app,
            placement.unitId,
            AdRequest.Builder().build(),
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) {
                    isLoading = false
                    ad.onPaidEventListener = AdRevenueTracker.listener(placement) { ad.responseInfo }
                    cachedAd = ad
                    loadedAt = SystemClock.elapsedRealtime()
                    Log.d(TAG, "${placement.key} loaded")
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    isLoading = false
                    cachedAd = null
                    Log.w(TAG, "${placement.key} lỗi: $error")
                }
            }
        )
    }

    // ===== App quay lại foreground =====
    override fun onStart(owner: LifecycleOwner) {
        if (isColdStart) {
            isColdStart = false
            return
        }
        if (skipNext) {
            skipNext = false
            Log.d(TAG, "skip ${placement.key}: quay lại từ click ads / màn hệ thống")
            return
        }
        val activity = currentActivity?.get() ?: return
        showIfAvailable(activity)
    }

    // ===== Show =====
    private fun showIfAvailable(activity: Activity) {
        val skipReason = when {
            !AdsManager.canRequest(activity) -> "ads đang tắt"
            activity.isFinishing || activity.isDestroyed -> "activity đang đóng"
            activity::class.java in excludedActivities -> "màn ${activity::class.java.simpleName} bị loại trừ"
            AdsManager.isFullscreenShowing -> "đang có quảng cáo toàn màn khác"
            !isFresh() -> "chưa load hoặc hết hạn"
            else -> null
        }
        if (skipReason != null) {
            Log.d(TAG, "skip ${placement.key}: $skipReason")
            preload()
            return
        }

        val ad = cachedAd ?: return
        if (!AdsManager.tryLockFullscreen()) return
        cachedAd = null

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                hideCover()
                AdsManager.releaseFullscreenLock()
                preload()
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                hideCover()
                AdsManager.releaseFullscreenLock()
                Log.w(TAG, "${placement.key} show lỗi: $error")
                preload()
            }
            override fun onAdClicked() {
                skipNext()
            }
        }
        showCover(activity)
        ad.show(activity)
    }

    // ===== Màn che: nền không được trong suốt =====
    private fun showCover(activity: Activity) {
        val root = activity.window.decorView as? ViewGroup ?: return
        val cover = activity.layoutInflater.inflate(R.layout.view_app_open_cover, root, false)
        root.addView(cover)
        coverView = WeakReference(cover)
    }

    private fun hideCover() {
        val cover = coverView?.get() ?: return
        (cover.parent as? ViewGroup)?.removeView(cover)
        coverView = null
    }

    // ===== Theo dõi Activity trên cùng =====
    override fun onActivityStarted(activity: Activity) {
        if (!AdsManager.isFullscreenShowing) {
            currentActivity = WeakReference(activity)
        }
    }

    override fun onActivityDestroyed(activity: Activity) {
        if (currentActivity?.get() === activity) currentActivity = null
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityResumed(activity: Activity) {}
    override fun onActivityPaused(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
}
```
