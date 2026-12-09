# U1 — Home: bấm cả ô mới chuyển màn (không chỉ bấm đúng nút con)

Phạm vi: `app/src/main/res/layout/activity_home.xml` và
`app/src/main/java/com/example/flashlight/ui/home/HomeActivity.kt`.

## 1. Hiện tượng

Ở màn Home, mỗi ô tính năng (Flash, Flash Alert, Screenlight, Edge Lighting) hiện
chỉ phản hồi khi bấm **trúng đúng nút/mũi tên nhỏ bên trong ô** (ví dụ "Explore
Modes", mũi tên bên phải...). Bấm vào phần còn lại của ô (icon, tiêu đề, mô tả,
khoảng trống...) thì không có gì xảy ra.

Riêng ô LED (Hero section trên cùng) cũng vậy: bấm vào phần "lưới LED chạy chữ"
hoặc khoảng trống của ô không mở gì cả; chỉ nút "Play Now!" và chữ
"Custom Text →" là bấm được.

Yêu cầu: bấm vào bất kỳ đâu trong ô (trừ vùng đã có nút con riêng) phải mở đúng
màn tương ứng. Với ô LED: bấm cả ô (trừ Play Now) → mở màn LED (Custom Text);
bấm riêng nút Play Now → mở màn Play LED, hành vi của Play Now phải giữ riêng,
không gộp vào hành vi của cả ô.

## 2. Nguyên nhân

Đọc `activity_home.xml` thì **5 ô đều đã có `android:id` trên root** rồi (không
thiếu id như có thể nghĩ ban đầu):

- `cardLed` — `FrameLayout`, dòng 95 (`activity_home.xml:95`)
- `cardFlash` — `LinearLayout`, dòng 287
- `cardAlert` — `LinearLayout`, dòng 346
- `cardScreenlight` — `LinearLayout`, dòng 414
- `cardEdge` — `LinearLayout`, dòng 614

Nhưng cả 5 root này **không có `android:clickable`, không có
`android:foreground`, và quan trọng nhất là không có `setOnClickListener` nào
gán cho chúng trong Kotlin**. Ví dụ `cardFlash` (`activity_home.xml:286-294`):

```xml
<LinearLayout
    android:id="@+id/cardFlash"
    android:layout_width="0dp"
    android:layout_height="wrap_content"
    android:layout_marginEnd="8dp"
    android:layout_weight="1"
    android:background="@drawable/bg_home_card_flash"
    android:orientation="vertical"
    android:padding="@dimen/home_card_padding">
```

Không có `foreground`/`clickable` → view này chưa từng được coi là có thể bấm.
Và trong `HomeActivity.kt`, hàm `setupClicks()` (dòng 109-155) chỉ gán
`setOnClickListener` cho các **nút/chữ con** bên trong ô, chưa bao giờ gán cho
chính `binding.cardFlash`, `binding.cardAlert`, `binding.cardScreenlight`,
`binding.cardEdge`, `binding.cardLed`:

```kotlin
binding.btnExploreModes.setOnClickListener {
    AdsManager.showInterThen(this, AdPlacement.INTER_HOME) {
        startActivity(Intent(this, FlashActivity::class.java))
    }
}
```

(`HomeActivity.kt:128-132`; tương tự với `btnSetUpAlerts`, `btnScreenlightOpen`, `tvAdjust`, `btnEdgeOpen`, `btnPlayNow`, `tvCustomText`.)

Đây chính là lý do: chỉ có `btnExploreModes`, `btnSetUpAlerts`,
`btnScreenlightOpen`, `tvAdjust`, `btnEdgeOpen`, `btnPlayNow`, `tvCustomText` là
có thể bấm được (vì chỉ chúng được gán `setOnClickListener` + có
`android:foreground="?attr/selectableItemBackground"` trong XML), còn `cardFlash`,
`cardAlert`, `cardScreenlight`, `cardEdge`, `cardLed` thì không — nên bấm vào
phần còn lại của ô không có phản hồi gì.

## 3. Cách sửa

Hướng đi: thêm `foreground` (ripple) + `clickable`/`focusable` cho root của 5 ô
trong XML, rồi gán thêm `setOnClickListener` cho chính 5 root đó trong Kotlin,
trỏ tới **cùng màn** mà nút con bên trong ô đang mở (riêng LED thì tách rõ: ô →
LedActivity, Play Now → LedPlayActivity).

Không dùng `MaterialCardView` vì toàn bộ 5 ô hiện là `LinearLayout`/`FrameLayout`
thường với `android:background` là drawable layer-list/shape có sẵn — đổi sang
`MaterialCardView` sẽ phải sửa lại toàn bộ cấu trúc nền (card đó có stroke,
gradient riêng theo từng ô), rủi ro vỡ layout không cần thiết. Cách rẻ và an
toàn nhất với layout hiện tại là `android:foreground="?attr/selectableItemBackground"`
— đây cũng chính là cách project đang dùng sẵn cho các nút con (`btnExploreModes`,
`btnScreenlightOpen`, `btnPlayNow`...), nên áp dụng tiếp lên root của ô là nhất
quán với phong cách code hiện tại, không cần thêm thư viện hay pattern mới.

Về việc ripple có bị "vuông" đè lên nền bo góc không: xem các drawable nền của
từng ô —

- `bg_home_card_flash.xml`, `bg_home_card_alert.xml`, `bg_home_card_screenlight.xml`:
  là `layer-list` gồm 2 lớp `<shape>`, **cả 2 lớp đều dùng
  `android:radius="@dimen/home_card_radius"` (24dp)** giống nhau.
- `bg_home_card_edge.xml`, `bg_home_card_led.xml`: là `<shape>` đơn, cũng
  `android:radius="@dimen/home_card_radius"`.

Vì mọi lớp nền của mọi ô đều cùng bán kính bo góc 24dp, nên chỉ cần set
`clipToOutline = true` cho root là ripple sẽ bị cắt đúng theo góc bo 24dp, không
lệch — giống cách `cardLed` đã làm sẵn trong `setupViews()`
(`HomeActivity.kt:88`: `binding.cardLed.clipToOutline = true`). Ta chỉ cần thêm
3 dòng tương tự cho `cardFlash`, `cardAlert`, `cardScreenlight`, `cardEdge`.

### Bước 1 — Thêm `foreground`/`clickable`/`focusable` cho ô LED

Mở `app/src/main/res/layout/activity_home.xml`, tìm (dòng 94-99):

```xml
            <!-- ========== THẺ LED ========== -->
            <FrameLayout
                android:id="@+id/cardLed"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="@dimen/home_header_to_card"
                android:background="@drawable/bg_home_card_led">
```

Thay bằng:

```xml
            <!-- ========== THẺ LED ========== -->
            <FrameLayout
                android:id="@+id/cardLed"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="@dimen/home_header_to_card"
                android:background="@drawable/bg_home_card_led"
                android:foreground="?attr/selectableItemBackground"
                android:clickable="true"
                android:focusable="true">
```

Giải thích:
- `android:foreground="?attr/selectableItemBackground"`: vẽ hiệu ứng ripple
  (gợn sóng) màu xám nhạt theo theme mặc định khi bấm, đè lên trên nội dung —
  đúng attr mà `btnExploreModes`, `btnPlayNow`... trong file này đang dùng.
- `android:clickable="true"`: báo cho Android biết view này có thể nhận sự
  kiện bấm (nếu không có dòng này, dù có gán `setOnClickListener` trong Kotlin
  thì Android vẫn tự bật `clickable` lúc runtime, nhưng ghi rõ trong XML giúp
  code dễ đọc, đúng chủ định ngay từ layout).
- `android:focusable="true"`: cho phép nhận focus (điều hướng bằng bàn phím/
  D-pad, hỗ trợ accessibility), đi kèm chuẩn với `clickable="true"`.

### Bước 2 — Thêm tương tự cho ô Flash

Tìm (dòng 286-294):

```xml
                <!-- Thẻ Flash -->
                <LinearLayout
                    android:id="@+id/cardFlash"
                    android:layout_width="0dp"
                    android:layout_height="wrap_content"
                    android:layout_marginEnd="8dp"
                    android:layout_weight="1"
                    android:background="@drawable/bg_home_card_flash"
                    android:orientation="vertical"
                    android:padding="@dimen/home_card_padding">
```

Thay bằng:

```xml
                <!-- Thẻ Flash -->
                <LinearLayout
                    android:id="@+id/cardFlash"
                    android:layout_width="0dp"
                    android:layout_height="wrap_content"
                    android:layout_marginEnd="8dp"
                    android:layout_weight="1"
                    android:background="@drawable/bg_home_card_flash"
                    android:foreground="?attr/selectableItemBackground"
                    android:clickable="true"
                    android:focusable="true"
                    android:orientation="vertical"
                    android:padding="@dimen/home_card_padding">
```

(3 dòng mới có ý nghĩa giống Bước 1, không lặp lại giải thích.)

### Bước 3 — Thêm tương tự cho ô Flash Alert

Tìm (dòng 345-353):

```xml
                <!-- Thẻ Flash Alert -->
                <LinearLayout
                    android:id="@+id/cardAlert"
                    android:layout_width="0dp"
                    android:layout_height="wrap_content"
                    android:layout_marginStart="8dp"
                    android:layout_weight="1"
                    android:background="@drawable/bg_home_card_alert"
                    android:orientation="vertical"
                    android:padding="@dimen/home_card_padding">
```

Thay bằng:

```xml
                <!-- Thẻ Flash Alert -->
                <LinearLayout
                    android:id="@+id/cardAlert"
                    android:layout_width="0dp"
                    android:layout_height="wrap_content"
                    android:layout_marginStart="8dp"
                    android:layout_weight="1"
                    android:background="@drawable/bg_home_card_alert"
                    android:foreground="?attr/selectableItemBackground"
                    android:clickable="true"
                    android:focusable="true"
                    android:orientation="vertical"
                    android:padding="@dimen/home_card_padding">
```

### Bước 4 — Thêm tương tự cho ô Screenlight

Tìm (dòng 413-423):

```xml
            <!-- ========== THẺ SCREENLIGHT ========== -->
            <LinearLayout
                android:id="@+id/cardScreenlight"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="@dimen/home_card_gap"
                android:background="@drawable/bg_home_card_screenlight"
                android:orientation="vertical"
                android:paddingStart="@dimen/home_card_padding"
                android:paddingTop="@dimen/home_card_padding"
                android:paddingEnd="@dimen/home_card_padding"
                android:paddingBottom="16dp">
```

Thay bằng:

```xml
            <!-- ========== THẺ SCREENLIGHT ========== -->
            <LinearLayout
                android:id="@+id/cardScreenlight"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="@dimen/home_card_gap"
                android:background="@drawable/bg_home_card_screenlight"
                android:foreground="?attr/selectableItemBackground"
                android:clickable="true"
                android:focusable="true"
                android:orientation="vertical"
                android:paddingStart="@dimen/home_card_padding"
                android:paddingTop="@dimen/home_card_padding"
                android:paddingEnd="@dimen/home_card_padding"
                android:paddingBottom="16dp">
```

Lưu ý: ô Screenlight có 2 nút con hiện tại là `btnScreenlightOpen` (mũi tên) và
`tvAdjust` (chữ "Adjust" + icon chevron) — cả hai **đều đang mở cùng một màn**
(`ScreenLightActivity`, xem Bước 7), nên không có xung đột khi thêm click cho
cả ô: bấm bất kỳ đâu trong ô này cũng chỉ ra một kết quả duy nhất.

### Bước 5 — Thêm tương tự cho ô Edge Lighting

Tìm (dòng 613-622):

```xml
            <!-- ========== THẺ EDGE LIGHTING ========== -->
            <LinearLayout
                android:id="@+id/cardEdge"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="@dimen/home_card_gap"
                android:background="@drawable/bg_home_card_edge"
                android:orientation="vertical"
                android:paddingStart="@dimen/home_card_padding"
                android:paddingTop="@dimen/home_card_padding"
                android:paddingEnd="@dimen/home_card_padding"
                android:paddingBottom="16dp">
```

Thay bằng:

```xml
            <!-- ========== THẺ EDGE LIGHTING ========== -->
            <LinearLayout
                android:id="@+id/cardEdge"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="@dimen/home_card_gap"
                android:background="@drawable/bg_home_card_edge"
                android:foreground="?attr/selectableItemBackground"
                android:clickable="true"
                android:focusable="true"
                android:orientation="vertical"
                android:paddingStart="@dimen/home_card_padding"
                android:paddingTop="@dimen/home_card_padding"
                android:paddingEnd="@dimen/home_card_padding"
                android:paddingBottom="16dp">
```

### Bước 6 — Cho ripple bo góc đúng (thêm `clipToOutline`)

Mở `app/src/main/java/com/example/flashlight/ui/home/HomeActivity.kt`, tìm
trong hàm `setupViews()` (dòng 87-91):

```kotlin
        binding.cardLed.clipToOutline = true
        binding.layoutMarquee.clipToOutline = true
        binding.btnScreenlightOpen.clipToOutline = true
        binding.btnEdgeOpen.clipToOutline = true
```

Thay bằng:

```kotlin
        binding.cardLed.clipToOutline = true
        binding.layoutMarquee.clipToOutline = true
        binding.btnScreenlightOpen.clipToOutline = true
        binding.btnEdgeOpen.clipToOutline = true
        binding.cardFlash.clipToOutline = true
        binding.cardAlert.clipToOutline = true
        binding.cardScreenlight.clipToOutline = true
        binding.cardEdge.clipToOutline = true
```

Giải thích: `clipToOutline = true` yêu cầu Android cắt (clip) toàn bộ nội dung
vẽ của view — bao gồm cả lớp `foreground` ripple vừa thêm ở Bước 2-5 — theo
đúng "outline" (đường viền) mà `background` của view sinh ra. Vì nền của 4 ô
này đều là shape bo góc 24dp (`@dimen/home_card_radius`, đã kiểm tra ở phần
Cách sửa phía trên), nên outline sinh ra là hình chữ nhật bo góc 24dp — ripple
sẽ bị cắt theo đúng hình đó, không bị vuông lồi ra ngoài 4 góc. `cardLed` đã có
sẵn dòng này từ trước, ta chỉ thêm 3 dòng còn thiếu cho 3 ô kia + ô Flash/Alert.

### Bước 7 — Thêm hàm dùng chung `openWithInter` và sửa `setupClicks()`

Mở `app/src/main/java/com/example/flashlight/ui/home/HomeActivity.kt`.

**7a. Thêm import `Activity`** — tìm đoạn đầu file (dòng 1-4):

```kotlin
package com.example.flashlight.ui.home

import android.content.Intent
import android.graphics.Color
```

Thay bằng:

```kotlin
package com.example.flashlight.ui.home

import android.app.Activity
import android.content.Intent
import android.graphics.Color
```

Giải thích: hàm dùng chung ở bước 7b nhận tham số kiểu
`Class<out Activity>` (tức "một class Activity bất kỳ"), nên cần import
`android.app.Activity`.

**7b. Thay toàn bộ hàm `setupClicks()`** — tìm đúng khối sau
(`HomeActivity.kt:109-155`, đây là toàn bộ nội dung hàm hiện tại):

```kotlin
    private fun setupClicks() {
        binding.btnCamera.setOnClickListener {
            AdsManager.showInterThen(this, AdPlacement.INTER_HOME) {
                startActivity(Intent(this, CameraActivity::class.java))
            }
        }
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        binding.btnPlayNow.setOnClickListener {
            AdsManager.showInterThen(this, AdPlacement.INTER_HOME) {
                startActivity(Intent(this, LedPlayActivity::class.java))
            }
        }
        binding.tvCustomText.setOnClickListener {
            AdsManager.showInterThen(this, AdPlacement.INTER_HOME) {
                startActivity(Intent(this, LedActivity::class.java))
            }
        }
        binding.btnExploreModes.setOnClickListener {
            AdsManager.showInterThen(this, AdPlacement.INTER_HOME) {
                startActivity(Intent(this, FlashActivity::class.java))
            }
        }
        binding.btnSetUpAlerts.setOnClickListener {
            AdsManager.showInterThen(this, AdPlacement.INTER_HOME) {
                startActivity(Intent(this, FlashAlertActivity::class.java))
            }
        }
        binding.btnScreenlightOpen.setOnClickListener {
            AdsManager.showInterThen(this, AdPlacement.INTER_HOME) {
                startActivity(Intent(this, ScreenLightActivity::class.java))
            }
        }
        binding.tvAdjust.setOnClickListener {
            AdsManager.showInterThen(this, AdPlacement.INTER_HOME) {
                startActivity(Intent(this, ScreenLightActivity::class.java))
            }
        }
        binding.btnEdgeOpen.setOnClickListener {
            AdsManager.showInterThen(this, AdPlacement.INTER_HOME) {
                startActivity(Intent(this, EdgeLightingActivity::class.java))
            }
        }
    }
```

Thay bằng:

```kotlin
    /**
     * Mở [target] sau khi (có thể) hiển thị quảng cáo xen giữa — dùng chung cho
     * mọi ô (card) và mọi nút con bên trong ô ở màn Home, để cả hai luôn trỏ tới
     * đúng 1 đích, qua đúng 1 đường AdsManager.showInterThen/INTER_HOME như cũ.
     */
    private fun openWithInter(target: Class<out Activity>) {
        AdsManager.showInterThen(this, AdPlacement.INTER_HOME) {
            startActivity(Intent(this, target))
        }
    }

    private fun setupClicks() {
        binding.btnCamera.setOnClickListener {
            AdsManager.showInterThen(this, AdPlacement.INTER_HOME) {
                startActivity(Intent(this, CameraActivity::class.java))
            }
        }
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        // ----- Thẻ LED (Hero section) -----
        // Bấm cả thẻ (trừ vùng nút Play Now) -> màn LED (Custom Text).
        binding.cardLed.setOnClickListener { openWithInter(LedActivity::class.java) }
        // Bấm đúng chữ "Custom Text →" -> cùng đích với bấm cả thẻ, giữ nguyên hành vi cũ.
        binding.tvCustomText.setOnClickListener { openWithInter(LedActivity::class.java) }
        // Nút "Play Now!" có đích RIÊNG: màn Play LED, không gộp với thẻ.
        binding.btnPlayNow.setOnClickListener { openWithInter(LedPlayActivity::class.java) }

        // ----- Thẻ Flash -----
        binding.cardFlash.setOnClickListener { openWithInter(FlashActivity::class.java) }
        binding.btnExploreModes.setOnClickListener { openWithInter(FlashActivity::class.java) }

        // ----- Thẻ Flash Alert -----
        binding.cardAlert.setOnClickListener { openWithInter(FlashAlertActivity::class.java) }
        binding.btnSetUpAlerts.setOnClickListener { openWithInter(FlashAlertActivity::class.java) }

        // ----- Thẻ Screenlight -----
        binding.cardScreenlight.setOnClickListener { openWithInter(ScreenLightActivity::class.java) }
        binding.btnScreenlightOpen.setOnClickListener { openWithInter(ScreenLightActivity::class.java) }
        binding.tvAdjust.setOnClickListener { openWithInter(ScreenLightActivity::class.java) }

        // ----- Thẻ Edge Lighting -----
        binding.cardEdge.setOnClickListener { openWithInter(EdgeLightingActivity::class.java) }
        binding.btnEdgeOpen.setOnClickListener { openWithInter(EdgeLightingActivity::class.java) }
    }
```

Giải thích từng phần:
- `openWithInter(target: Class<out Activity>)`: hàm chung thay cho việc lặp lại
  `AdsManager.showInterThen(this, AdPlacement.INTER_HOME) { startActivity(...) }`
  ở mọi nơi. Không đổi cách quảng cáo hoạt động — vẫn gọi đúng
  `AdsManager.showInterThen` với đúng `AdPlacement.INTER_HOME` như code cũ, chỉ
  gom logic lặp lại vào 1 chỗ để card và nút con dùng chung, tránh gõ sai/lệch
  giữa 2 nơi.
- `binding.cardLed.setOnClickListener { openWithInter(LedActivity::class.java) }`:
  gán hành vi mở màn LED cho chính toàn bộ ô LED.
- `binding.btnPlayNow.setOnClickListener { openWithInter(LedPlayActivity::class.java) }`:
  giữ `btnPlayNow` có đích riêng (`LedPlayActivity`), không bị đổi theo `cardLed`.
- Mỗi cặp "card + nút con" (`cardFlash`+`btnExploreModes`,
  `cardAlert`+`btnSetUpAlerts`, `cardScreenlight`+`btnScreenlightOpen`+`tvAdjust`,
  `cardEdge`+`btnEdgeOpen`) đều gọi `openWithInter` với **cùng đích**, nên bấm ô
  hay bấm nút con bên trong đều ra đúng 1 kết quả.

**Vì sao bấm trúng nút con không bị "chạy 2 lần" (card cha + nút con cùng
chạy)?** Android xử lý chạm theo cơ chế *dispatch từ ngoài vào trong, nhưng
quyết định "ai được coi là đã bấm" từ trong ra ngoài*: khi tay chạm xuống, hệ
thống dò tọa độ chạm (hit-test) từ view cha xuống tận view con nằm sâu nhất tại
đúng điểm chạm đó (vd `btnExploreModes`, `btnPlayNow`, `tvCustomText`...). Nếu
view con đó đang `clickable` (vì đã được gán `setOnClickListener`, kể cả không
phải con trực tiếp mà là con cháu nằm sâu như `tvCustomText`/`btnPlayNow` trong
`cardLed`), thì chính view con sẽ xử lý và "tiêu thụ" (consume) sự kiện chạm đó
trong `dispatchTouchEvent` của nó, trả về `true`. Khi đã trả `true`, các
`ViewGroup` cha phía trên (bao gồm `cardFlash`, `cardLed`...) nhận lại `true` từ
lệnh gọi đệ quy xuống con, nên **không tự chạy `onTouchEvent`/`performClick` của
chính nó nữa** — nghĩa là card cha không hề nhận được cú bấm đó. Card cha chỉ
`performClick` khi điểm chạm rơi vào vùng của chính nó mà không trúng bất kỳ
view con nào có `clickable = true` nằm tại điểm đó. Vì vậy: bấm trúng nút con →
chỉ nút con xử lý; bấm phần còn lại của ô → chỉ card cha xử lý; không có
trường hợp nào cả hai cùng chạy.

## 4. Điểm kiểm tra

| Làm gì | Kết quả đúng |
|---|---|
| Bấm vào giữa ô Flash (vùng icon/tiêu đề/mô tả, không trúng nút) | Mở `FlashActivity` |
| Bấm nút "Explore Modes" (`btnExploreModes`) trong ô Flash | Mở `FlashActivity`, chỉ 1 lần — không mở 2 màn chồng nhau |
| Bấm vào giữa ô Flash Alert | Mở `FlashAlertActivity` |
| Bấm nút "Set Up Alerts" (`btnSetUpAlerts`) | Mở `FlashAlertActivity`, chỉ 1 lần |
| Bấm vào giữa ô Screenlight (không trúng mũi tên/"Adjust") | Mở `ScreenLightActivity` |
| Bấm mũi tên (`btnScreenlightOpen`) hoặc chữ "Adjust" (`tvAdjust`) | Mở `ScreenLightActivity`, chỉ 1 lần |
| Bấm vào giữa ô Edge Lighting (không trúng mũi tên) | Mở `EdgeLightingActivity` |
| Bấm mũi tên (`btnEdgeOpen`) | Mở `EdgeLightingActivity`, chỉ 1 lần |
| Bấm vào giữa ô LED (vùng lưới chạy chữ/khoảng trống, không trúng Play Now) | Mở `LedActivity` (màn Custom Text) |
| Bấm chữ "Custom Text →" (`tvCustomText`) trong ô LED | Mở `LedActivity`, giống kết quả bấm giữa ô, không mở 2 lần |
| Bấm đúng nút "Play Now!" (`btnPlayNow`) | Mở `LedPlayActivity` — **không** mở `LedActivity` trước |
| Ripple khi bấm ô Flash/Alert/Screenlight/Edge/LED | Gợn sóng bo theo đúng góc tròn của ô (24dp), không bị vuông lồi ra ngoài 4 góc |
| Quảng cáo interstitial (`INTER_HOME`) | Vẫn hiện/không hiện đúng như hành vi cũ của `AdsManager.showInterThen`, không đổi cách gọi Ads SDK |

## 5. Câu hỏi cần hỏi lead

1. Khi bấm cả ô (không chỉ nút con), có cần thêm hiệu ứng nhấn/scale-down (ví
   dụ ô hơi lún xuống khi giữ tay) ngoài ripple mặc định
   (`selectableItemBackground`) hay không, hay ripple mặc định là đủ cho yêu
   cầu lần này?
2. Ô Screenlight đang có 2 điểm bấm con trùng đích (`btnScreenlightOpen` và
   `tvAdjust` đều mở `ScreenLightActivity`) — việc thêm click cho cả ô khiến 3
   chỗ (ô, mũi tên, "Adjust") đều dẫn tới cùng 1 màn; có cần tách hành vi riêng
   cho "Adjust" (ví dụ mở sẵn tab chỉnh màu) hay giữ chung như hiện tại là đúng
   ý đồ thiết kế?
3. Khi toàn bộ ô trở thành 1 vùng bấm lớn, TalkBack (accessibility) sẽ đọc gộp
   toàn bộ nội dung con cháu của ô thành một mục — có cần gán thêm
   `android:contentDescription` riêng cho từng ô (`cardFlash`, `cardAlert`,
   `cardScreenlight`, `cardEdge`, `cardLed`) để mô tả rõ hơn cho người dùng
   khiếm thị, hay để mặc định như vậy?
