# B2 — Native full screen: nút X che thanh giờ/pin, cần đưa vào trong khung quảng cáo

## 1. Hiện tượng

Ở màn quảng cáo native toàn màn hình (`NativeFullActivity` — dùng cho `native_full_splash`,
`native_full_after_inter`; và `NativeFullPageFragment` — dùng trong ViewPager Onboarding cho
`native_obd12_full`, `native_obd34_full`), nút đóng (X) và số đếm ngược bị thanh trạng thái
(giờ, pin, sóng) của hệ thống đè lên, rất khó bấm hoặc che mất luôn.

## 2. Nguyên nhân

Project khai báo `compileSdk`/`targetSdk = 37` (`app/build.gradle.kts`). Từ Android 15
(API 35) trở lên, **targetSdk ≥ 35 bắt buộc edge-to-edge**: hệ thống tự vẽ nội dung app tràn ra
sau thanh trạng thái/thanh điều hướng, kể cả khi app không tự gọi `enableEdgeToEdge()`. App phải
**tự chừa khoảng trống** (padding) bằng tay cho các View nằm sát mép trên/dưới, nếu không chúng
sẽ bị vẽ đè lên dưới system bar.

`AndroidManifest.xml:135-137` khai báo `NativeFullActivity` **không có `android:theme`** riêng →
kế thừa theme mặc định `@style/Theme.FlashLight` của `<application>` — không có gì đặc biệt ngăn
edge-to-edge ở đây, nghĩa là `NativeFullActivity` chắc chắn bị ảnh hưởng bởi quy tắc edge-to-edge
bắt buộc nói trên.

Mở `app/src/main/java/com/example/flashlight/ui/ads/NativeFullActivity.kt`, hàm `onCreate`
(dòng 29-57): **không có bất kỳ dòng nào xử lý padding/inset cho system bars.** Đáng chú ý:
dòng 15 đã có sẵn `import com.example.flashlight.core.ui.fitSystemBars` nhưng **hàm này chưa
từng được gọi ở đâu trong file** — gần như chắc chắn người viết đã định gọi nhưng quên, hoặc bị
xoá nhầm lúc sửa code.

So sánh với `NativeFullPageFragment.kt` (dùng chung layout `native_ad_full.xml`/
`activity_native_full.xml`), hàm `onViewCreated` **đã có** xử lý inset đúng cách:
```kotlin
ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
    val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
    v.updatePadding(top = bars.top, bottom = bars.bottom)
    insets
}
ViewCompat.requestApplyInsets(view)
```
→ Đây là bằng chứng rõ nhất: **cùng 1 bộ layout, 2 nơi dùng, chỉ 1 nơi (`NativeFullActivity`)
quên xử lý inset** — đúng là lỗi thiếu sót, không phải cố ý.

Thêm vào đó, `activity_native_full.xml:14-39` đặt thanh đếm ngược + nút X thành **1 khối riêng,
nằm NGOÀI khung quảng cáo** (`adSlot`), dùng `layout_marginTop="44dp"` cố định để chừa chỗ — con
số 44dp này không liên quan gì tới chiều cao thật của status bar trên từng máy (mỗi máy/mỗi chế
độ hiển thị có chiều cao status bar khác nhau), nên dù có vá thêm padding cho đúng, cách làm
"đoán cứng 44dp" này vẫn không bền.

## 3. Cách sửa

### Bước 1 — Vá ngay nguyên nhân chính: gọi `fitSystemBars()` cho `NativeFullActivity`

Mở `NativeFullActivity.kt`, tìm đoạn `onCreate` (dòng 29-57), chỗ vừa `setContentView` xong:

**Trước:**
```kotlin
        binding = ActivityNativeFullBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val adView = layoutInflater.inflate(R.layout.native_ad_full, binding.adSlot, false) as NativeAdView
```
**Sau:**
```kotlin
        binding = ActivityNativeFullBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.fitSystemBars()
        val adView = layoutInflater.inflate(R.layout.native_ad_full, binding.adSlot, false) as NativeAdView
```
Giải thích: `fitSystemBars()` (đã có sẵn trong `core/ui/SystemBars.kt`, đã được import sẵn ở
dòng 15 của chính file này) tự cộng thêm padding-top = chiều cao status bar thật và
padding-bottom = chiều cao navigation bar thật vào `binding.root` — không cần đoán số dp cố định
nào cả, đúng với MỌI máy. Đây là hàm **y hệt** các màn khác trong app đang dùng (`LedActivity`,
`ScreenLightActivity`...) nên không phải viết thêm code mới, chỉ cần gọi đúng chỗ.

### Bước 2 — Dọn layout: bỏ margin đoán mò 44dp ở `adSlot`

Mở `app/src/main/res/layout/activity_native_full.xml`, dòng 7-11:

**Trước:**
```xml
    <FrameLayout
        android:id="@+id/adSlot"
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:layout_marginTop="44dp" />
```
**Sau:**
```xml
    <FrameLayout
        android:id="@+id/adSlot"
        android:layout_width="match_parent"
        android:layout_height="match_parent" />
```
Giải thích: bỏ `layout_marginTop="44dp"` vì giờ `binding.root` (ở Bước 1) đã tự có padding đúng
bằng chiều cao system bar thật rồi — không cần cộng thêm 44dp đoán mò cho thanh đếm ngược/nút X
nữa (lý do thanh đó dời vào trong `adSlot` ở Bước 3 dưới đây).

### Bước 3 — Dời thanh đếm ngược + nút X vào bên trong `native_ad_full.xml`

Đây là thay đổi cấu trúc: thay vì 1 thanh riêng vẽ ĐÈ LÊN quảng cáo (nằm ngoài `NativeAdView`),
đưa `tvCountdown` + `btnClose` vào làm 1 hàng ngang NẰM TRONG chính khung quảng cáo
(`native_ad_full.xml`), ở góc TRÁI, phía trên hàng "Ad + icon + tiêu đề" hiện có — để không đè
lên icon AdChoices (Google luôn tự vẽ ở góc PHẢI TRÊN của `NativeAdView`, ngoài tầm kiểm soát của
layout mình) và không đè lên nhãn "Ad".

⚠️ Quan trọng: `tvCountdown`/`btnClose` phải nằm NGOÀI vai trò "asset" của `NativeAdView` — tức
là KHÔNG được gọi `nativeAdView.iconView = ...`/`callToActionView = ...` hay bất kỳ dòng gán asset
nào trỏ vào 2 view này trong `NativeAdBinder.bind(...)`. Mở `core/ads/NativeAdBinder.kt` kiểm tra
lại: file đó chỉ gán `headlineView`, `bodyView`, `mediaView`, `iconView`, `callToActionView` —
không đụng tới `tvCountdown`/`btnClose`, nên bước này an toàn, không cần sửa `NativeAdBinder.kt`.

Mở `app/src/main/res/layout/native_ad_full.xml`, tìm đoạn đầu (dòng 8-13, ngay sau
`<LinearLayout ... padding="16dp">` mở ra, trước hàng "Ad + icon + headline" ở dòng 14):

**Trước:**
```xml
    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:orientation="vertical"
        android:padding="16dp">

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
```
**Sau:**
```xml
    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:orientation="vertical"
        android:padding="16dp">

        <!-- Hàng đếm ngược / nút đóng: nằm TRONG khung quảng cáo, góc trái, KHÔNG phải asset -->
        <FrameLayout
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:layout_gravity="start"
            android:layout_marginBottom="8dp">

            <TextView
                android:id="@+id/tvCountdown"
                android:layout_width="28dp"
                android:layout_height="28dp"
                android:background="@drawable/bg_native_skeleton"
                android:gravity="center"
                android:textColor="@color/text_primary"
                android:textSize="12sp" />

            <ImageView
                android:id="@+id/btnClose"
                android:layout_width="32dp"
                android:layout_height="32dp"
                android:background="?attr/selectableItemBackgroundBorderless"
                android:contentDescription="ad close"
                android:padding="6dp"
                android:src="@drawable/ic_close"
                android:visibility="gone" />
        </FrameLayout>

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
```
Giải thích: thêm 1 `FrameLayout` mới làm hàng ĐẦU TIÊN trong cột dọc (trước hàng "Ad+icon+tiêu
đề"), `layout_gravity="start"` để nó bám mép trái, `wrap_content` để không lan sang phải (chừa
chỗ an toàn cho AdChoices ở góc phải). `tvCountdown`/`btnClose` giữ nguyên id, giữ nguyên toàn bộ
thuộc tính cũ (chỉ bỏ `layout_gravity="center_vertical|start"` vì giờ `FrameLayout` cha đã tự
canh trái rồi, không cần set lại trên từng view con).

Sau bước này, `activity_native_full.xml` chỉ còn `adSlot`, xoá hẳn khối `<!-- Thanh trên cùng -->`
(dòng 13-39 cũ):

**Trước (toàn bộ `activity_native_full.xml` sau Bước 2):**
```xml
<?xml version="1.0" encoding="utf-8"?>
<FrameLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="@color/background">

    <FrameLayout
        android:id="@+id/adSlot"
        android:layout_width="match_parent"
        android:layout_height="match_parent" />

    <!-- Thanh trên cùng: đếm ngược / nút X, NGOÀI khung quảng cáo -->
    <FrameLayout
        android:layout_width="match_parent"
        android:layout_height="44dp"
        android:paddingHorizontal="12dp">

        <TextView
            android:id="@+id/tvCountdown"
            android:layout_width="28dp"
            android:layout_height="28dp"
            android:layout_gravity="center_vertical|start"
            android:background="@drawable/bg_native_skeleton"
            android:gravity="center"
            android:textColor="@color/text_primary"
            android:textSize="12sp" />

        <ImageView
            android:id="@+id/btnClose"
            android:layout_width="32dp"
            android:layout_height="32dp"
            android:layout_gravity="center_vertical|start"
            android:background="?attr/selectableItemBackgroundBorderless"
            android:contentDescription="ad close"
            android:padding="6dp"
            android:src="@drawable/ic_close"
            android:visibility="gone" />
    </FrameLayout>
</FrameLayout>
```
**Sau:**
```xml
<?xml version="1.0" encoding="utf-8"?>
<FrameLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="@color/background">

    <FrameLayout
        android:id="@+id/adSlot"
        android:layout_width="match_parent"
        android:layout_height="match_parent" />
</FrameLayout>
```
Giải thích: `tvCountdown`/`btnClose` đã chuyển hẳn vào `native_ad_full.xml` ở Bước 3 nên không
còn cần khai báo trùng ở `activity_native_full.xml` nữa — `ActivityNativeFullBinding` từ giờ chỉ
còn tham chiếu `binding.adSlot`, không còn `binding.tvCountdown`/`binding.btnClose`.

### Bước 4 — Sửa `NativeFullActivity.kt`: lấy `tvCountdown`/`btnClose` từ `adView` thay vì `binding`

Vì 2 view đó không còn trong `ActivityNativeFullBinding` nữa, mọi chỗ đang viết
`binding.tvCountdown`/`binding.btnClose` phải đổi sang lấy từ `adView` (biến cục bộ đang giữ
`NativeAdView` vừa `inflate` ra).

Mở `NativeFullActivity.kt`, đầu file thêm 2 import (ngay dưới dòng 8 `import androidx.core.view.isVisible`):

**Trước (dòng 7-9):**
```kotlin
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
```
**Sau:**
```kotlin
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
```

Thêm 2 field lưu view (ngay dưới dòng khai báo `private var canClose = false`, trong phần khai
báo field đầu class — khoảng dòng 25-27):

**Trước:**
```kotlin
    private lateinit var binding: ActivityNativeFullBinding
    private var nativeAd: NativeAd? = null
    private var canClose = false
```
**Sau:**
```kotlin
    private lateinit var binding: ActivityNativeFullBinding
    private var nativeAd: NativeAd? = null
    private var canClose = false
    private lateinit var tvCountdown: TextView
    private lateinit var btnClose: ImageView
```

Trong `onCreate`, ngay sau dòng `binding.adSlot.addView(adView)` (dòng ~48), gán 2 field này từ
chính `adView` vừa thêm vào:

**Trước (dòng 42-52):**
```kotlin
        binding = ActivityNativeFullBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.fitSystemBars()
        val adView = layoutInflater.inflate(R.layout.native_ad_full, binding.adSlot, false) as NativeAdView
        NativeAdBinder.bind(ad, adView)
        binding.adSlot.addView(adView)

        // (3) Nút X theo config
        setupClose(AdConfig.nativeFullCloseDelaySec)
        binding.btnClose.setOnClickListener { finish() }
        onBackPressedDispatcher.addCallback(this) {
            if (canClose) finish()
        }
```
**Sau:**
```kotlin
        binding = ActivityNativeFullBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.fitSystemBars()
        val adView = layoutInflater.inflate(R.layout.native_ad_full, binding.adSlot, false) as NativeAdView
        NativeAdBinder.bind(ad, adView)
        binding.adSlot.addView(adView)
        tvCountdown = adView.findViewById(R.id.tvCountdown)
        btnClose = adView.findViewById(R.id.btnClose)

        // (3) Nút X theo config
        setupClose(AdConfig.nativeFullCloseDelaySec)
        btnClose.setOnClickListener { finish() }
        onBackPressedDispatcher.addCallback(this) {
            if (canClose) finish()
        }
```
Giải thích: `adView.findViewById(R.id.tvCountdown)` tìm đúng `TextView` vừa được chuyển vào
`native_ad_full.xml` ở Bước 3 (cùng 1 `R.id`, không đổi tên nên không cần sửa gì khác). Gán vào
field `tvCountdown`/`btnClose` để 2 hàm `setupClose`/`showCloseButton` phía dưới dùng lại được mà
không phải sửa thêm.

Cuối cùng, trong 2 hàm `setupClose` và `showCloseButton` (dòng 60-80), đổi mọi `binding.tvCountdown`
→ `tvCountdown` và `binding.btnClose` → `btnClose`:

**Trước:**
```kotlin
    private fun setupClose(delaySec: Long) {
        when {
            delaySec < 0 -> {                    // -1: không có nút X, chỉ Back
                binding.tvCountdown.isVisible = false
                canClose = true
            }
            delaySec == 0L -> showCloseButton()   // 0: hiện X ngay
            else -> lifecycleScope.launch {       // N: đếm ngược N giây
                for (second in delaySec downTo 1) {
                    binding.tvCountdown.text = second.toString()
                    delay(1000)
                }
                showCloseButton()
            }
        }
    }

    private fun showCloseButton() {
        binding.tvCountdown.isVisible = false
        binding.btnClose.isVisible = true
        canClose = true
    }
```
**Sau:**
```kotlin
    private fun setupClose(delaySec: Long) {
        when {
            delaySec < 0 -> {                    // -1: không có nút X, chỉ Back
                tvCountdown.isVisible = false
                canClose = true
            }
            delaySec == 0L -> showCloseButton()   // 0: hiện X ngay
            else -> lifecycleScope.launch {       // N: đếm ngược N giây
                for (second in delaySec downTo 1) {
                    tvCountdown.text = second.toString()
                    delay(1000)
                }
                showCloseButton()
            }
        }
    }

    private fun showCloseButton() {
        tvCountdown.isVisible = false
        btnClose.isVisible = true
        canClose = true
    }
```
Giải thích: logic đếm ngược/hiện nút X giữ nguyên 100%, chỉ đổi nguồn lấy view.

### Bước 5 — Sửa `NativeFullPageFragment.kt` tương tự

File này cũng dùng chung `activity_native_full.xml`/`native_ad_full.xml`, và cũng đang đọc
`binding.tvCountdown`/`binding.btnClose` (những view giờ không còn trong binding nữa), nên phải
sửa y hệt Bước 4.

Mở `NativeFullPageFragment.kt`, thêm field (ngay dưới dòng `private var countdownJob: Job? = null`):

**Trước:**
```kotlin
    private var canClose = false
    private var countdownJob: Job? = null
```
**Sau:**
```kotlin
    private var canClose = false
    private var countdownJob: Job? = null
    private var tvCountdown: android.widget.TextView? = null
    private var btnClose: android.widget.ImageView? = null
```
Giải thích: dùng kiểu **nullable** (`?`) thay vì `lateinit` như bên `NativeFullActivity`, vì ở
đây có nhánh "không có `ad`" (dòng `canClose = true` trong `onViewCreated`) — lúc đó sẽ KHÔNG có
`adView` nào được tạo ra, nên không có gì để `findViewById`. Nullable giúp các chỗ dùng sau
(`onResume`) không bị crash khi rơi vào đúng nhánh hiếm gặp này.

Trong `onViewCreated` (dòng 35-58), chỗ đang tạo `adView`:

**Trước:**
```kotlin
        // (2) Mượn quảng cáo từ Activity và hiển thị
        val ad = host.fullAdFor(placement)
        if (ad != null) {
            val adView = layoutInflater.inflate(R.layout.native_ad_full, binding.adSlot, false) as NativeAdView
            NativeAdBinder.bind(ad, adView)
            binding.adSlot.addView(adView)
        } else {
            canClose = true     // không có ad (hiếm) → cho qua luôn
        }

        binding.btnClose.setOnClickListener { host.goNext() }
```
**Sau:**
```kotlin
        // (2) Mượn quảng cáo từ Activity và hiển thị
        val ad = host.fullAdFor(placement)
        if (ad != null) {
            val adView = layoutInflater.inflate(R.layout.native_ad_full, binding.adSlot, false) as NativeAdView
            NativeAdBinder.bind(ad, adView)
            binding.adSlot.addView(adView)
            tvCountdown = adView.findViewById(R.id.tvCountdown)
            btnClose = adView.findViewById(R.id.btnClose)
            btnClose?.setOnClickListener { host.goNext() }
        } else {
            canClose = true     // không có ad (hiếm) → cho qua luôn
        }
```
Giải thích: gán `tvCountdown`/`btnClose` giống Bước 4, và dời luôn dòng
`setOnClickListener { host.goNext() }` vào ĐÚNG bên trong nhánh `if (ad != null)` — vì nếu không
có `ad` thì cũng không có nút X nào để gán listener nữa (trước đây dòng này nằm NGOÀI nhánh
if/else, gọi `binding.btnClose` sẽ không còn hợp lệ sau khi bỏ view này khỏi binding).

Trong `onResume` (dòng 61-78) và `showClose` (dòng 85-90), đổi mọi `binding.tvCountdown`/
`binding.btnClose` sang gọi qua dấu `?.` (vì giờ là nullable):

**Trước:**
```kotlin
    override fun onResume() {
        super.onResume()
        val delaySec = AdConfig.nativeFullCloseDelaySec
        when {
            delaySec < 0 -> {                       // -1: không có X, vuốt để qua
                binding.tvCountdown.isVisible = false
                binding.btnClose.isVisible = false
                host.setSwipeEnabled(true)
            }
            canClose || delaySec == 0L -> showClose()
            else -> {                               // N giây: khóa vuốt, đếm ngược
                host.setSwipeEnabled(false)
                countdownJob = viewLifecycleOwner.lifecycleScope.launch {
                    for (second in delaySec downTo 1) {
                        binding.tvCountdown.isVisible = true
                        binding.tvCountdown.text = second.toString()
                        delay(1000)
                    }
                    showClose()
                }
            }
        }
    }
```
**Sau:**
```kotlin
    override fun onResume() {
        super.onResume()
        val delaySec = AdConfig.nativeFullCloseDelaySec
        when {
            delaySec < 0 -> {                       // -1: không có X, vuốt để qua
                tvCountdown?.isVisible = false
                btnClose?.isVisible = false
                host.setSwipeEnabled(true)
            }
            canClose || delaySec == 0L -> showClose()
            else -> {                               // N giây: khóa vuốt, đếm ngược
                host.setSwipeEnabled(false)
                countdownJob = viewLifecycleOwner.lifecycleScope.launch {
                    for (second in delaySec downTo 1) {
                        tvCountdown?.isVisible = true
                        tvCountdown?.text = second.toString()
                        delay(1000)
                    }
                    showClose()
                }
            }
        }
    }
```
Và:

**Trước:**
```kotlin
    private fun showClose() {
        canClose = true
        binding.tvCountdown.isVisible = false
        binding.btnClose.isVisible = true
        host.setSwipeEnabled(true)
    }
```
**Sau:**
```kotlin
    private fun showClose() {
        canClose = true
        tvCountdown?.isVisible = false
        btnClose?.isVisible = true
        host.setSwipeEnabled(true)
    }
```
Giải thích: `?.` là "gọi nếu khác null, không có gì thì bỏ qua, không crash" — đúng ý cho trường
hợp hiếm "không có ad" đã nói ở trên.

**Lưu ý:** `ViewCompat.setOnApplyWindowInsetsListener` trong `NativeFullPageFragment.kt` (dòng
40-45) đã đúng rồi, **không cần sửa gì** — chỉ áp dụng Bước 1-5 bổ sung thêm phần tìm view mới.

## 4. Điểm kiểm tra

| Làm gì | Kết quả đúng |
|---|---|
| Mở `NativeFullActivity` (vd sau `inter_splash` khi về Language) trên máy có notch/status bar lớn | Nút X / số đếm ngược nằm RÕ RÀNG dưới status bar, không bị icon giờ/pin/sóng che |
| Đợi hết đếm ngược, bấm X | Đóng quảng cáo bình thường như cũ |
| Mở trang quảng cáo trong Onboarding (`NativeFullPageFragment`, vd `native_obd12_full`) | Nút X / đếm ngược cũng không bị che, vị trí nhất quán với `NativeFullActivity` |
| Trường hợp hiếm: Onboarding không có sẵn `ad` cho trang quảng cáo | Không crash (do `tvCountdown`/`btnClose` nullable), tự cho qua trang (`canClose = true` như cũ) |
| Nhìn tổng thể khung quảng cáo | Icon AdChoices (Google tự vẽ góc phải trên) không bị nút X/đếm ngược che hay đè lên |
| `adb logcat -d | grep -i "FATAL\|AndroidRuntime"` | Không crash |

## 5. Câu cần hỏi lead

- Vị trí "góc trái, hàng đầu, phía trên nhãn Ad" có đúng ý lead muốn không, hay lead muốn nút X ở
  góc phải DƯỚI AdChoices (phải thiết kế lại khoảng cách để không đè lên AdChoices, phức tạp hơn)?
- `44dp` cũ (đã bỏ) có phải số cố định do lead yêu cầu cho 1 thiết kế cụ thể nào không, hay chỉ là
  số tạm người viết code tự đoán? Nếu là yêu cầu thiết kế thật, cần xem lại toàn bộ khoảng cách
  sau khi đổi sang `fitSystemBars()`.
