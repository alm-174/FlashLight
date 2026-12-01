# Giải Thích Toàn Bộ Luồng Màn Hình LED (Chữ Chạy LED Scroller)

> **Lưu ý về cấu trúc file thực tế trong dự án:**
> - File `ui/led/LedConfig.kt` không tách riêng; `LedDirection`, `LedEffect`, `LedConfig` và `LedStore` được viết chung trong [`ui/led/LedStore.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedStore.kt).
> - Màn Home ([`HomeActivity.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/home/HomeActivity.kt) & [`activity_home.xml`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/layout/activity_home.xml)) hiện dùng `TextView` tĩnh `tvMarquee` kèm `DotGridDrawable`, **chưa** gắn `MarqueeView` (`marqueeHome`) hay đọc `LedStore.flow` (chi tiết ở mục 4h và mục 7).

---

## 1. Bức tranh tổng thể

Màn hình LED cho phép người dùng biến điện thoại thành một bảng chữ chạy điện tử tuỳ biến. Người dùng có thể nhập nội dung chữ, chỉnh cỡ chữ, tốc độ chạy, màu chữ, hướng di chuyển, hiệu ứng phát sáng và ảnh nền.

Tính năng này gồm **2 màn hình (Activity)**:
1. **`LedActivity`**: màn hình dọc dùng để cấu hình toàn bộ thông số và xem trước trực tiếp qua `MarqueeView`.
2. **`LedPlayActivity`**: màn hình ngang toàn màn hình (fullscreen), chỉ hiển thị ảnh nền, chữ chạy cỡ thật và nút đóng.

Toàn bộ cấu hình được lưu bền vững vào `DataStore` qua `LedStore` để lần sau mở lại app hay bấm **Play Now!** từ Home vẫn giữ nguyên cài đặt.

```mermaid
flowchart TD
    DS[("DataStore\n(flashlight_settings)")]
    Prefs["PrefsStore&lt;T&gt;\n(core/data)"]
    Store["LedStore\n(ui/led/LedStore.kt)"]
    VM["LedViewModel\n(ui/led/LedViewModel.kt)"]
    Act["LedActivity\n(ui/led/LedActivity.kt)"]
    Play["LedPlayActivity\n(ui/led/LedPlayActivity.kt)"]

    MV["MarqueeView\n(View tự vẽ)"]
    BG["LedBackgrounds\n(object tiện ích ảnh)"]
    BGA["LedBackgroundAdapter\n(RecyclerView nền)"]
    CPA["ColorPaletteAdapter\n(RecyclerView màu)"]
    CPD["ColorPickerDialog\n(DialogFragment chọn màu)"]

    DS <-->|"gọi edit() / đọc data"| Prefs
    Prefs <-->|"kế thừa"| Store
    VM -->|"gọi store.update() / store.current()"| Store
    Store -->|"collect Flow (store.flow)"| VM
    VM -->|"collect StateFlow (config, backgrounds)"| Act
    Act -->|"gọi setFontSize, selectColor..."| VM

    Act -->|"gọi thuộc tính & setter"| MV
    Act -->|"gọi decode()"| BG
    Act -->|"gọi submit()"| BGA
    BGA -->|"gọi decode()"| BG
    VM -->|"gọi list(), import()"| BG
    Act -->|"gọi submit()"| CPA
    Act -->|"gọi show() / nhận Fragment Result"| CPD

    Play -->|"gọi store.current() (1 lần)"| Store
    Play -->|"gọi thuộc tính & setter"| MV
    Play -->|"gọi decode()"| BG
```

---

## 2. Từng file làm nhiệm vụ gì

| Tên file | Nhiệm vụ (1 câu) | Thuộc tầng nào | Phụ thuộc vào file nào | Nếu xoá file này thì cái gì hỏng |
| :--- | :--- | :--- | :--- | :--- |
| [`ui/led/LedStore.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedStore.kt) | Định nghĩa `LedDirection`, `LedEffect`, `LedConfig` và cách đọc/ghi 8 khoá LED vào DataStore. | Data | `PrefsStore.kt`, `AppModule.kt` (`DataStore`) | `LedViewModel`, `LedActivity`, `LedPlayActivity`, `MarqueeView` mất kiểu dữ liệu & lưu trữ. |
| [`core/data/PrefsStore.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/data/PrefsStore.kt) | Lớp cha trừu tượng bọc `DataStore`, xử lý lỗi IO và mã hoá danh sách màu HEX. | Data (dùng chung) | `DataStore<Preferences>` | Tất cả các Store (`LedStore`, `ScreenLightStore`...) không biên dịch được. |
| [`di/AppModule.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/di/AppModule.kt) | Cung cấp duy nhất 1 instance `DataStore` (`"flashlight_settings"`) cho Hilt inject. | DI / Hạ tầng | Android `Context`, DataStore | Hilt báo lỗi thiếu dependency `DataStore<Preferences>` khi build. |
| [`ui/led/MarqueeView.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/MarqueeView.kt) | Custom View tự vẽ chữ chạy theo thời gian kèm hiệu ứng Glow/Blink/Neon/Fade trên `Canvas`. | View tự vẽ | `LedDirection`, `LedEffect` (`LedStore.kt`) | `activity_led.xml` và `activity_led_play.xml` crash khi inflate; mất chữ chạy LED. |
| [`ui/led/LedBackgrounds.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedBackgrounds.kt) | Liệt kê ảnh nền từ `assets` + bộ nhớ app, copy ảnh mới và decode thu nhỏ theo `inSampleSize`. | Tiện ích (Data/File) | `Context`, `assets/led_backgrounds/` | Không nạp được ảnh nền trong adapter, preview và màn Play. |
| [`ui/led/LedViewModel.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedViewModel.kt) | Giữ state `config` & `backgrounds`, debounce chữ nhập 400ms và điều phối cập nhật xuống `LedStore`. | ViewModel | `LedStore.kt`, `LedBackgrounds.kt`, `DefaultPalette` | `LedActivity` không có state, không lưu được cấu hình và không xử lý được logic. |
| [`ui/led/LedBackgroundAdapter.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedBackgroundAdapter.kt) | Adapter cho danh sách ngang gồm nút `[+]` và các ô ảnh nền có viền chọn. | UI (Adapter) | `LedBackgrounds.kt`, `item_led_background.xml` | Thanh chọn ảnh nền ở `LedActivity` trống trơn, không bấm chọn/thêm ảnh được. |
| [`ui/led/LedActivity.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedActivity.kt) | Màn hình tuỳ chỉnh LED: lắng nghe nhập liệu, slider, màu sắc, ảnh nền và mở màn Play. | UI (Activity) | `LedViewModel`, `MarqueeView`, `ColorPaletteAdapter`, `ColorPickerDialog`, `SystemBars`, `SliderExt` | Không mở được màn chỉnh sửa LED từ Home. |
| [`ui/led/LedPlayActivity.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedPlayActivity.kt) | Màn hình ngang toàn màn hình đọc cấu hình một lần từ `LedStore` để phát chữ LED. | UI (Activity) | `LedStore.kt`, `MarqueeView`, `LedBackgrounds`, `SystemBars.kt` | Bấm nút Fullscreen ở `LedActivity` hoặc Play Now ở Home sẽ crash `ActivityNotFoundException`. |
| [`res/layout/activity_led.xml`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/layout/activity_led.xml) | Khung giao diện cuộn dọc của màn chỉnh LED (Preview, Text, Font/Speed, Color, Direction, Effects, Background). | UI (Layout) | `MarqueeView`, `view_screen_header.xml`, `styles.xml` | `ActivityLedBinding` không được sinh ra; `LedActivity` lỗi biên dịch. |
| [`res/layout/activity_led_play.xml`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/layout/activity_led_play.xml) | Khung màn hình đen toàn màn hình chứa `ivBackground`, `marquee` và nút đóng `btnClose`. | UI (Layout) | `MarqueeView` | `ActivityLedPlayBinding` không được sinh ra; `LedPlayActivity` lỗi biên dịch. |
| [`res/layout/item_led_background.xml`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/layout/item_led_background.xml) | Layout 1 ô trong danh sách ảnh nền (ảnh bo góc 8dp, viền trạng thái `vBorder`, dấu `+`). | UI (Layout) | `bg_ft_media_item.xml`, `ShapeAppearance.Ft.Rounded8` | `ItemLedBackgroundBinding` mất; `LedBackgroundAdapter` lỗi biên dịch. |
| [`core/ui/ColorPaletteAdapter.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/ColorPaletteAdapter.kt) | Lưới màu 5 cột dùng chung cho LED và Screen Light (nút bảng màu + các vòng tròn màu). | UI (dùng chung) | `item_color_swatch.xml` | Mất bảng chọn màu ở cả màn LED và màn Screen Light. |
| [`core/ui/colorpicker/ColorPickerDialog.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/colorpicker/ColorPickerDialog.kt) | Hộp thoại chọn màu HSV/Alpha trả kết quả qua Fragment Result API. | UI (Dialog dùng chung) | `SatValView`, `HueSliderView`, `AlphaSliderView` | Bấm ô bảng màu trong lưới màu sẽ lỗi biên dịch / không thêm được màu mới. |
| [`core/ui/SystemBars.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/SystemBars.kt) | Hàm mở rộng xử lý edge-to-edge (`enableDarkEdgeToEdge`), bù padding (`fitSystemBars`) và ẩn thanh hệ thống (`enterImmersiveMode`). | Tiện ích (UI) | AndroidX Core ViewCompat | Giao diện bị thanh trạng thái/điều hướng đè lên hoặc màn Play không ẩn được thanh điều hướng. |
| [`core/ui/SliderExt.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/SliderExt.kt) | Hàm mở rộng `applyGlowThumb()` gắn quầng sáng vàng cho Material `Slider`. | Tiện ích (UI) | `bg_slider_thumb_glow.xml` | Các thanh trượt ở `LedActivity` và `ScreenLightActivity` bị mất núm phát sáng và lỗi biên dịch. |

---

## 3. Đi qua từng file, từng hàm

Thứ tự đọc tốt nhất là từ **Dữ liệu gốc $\rightarrow$ Bộ vẽ & Tiện ích $\rightarrow$ Logic $\rightarrow$ Giao diện**:
`LedConfig` $\rightarrow$ `LedStore` $\rightarrow$ `MarqueeView` $\rightarrow$ `LedBackgrounds` $\rightarrow$ `LedViewModel` $\rightarrow$ `LedBackgroundAdapter` $\rightarrow$ `LedActivity` $\rightarrow$ `LedPlayActivity`.

---

### 3.1. `LedConfig`, `LedDirection`, `LedEffect` (trong [`ui/led/LedStore.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedStore.kt#L16-L38))

Tại sao tách cấu hình thành một `data class` bất biến? Vì khi mọi thông số nằm gọn trong 1 object không thay đổi trực tiếp, chỉ cần sao chép ra bản mới mỗi lần sửa là toàn bộ UI biết chính xác cái gì vừa thay đổi mà không bị lỗi ghi đè dữ liệu.

| Thành phần | Ý nghĩa | Được dùng ở |
| :--- | :--- | :--- |
| `enum class LedDirection` | 4 hướng chạy: `RIGHT`, `LEFT`, `DOWN`, `UP`. | `LedStore`, `MarqueeView`, `LedViewModel`, `LedActivity`. |
| `enum class LedEffect` | 4 hiệu ứng: `GLOW`, `BLINK`, `NEON`, `FADE`. | `LedStore`, `MarqueeView`, `LedViewModel`, `LedActivity`. |
| `data class LedConfig` | Giữ 8 trường cấu hình và các hằng số giới hạn (`DEFAULT_TEXT = "HELLO WORLD"`, `MIN_FONT = 16`, `MAX_FONT = 160`, `MIN_SPEED = 1`, `MAX_SPEED = 10`). | Toàn bộ các file trong `ui/led/`. |

⭐ **Kiến thức mới — `data class copy()`**:
Vì các thuộc tính của `LedConfig` đều là `val` (chỉ đọc), muốn đổi tốc độ ta gọi `config.copy(speedSec = 8)`. Kotlin sẽ tự tạo ra một object `LedConfig` mới giữ nguyên 7 trường còn lại và chỉ thay đổi `speedSec`, giúp `StateFlow` và `distinctUntilChanged()` phát hiện ngay sự khác biệt.

---

### 3.2. `LedStore` ([`ui/led/LedStore.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedStore.kt#L40-L79))

`LedStore` kế thừa [`PrefsStore<LedConfig>`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/data/PrefsStore.kt) để không phải viết lại logic xử lý lỗi đọc đĩa hay `distinctUntilChanged()`. Nó chỉ làm đúng một việc: dịch qua lại giữa `Preferences` (cặp key-value phẳng trên đĩa) và `LedConfig` (object Kotlin có kiểu rõ ràng).

| Hàm / Property | Làm gì | Gọi tới | Được gọi từ |
| :--- | :--- | :--- | :--- |
| `flow` *(kế thừa từ `PrefsStore`)* | Phát ra `LedConfig` mới mỗi khi DataStore thay đổi. | `dataStore.data`, `read(prefs)` | `LedViewModel.config`. |
| `current()` *(kế thừa từ `PrefsStore`)* | Đọc cấu hình hiện tại đúng 1 lần rồi dừng (`flow.first()`). | `flow.first()` | `LedViewModel.savedText()`, `LedPlayActivity.onCreate()`. |
| `update(transform)` *(kế thừa từ `PrefsStore`)* | Ghi đè cấu hình mới an toàn trong 1 transaction. | `dataStore.edit`, `read()`, `write()` | `LedViewModel` (`edit`, `addColor`, `importBackground`, `init`). |
| `read(prefs: Preferences)` | Đọc 8 key từ `Preferences`, thiếu key nào thì lấy giá trị mặc định. | `decodeColors()`, `LedDirection.valueOf()`, `LedEffect.valueOf()` | `PrefsStore.flow`, `PrefsStore.update()`. |
| `write(prefs, value)` | Ghi 8 thuộc tính của `LedConfig` vào `MutablePreferences`. | `encodeColors()` | `PrefsStore.update()`. |

```kotlin
// ui/led/LedStore.kt (dòng 48 - 49)
direction = prefs[DIRECTION]?.let { runCatching { LedDirection.valueOf(it) }.getOrNull() } ?: LedDirection.LEFT,
effect = prefs[EFFECT]?.let { runCatching { LedEffect.valueOf(it) }.getOrNull() } ?: LedEffect.GLOW,
```
- `prefs[DIRECTION]`: lấy chuỗi tên enum đã lưu (ví dụ `"LEFT"`), trả về `null` nếu chưa từng lưu.
- `runCatching { LedDirection.valueOf(it) }.getOrNull()`: chuyển chuỗi thành enum; nếu dữ liệu cũ bị sai tên thì bắt ngoại lệ và trả về `null` thay vì làm crash app.
- `?: LedDirection.LEFT`: nếu `null` thì rơi về hướng mặc định là chạy sang trái.

⭐ **Kiến thức mới — `enum valueOf` + `runCatching`**:
`Enum.valueOf("TEN_SAI")` sẽ ném lỗi `IllegalArgumentException` và văng app nếu sau này bạn đổi tên một giá trị enum trong code. Bọc nó trong `runCatching { ... }.getOrNull()` là mẹo phòng thủ chuẩn trong Kotlin giúp app tự hồi phục về giá trị mặc định.

---

### 3.3. `MarqueeView` ([`ui/led/MarqueeView.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/MarqueeView.kt))

Tại sao phải tự viết Custom View kế thừa `View` thay vì dùng `TextView` với `ellipsize="marquee"`? Vì `TextView` của Android chỉ chạy được **ngang sang trái**, đòi hỏi view phải có `isSelected = true`, không kiểm soát được tốc độ chính xác theo giây, không chạy dọc lên/xuống được và không vẽ được hiệu ứng viền Neon hay nhấp nháy đồng bộ.

| Hàm / Property | Làm gì | Gọi tới | Được gọi từ |
| :--- | :--- | :--- | :--- |
| `text`, `textSizePx`, `textColor`, `effect`, `durationMs` | Lưu thông số hiển thị và gọi `invalidate()` để vẽ lại. | `invalidate()` | `LedActivity`, `LedPlayActivity`. |
| `direction` | Lưu hướng chạy mới, reset `startTime` về hiện tại để chữ bắt đầu lại từ mép, rồi gọi `invalidate()`. | `SystemClock.uptimeMillis()`, `invalidate()` | `LedActivity`, `LedPlayActivity`. |
| `setTextSizeSp(sp)` | Đổi đơn vị `sp` sang `px` rồi gán vào `textSizePx`. | `spToPx(sp)` | `LedActivity.render()`, `LedPlayActivity.onCreate()`. |
| `spToPx(sp)` | Dùng `TypedValue.applyDimension` quy đổi `sp` sang pixel theo máy. | `TypedValue.applyDimension()` | `MarqueeView` (`textSizePx`, `setTextSizeSp`). |
| `onDraw(canvas)` | Tính vị trí chữ theo thời gian trôi qua, áp dụng hiệu ứng lên `Paint`, vẽ chữ và hẹn khung hình tiếp theo. | `measureText()`, `drawText()`, `setShadowLayer()`, `postInvalidateOnAnimation()` | Hệ thống Android tự gọi mỗi khung hình. |
| `loadLedTypeface(context)` | Tìm font `orbitron_black` theo tên trong `res/font`; nếu chưa có thì dùng `Typeface.DEFAULT_BOLD`. | `ResourcesCompat.getFont()` | Khối `init` của `MarqueeView`. |

#### Giải thích công thức tính vị trí chữ theo thời gian
```kotlin
// ui/led/MarqueeView.kt (dòng 60 - 71)
val elapsed = SystemClock.uptimeMillis() - startTime
...
val progress = (elapsed % durationMs).toFloat() / durationMs
val centerBaseline = height / 2f - (fm.ascent + fm.descent) / 2f
val (x, baseline) = when (direction) {
    LedDirection.LEFT -> (width - progress * (width + textWidth)) to centerBaseline
    LedDirection.RIGHT -> (-textWidth + progress * (width + textWidth)) to centerBaseline
    LedDirection.UP -> ((width - textWidth) / 2f) to (height - progress * (height + textHeight) - fm.ascent)
    LedDirection.DOWN -> ((width - textWidth) / 2f) to (-textHeight + progress * (height + textHeight) - fm.ascent)
}
```
⭐ **Kiến thức mới — Destructuring `Pair` (`to`)**:
Phép toán `a to b` tạo nhanh một `Pair(a, b)`. Viết `val (x, baseline) = ...` giúp tách cặp toạ độ vừa trả về từ `when` thành 2 biến riêng biệt ngay trên 1 dòng.

Để hiểu rõ chữ đi từ ngoài mép này sang khuất hẳn mép kia thế nào, hãy lấy ví dụ cụ thể:
- Khung vẽ có `width = 1000px`, `height = 300px`.
- Chữ có `textWidth = 400px`, chiều cao chữ `textHeight = 100px`, khoảng cách từ baseline lên đỉnh chữ `fm.ascent = -80px` (trong Android, đi lên trên baseline là số âm).
- Tổng quãng đường chạy ngang là `width + textWidth = 1400px`. Tổng quãng đường chạy dọc là `height + textHeight = 400px`.

| Hướng | Công thức | `progress = 0` (bắt đầu) | `progress = 0.5` (giữa lượt) | `progress = 1` (hết lượt) |
| :--- | :--- | :--- | :--- | :--- |
| **`LEFT`** | `x = width - p * (width + textWidth)` | `x = 1000` (chữ nằm chờ ngay ngoài mép phải) | `x = 1000 - 700 = 300` (chữ nằm giữa khung: `300` đến `700`) | `x = -400` (đuôi chữ vừa khuất hẳn mép trái) |
| **`RIGHT`** | `x = -textWidth + p * (width + textWidth)` | `x = -400` (chữ nằm chờ ngoài mép trái) | `x = -400 + 700 = 300` (chữ nằm giữa khung) | `x = 1000` (đầu chữ vừa vượt qua mép phải) |
| **`UP`** | `baseline = height - p * (height + textHeight) - fm.ascent` | `baseline = 300 - (-80) = 380` $\rightarrow$ đỉnh chữ ở `380 + (-80) = 300` (ngay mép dưới) | `baseline = 300 - 200 + 80 = 180` $\rightarrow$ đỉnh chữ ở `100` (giữa khung dọc) | `baseline = 300 - 400 + 80 = -20` $\rightarrow$ đáy chữ vừa khuất mép trên |
| **`DOWN`** | `baseline = -textHeight + p * (height + textHeight) - fm.ascent` | `baseline = -100 + 80 = -20` (đáy chữ chờ ngay mép trên) | `baseline = -100 + 200 + 80 = 180` (giữa khung dọc) | `baseline = -100 + 400 + 80 = 380` $\rightarrow$ đỉnh chữ ở `300` (vừa khuất mép dưới) |

#### 4 hiệu ứng làm gì với `Paint`?
- **`GLOW`** *(mặc định)*: giữ `alpha = 255` (đặc 100%), tô màu `textColor` lên `fillPaint` và vẽ đè chữ **2 lần** với bán kính phát sáng `glow` rồi `glow / 2f` bằng `setShadowLayer` để ánh sáng tâm đậm hơn viền ngoài.
- **`BLINK`**: lấy `(elapsed / 500) % 2 == 0L`, cứ mỗi `500ms` (nửa giây) thì đảo `alpha` giữa `255` (sáng rõ) và `30` (mờ gần như tắt), vẫn vẽ 2 lớp bóng như `GLOW`.
- **`FADE`**: dùng hàm sóng hình sin `sin(2 * PI * elapsed / 1600.0)` biến thiên tuần hoàn mỗi `1600ms`, làm `alpha` tăng giảm mượt mà từ `51` (20%) lên `255` (100%) rồi lại xuống `51`.
- **`NEON`**: dùng 2 `Paint` khác nhau: trước tiên `strokePaint` (`Style.STROKE`) vẽ phần **viền ngoài** màu `textColor` kèm bóng `glow` rộng; sau đó `fillPaint` vẽ phần **lõi chữ màu trắng** (`Color.WHITE`, alpha 90%) với bóng nhẹ hơn, mô phỏng đúng bóng đèn tuýp neon ngoài đời thực.

⭐ **Kiến thức mới — `onDraw`, `postInvalidateOnAnimation`, `setShadowLayer`**:
- `onDraw(canvas)`: giống như một tờ giấy trắng hệ thống đưa cho bạn vẽ mỗi khung hình; tuyệt đối không tạo object `Paint` mới bên trong hàm này để tránh giật lag.
- `postInvalidateOnAnimation()`: bảo Android *"đến nhịp làm tươi màn hình tiếp theo (thường 60 lần/giây) thì gọi lại `onDraw` cho tôi"*, giúp chuyển động mượt mà đồng bộ với tần số quét của màn hình.
- `setShadowLayer(radius, dx, dy, color)`: vẽ lớp bóng mờ phía sau chữ; khi `dx = 0f, dy = 0f` và `color` trùng màu chữ, cái bóng biến thành hào quang phát sáng toả đều xung quanh nét chữ.

---

### 3.4. `LedBackgrounds` ([`ui/led/LedBackgrounds.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedBackgrounds.kt))

Tại sao tách việc đọc/copy file ảnh sang một `object` riêng? Vì thao tác đĩa và giải mã `Bitmap` rất nặng; gom vào một nơi giúp cả `LedViewModel`, `LedBackgroundAdapter`, `LedActivity` và `LedPlayActivity` dùng chung quy ước tiền tố `"asset:"` / `"file:"` và cùng chạy an toàn trên luồng nền `Dispatchers.IO`.

| Hàm | Làm gì | Gọi tới | Được gọi từ |
| :--- | :--- | :--- | :--- |
| `list(context)` | Lấy danh sách ảnh người dùng tự thêm (mới nhất trước) nối với 10 ảnh có sẵn trong `assets/led_backgrounds/`. | `context.assets.list()`, `File(context.filesDir, ...).listFiles()` | `LedViewModel.refreshBackgrounds()`. |
| `import(context, uri)` | Copy ảnh từ thư viện máy (`content://`) vào thư mục riêng `filesDir/led_backgrounds/` và trả về chuỗi `"file:..."`. | `contentResolver.openInputStream(uri)`, `input.copyTo()` | `LedViewModel.importBackground(uri)`. |
| `decode(context, path, targetWidthPx)` | Đọc kích thước ảnh trước, tính tỉ lệ thu nhỏ `inSampleSize` rồi mới giải mã thành `Bitmap` vừa khung hình. | `open()`, `BitmapFactory.decodeStream()` | `LedBackgroundAdapter.VH.bind()`, `LedActivity.renderPreviewBackground()`, `LedPlayActivity.onCreate()`. |
| `open(context, path)` *(private)* | Mở `InputStream` tuỳ theo tiền tố `"asset:"` hay `"file:"`. | `context.assets.open()`, `File.inputStream()` | `LedBackgrounds.decode()`. |

```kotlin
// ui/led/LedBackgrounds.kt (dòng 44 - 50)
val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
open(context, path).use { BitmapFactory.decodeStream(it, null, bounds) }
var sample = 1
while (bounds.outWidth / (sample * 2) >= targetWidthPx) sample *= 2
val options = BitmapFactory.Options().apply { inSampleSize = sample }
open(context, path).use { BitmapFactory.decodeStream(it, null, options) }
```
- Dòng 1–2: bật `inJustDecodeBounds = true` để Android **chỉ đọc thông số chiều rộng/cao** của ảnh mà chưa nạp pixel vào RAM.
- Dòng 3–4: tăng `sample` theo luỹ thừa của 2 (`1, 2, 4, 8...`) miễn sao chiều rộng sau khi chia vẫn lớn hơn hoặc bằng `targetWidthPx`.
- Dòng 5–6: mở stream lần hai để giải mã ảnh thật với `inSampleSize = sample`.

⭐ **Kiến thức mới — `Dispatchers.IO` và `inSampleSize`**:
- `withContext(Dispatchers.IO)` chuyển việc đọc file và giải mã ảnh từ Main Thread (luồng giao diện) sang luồng chuyên xử lý đĩa/mạng để màn hình không bị đơ hay báo lỗi ANR.
- `inSampleSize`: nếu ảnh chụp 4000px chỉ để hiện trong ô nhỏ 86dp (~250px), đặt `inSampleSize = 8` giúp giảm dung lượng RAM tiêu thụ xuống $8^2 = 64$ lần, tránh văng lỗi tràn bộ nhớ (`OutOfMemoryError`).

---

### 3.5. `LedViewModel` ([`ui/led/LedViewModel.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedViewModel.kt))

`LedViewModel` giữ toàn bộ trạng thái sống sót qua việc xoay màn hình và đứng giữa ngăn Activity không phải làm việc trực tiếp với DataStore hay File IO.

| Hàm / Property | Làm gì | Gọi tới | Được gọi từ |
| :--- | :--- | :--- | :--- |
| `config: StateFlow<LedConfig>` | Chuyển `store.flow` thành `StateFlow` giữ giá trị mới nhất trong 5 giây khi xoay màn hình. | `store.flow.stateIn(...)` | `LedActivity.onCreate()`, `LedActivity` (mở ColorPicker). |
| `backgrounds: StateFlow<List<String>>` | Phát danh sách đường dẫn ảnh nền (user + assets). | `_backgrounds.asStateFlow()` | `LedActivity.onCreate()`. |
| `init` | Nạp danh sách ảnh nền và lắng nghe `typedText` có `drop(1).debounce(400)` để lưu chữ sau khi ngừng gõ 400ms. | `refreshBackgrounds()`, `store.update()` | Tự chạy khi `LedViewModel` được tạo. |
| `savedText()` | Đọc thẳng chữ đã lưu từ DataStore cho lần gán đầu tiên vào `EditText`. | `store.current()` | `LedActivity.onCreate()` (khi `savedInstanceState == null`). |
| `onTextChanged(text)` | Đẩy chuỗi mới vào `typedText` để bắt đầu đếm ngược debounce. | `typedText.value = text` | `LedActivity.setupInputs()` (`doAfterTextChanged`). |
| `setFontSize`, `setSpeed`, `selectColor`, `setDirection`, `setEffect` | Cập nhật từng thuộc tính riêng lẻ vào `LedStore` thông qua hàm `edit`. | `edit { ... }` | `LedActivity` (slider, adapter màu, nút hướng, chip hiệu ứng). |
| `addColor(color)` | Chọn màu mới từ ColorPicker và giữ tối đa 3 màu custom (xem lưu ý ở mục 7). | `DefaultPalette.colors`, `store.update()` | `LedActivity` (`setFragmentResultListener`). |
| `toggleBackground(path)` | Chọn ảnh nền; nếu bấm lại chính ảnh đang chọn thì đặt `background = null` (về nền đen). | `edit { ... }` | `LedActivity` (`backgroundAdapter` `onSelect`). |
| `importBackground(uri)` | Copy ảnh mới, chọn làm nền hiện tại và tải lại danh sách ảnh nền. | `LedBackgrounds.import()`, `store.update()`, `refreshBackgrounds()` | `LedActivity` (`pickImage` callback). |
| `edit(transform)` *(private)* | Khởi chạy coroutine gọi `store.update(transform)`. | `viewModelScope.launch`, `store.update()` | Các hàm setter trong `LedViewModel`. |

```kotlin
// ui/led/LedViewModel.kt (dòng 38 - 42)
viewModelScope.launch {
    typedText.drop(1).debounce(400).collect { text ->
        if (text != null) store.update { it.copy(text = text) }
    }
}
```
- `drop(1)`: bỏ qua giá trị khởi tạo `null` đầu tiên của `MutableStateFlow(null)`.
- `debounce(400)`: mỗi khi có chữ mới được gõ vào, đồng hồ đếm 400ms sẽ reset lại; chỉ khi người dùng ngừng gõ đủ 400ms thì giá trị mới trôi xuống `collect` để ghi DataStore.

⭐ **Kiến thức mới — `stateIn` và `debounce`**:
- `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LedConfig())`: biến Flow lạnh thành StateFlow nóng; nếu UI ngắt kết nối dưới 5 giây (như lúc xoay màn hình), luồng đọc DataStore vẫn được giữ ấm để Activity mới dùng lại ngay.
- `debounce`: giống như đợi người nói dứt câu rồi mới ghi chép, tránh việc gõ 10 chữ cái lại ghi xuống đĩa cứng 10 lần.

---

### 3.6. `LedBackgroundAdapter` ([`ui/led/LedBackgroundAdapter.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedBackgroundAdapter.kt))

Adapter này dùng `ListAdapter` + `DiffUtil` để hiển thị lẫn lộn nút `[+]` (ô đầu tiên, rộng 72dp) và các ô ảnh nền (rộng 86dp) trong cùng một `RecyclerView` ngang.

| Hàm / Thành phần | Làm gì | Gọi tới | Được gọi từ |
| :--- | :--- | :--- | :--- |
| `submit(paths, selected)` | Ghép `BackgroundItem(null, false)` vào đầu danh sách rồi đẩy vào `submitList`. | `submitList()` | `LedActivity.render()`. |
| `onCreateViewHolder` | Inflate layout `item_led_background.xml`. | `ItemLedBackgroundBinding.inflate()` | `RecyclerView`. |
| `VH.bind(item)` | Huỷ job tải ảnh cũ, chỉnh bề rộng ô, hiện/ẩn icon `+` hoặc ảnh + viền chọn, và tải ảnh nền bất đồng bộ. | `loadJob?.cancel()`, `LedBackgrounds.decode()`, `onAddClick()`, `onSelect()` | `onBindViewHolder`. |
| `Diff` | So sánh danh sách cũ và mới theo `path` (`areItemsTheSame`) và toàn bộ `BackgroundItem` (`areContentsTheSame`). | `o.path == n.path`, `o == n` | `ListAdapter`. |

```kotlin
// ui/led/LedBackgroundAdapter.kt (dòng 35 - 36 & 53 - 56)
loadJob?.cancel()   // ô được tái sử dụng → hủy lần tải ảnh cũ để ảnh không bị nhầm ô
...
loadJob = scope.launch {
    val bmp = LedBackgrounds.decode(b.root.context, item.path!!, res.getDimensionPixelSize(R.dimen.led_bg_item_width))
    b.ivImage.setImageBitmap(bmp)
}
```
Vì `RecyclerView` tái sử dụng (recycle) lại các `ViewHolder` khi bạn cuộn nhanh, nếu một ô cũ vẫn đang tải ảnh A dở dang mà đã bị gán cho ảnh B, không có `loadJob?.cancel()` thì ảnh A tải xong sau sẽ đè nhầm lên ô B!

---

### 3.7. `LedActivity` ([`ui/led/LedActivity.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedActivity.kt))

`LedActivity` là màn hình điều khiển trung tâm: gắn tất cả input của người dùng tới `LedViewModel`, đồng thời lắng nghe cặp `(config, backgrounds)` để cập nhật toàn bộ giao diện một cách đồng nhất trong hàm `render()`.

| Hàm / Property | Làm gì | Gọi tới | Được gọi từ |
| :--- | :--- | :--- | :--- |
| `paletteAdapter` | Adapter lưới màu 5 cột; bấm `+` mở `ColorPickerDialog`, bấm màu gọi `viewModel.selectColor`. | `ColorPickerDialog.show()`, `viewModel.selectColor()` | `onCreate()`, `render()`. |
| `pickImage` | Bộ chọn ảnh hệ thống `PickVisualMedia`; có ảnh thì gọi `viewModel.importBackground(uri)`. | `viewModel.importBackground(uri)` | `backgroundAdapter` `onAddClick`. |
| `directionButtons` / `effectChips` | Map nối enum với nút/chip tương ứng bằng `by lazy`. | ViewBinding (`binding.btnDir...`, `binding.chip...`) | `setupInputs()`, `render()`. |
| `onCreate` | Bật edge-to-edge, setup header, adapter, inputs, nhận Fragment Result, nạp `savedText()` lần đầu và collect `(config, backgrounds)`. | `enableDarkEdgeToEdge()`, `fitSystemBars()`, `setupPalette()`, `setupInputs()`, `repeatOnLifecycle()` | Hệ thống Android khi mở màn LED. |
| `setupInputs` | Gắn quầng sáng slider, lắng nghe `etText`, 2 slider (`draggingSlider`), 4 nút hướng và 4 chip hiệu ứng. | `applyGlowThumb()`, `doAfterTextChanged()`, `viewModel.set...()` | `onCreate()`. |
| `render(config, backgrounds)` | Cập nhật `previewMarquee`, 2 slider (khi không kéo), trạng thái `isSelected` của hướng & hiệu ứng, bảng màu, ảnh nền. | `paletteAdapter.submit()`, `backgroundAdapter.submit()`, `renderPreviewBackground()` | Flow `combine` trong `onCreate()`. |
| `renderPreviewBackground(path)` | Chỉ decode lại ảnh nền preview khi `path != lastBackground`. | `LedBackgrounds.decode()` | `render()`. |

⭐ **Kiến thức mới — `by lazy`, Fragment Result API, Photo Picker, `@AndroidEntryPoint`**:
- **`by lazy`**: trì hoãn việc khởi tạo `directionButtons` và `effectChips` cho đến lần đầu tiên chúng được dùng (sau `setContentView`), nhờ vậy `binding` chắc chắn đã sẵn sàng.
- **Fragment Result API**: giao tiếp an toàn giữa `ColorPickerDialog` và `LedActivity` qua `requestKey` (`"led_pick_color"`); nếu xoay máy trong lúc đang mở dialog, kết quả vẫn không bị mất như khi truyền lambda callback.
- **Photo Picker (`PickVisualMedia`)**: trình chọn ảnh chuẩn mới của Android, cho phép người dùng chọn 1 ảnh an toàn mà app **không cần** xin quyền đọc toàn bộ bộ nhớ (`READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE`).
- **`@AndroidEntryPoint`**: đánh dấu cho Hilt biết cần tự động tạo code bơm phụ thuộc (để `by viewModels()` khởi tạo được `LedViewModel` đã nhận `LedStore` và `appContext`).

---

### 3.8. `LedPlayActivity` ([`ui/led/LedPlayActivity.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedPlayActivity.kt))

Màn hình phát toàn cảnh chỉ làm đúng một nhiệm vụ: bật chế độ không ngủ, ẩn thanh hệ thống, đọc cấu hình hiện có từ `LedStore` 1 lần rồi chạy chữ hết cỡ.

| Thành phần | Làm gì | Gọi tới | Được gọi từ |
| :--- | :--- | :--- | :--- |
| `@Inject lateinit var store: LedStore` | Nhận trực tiếp `LedStore` từ Hilt mà không cần qua ViewModel. | Hilt DI | Hệ thống khi tạo Activity (`@AndroidEntryPoint`). |
| `onCreate` | Ẩn thanh hệ thống, giữ sáng màn hình, cài đặt nút đóng ẩn/hiện khi chạm màn hình, đọc `store.current()` để đổ cấu hình vào `binding.marquee` và `binding.ivBackground`. | `enterImmersiveMode()`, `window.addFlags()`, `store.current()`, `LedBackgrounds.decode()` | Hệ thống khi mở từ `LedActivity` hoặc `HomeActivity`. |

⭐ **Kiến thức mới — `FLAG_KEEP_SCREEN_ON`**:
Cờ `WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON` ngăn hệ điều hành tự tắt màn hình sau 15–30 giây không chạm, không cần xin thêm quyền đặc biệt nào và tự động hết hiệu lực ngay khi người dùng đóng `LedPlayActivity`.

---

## 4. Lần theo từng kịch bản

### 4a. Mở màn LED lần đầu (chưa có dữ liệu) và lần sau (đã có dữ liệu)

**Lần đầu (DataStore trống):**
1. `HomeActivity.setupClicks()` (`tvCustomText`) $\rightarrow$ `startActivity(LedActivity)`.
2. `LedActivity.onCreate()` $\rightarrow$ khởi tạo `LedViewModel` $\rightarrow$ `LedViewModel.init` gọi `refreshBackgrounds()` (nạp 10 ảnh assets) và bật coroutine `debounce`.
3. Vì `savedInstanceState == null`, `LedActivity.onCreate()` gọi `viewModel.savedText()` $\rightarrow$ `LedStore.current()` $\rightarrow$ `LedStore.read(emptyPrefs)` trả về `LedConfig.DEFAULT_TEXT` (`"HELLO WORLD"`).
4. `binding.etText.setText("HELLO WORLD")` kích hoạt `doAfterTextChanged` $\rightarrow$ `previewMarquee.text` nhận `"HELLO WORLD"` và `viewModel.onTextChanged("HELLO WORLD")` (400ms sau ghi xuống DataStore).
5. `LedActivity.onCreate()` lắng nghe `viewModel.config.combine(viewModel.backgrounds)` $\rightarrow$ `LedActivity.render(config, backgrounds)` chạy $\rightarrow$ khung preview, slider (`64px`, `5s`), hướng `LEFT`, chip `GLOW`, bảng màu (vàng mặc định), 10 ảnh nền xuất hiện trên màn hình.

**Lần sau (đã có dữ liệu lưu trước đó):**
- Quy trình y hệt từ bước 1–5, nhưng ở bước 3 và bước 5, `LedStore.read(prefs)` đọc được chữ, cỡ chữ, tốc độ, màu, hướng, hiệu ứng, ảnh nền đã lưu trước đó nên mọi thứ khôi phục chính xác như lần dùng trước.

```mermaid
sequenceDiagram
    autonumber
    participant Home as HomeActivity
    participant Act as LedActivity
    participant VM as LedViewModel
    participant Store as LedStore
    participant BG as LedBackgrounds

    Home->>Act: startActivity(LedActivity)
    Act->>VM: viewModels() khởi tạo LedViewModel
    VM->>BG: LedBackgrounds.list(appContext)
    BG-->>VM: 10 asset + ảnh user (nếu có)
    Act->>VM: viewModel.savedText()
    VM->>Store: store.current()
    Store-->>Act: "HELLO WORLD" (hoặc chữ đã lưu)
    Act->>Act: binding.etText.setText(...)
    Act->>VM: collect config.combine(backgrounds)
    VM-->>Act: emit (LedConfig, List~String~)
    Act->>Act: render(config, backgrounds)
```

---

### 4b. Gõ chữ vào ô nhập $\rightarrow$ preview đổi ngay $\rightarrow$ lưu DataStore sau 400ms

Tại sao lại phải tách "đổi preview ngay" khỏi "lưu vào DataStore"? Nếu đợi DataStore lưu xong mới đổi chữ trên `previewMarquee`, người dùng sẽ cảm thấy gõ bị trễ; còn nếu gõ từng phím mà ghi đĩa liên tục thì máy sẽ giật.

1. Người dùng gõ phím vào `binding.etText`.
2. `LedActivity.setupInputs()` (`etText.doAfterTextChanged`) chạy ngay trên Main Thread:
   - Gán trực tiếp `binding.previewMarquee.text = text.ifBlank { LedConfig.DEFAULT_TEXT }` $\rightarrow$ chữ trên preview đổi **tức thì**.
   - Gọi `viewModel.onTextChanged(text)` $\rightarrow$ gán `typedText.value = text`.
3. `LedViewModel.init` có luồng `typedText.drop(1).debounce(400)`:
   - Nếu trong vòng 400ms người dùng gõ tiếp phím khác, bộ đếm 400ms tự động reset lại.
   - Chỉ khi người dùng ngừng gõ đủ **400ms**, chữ mới đi qua `debounce(400)` vào `collect` $\rightarrow$ `store.update { it.copy(text = text) }` $\rightarrow$ ghi xuống DataStore.

```mermaid
sequenceDiagram
    autonumber
    actor User as Người dùng
    participant ET as etText (LedActivity)
    participant MV as previewMarquee
    participant VM as LedViewModel
    participant Store as LedStore

    User->>ET: Gõ "H" rồi "I" (cách nhau 100ms)
    ET->>MV: Gán trực tiếp text = "H", rồi "HI" (tức thì)
    ET->>VM: onTextChanged("H") -> onTextChanged("HI")
    Note over VM: debounce(400) reset ở "H", đếm lại ở "HI"
    Note over VM: Sau 400ms không gõ thêm...
    VM->>Store: store.update { it.copy(text = "HI") }
```

---

### 4c. Kéo slider Font Size / Speed

1. Người dùng đặt tay lên núm `sliderFontSize` hoặc `sliderSpeed` $\rightarrow$ `onStartTrackingTouch` đặt `draggingSlider = true`.
2. Khi ngón tay đang kéo qua lại $\rightarrow$ `addOnChangeListener` chạy liên tục nhiều lần/giây:
   - Chỉ đổi text hiển thị (`tvFontSize` thành `"90px"` hoặc `tvSpeed` thành `"3s"`), và riêng `sliderSpeed` có đổi trực tiếp `previewMarquee.durationMs`.
   - **Không** gọi `viewModel.setFontSize` / `setSpeed` lúc này để tránh ghi DataStore hàng chục lần/giây gây nghẽn đĩa.
   - Cờ `draggingSlider = true` ngăn `render()` (nếu vô tình chạy trong lúc đang kéo do một flow khác phát ra) ghi đè giá trị cũ từ DataStore làm **giật ngược núm trượt** dưới ngón tay người dùng.
3. Khi người dùng thả tay $\rightarrow$ `onStopTrackingTouch` đặt `draggingSlider = false` và gọi `viewModel.setFontSize(value)` hoặc `viewModel.setSpeed(value)` $\rightarrow$ `LedStore.update()` ghi xuống DataStore $\rightarrow$ Flow phát về `LedActivity.render()` cập nhật `previewMarquee`.

```mermaid
sequenceDiagram
    autonumber
    actor User as Người dùng
    participant Slider as sliderSpeed
    participant Act as LedActivity
    participant VM as LedViewModel
    participant Store as LedStore

    User->>Slider: Chạm giữ núm trượt
    Slider->>Act: onStartTrackingTouch() -> draggingSlider = true
    User->>Slider: Kéo từ 5s sang 2s
    Slider->>Act: onValueChange(2) -> đổi tvSpeed & previewMarquee.durationMs (CHƯA lưu)
    User->>Slider: Thả tay
    Slider->>Act: onStopTrackingTouch() -> draggingSlider = false
    Act->>VM: setSpeed(2)
    VM->>Store: store.update { it.copy(speedSec = 2) }
    Store-->>Act: Flow -> render() cập nhật toàn bộ UI đồng bộ
```

---

### 4d. Bấm nút hướng và chip hiệu ứng

1. Người dùng bấm một nút hướng (ví dụ `btnDirRight`) hoặc chip hiệu ứng (ví dụ `chipNeon`).
2. Listener trong `LedActivity.setupInputs()` gọi `viewModel.setDirection(LedDirection.RIGHT)` hoặc `viewModel.setEffect(LedEffect.NEON)`.
3. `LedViewModel.edit` gọi `store.update { ... }` $\rightarrow$ DataStore ghi enum mới dưới dạng `.name` (`"RIGHT"`, `"NEON"`).
4. DataStore phát `LedConfig` mới $\rightarrow$ `LedActivity.render()` chạy:
   - `directionButtons.forEach { (dir, button) -> button.isSelected = dir == config.direction }` $\rightarrow$ drawable selector `bg_ft_option.xml` và `ft_option_icon.xml` tự đổi viền + icon sang màu xanh primary.
   - `effectChips.forEach { (effect, chip) -> chip.isSelected = effect == config.effect }` $\rightarrow$ selector `bg_ft_chip.xml` và `ft_option_text.xml` tự đổi chip sang nền xanh mờ + viền xanh + chữ xanh.
   - `previewMarquee.direction` / `previewMarquee.effect` đổi theo, chữ trên preview lập tức đổi hướng hoặc đổi hiệu ứng.

```mermaid
sequenceDiagram
    autonumber
    actor User as Người dùng
    participant Btn as btnDirRight / chipNeon
    participant Act as LedActivity
    participant VM as LedViewModel
    participant Store as LedStore

    User->>Btn: Bấm chọn
    Btn->>Act: OnClickListener
    Act->>VM: setDirection(RIGHT) / setEffect(NEON)
    VM->>Store: store.update { ... }
    Store-->>VM: Flow phát LedConfig mới
    VM-->>Act: render(config, backgrounds)
    Act->>Btn: button.isSelected = true (selector đổi viền & màu)
    Act->>Act: previewMarquee.direction / effect cập nhật
```

---

### 4e. Chọn màu: bấm ô `+` $\rightarrow$ `ColorPickerDialog` $\rightarrow$ `Choose` $\rightarrow$ quay về `LedActivity`

1. Người dùng bấm vào ô đầu tiên (`PaletteItem.Add`, icon bảng màu) trong `rvColors`.
2. `ColorPaletteAdapter` gọi `onAddClick()` $\rightarrow$ `LedActivity` gọi `ColorPickerDialog.show(supportFragmentManager, KEY_PICK_COLOR, viewModel.config.value.color)`.
3. Người dùng kéo `HueSliderView`, `SatValView`, `AlphaSliderView` để chọn màu rồi bấm nút `btnConfirm` ("Choose").
4. `ColorPickerDialog` gọi `setFragmentResult(KEY_PICK_COLOR, bundleOf(RESULT_COLOR to currentColor()))` và `dismiss()`.
5. `FragmentManager` chuyển Bundle về cho listener đã đăng ký ở `LedActivity.onCreate()` (`supportFragmentManager.setFragmentResultListener(KEY_PICK_COLOR, this)`).
6. Listener lấy màu qua `ColorPickerDialog.colorFrom(result)` và gọi `viewModel.addColor(color)`.
7. `LedViewModel.addColor` lưu màu vào `customColors` + đặt `color` thành màu vừa chọn $\rightarrow$ DataStore phát State mới $\rightarrow$ `LedActivity.render()` cập nhật `previewMarquee.textColor` và đẩy danh sách màu mới vào `paletteAdapter.submit(...)` (ô màu mới hiện ra kèm vòng viền xanh).

```mermaid
sequenceDiagram
    autonumber
    actor User as Người dùng
    participant CPA as ColorPaletteAdapter
    participant Act as LedActivity
    participant FM as FragmentManager
    participant Dlg as ColorPickerDialog
    participant VM as LedViewModel

    User->>CPA: Bấm ô bảng màu (+)
    CPA->>Act: onAddClick()
    Act->>Dlg: ColorPickerDialog.show(fm, "led_pick_color", currentColor)
    User->>Dlg: Kéo chọn màu mới và bấm Choose
    Dlg->>FM: setFragmentResult("led_pick_color", bundle)
    Dlg->>Dlg: dismiss()
    FM-->>Act: FragmentResultListener nhận bundle
    Act->>VM: addColor(ColorPickerDialog.colorFrom(bundle))
    VM-->>Act: StateFlow emit config mới -> render() vẽ màu mới & ô tròn mới
```

---

### 4f. Chọn ảnh nền từ assets & thêm ảnh từ máy bằng Photo Picker

**Chọn ảnh có sẵn trong `assets`:**
1. Người dùng bấm 1 ảnh trong `rvBackgrounds` $\rightarrow$ `LedBackgroundAdapter.VH` gọi `onSelect(item.path)` $\rightarrow$ `LedActivity` gọi `viewModel.toggleBackground(path)`.
2. `LedViewModel` lưu `background = path` (hoặc `null` nếu bấm lại ảnh đang chọn) vào `LedStore`.
3. DataStore phát `LedConfig` mới $\rightarrow$ `LedActivity.render()`:
   - `backgroundAdapter.submit(backgrounds, config.background)` đổi viền ảnh đang chọn sang màu xanh (`vBorder` dùng `duplicateParentState="true"`).
   - `renderPreviewBackground(config.background)` kiểm tra `path != lastBackground`, gọi `LedBackgrounds.decode(...)` trên `Dispatchers.IO` rồi gán `Bitmap` vào `binding.ivPreviewBackground`.

**Thêm ảnh từ máy bằng Photo Picker:**
1. Người dùng bấm ô `[+]` trong `rvBackgrounds` $\rightarrow$ `onAddClick()` chạy `pickImage.launch(PickVisualMediaRequest(ImageOnly))`.
2. Người dùng chọn ảnh từ thư viện hệ thống $\rightarrow$ callback trả về `uri` (`content://...`).
3. `LedActivity` gọi `viewModel.importBackground(uri)` $\rightarrow$ `LedBackgrounds.import(appContext, uri)`:
   - **Ảnh được copy đi đâu?** Vào thư mục nội bộ riêng của app: `context.filesDir/led_backgrounds/user_<timestamp>.jpg`.
   - **Vì sao phải copy?** Quyền truy cập `uri` do Photo Picker cấp chỉ mang tính tạm thời (có thể mất sau khi tắt app hoặc người dùng xoá ảnh gốc ngoài Thư viện); copy vào `filesDir` giúp app đọc lại vĩnh viễn không bao giờ lỗi hay cần xin quyền bộ nhớ.
4. `LedViewModel` cập nhật `store.update { it.copy(background = path) }` và gọi `refreshBackgrounds()` để đưa ảnh vừa thêm lên ngay sau ô `[+]`.

```mermaid
sequenceDiagram
    autonumber
    actor User as Người dùng
    participant BGA as LedBackgroundAdapter
    participant Act as LedActivity
    participant Picker as Photo Picker (OS)
    participant VM as LedViewModel
    participant BG as LedBackgrounds
    participant Store as LedStore

    User->>BGA: Bấm ô [+]
    BGA->>Act: onAddClick()
    Act->>Picker: pickImage.launch(ImageOnly)
    User->>Picker: Chọn 1 ảnh từ máy
    Picker-->>Act: Trả về content:// uri
    Act->>VM: importBackground(uri)
    VM->>BG: LedBackgrounds.import(appContext, uri)
    Note over BG: Copy vào filesDir/led_backgrounds/user_xxx.jpg
    BG-->>VM: Trả về "file:/.../user_xxx.jpg"
    VM->>Store: store.update { it.copy(background = path) }
    VM->>BG: refreshBackgrounds() -> LedBackgrounds.list()
    VM-->>Act: combine emit -> render() hiện ảnh mới & viền chọn
```

---

### 4g. Bấm Fullscreen $\rightarrow$ `LedPlayActivity` đọc cấu hình thế nào

1. Người dùng bấm nút `btnFullscreen` ở góc phải trên khung preview của `LedActivity`.
2. `LedActivity` gọi `startActivity(Intent(this, LedPlayActivity::class.java))` (không nhét thêm dữ liệu vào Intent).
3. `LedPlayActivity.onCreate()` chạy:
   - Gọi `enterImmersiveMode()` ẩn thanh trạng thái + thanh điều hướng.
   - Bật `FLAG_KEEP_SCREEN_ON`.
   - Chạy `lifecycleScope.launch { val config = store.current() ... }` để lấy bản cấu hình mới nhất từ `LedStore`, đổ vào `binding.marquee` (với cỡ chữ thật `config.fontSize`) và giải mã ảnh nền toàn màn hình vào `binding.ivBackground`.

**Vì sao `LedPlayActivity` dùng `store.current()` mà không cần ViewModel?**
Màn `LedPlayActivity` chỉ là màn **chỉ đọc 1 lần khi mở** (không có nút chỉnh sửa nào để tạo dữ liệu mới, cũng không cần giữ trạng thái nhập liệu dở dang). Nhờ `LedStore` là Singleton của Hilt, `store.current()` đọc thẳng `flow.first()` từ DataStore đã đủ nhanh và gọn, không cần tốn thêm 1 class `LedPlayViewModel`.

```mermaid
sequenceDiagram
    autonumber
    actor User as Người dùng
    participant Act as LedActivity
    participant Play as LedPlayActivity
    participant Store as LedStore
    participant MV as MarqueeView (Play)

    User->>Act: Bấm btnFullscreen
    Act->>Play: startActivity(LedPlayActivity)
    Play->>Play: enterImmersiveMode() + FLAG_KEEP_SCREEN_ON
    Play->>Store: store.current() (lấy 1 lần)
    Store-->>Play: LedConfig mới nhất
    Play->>MV: Gán text, color, direction, effect, durationMs, fontSize
    Play->>Play: Giải mã ảnh nền (nếu config.background != null)
```

---

### 4h. Đổi chữ ở màn LED $\rightarrow$ quay về Home $\rightarrow$ card LED ở Home

**Thực tế trong code hiện tại:**
1. Khi bạn đổi chữ ở `LedActivity`, chữ mới được lưu vào `DataStore` qua `LedStore`.
2. Khi bạn bấm Back quay về `HomeActivity`, card LED trên Home **chưa tự cập nhật** chữ mới hay tốc độ mới. Lý do là [`activity_home.xml`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/layout/activity_home.xml#L181-L240) hiện vẫn dùng một `TextView` thường (`@+id/tvMarquee`) gán chữ cứng `@string/home_led_default_marquee` và `tvSpeedValue` gán cứng `"5s"`, còn [`HomeActivity.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/home/HomeActivity.kt) chưa inject `LedStore` để lắng nghe `store.flow`.
3. Tuy nhiên, nếu bạn bấm nút **Play Now!** (`btnPlayNow`) ngay trên card LED ở Home, `HomeActivity` mở `LedPlayActivity`, và màn Play sẽ đọc `store.current()` nên vẫn chạy đúng chữ mới bạn vừa sửa ở màn LED.

*(Cơ chế đúng theo thiết kế để Home tự cập nhật: thay `tvMarquee` bằng `MarqueeView` hoặc cập nhật `tvMarquee.text`/`tvSpeedValue.text` bằng cách để `HomeActivity` collect `ledStore.flow` trong `repeatOnLifecycle(STARTED)`.)*

```mermaid
sequenceDiagram
    autonumber
    actor User as Người dùng
    participant Led as LedActivity
    participant Store as LedStore
    participant Home as HomeActivity
    participant Play as LedPlayActivity

    User->>Led: Sửa chữ mới & bấm Back
    Led->>Store: Đã lưu chữ mới vào DataStore
    Led-->>Home: Quay về HomeActivity
    Note over Home: Code hiện tại: Home chưa collect LedStore.flow\nnên tvMarquee vẫn hiện chữ mặc định
    User->>Home: Bấm btnPlayNow
    Home->>Play: startActivity(LedPlayActivity)
    Play->>Store: store.current()
    Store-->>Play: Trả về chữ mới đã lưu -> phát đúng chữ mới
```

---

## 5. Dữ liệu chảy thế nào

### 5.1. Đường đi của 1 giá trị (ví dụ: tốc độ chạy chữ `speedSec`)
1. **Chạm & kéo**: Người dùng kéo `binding.sliderSpeed` tới `3` $\rightarrow$ `onChangeListener` cập nhật `binding.tvSpeed` (`"3s"`) và `binding.previewMarquee.durationMs = 3000L`.
2. **Thả tay**: `onStopTrackingTouch` gọi `viewModel.setSpeed(3)`.
3. **ViewModel**: `LedViewModel.setSpeed(3)` gọi `edit { it.copy(speedSec = 3) }` $\rightarrow$ `store.update(...)`.
4. **Store & DataStore**: `PrefsStore.update` chạy `dataStore.edit` $\rightarrow$ `LedStore.write` ghi `prefs[intPreferencesKey("led_speed")] = 3` xuống file `flashlight_settings.preferences_pb`.
5. **Flow phát ngược lên**: `dataStore.data` tự phát snapshot mới $\rightarrow$ `LedStore.read` dựng lại `LedConfig(speedSec = 3, ...)` $\rightarrow$ `LedViewModel.config` (`StateFlow`) cập nhật giá trị mới.
6. **UI nhận & vẽ**: `LedActivity` đang collect `viewModel.config.combine(...)` nhận được `config` mới $\rightarrow$ `render()` gán `binding.previewMarquee.durationMs = config.speedSec * 1000L` (tức `3000L`).
7. **Khung hình vẽ**: Trong `MarqueeView.onDraw()`, `progress = (elapsed % 3000L).toFloat() / 3000L` $\rightarrow$ chữ chạy hết màn hình nhanh hơn (3 giây/lượt thay vì 5 giây).

### 5.2. Danh sách các key lưu trong DataStore cho LED

Tất cả được khai báo trong `private companion object` của [`LedStore.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedStore.kt#L68-L77):

| Tên key trong DataStore | Kiểu lưu trên DataStore | Thuộc tính trong `LedConfig` | Giá trị mặc định |
| :--- | :--- | :--- | :--- |
| `"led_text"` | `String` (`stringPreferencesKey`) | `text: String` | `"HELLO WORLD"` (`LedConfig.DEFAULT_TEXT`) |
| `"led_font_size"` | `Int` (`intPreferencesKey`) | `fontSize: Int` | `64` |
| `"led_speed"` | `Int` (`intPreferencesKey`) | `speedSec: Int` | `5` |
| `"led_color"` | `Int` (`intPreferencesKey`) | `color: Int` | `0xFFFFD54F.toInt()` (`LedConfig.DEFAULT_COLOR`) |
| `"led_direction"` | `String` (`stringPreferencesKey`) | `direction: LedDirection` | `LedDirection.LEFT` (`"LEFT"`) |
| `"led_effect"` | `String` (`stringPreferencesKey`) | `effect: LedEffect` | `LedEffect.GLOW` (`"GLOW"`) |
| `"led_background"` | `String` (`stringPreferencesKey`) | `background: String?` | `null` (lưu `""` khi không chọn ảnh) |
| `"led_custom_colors"` | `String` (`stringPreferencesKey`) | `customColors: List<Int>` | `emptyList()` (lưu chuỗi HEX cách nhau bằng dấu `,`) |

---

## 6. So sánh với màn Screen Light

| Tiêu chí | Giống nhau (Tái sử dụng chung) | Khác nhau (Điểm mới của màn LED) |
| :--- | :--- | :--- |
| **Lưu trữ dữ liệu** | Đều dùng `PrefsStore<T>` trên cùng 1 `DataStore` (`"flashlight_settings"`); dùng `encodeColors`/`decodeColors`. | `ScreenLightStore` chỉ lưu 3 trường (`color`, `brightness`, `customColors`); `LedStore` lưu tới 8 trường có cả `enum` và đường dẫn ảnh. |
| **ViewModel** | Đều dùng `@HiltViewModel`, biến `store.flow` thành `StateFlow` với `stateIn(..., WhileSubscribed(5_000), ...)`, và `addColor(color)` giới hạn bảng màu tối đa 9 màu tổng. | `LedViewModel` có thêm `StateFlow<List<String>>` cho ảnh nền, `debounce(400)` cho chữ nhập, `savedText()`, và `combine` 2 flow ở Activity. |
| **Bảng màu & Dialog** | Dùng chung 100% `ColorPaletteAdapter` (`setupPalette`, `DefaultPalette`) và `ColorPickerDialog` qua Fragment Result API. | Chỉ khác `requestKey`: `"screenlight_pick_color"` vs `"led_pick_color"`. |
| **Thanh kéo (Slider)** | Dùng chung style `Widget.App.Slider`, hàm `applyGlowThumb()`, và cờ `dragging...` để chỉ lưu khi thả tay (`onStopTrackingTouch`). | Screen Light có 1 slider độ sáng (`0..100`); LED có 2 slider (`sliderFontSize` `16..160` và `sliderSpeed` `1..10`), riêng `sliderSpeed` cập nhật preview trực tiếp khi kéo. |
| **Khung xem trước** | Đều có khung xem trước cao `192dp` kèm nút viên thuốc bo góc ở góc phải trên để mở màn Play. | Screen Light dùng `GradientDrawable` tô 1 màu phẳng; LED dùng Custom View `MarqueeView` vẽ hoạt ảnh chữ 60fps đè trên `ImageView` ảnh nền. |
| **Tiện ích hệ thống** | Dùng chung `enableDarkEdgeToEdge()`, `fitSystemBars()`, `enterImmersiveMode()`, `view_screen_header.xml`. | Không khác ở phần tiện ích hệ thống. |
| **Màn Play** | Đều là Activity riêng với `Theme.App.Fullscreen`, ẩn thanh hệ thống, bật `FLAG_KEEP_SCREEN_ON`, đọc `store.current()` 1 lần, chạm để ẩn/hiện `btnClose`. | `ScreenLightPlayActivity` đổi độ sáng cửa sổ `window.attributes.screenBrightness` và không ép ngang trong Manifest; `LedPlayActivity` có `android:screenOrientation="landscape"` trong Manifest, chạy `MarqueeView` và decode ảnh nền khổ lớn. |

---

## 7. Những chỗ dễ sai / cần chú ý

### Các lỗi thường gặp khi ghép màn hình
1. **Thiếu khai báo `AndroidManifest.xml`**: quên khai báo `LedActivity` hoặc `LedPlayActivity` sẽ gây crash `ActivityNotFoundException` khi bấm vào card LED. Với `LedPlayActivity`, cần có `android:theme="@style/Theme.App.Fullscreen"` và `android:screenOrientation="landscape"`.
2. **Quên `@AndroidEntryPoint` trên Activity**: `LedActivity` dùng `by viewModels()` cho `LedViewModel` có `@HiltViewModel`; `LedPlayActivity` dùng `@Inject lateinit var store`. Thiếu `@AndroidEntryPoint` sẽ crash `CreationExtras` hoặc `UninitializedPropertyAccessException` khi mở màn.
3. **Sai ID ViewBinding với layout `include`**: header dùng `<include android:id="@+id/header" layout="@layout/view_screen_header" />` nên phải gọi `binding.header.tvTitle`, không phải `binding.tvTitle`.
4. **Thư mục `assets/led_backgrounds/` trống hoặc sai tên**: `context.assets.list("led_backgrounds")` trả về rỗng khiến thanh Background chỉ hiện đúng nút `[+]` (hiện tại dự án đã có đủ `bg_01.png` $\rightarrow$ `bg_10.png`).
5. **Margin hai đầu của Material `Slider`**: trong `activity_led.xml`, `sliderFontSize` và `sliderSpeed` không đặt `marginStart="-12dp"` / `marginEnd="-12dp"` như bên `activity_screen_light.xml`, khiến rãnh trượt bị thụt vào nhẹ so với tiêu đề card.
6. **Truyền `targetWidthPx = 0` vào `LedBackgrounds.decode()`**: nếu gọi trước khi view đo xong kích thước mà quên `.coerceAtLeast(400)`, phép chia `bounds.outWidth / (sample * 2) >= 0` sẽ thành **vòng lặp vô hạn**!

### Các điểm đáng ngờ / bug phát hiện trong code thật (chỉ ghi lại, chưa sửa)

| Vị trí (File : dòng) | Hiện trạng trong code | Lý do đáng chú ý / tác động |
| :--- | :--- | :--- |
| [`LedActivity.kt:154`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedActivity.kt#L154) & [`LedActivity.kt:112`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedActivity.kt#L112) | Khi người dùng xoá hết chữ trong `etText`, `doAfterTextChanged` tạm cho preview hiện `DEFAULT_TEXT`, nhưng 400ms sau `LedViewModel` lưu `""` vào DataStore. Khi `render()` chạy lại với `config.text == ""`, dòng `if (binding.etText.text.isNullOrBlank()) text = config.text` gán `previewMarquee.text = ""`! | Sau 400ms kể từ lúc xoá trắng ô nhập, chữ trên khung xem trước bị biến mất hoàn toàn (trống trơn), khác với `LedPlayActivity` có `.ifBlank { LedConfig.DEFAULT_TEXT }`. |
| [`LedActivity.kt:158`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedActivity.kt#L158) & [`LedPlayActivity.kt:40`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedPlayActivity.kt#L40) | Trong `LedActivity.render()`, cỡ chữ preview bị giới hạn `(config.fontSize / 2f).coerceIn(16f, 48f)` và chỉ cập nhật khi thả tay kéo `sliderFontSize` (không cập nhật live như `sliderSpeed`). | Nếu kéo `fontSize` lên `160px`, phần lớn từ `96..160` bị kẹp trần ở `48sp` trên preview nên kéo tiếp không thấy preview to thêm; ngoài ra nhãn hiện đơn vị `px` (`64px`) nhưng `setTextSizeSp` lại truyền theo `sp`. |
| [`LedViewModel.kt:61-73`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedViewModel.kt#L61-L73) | `val defaultColors = DefaultPalette.colors.take(6)` (6 màu), `val maxCustom = 9 - defaultColors.size` tính ra **3**, nhưng comment ghi `// = 2 màu mới`, `7 màu mặc định`, `thêm màu mới vào cuối, rồi giữ lại 2 màu mới nhất` trong khi code thực tế ghép vào đầu `(listOf(color) + ...).take(maxCustom)` và giữ 3 màu. | Comment không khớp với code chạy thật (giữ 3 màu custom và đưa màu mới lên đầu danh sách custom, khiến tổng bảng là `1 nút + + 6 màu gốc + 3 màu custom = 10 ô`, vừa tròn 2 hàng 5 cột). |
| [`MarqueeView.kt:120`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/MarqueeView.kt#L120) | Hàm `loadLedTypeface` tìm font `"orbitron_black"` trong `res/font/`. | Thư mục `res/font/` hiện chỉ có `pathway_extreme*`, chưa có `orbitron_black`, nên `MarqueeView` đang rơi về font `Typeface.DEFAULT_BOLD` mặc định. |
| [`LedStore.kt:11`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/led/LedStore.kt#L11) | Import `com.example.flashlight.ui.screenlight.ScreenLightConfig`. | Import thừa không được sử dụng ở đâu trong file. |
| [`HomeActivity.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/home/HomeActivity.kt) & [`activity_home.xml:181`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/layout/activity_home.xml#L181) | Thẻ LED ở Home vẫn dùng `TextView` tĩnh `tvMarquee` và chưa đọc `LedStore.flow`. | Đổi chữ/tốc độ ở `LedActivity` xong quay về Home thì card LED chưa tự đổi theo (nhưng bấm `Play Now!` thì `LedPlayActivity` vẫn chạy đúng cài đặt mới). |

---

## 8. Tự kiểm tra

1. Nếu bỏ `.debounce(400)` trong `LedViewModel.init`, chuyện gì xảy ra khi người dùng gõ một câu dài 50 ký tự?
2. Vì sao `MarqueeView` tính vị trí `(x, baseline)` theo thời gian thực (`SystemClock.uptimeMillis() - startTime`) chứ không cộng thêm một lượng cố định `x -= speed` mỗi lần chạy `onDraw`?
3. Trong `LedActivity.onCreate`, tại sao dòng `binding.etText.setText(viewModel.savedText())` phải đặt trong `if (savedInstanceState == null)` thay vì gán lại chữ trong hàm `render()`?
4. Chuyện gì xảy ra nếu bạn bỏ `loadJob?.cancel()` trong `LedBackgroundAdapter.VH.bind()` khi người dùng cuộn danh sách ảnh nền nhanh?
5. Tại sao `LedActivity` dùng `viewModel.config.combine(viewModel.backgrounds)` thay vì mở 2 coroutine `collect` riêng biệt cho `config` và `backgrounds`?
6. Trong `LedPlayActivity`, vì sao người ta dùng `store.current()` mà không tạo một `LedPlayViewModel` có `StateFlow` như `LedActivity`?
7. Khi người dùng chọn ảnh từ máy qua Photo Picker, tại sao phải copy ảnh vào `context.filesDir` (`LedBackgrounds.import`) thay vì lưu thẳng đường dẫn `content://...` vào `LedStore`?
8. Điều gì xảy ra nếu trong `LedStore.read()`, bạn dùng thẳng `LedDirection.valueOf(it)` mà không bọc trong `runCatching`?
9. Cờ `draggingSlider` trong `LedActivity` bảo vệ thanh trượt khỏi lỗi gì khi người dùng đang kéo ngón tay?
10. Trong `MarqueeView`, tại sao `LedEffect.GLOW` lại gọi `canvas.drawText(...)` tới 2 lần trên cùng một toạ độ `(x, baseline)`?

---

## Đáp án

1. **Nếu bỏ `debounce(400)`**: Gõ 50 ký tự sẽ gọi `store.update()` 50 lần liên tiếp, tức là ghi file DataStore xuống đĩa flash 50 lần trong vài giây, gây lãng phí I/O, dễ khựng giao diện và tăng nguy cơ xung đột cập nhật luồng.
2. **Vì sao tính vị trí theo thời gian chứ không cộng dồn mỗi khung hình**: Tần số quét màn hình mỗi máy khác nhau (60Hz, 90Hz, 120Hz) và đôi khi khung hình bị trễ. Nếu cộng dồn `x -= 5` mỗi khung hình, máy 120Hz sẽ chạy nhanh **gấp đôi** máy 60Hz; tính theo `elapsed = uptimeMillis() - startTime` đảm bảo `5s` luôn là đúng 5 giây trên mọi thiết bị.
3. **Vì sao chỉ gán `etText` khi `savedInstanceState == null`**: Nếu gán `etText.setText(...)` bên trong `render()`, mỗi lần DataStore phát lại (ngay sau khi debounce lưu xong), con trỏ nhập liệu trong `EditText` sẽ bị nhảy về đầu dòng hoặc gây vòng lặp `doAfterTextChanged`. Khi xoay màn hình (`savedInstanceState != null`), Android tự động lưu và khôi phục nội dung `EditText` sẵn rồi nên không cần gán lại.
4. **Nếu bỏ `loadJob?.cancel()`**: Các `ViewHolder` được tái sử dụng khi cuộn. Job cũ đang giải mã ảnh của vị trí cũ có thể hoàn thành muộn hơn và ghi đè hình ảnh sai lên ô ở vị trí mới vừa cuộn tới.
5. **Vì sao dùng `combine` hai Flow**: `backgroundAdapter.submit(backgrounds, config.background)` cần **cả hai** dữ liệu cùng lúc (danh sách đường dẫn ảnh và ảnh đang được chọn) để vẽ đúng viền xanh cho ô đang chọn; dùng `combine` đảm bảo bất cứ bên nào thay đổi cũng gọi `render(config, backgrounds)` đồng bộ với dữ liệu mới nhất của cả hai bên.
6. **Vì sao `LedPlayActivity` dùng `store.current()` không cần ViewModel**: Màn Play chỉ đọc cấu hình đúng một lần lúc mở lên để phát, không có thao tác sửa dữ liệu hay giữ state phức tạp qua các sự kiện tương tác như `LedActivity`.
7. **Vì sao phải copy ảnh vào `filesDir`**: URI trả về từ Photo Picker chỉ được hệ điều hành cấp quyền đọc tạm thời trong phiên chạy hiện tại; lần sau mở lại app (hoặc khi người dùng xoá ảnh ngoài Thư viện) app sẽ mất quyền đọc URI đó và không nạp được ảnh nền nữa.
8. **Nếu không bọc `runCatching` quanh `valueOf`**: Nếu sau này tên một giá trị enum bị đổi hoặc bị xoá trong bản cập nhật mới, người dùng nâng cấp app có dữ liệu cũ lưu tên enum cũ sẽ bị crash ngay lập tức khi vừa mở app (`IllegalArgumentException`).
9. **Vai trò của `draggingSlider`**: Khi người dùng đang kéo thanh trượt, nếu DataStore phát ra một `LedConfig` khác (ví dụ do một cập nhật trước đó vừa xong), `render()` sẽ chạy và đặt `slider.value` quay ngược về giá trị cũ ngay dưới ngón tay người dùng, làm nút trượt bị giật.
10. **Vì sao `GLOW` vẽ `drawText` 2 lần**: Lần 1 vẽ với bán kính bóng lớn (`glow = textSizePx * 0.3f`) tạo quầng sáng toả rộng; lần 2 vẽ đè với bán kính nhỏ hơn một nửa (`glow / 2f`) để phần lõi sát nét chữ có ánh sáng tập trung và rực hơn theo đúng thiết kế Figma.
