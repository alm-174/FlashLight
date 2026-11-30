# Giải Thích Toàn Bộ Kiến Trúc & Luồng Màn Hình Screen Light (Đèn Màn Hình)

> **Tài liệu dành cho lập trình viên Android mới bắt đầu**  
> Dự án: **Flashlight** (`com.example.flashlight`)  
> Mục tiêu: Hiểu tường tận từ kiến trúc dữ liệu (DataStore, Hilt), tầng logic (StateFlow, ViewModel), giao diện (RecyclerView ListAdapter, Material Slider, Custom View đồ họa Canvas/Shader) cho tới cơ chế hiển thị toàn màn hình (Immersive Mode, Window Brightness).

---

## 1. Bức Tranh Tổng Thể (The Big Picture)

### 1.1. Luồng dữ liệu hai chiều (Unidirectional Data Flow - UDF)
Trong kiến trúc Android hiện đại (khuyến nghị bởi Google), dữ liệu chỉ chảy theo **một chiều duy nhất** để tránh xung đột trạng thái:
1. **Chiều xuôi (State)**: Dữ liệu từ DataStore đĩa cứng đi qua Repository (`ScreenLightStore`) $\rightarrow$ `ScreenLightViewModel` $\rightarrow$ phát ra `StateFlow` $\rightarrow$ `ScreenLightActivity` lắng nghe và cập nhật giao diện (hàm `render`).
2. **Chiều ngược (User Actions/Events)**: Khi người dùng tương tác (chạm chọn màu, thả tay trên thanh trượt, chọn màu từ Dialog) $\rightarrow$ Activity gọi hàm tương ứng trong ViewModel $\rightarrow$ ViewModel ghi xuống Store $\rightarrow$ Store cập nhật DataStore $\rightarrow$ DataStore tự động phát ra dữ liệu mới và chu trình lặp lại.

```mermaid
flowchart TD
    subgraph Data Layer ["Tầng Dữ Liệu (Disk & Memory)"]
        DS[("DataStore: flashlight_settings")] <-->|Read / Write| Store["ScreenLightStore\n(kế thừa PrefsStore)"]
    end

    subgraph Logic Layer ["Tầng Logic (ViewModel)"]
        Store -->|store.flow| VM["ScreenLightViewModel\nval config: StateFlow"]
        VM -->|store.update| Store
    end

    subgraph UI Layer ["Tầng Giao Diện (Activity & Custom Views)"]
        VM -->|collectState| Act["ScreenLightActivity\nhàm render(config)"]
        Act -->|Cập nhật màu| Preview["Khung Xem Trước\n(previewBackground)"]
        Act -->|submitList| Adapter["ColorPaletteAdapter\n(RecyclerView lưới 5 cột)"]
        Act -->|Cập nhật giá trị| Slider["Material Slider\n(tvBrightness)"]

        Adapter -.->|onColorClick| VM
        Slider -.->|onStopTrackingTouch| VM
        Act -->|Mở Dialog| Dialog["ColorPickerDialog\n(Custom Views Canvas/Shader)"]
        Dialog -.->|Fragment Result API| Act
        Act -.->|addColor| VM

        Act -->|Bấm nút Play ▶| Play["ScreenLightPlayActivity\n(Toàn màn hình ngang)"]
        Play <-->|store.current| Store
    end
```

### 1.2. Bảng phân công nhiệm vụ của từng file

| Tên File | Vai trò & Trách nhiệm chính | Ai gọi / Ai sử dụng file này? |
| :--- | :--- | :--- |
| [`ScreenLightStore.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightStore.kt) | Định nghĩa cấu trúc `ScreenLightConfig` và bộ chuyển đổi đọc/ghi các khóa `intPreferencesKey`, `stringPreferencesKey`. | Do `ScreenLightViewModel` và `ScreenLightPlayActivity` inject vào qua Hilt. |
| [`PrefsStore.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/data/PrefsStore.kt) | Lớp cha trừu tượng (abstract base) xử lý đọc `Flow<T>`, xử lý lỗi ngoại lệ IO, hàm `update` dùng transaction `edit`. | `ScreenLightStore` (và các Store tính năng khác như Flash, LED...) kế thừa. |
| [`AppModule.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/di/AppModule.kt) | Cung cấp Singleton `DataStore<Preferences>` cho toàn app với tên file duy nhất `"flashlight_settings"`. | Hilt Dependency Injection tự động nạp khi cần `DataStore`. |
| [`ScreenLightViewModel.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightViewModel.kt) | Giữ trạng thái `config: StateFlow`, cung cấp các hàm nghiệp vụ: `selectColor`, `setBrightness`, `addColor`. | `ScreenLightActivity` inject thông qua delegate `by viewModels()`. |
| [`ScreenLightActivity.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightActivity.kt) | Màn hình điều khiển chính: kết nối ViewModel với RecyclerView bảng màu, thanh trượt Slider, khung xem trước và mở Dialog. | Được mở từ `HomeActivity` khi bấm vào thẻ Screen Light hoặc nút "Adjust". |
| [`activity_screen_light.xml`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/layout/activity_screen_light.xml) | Layout giao diện XML dọc: thanh header, khung xem trước (có nút Play ▶), thẻ chỉnh độ sáng (Slider) và thẻ bảng màu (RecyclerView). | `ScreenLightActivity` nạp qua ViewBinding. |
| [`ColorPaletteAdapter.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/ColorPaletteAdapter.kt) | Adapter kế thừa `ListAdapter` để hiển thị danh sách dạng lưới: ô nút Thêm màu (+) và các ô vòng tròn swatch màu sắc. | `ScreenLightActivity` khởi tạo và gán vào `binding.rvColors`. |
| [`item_color_swatch.xml`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/layout/item_color_swatch.xml) | Giao diện cho một ô đơn lẻ trong bảng màu: gồm một `FrameLayout` bo tròn 42dp và icon (icon palette hoặc icon xóa `x`). | `ColorPaletteAdapter.SwatchViewHolder` inflate. |
| [`styles.xml`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/values/styles.xml) | Khai báo style `Widget.App.Slider` tùy biến rãnh trượt 8dp màu xám `#353534`, ẩn nhãn bóng nước và ẩn các vạch chia tick. | `Slider` trong XML và theme chung thông qua `themes.xml`. |
| [`SliderExt.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/SliderExt.kt) | Hàm mở rộng `Slider.applyGlowThumb()` để gắn drawable núm trượt phát sáng. | `ScreenLightActivity` gọi trong `setupBrightnessSlider()`. |
| [`bg_slider_thumb_glow.xml`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/drawable/bg_slider_thumb_glow.xml) | Layer-list drawable gồm 2 lớp: lớp dưới là quầng sáng tỏa tròn màu vàng (radial gradient), lớp trên là núm tròn xanh primary 24dp. | Gán làm núm trượt qua `setCustomThumbDrawable`. |
| [`ColorPickerDialog.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/colorpicker/ColorPickerDialog.kt) | Hộp thoại chọn màu dạng `DialogFragment`, trả kết quả qua Fragment Result API, điều phối 3 view con SatVal, Hue và Alpha. | `ScreenLightActivity` mở khi người dùng bấm vào ô Thêm màu (+). |
| [`SatValView.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/colorpicker/SatValView.kt) | Custom View vẽ vùng chữ nhật 2D chọn Độ bão hòa (Saturation - trục ngang) và Độ sáng (Value - trục dọc) bằng 2 lớp `LinearGradient`. | Đặt bên trong layout `dialog_color_picker.xml`. |
| [`HueSliderView.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/colorpicker/HueSliderView.kt) | Custom View vẽ thanh dải màu cầu vồng 360 độ (Hue) bằng `LinearGradient` 7 mốc màu. | Đặt bên trong layout `dialog_color_picker.xml`. |
| [`AlphaSliderView.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/colorpicker/AlphaSliderView.kt) | Custom View vẽ thanh chỉnh độ trong suốt bằng `BitmapShader` nền ô cờ bàn cờ caro lót dưới dải màu chuyển từ trong suốt sang đặc. | Đặt bên trong layout `dialog_color_picker.xml`. |
| [`dialog_color_picker.xml`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/layout/dialog_color_picker.xml) | Layout cho hộp thoại: thẻ trắng nổi bên trên, chứa SatValView, HueSlider, AlphaSlider, các ô hiển thị HEX, RGB và nút "Choose". | `ColorPickerDialog` inflate trong `onCreateView`. |
| [`ScreenLightPlayActivity.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightPlayActivity.kt) | Màn hình phát sáng toàn màn hình: ép xoay ngang, ẩn toàn bộ thanh hệ thống, khóa sáng màn hình tối đa và giữ màn hình không tắt. | `ScreenLightActivity` mở qua Intent khi người dùng bấm nút Play ▶. |
| [`activity_screen_light_play.xml`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/layout/activity_screen_light_play.xml) | Layout cực kỳ tinh gọn gồm 1 `FrameLayout` nền màu và nút đóng (x) mờ dần. | `ScreenLightPlayActivity` nạp qua ViewBinding. |
| [`SystemBars.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/SystemBars.kt) | Bộ extension xử lý giao diện tràn viền: `enableDarkEdgeToEdge()`, bù padding `fitSystemBars()`, và ẩn thanh hệ thống `enterImmersiveMode()`. | Các Activity trong dự án sử dụng để quản lý Insets hệ thống. |

> **Lưu ý thực tế từ Codebase**: Trong đề bài có nhắc tới file `styles_features.xml`, nhưng trong thực tế dự án, toàn bộ style `Widget.App.Slider` và `Ft.Card` đều được tập trung trong file [`styles.xml`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/values/styles.xml) và theme chung [`themes.xml`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/values/themes.xml).

---

## 2. Dữ Liệu Được Lưu Trữ Như Thế Nào (Data Layer)

### 2.1. Cấu trúc dữ liệu `ScreenLightConfig`
Toàn bộ trạng thái của màn hình Screen Light được gói gọn trong một `data class` bất biến (immutable):

```kotlin
// ui/screenlight/ScreenLightStore.kt (dòng 16 - 22)
data class ScreenLightConfig(
    val color: Int = DefaultPalette.colors.first(),
    /** Độ sáng màn hình khi Play, 5..100 (%). */
    val brightness: Int = 80,
    /** Màu người dùng tự thêm bằng hộp chọn màu. */
    val customColors: List<Int> = emptyList()
)
```
- `color`: Mã màu ARGB kiểu `Int` đang được chọn làm đèn (mặc định là màu xanh da trời đầu tiên trong bảng màu chuẩn).
- `brightness`: Độ sáng phần trăm từ 5% đến 100% (mặc định 80%).
- `customColors`: Danh sách các mã màu người dùng đã tạo thêm bằng hộp thoại chọn màu (lưu dưới dạng danh sách `Int`).

### 2.2. Khái niệm và cơ chế của `PrefsStore`
> **Thuật ngữ đời thường**: Hãy tưởng tượng `DataStore` giống như một cuốn sổ ghi chép chung của cả nhà. Nếu ai cũng tự do viết vào đó mà không có quy tắc, cuốn sổ sẽ rất lộn xộn. `PrefsStore` giống như một "người quản gia chuyên môn" biết chính xác từng mục cần dịch sang chữ như thế nào và ghi vào trang nào.

Lớp [`PrefsStore<T>`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/data/PrefsStore.kt#L14-L29) là một lớp trừu tượng bao bọc quanh Jetpack Preferences DataStore:
1. **Chuyển đổi dữ liệu tự động**: Cung cấp 2 hàm trừu tượng `read(prefs: Preferences): T` và `write(prefs: MutablePreferences, value: T)`.
2. **An toàn trước lỗi IO (File corruption)**: Lắng nghe luồng dữ liệu `dataStore.data` bằng toán tử `.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }`. Nếu file bị lỗi đọc đĩa, app không bao giờ bị crash mà tự động phát ra cấu hình rỗng (sẽ dùng giá trị mặc định).
3. **Tiết kiệm hiệu năng**: Toán tử `.distinctUntilChanged()` đảm bảo rằng nếu dữ liệu mới giống hệt dữ liệu cũ, Flow sẽ không phát lại, giúp UI không bị vẽ lại thừa thãi.
4. **Mã hóa mảng màu**: Vì Preferences DataStore không có kiểu lưu `List<Int>`, file [`PrefsStore.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/data/PrefsStore.kt#L32-L35) cung cấp hai extension chuyển đổi danh sách màu thành chuỗi HEX ngăn cách bởi dấu phẩy:
   ```kotlin
   fun List<Int>.encodeColors(): String = joinToString(",") { Integer.toHexString(it) }
   fun String.decodeColors(): List<Int> =
       split(',').filter { it.isNotBlank() }.mapNotNull { it.toLongOrNull(16)?.toInt() }
   ```

### 2.3. Vì sao toàn bộ app dùng chung 1 file DataStore?
Trong file [`AppModule.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/di/AppModule.kt#L16-L26), ta thấy:
```kotlin
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "flashlight_settings"
)
```
**Tại sao không tạo riêng mỗi màn một file DataStore (ví dụ `screenlight_prefs`, `flash_prefs`...)?**
- **Quy tắc vàng của Jetpack DataStore**: Tuyệt đối không được mở nhiều hơn một instance DataStore trỏ tới cùng một file vật lý trên cùng một tiến trình, vì DataStore quản lý việc đọc/ghi đồng thời bằng luồng coroutines nội bộ.
- Việc tập trung toàn bộ cài đặt vào một file duy nhất `"flashlight_settings"` giúp việc backup dữ liệu (`backup_rules.xml`), dọn dẹp bộ nhớ đệm hoặc kiểm tra đồng bộ diễn ra nhanh gọn, không tốn tài nguyên hệ điều hành để mở và khóa (file lock) nhiều file đĩa cùng lúc.

### 2.4. Tại sao ViewModel dùng `stateIn(WhileSubscribed(5000))`?
Trong [`ScreenLightViewModel.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightViewModel.kt#L17-L22):
```kotlin
val config: StateFlow<ScreenLightConfig> = store.flow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScreenLightConfig())
```
> **Thuật ngữ đời thường**: `Flow` thông thường giống như một vòi nước lạnh: khi nào bạn vặn vòi (gọi `collect`), nước mới bắt đầu chảy từ nhà máy đến. `StateFlow` giống như một bình nước nóng có sẵn: mở vòi là có ngay nước uống lập tức (giá trị hiện tại `value`).

Toán tử `stateIn` biến một `Flow` lạnh thành `StateFlow` nóng luôn lưu giữ giá trị gần nhất. Đặc biệt là tham số:
`SharingStarted.WhileSubscribed(5_000)`:
- Khi người dùng **xoay màn hình**, Activity cũ bị hủy (`onDestroy`) và Activity mới được tạo (`onCreate`). Trong khoảng thời gian cực ngắn (~vài trăm mili-giây) giữa lúc Activity cũ hủy và Activity mới kết nối lại, số lượng người nghe (subscribers) giảm về 0.
- Nếu không có khoảng chờ 5000ms (5 giây), Flow phía dưới sẽ lập tức bị hủy kết nối và kết nối lại từ đầu, đọc lại đĩa cứng gây lãng phí bộ nhớ và CPU.
- Bộ đệm 5000ms hoạt động như một cơ chế "giữ kết nối tạm thời", đảm bảo khi xoay máy xong, màn hình mới lập tức có ngay dữ liệu để hiển thị mà không phải đọc lại file.

---

## 3. Bảng Chọn Màu Được Tạo Ra Thế Nào (Color Palette)

### 3.1. Chuyển đổi dữ liệu sang `PaletteItem`
Giao diện bảng màu không chỉ có các màu sắc mà ô đầu tiên luôn là một nút đặc biệt: nút "Thêm màu mới" có icon hình bảng vẽ (`ic_palette`).

Để RecyclerView hiển thị được cả hai loại ô khác biệt này một cách an toàn và tường minh về kiểu, ta dùng `sealed interface`:
```kotlin
// core/ui/ColorPaletteAdapter.kt (dòng 23 - 26)
sealed interface PaletteItem {
    data object Add : PaletteItem
    data class Swatch(val color: Int, val selected: Boolean, val deletable: Boolean) : PaletteItem
}
```

Hàm `submit` biến đổi danh sách màu thô thành danh sách `PaletteItem`:
```kotlin
// core/ui/ColorPaletteAdapter.kt (dòng 35 - 41)
fun submit(colors: List<Int>, selected: Int?, showAdd: Boolean = true, deletable: Boolean = false) {
    val items = buildList {
        if (showAdd) add(PaletteItem.Add)
        colors.forEach { add(PaletteItem.Swatch(it, it == selected, deletable)) }
    }
    submitList(items)
}
```

### 3.2. Vì sao dùng `DiffUtil` và `GradientDrawable` vẽ hình tròn bằng code?
1. **`DiffUtil` (ItemCallback)**:
   - `areItemsTheSame`: Kiểm tra danh tính của ô. Với nút Add, luôn là `true`. Với ô màu, hai ô là một nếu chúng có cùng mã màu `old.color == new.color`.
   - `areContentsTheSame`: Kiểm tra nội dung có đổi không (`old == new`). Nếu người dùng chọn sang màu khác, ô cũ đổi `selected` từ `true` $\rightarrow$ `false`, ô mới đổi từ `false` $\rightarrow$ `true`. `DiffUtil` tính toán và **chỉ yêu cầu vẽ lại đúng 2 ô này**, các ô khác giữ nguyên hoàn toàn!
2. **Vẽ hình tròn bằng `GradientDrawable`**:
   - Thay vì tạo hàng chục file XML drawable hình tròn cho từng màu, ta tạo đối tượng `GradientDrawable().apply { shape = GradientDrawable.OVAL }` trực tiếp trong Kotlin code.
   - Khi ô được chọn (`item.selected == true`), ta chỉ cần gọi lệnh:
     `circle.setStroke(ctx.dpToPx(2f).toInt(), ContextCompat.getColor(ctx, R.color.primary))`
     để vẽ thêm đường viền màu xanh dạ quang 2dp quanh hình tròn cực kỳ linh hoạt.

### 3.3. Vì sao bấm màu thì viền xanh KHÔNG đổi ngay lập tức?
Đây là một câu hỏi phỏng vấn kinh điển về **Unidirectional Data Flow (UDF)**:
Khi người dùng bấm vào một ô tròn màu xanh lá:
1. `ViewHolder` bắt sự kiện click $\rightarrow$ gọi callback `onColorClick(item.color)`.
2. Callback này **không hề** tự ý đổi giao diện của ô đó thành "đang chọn".
3. Thay vào đó, nó gửi tín hiệu lên `viewModel.selectColor(color)` $\rightarrow$ ghi vào DataStore.
4. Khi DataStore ghi thành công, nó phát ra State mới $\rightarrow$ `render(config)` được gọi $\rightarrow$ `paletteAdapter.submit(...)` gửi danh sách mới vào `ListAdapter`.
5. `DiffUtil` so sánh thấy ô xanh lá giờ có `selected = true`, lúc này viền xanh mới xuất hiện.

**Lợi ích**: UI hoàn toàn là một hàm thuần túy phản ánh trạng thái của cơ sở dữ liệu (`UI = f(State)`). Không bao giờ có hiện tượng "trên màn hình hiển thị đang chọn màu vàng nhưng bên dưới DataStore lại lưu màu đỏ".

### 3.4. Sơ đồ trình tự: Bấm chọn màu

```mermaid
sequenceDiagram
    autonumber
    actor User as Người dùng
    participant VH as SwatchViewHolder
    participant Act as ScreenLightActivity
    participant VM as ScreenLightViewModel
    participant Store as ScreenLightStore
    participant Adapter as ColorPaletteAdapter

    User->>VH: Chạm vào ô màu tím (#BA68C8)
    VH->>Act: onColorClick(0xFFBA68C8)
    Act->>VM: selectColor(0xFFBA68C8)
    VM->>Store: store.update { it.copy(color = ...) }
    Store-->>VM: Flow phát ra ScreenLightConfig mới
    VM-->>Act: StateFlow cập nhật config mới
    Act->>Act: render(config)
    Act->>Adapter: submit(colors, selected = 0xFFBA68C8)
    Adapter->>Adapter: DiffUtil tính toán thay đổi
    Adapter->>VH: onBindViewHolder vẽ viền xanh primary lên ô tím
```

---

## 4. Thanh Kéo Độ Sáng (Material Slider)

### 4.1. Bảng so sánh Material Slider và SeekBar cổ điển

| Tiêu chí | Android `SeekBar` cổ điển | Google `Material Slider` (Dự án đang dùng) |
| :--- | :--- | :--- |
| **Thư viện** | Nằm trong SDK Android gốc từ đời đầu. | Nằm trong `com.google.android.material.slider.Slider`. |
| **Khả năng tùy biến** | Khó chỉnh kích thước rãnh và núm, hay bị vỡ tỉ lệ padding. | Tùy biến cực mạnh qua style XML: `trackHeight`, `thumbRadius`, `haloColor`... |
| **Vùng chạm (Touch Target)** | Vùng chạm nhỏ, sát rạt với ngón tay, người dùng khó với tới. | Tự động mở rộng vùng nhận cảm ứng đạt chuẩn trợ năng (Accessibility) 48dp. |
| **API sự kiện** | `OnSeekBarChangeListener` phải override 3 hàm dài dòng. | `addOnChangeListener` và `addOnSliderTouchListener` cực kỳ gọn gàng. |

### 4.2. Giải mã các thuộc tính trong style `Widget.App.Slider`
Trong [`styles.xml`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/values/styles.xml#L102-L113):
```xml
<style name="Widget.App.Slider" parent="Widget.MaterialComponents.Slider">
    <item name="trackColorActive">@color/track</item>
    <item name="trackColorInactive">@color/track</item>
    <item name="trackHeight">8dp</item>
    <item name="thumbColor">@color/primary</item>
    <item name="thumbRadius">18dp</item>
    <item name="thumbElevation">0dp</item>
    <item name="haloColor">@android:color/transparent</item>
    <item name="labelBehavior">gone</item>
    <item name="tickVisible">false</item>
    <item name="tickColorActive">@android:color/transparent</item>
    <item name="tickColorInactive">@android:color/transparent</item>
</style>
```
- `trackColorActive` & `trackColorInactive`: Đặt cùng màu xám đậm `@color/track` (`#353534`) để cả đoạn rãnh phía trước và phía sau núm trượt đều có màu đồng nhất theo thiết kế Figma (không bị chia thành 2 màu như mặc định).
- `trackHeight`: Rãnh thanh trượt dày dặn 8dp.
- `thumbRadius`: Bán kính núm trượt 18dp (đường kính tổng 36dp bao gồm cả quầng sáng).
- `haloColor`: `@android:color/transparent` $\rightarrow$ Tắt vòng tròn bóng nước mờ tỏa ra khi người dùng ấn giữ núm trượt của Material Design gốc.
- `labelBehavior`: `gone` $\rightarrow$ Ẩn hoàn toàn bong bóng chữ hiện số nhảy múa trên đầu núm trượt vì app đã hiển thị số % riêng ở góc trên bên phải thẻ.
- `tickVisible`: `false` $\rightarrow$ Tắt các dấu chấm chia độ trên rãnh trượt để giao diện tối giản, mượt mà.

### 4.3. Vì sao chỉ LƯU khi thả tay, còn khi kéo chỉ đổi chữ %?
Xem đoạn code xử lý sự kiện trong [`ScreenLightActivity.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightActivity.kt#L74-L86):
```kotlin
// Khi kéo: chỉ cập nhật chữ "80%". Thả tay mới lưu → không ghi DataStore hàng chục lần/giây.
slider.addOnChangeListener { _, value, _ ->
    binding.tvBrightness.text = getString(R.string.ft_percent, value.toInt())
}
slider.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
    override fun onStartTrackingTouch(s: Slider) {
        draggingBrightness = true
    }

    override fun onStopTrackingTouch(s: Slider) {
        draggingBrightness = false
        viewModel.setBrightness(s.value.toInt())
    }
})
```
- Khi ngón tay miết trên màn hình, sự kiện `addOnChangeListener` bắn ra liên tục từ **30 đến 60 lần trong một giây**.
- Ghi dữ liệu vào DataStore đồng nghĩa với việc mở file trên đĩa flash, serialize dữ liệu và ghi xuống ổ cứng. Nếu gọi ghi liên tục 60 lần/giây sẽ gây **nghẽn I/O (Disk thrashing)**, làm đơ giật giao diện (Jank/Drop frames) và hao pin.
- Do đó, khi kéo ngón tay, ta chỉ cập nhật nội dung Text trên RAM (`binding.tvBrightness.text`). Chỉ khi người dùng nhấc ngón tay ra (`onStopTrackingTouch`), ta mới ghi một giá trị duy nhất chốt hạ xuống DataStore.

### 4.4. Cờ `draggingBrightness` chống giật nút
- Trong khi người dùng đang kéo thanh trượt từ 80% xuống 20%, nếu một tiến trình nền vô tình cập nhật hoặc DataStore phát ra dữ liệu cũ (80%), hàm `render(config)` sẽ nhận được giá trị 80%.
- Nếu không có cờ `if (!draggingBrightness)`, hàm `render` sẽ ép `slider.value = 80f`, giật ngược thanh trượt về vị trí cũ ngay dưới ngón tay của người dùng.
- Biến cờ `draggingBrightness = true` đóng vai trò như một chiếc "chốt bảo vệ", tạm thời phớt lờ các cập nhật vị trí thanh trượt từ StateFlow cho đến khi người dùng buông tay.

### 4.5. Quầng sáng vàng xung quanh núm trượt (`applyGlowThumb`)
Trong file [`bg_slider_thumb_glow.xml`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/drawable/bg_slider_thumb_glow.xml), núm trượt được tạo bởi một `layer-list` kết hợp:
1. **Lớp ngoài (36dp $\times$ 36dp)**: Vẽ hình oval với `radial gradient` tâm vàng nhạt `#80FFD54F`, tỏa dần ra ngoài viền và trong suốt hoàn toàn `#00FFD54F` ở bán kính 18dp.
2. **Lớp trong (24dp $\times$ 24dp)**: Vẽ hình tròn màu xanh ngọc `@color/primary` làm núm trượt thực sự.
3. Khi gọi extension `slider.applyGlowThumb()` trong [`SliderExt.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/SliderExt.kt#L8-L9), hàm `setCustomThumbDrawable` sẽ gắn cả cụm phát sáng này vào thanh trượt, tạo hiệu ứng phát quang đặc trưng theo đúng bản vẽ thiết kế.

---

## 5. Hộp Chọn Màu (Color Picker Dialog) Được Thiết Kế Thế Nào

### 5.1. Mô hình màu HSV (Hue - Saturation - Value)
Khác với RGB biểu diễn màu qua 3 tia sáng vật lý (Đỏ - Xanh lá - Xanh dương), hệ màu **HSV** được tạo ra để phù hợp với tâm lý học thị giác của con người:
- **Hue (H - Sắc màu)**: Là góc trên vòng tròn màu sắc, chạy từ $0^\circ$ đến $360^\circ$ (Đỏ $\rightarrow$ Vàng $\rightarrow$ Xanh lá $\rightarrow$ Lục lam $\rightarrow$ Xanh dương $\rightarrow$ Tím $\rightarrow$ Đỏ).
- **Saturation (S - Độ bão hòa)**: Đi từ $0.0$ đến $1.0$ (từ trắng nhờ nhờ nhạt nhẽo đến màu rực rỡ thuần khiết).
- **Value (V - Độ sáng)**: Đi từ $0.0$ đến $1.0$ (từ đen hoàn toàn không có ánh sáng đến độ sáng cao nhất).

**Vì sao hộp chọn màu chia làm 3 phần như vậy?**
1. **Ô chữ nhật lớn (`SatValView`)**: Cố định góc sắc màu H, ta có một mặt phẳng 2 chiều: trục hoành $X$ là Độ đậm $S$ ($0 \rightarrow 1$), trục tung $Y$ là Độ sáng $V$ ($1 \rightarrow 0$).
2. **Thanh cầu vồng (`HueSliderView`)**: Dùng để chọn sắc màu chủ đạo H từ 0 đến 360 độ.
3. **Thanh ô cờ (`AlphaSliderView`)**: Dùng để điều chỉnh độ mờ đục/trong suốt (Alpha từ 0 đến 255).

#### Ví dụ số thực tế: Màu tím `#9751F2` (Màu mẫu trong `dialog_color_picker.xml`)
- Chuyển đổi HEX `#9751F2`:
  - $R = 151$, $G = 81$, $B = 242$.
  - Giá trị lớn nhất $Max = 242$ (tương ứng kênh Blue), Nhỏ nhất $Min = 81$ (kênh Green), Chênh lệch $\Delta = 161$.
  - **Độ sáng $V$** = $\frac{Max}{255} = \frac{242}{255} \approx \mathbf{0.949}$ (khoảng 95%).
  - **Độ bão hòa $S$** = $\frac{\Delta}{Max} = \frac{161}{242} \approx \mathbf{0.665}$ (khoảng 66.5%).
  - **Sắc màu $H$** = $60^\circ \times \left(\frac{R - G}{\Delta} + 4\right) = 60^\circ \times \left(\frac{151 - 81}{161} + 4\right) \approx \mathbf{266^\circ}$ (Nằm ở vùng màu tím!).
- Khi nạp màu `#9751F2` vào dialog: Núm thanh cầu vồng nhảy tới góc $266^\circ$, núm trong ô chữ nhật nhảy tới tọa độ $x = 66.5\%$ và $y = (1 - 0.949) = 5.1\%$ từ trên xuống.

### 5.2. `SatValView`: Vẽ 2 lớp Gradient lồng nhau
Trong [`SatValView.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/colorpicker/SatValView.kt#L55-L65):
```kotlin
override fun onDraw(canvas: Canvas) {
    val s = shader ?: buildShader().also { shader = it }
    paint.shader = s
    canvas.drawRoundRect(rect, radius, radius, paint)
    canvas.drawRoundRect(rect, radius, radius, shadePaint)

    val x = saturation * width
    val y = (1f - value) * height
    canvas.drawCircle(x, y, thumbRadius, thumbPaint)
}

private fun buildShader(): Shader {
    val pureHue = Color.HSVToColor(floatArrayOf(hue, 1f, 1f))
    return LinearGradient(0f, 0f, width.toFloat(), 0f, Color.WHITE, pureHue, Shader.TileMode.CLAMP)
}
```
**Cách vẽ cực kỳ thông minh**:
- Lớp 1 (`paint`): Tô một dải `LinearGradient` nằm ngang từ trái qua phải: Màu Trắng (`Color.WHITE`) $\rightarrow$ Màu thuần của sắc màu (`pureHue`).
- Lớp 2 (`shadePaint`): Tô đè ngay lên trên một dải `LinearGradient` nằm dọc từ trên xuống dưới: Trong suốt (`Color.TRANSPARENT`) $\rightarrow$ Màu Đen (`Color.BLACK`).
- **Kết quả hòa trộn tự nhiên**: Góc trên-trái là Trắng, góc trên-phải là Màu thuần, góc dưới-trái và dưới-phải đều chuyển dần thành Đen kịt!
- Khi chạm ngón tay vào màn hình (`onTouchEvent`), công thức quy đổi vị trí cực kỳ trực quan:
  $$S = \frac{event.x}{width}, \quad V = 1.0 - \frac{event.y}{height}$$

### 5.3. `HueSliderView` và `AlphaSliderView` (Nền ô cờ bàn cờ bằng `BitmapShader`)
1. **`HueSliderView`**:
   - Sử dụng một mảng 7 màu tại các mốc góc chia đều $60^\circ$: Đỏ ($0^\circ$), Vàng ($60^\circ$), Lục ($120^\circ$), Lam ($180^\circ$), Chàm ($240^\circ$), Tím ($300^\circ$), Đỏ ($360^\circ$).
   - Dùng `LinearGradient` nối 7 mốc màu này tạo thành dải cầu vồng tuyệt đẹp.
2. **`AlphaSliderView` (Bàn cờ trong suốt)**:
   - Trong suốt không thể nhìn thấy bằng mắt nếu không có nền tương phản. Tiêu chuẩn quốc tế là dùng các ô vuông xám trắng so le (bàn cờ).
   - Trong khối `init` của [`AlphaSliderView.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/colorpicker/AlphaSliderView.kt#L40-L50), ta tạo một Bitmap tí hon chỉ gồm 4 ô vuông ($2 \times 2$, mỗi ô 4dp): 2 ô trắng, 2 ô xám.
   - Dùng `BitmapShader(checker, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)`: Android sẽ tự động nhân bản vô tận ô cờ này phủ kín diện tích mà **không tốn bộ nhớ** và **tuyệt đối không tạo lại Bitmap trong `onDraw`**.
   - Phía trên nền bàn cờ, ta vẽ một dải màu từ trong suốt `ColorUtils.setAlphaComponent(color, 0)` sang đặc nguyên bản `ColorUtils.setAlphaComponent(color, 255)`.

### 5.4. Vì sao dùng `DialogFragment` và `Fragment Result API`?
1. **Vì sao là `DialogFragment` thay vì `AlertDialog`?**
   - `AlertDialog` chỉ là một cửa sổ nổi đơn giản. Khi người dùng xoay điện thoại ngang/dọc, `AlertDialog` rất dễ bị rò rỉ bộ nhớ (WindowLeaked exception) hoặc mất trắng dữ liệu đang chọn dở.
   - `DialogFragment` là một Fragment chính quy, có vòng đời chuẩn (Lifecycle), tự động lưu và khôi phục trạng thái thông qua `onSaveInstanceState(outState)` (lưu màu đang chọn dở vào Bundle).
2. **Vì sao dùng Fragment Result API thay vì truyền Lambda callback `(Int) -> Unit`?**
   - Khi hệ thống hủy và tái tạo Activity/Dialog do xoay máy hoặc đổi ngôn ngữ, hệ thống bắt buộc phải dùng **Constructor rỗng** để tái tạo Fragment.
   - Nếu bạn truyền hàm callback `onColorSelected: (Int) -> Unit` vào Dialog, callback đó **sẽ bị biến mất vĩnh viễn** sau khi xoay màn hình!
   - Với **Fragment Result API**:
     Activity đăng ký: `supportFragmentManager.setFragmentResultListener(KEY, this) { _, bundle -> ... }`.
     Dialog khi bấm Confirm gọi: `setFragmentResult(KEY, bundleOf(RESULT_COLOR to color))`.
     Cơ chế này gắn liền với `FragmentManager` của hệ điều hành, nên dù có xoay máy cả chục lần, Activity mới vẫn nhận được kết quả chuẩn xác 100%.

```mermaid
sequenceDiagram
    autonumber
    participant Act as ScreenLightActivity
    participant FM as SupportFragmentManager
    participant Dlg as ColorPickerDialog
    participant VM as ScreenLightViewModel

    Act->>Dlg: ColorPickerDialog.show(fm, KEY, currentColor)
    Note over Dlg: Người dùng kéo Hue, chỉnh Sat/Val, xem mã HEX
    User->>Dlg: Bấm nút "Choose"
    Dlg->>FM: setFragmentResult(KEY, bundleOf("result_color" to color))
    Dlg->>Dlg: dismiss()
    FM-->>Act: Kích hoạt FragmentResultListener đã đăng ký
    Act->>VM: viewModel.addColor(resultColor)
```

### 5.5. Thiết kế cửa sổ đặc biệt của Dialog
Trong file [`ColorPickerDialog.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/colorpicker/ColorPickerDialog.kt#L77-L85) và [`dialog_color_picker.xml`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/layout/dialog_color_picker.xml#L1-L32):
- Thông thường, một Dialog sẽ nằm lơ lửng chính giữa màn hình. Nhưng trong Figma, hộp thoại màu là một tấm thẻ trắng nằm áp sát phía trên, ngay dưới thanh tiêu đề.
- Để làm được điều này, trong hàm `onStart()`, cửa sổ Dialog được ép tràn toàn màn hình:
  `setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)` với nền trong suốt.
- Phía trong layout XML:
  - Cả màn hình được bao bởi `rootPicker` (clickable).
  - Tấm thẻ trắng `card` có `layout_marginTop="60dp"` và cũng được gắn `clickable="true"`.
  - **Hiệu ứng chạm ngoài để đóng**: Khi người dùng chạm ra ngoài tấm thẻ trắng, sự kiện chạm rơi vào `rootPicker` $\rightarrow$ gọi `dismiss()`. Khi chạm bên trong thẻ trắng, thẻ trắng nuốt sự kiện, dialog không bị đóng nhầm.

---

## 6. Màn Hình Play (Toàn Màn Hình Phát Sáng)

### 6.1. Vì sao `ScreenLightPlayActivity` là một Activity riêng biệt?
Thay vì dùng chung một màn hình rồi ẩn các nút đi, kiến trúc tách rời thành một Activity riêng mang lại những lợi ích vượt trội:
1. **Ép xoay ngang (`sensorLandscape`)**: Khai báo trong `AndroidManifest.xml` giúp khi mở đèn, màn hình tự động quay ngang theo cảm biến để diện tích phát sáng lớn nhất.
2. **Chế độ Immersive Mode (Toàn màn hình ẩn toàn bộ thanh điều hướng & trạng thái)**: Sử dụng hàm extension trong [`SystemBars.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/SystemBars.kt#L45-L51):
   ```kotlin
   fun Activity.enterImmersiveMode() {
       WindowCompat.setDecorFitsSystemWindows(window, false)
       WindowInsetsControllerCompat(window, window.decorView).apply {
           hide(WindowInsetsCompat.Type.systemBars())
           systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
       }
   }
   ```
3. **Giữ màn hình luôn sáng**: Cờ `window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)` đảm bảo màn hình không bị tắt ngúm khi người dùng đang dùng làm đèn ngủ hoặc đèn soi đồ.
4. **Độ sáng cửa sổ (`screenBrightness`) không cần xin quyền**:
   ```kotlin
   // ui/screenlight/ScreenLightPlayActivity.kt (dòng 42 - 44)
   window.attributes = window.attributes.apply {
       screenBrightness = (config.brightness / 100f).coerceIn(0.05f, 1f)
   }
   ```
   Nếu muốn đổi độ sáng hệ thống của điện thoại, app phải xin quyền nguy hiểm `WRITE_SETTINGS`. Nhưng bằng cách gán thẳng vào thuộc tính `window.attributes.screenBrightness`, ta chỉ thay đổi độ sáng **riêng cho cửa sổ này**. Khi bấm đóng hoặc thoát ra ngoài, hệ điều hành tự động trả máy về độ sáng ban đầu của người dùng một cách sạch sẽ!

### 6.2. Vì sao màn Play đọc cấu hình từ Store thay vì nhận qua Intent?
Trong [`ScreenLightPlayActivity.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightPlayActivity.kt#L39-L45):
```kotlin
lifecycleScope.launch {
    val config = store.current()
    binding.rootPlay.setBackgroundColor(config.color)
    window.attributes = window.attributes.apply {
        screenBrightness = (config.brightness / 100f).coerceIn(0.05f, 1f)
    }
}
```
- **Single Source of Truth (Nguồn chân lý duy nhất)**: Dữ liệu luôn nằm ở `ScreenLightStore`.
- Nếu truyền qua `Intent.putExtra("color", color)`: Khi app được mở từ một widget ngoài màn hình chính, từ notification, hoặc khi Activity bị hệ điều hành tiêu diệt rồi tái tạo lại (process death), dữ liệu trong Intent có thể bị cũ hoặc thiếu. Việc đọc trực tiếp từ Store đảm bảo tính nhất quán tuyệt đối.

---

## 7. Theo Dõi Một Lần Dùng Từ Đầu Đến Cuối (Step-by-Step Execution)

Hãy cùng đồng hành với người dùng từ lúc mở app cho đến khi thoát:

### Bước 1: Mở màn hình Screen Light từ Home
- Người dùng chạm vào nút "Adjust" hoặc khung Screen Light ở màn hình chính.
- [`HomeActivity.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/home/HomeActivity.kt#L82) chạy:
  `startActivity(Intent(this, ScreenLightActivity::class.java))`.
- [`ScreenLightActivity.onCreate`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightActivity.kt#L43) chạy:
  - Khởi tạo `binding`, gọi `fitSystemBars()` để đệm khoảng trống tránh bị tai thỏ/thanh trạng thái đè lên.
  - Gắn `paletteAdapter` vào RecyclerView dạng lưới 5 cột thông qua `setupPalette()`.
  - Đăng ký `setFragmentResultListener` để chờ nhận kết quả từ hộp chọn màu.
  - Bắt đầu coroutine `repeatOnLifecycle(Lifecycle.State.STARTED)` để hứng StateFlow từ `viewModel.config`.
  - StateFlow phát ra giá trị đọc được từ DataStore $\rightarrow$ hàm `render(config)` chạy: khung preview chuyển màu xanh lơ, thanh trượt nhảy lên mốc 80%, các chấm màu được vẽ lên lưới.

### Bước 2: Chọn một màu có sẵn trong bảng màu
- Người dùng bấm vào ô màu vàng (`#FFD54F`).
- [`ColorPaletteAdapter.SwatchViewHolder`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/ColorPaletteAdapter.kt#L73) nhận sự kiện click $\rightarrow$ kích hoạt `onColorClick(item.color)`.
- Callback chuyển tới [`ScreenLightViewModel.selectColor`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightViewModel.kt#L24) $\rightarrow$ gọi `store.update { it.copy(color = color) }`.
- `ScreenLightStore` ghi màu mới vào file `flashlight_settings` trên đĩa.
- DataStore phát dữ liệu mới $\rightarrow$ ViewModel phát StateFlow mới $\rightarrow$ [`ScreenLightActivity.render`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightActivity.kt#L89) chạy:
  - Khung xem trước `previewBackground.setColor(...)` chuyển ngay sang màu vàng.
  - `paletteAdapter.submit(...)` gửi danh sách mới $\rightarrow$ `DiffUtil` so sánh $\rightarrow$ vòng viền xanh primary biến mất ở ô cũ và xuất hiện bao quanh ô màu vàng.

### Bước 3: Thêm màu mới bằng hộp chọn màu
- Người dùng bấm vào ô đầu tiên (icon bảng vẽ `ic_palette`).
- Adapter gọi `onAddClick()` $\rightarrow$ hàm [`openColorPicker()`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightActivity.kt#L100) chạy.
- [`ColorPickerDialog.show(...)`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/colorpicker/ColorPickerDialog.kt#L120) tạo dialog và hiển thị lên màn hình.
- Người dùng kéo thanh cầu vồng `HueSliderView` sang màu tím, kéo thanh chữ nhật `SatValView` để tăng độ rực, các ô mã màu nhảy sang `#9751F2`, R:151, G:81, B:242.
- Người dùng bấm nút **"Choose"**:
  - [`ColorPickerDialog`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/colorpicker/ColorPickerDialog.kt#L67) gọi `setFragmentResult("screenlight_pick_color", bundle)` rồi `dismiss()`.
  - `ScreenLightActivity` nhận được bundle qua `setFragmentResultListener` $\rightarrow$ gọi [`viewModel.addColor(color)`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightViewModel.kt#L33).
  - ViewModel kiểm tra nếu màu chưa có trong `customColors` thì thêm vào danh sách và chọn luôn màu đó làm màu hiện tại.
  - Bảng màu cập nhật: xuất hiện thêm một ô tròn màu tím mới ở cuối danh sách và ô này được khoanh viền chọn ngay lập tức.

### Bước 4: Kéo điều chỉnh độ sáng
- Người dùng chạm vào núm phát sáng của thanh trượt `Slider`.
- [`onStartTrackingTouch`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightActivity.kt#L78) bật cờ `draggingBrightness = true`.
- Khi rê ngón tay từ 80% về 50%: `addOnChangeListener` liên tục đổi dòng chữ hiển thị thành `"50%"`.
- Người dùng nhấc tay ra: [`onStopTrackingTouch`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightActivity.kt#L82) tắt cờ `draggingBrightness = false` và gửi lệnh [`viewModel.setBrightness(50)`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightViewModel.kt#L28).
- DataStore lưu giá trị `50`.

### Bước 5: Bấm nút Play ▶ và thoát
- Người dùng bấm vào nút Play hình viên thuốc ở góc trên khung xem trước.
- `startActivity(Intent(this, ScreenLightPlayActivity::class.java))` được kích hoạt.
- [`ScreenLightPlayActivity`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightPlayActivity.kt#L26) mở ra:
  - Máy lập tức xoay ngang.
  - Toàn bộ thanh trạng thái và thanh điều hướng ẩn đi biến mất (`enterImmersiveMode`).
  - Màn hình sáng bừng lên đúng mức 50% và đổi màu tím vừa chọn.
  - Nút đóng `btnClose` có thể được ẩn/hiện khi chạm vào màn hình.
- Người dùng bấm vào nút đóng `btnClose`:
  - Hàm `finish()` được gọi.
  - Màn hình Play đóng lại, máy tự động quay về màn hình dọc `ScreenLightActivity`, độ sáng trở lại bình thường.

---

## 8. Tự Kiểm Tra (Để Tôi Luyện Tay Nghề)

### 8.1. Tám câu hỏi từ dễ đến khó

1. **(Cơ bản)**: Tại sao khung xem trước `binding.preview` trong `ScreenLightActivity` chỉ hiển thị màu với độ trong suốt 84% (alpha 214) thay vì 100%?  
   *Gợi ý file*: Xem hàm `render` trong [`ScreenLightActivity.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightActivity.kt#L90).
2. **(Cơ bản)**: Danh sách màu mặc định (`DefaultPalette.colors`) ban đầu gồm bao nhiêu màu và được lưu ở đâu?  
   *Gợi ý file*: Xem [`ColorPaletteAdapter.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/ColorPaletteAdapter.kt#L16).
3. **(Trung bình)**: Nếu người dùng xoay ngang điện thoại khi đang mở `ColorPickerDialog`, màu người dùng đang chọn dở có bị mất về màu ban đầu không? Cơ chế nào đảm bảo điều đó?  
   *Gợi ý file*: Xem hàm `onSaveInstanceState` và `onViewCreated` trong [`ColorPickerDialog.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/colorpicker/ColorPickerDialog.kt#L35).
4. **(Trung bình)**: Trong `ColorPaletteAdapter.kt`, hàm `setupPalette()` có dòng lệnh `itemAnimator = null`. Dòng này có mục đích gì? Nếu bỏ nó đi thì điều gì sẽ xảy ra khi đổi màu?  
   *Gợi ý file*: Xem cuối file [`ColorPaletteAdapter.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/ColorPaletteAdapter.kt#L94).
5. **(Khá)**: Tại sao trong `SatValView.kt`, tác giả không dùng `ComposeShader` để kết hợp 2 dải màu gradient mà lại phải vẽ bằng 2 lệnh `drawRoundRect` đè lên nhau?  
   *Gợi ý file*: Đọc chú thích ở đầu file [`SatValView.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/colorpicker/SatValView.kt#L19).
6. **(Khá)**: Trong `AlphaSliderView.kt`, tại sao đoạn code tạo Bitmap hình bàn cờ caro lại được đặt trong khối `init` mà tuyệt đối không được viết trong hàm `onDraw(canvas: Canvas)`?  
   *Gợi ý file*: Xem khối `init` trong [`AlphaSliderView.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/colorpicker/AlphaSliderView.kt#L39).
7. **(Nâng cao)**: Tại sao trong `ScreenLightViewModel.kt`, hàm `addColor(color)` lại có đoạn kiểm tra `if (color in c.customColors)`? Điều gì xảy ra với DataStore nếu không có câu lệnh kiểm tra này?  
   *Gợi ý file*: Xem hàm `addColor` trong [`ScreenLightViewModel.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightViewModel.kt#L34).
8. **(Nâng cao)**: Khi người dùng gạt tay trên `HueSliderView` hoặc `SatValView`, tại sao lại cần gọi câu lệnh `parent?.requestDisallowInterceptTouchEvent(true)`?  
   *Gợi ý file*: Xem hàm `onTouchEvent` trong [`SatValView.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/colorpicker/SatValView.kt#L72).

---

### 8.2. Ba bài tập nhỏ tự thực hành

#### Bài tập 1: Đổi bảng màu hiển thị từ 5 cột thành 6 cột
- **Yêu cầu**: Hiện tại bảng màu đang chia 5 cột (mỗi hàng 5 ô). Hãy đổi để mỗi hàng hiển thị 6 ô tròn.
- **File cần sửa**: [`ColorPaletteAdapter.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/ColorPaletteAdapter.kt#L93)
- **Vị trí**: Trong hàm `fun RecyclerView.setupPalette(adapter: ColorPaletteAdapter)` ở dòng 93.
- **Cách làm**: Đổi `layoutManager = GridLayoutManager(context, 5)` thành `GridLayoutManager(context, 6)`. (Lưu ý: trong `activity_screen_light.xml` ở dòng 127 có thuộc tính xem trước `tools:spanCount="5"` bạn cũng có thể đổi thành `6` để xem trước trên preview XML).

#### Bài tập 2: Thêm hiển thị phần trăm độ trong suốt vào thanh Alpha
- **Yêu cầu**: Khi kéo thanh trượt độ trong suốt `AlphaSliderView`, người dùng muốn nhìn thấy số phần trăm độ mờ (ví dụ `100%`, `50%`) hiển thị trực quan.
- **File cần sửa**: [`dialog_color_picker.xml`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/layout/dialog_color_picker.xml) và [`ColorPickerDialog.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/core/ui/colorpicker/ColorPickerDialog.kt#L62).
- **Cách làm**:
  1. Trong `dialog_color_picker.xml`, thêm một `TextView` mang id `@+id/tvAlphaPercent` ngay cạnh hoặc phía trên `alphaSlider`.
  2. Trong `ColorPickerDialog.kt` tại dòng 62 trong callback `binding.alphaSlider.onChanged = { a -> ... }`, thêm dòng:
     `binding.tvAlphaPercent.text = "${(a * 100).roundToInt()}%"`.

#### Bài tập 3: Nâng độ sáng tối thiểu của màn hình từ 5% lên 10%
- **Yêu cầu**: Một số máy khi để độ sáng 5% màn hình quá tối không nhìn thấy gì để chỉnh lại, hãy nâng độ sáng tối thiểu lên 10%.
- **Các file cần sửa**:
  1. [`activity_screen_light.xml`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/res/layout/activity_screen_light.xml#L92): Tìm thẻ `<com.google.android.material.slider.Slider android:id="@+id/sliderBrightness" ...>`, đổi thuộc tính `android:valueFrom="5"` thành `android:valueFrom="10"`.
  2. [`ScreenLightActivity.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightActivity.kt#L93): Trong hàm `render`, đổi `.coerceIn(5f, 100f)` thành `.coerceIn(10f, 100f)`.
  3. [`ScreenLightPlayActivity.kt`](file:///C:/Users/Lam/AndroidStudioProjects/FlashLight/app/src/main/java/com/example/flashlight/ui/screenlight/ScreenLightPlayActivity.kt#L43): Đổi `(config.brightness / 100f).coerceIn(0.05f, 1f)` thành `.coerceIn(0.1f, 1f)`.

---

## 9. Đáp Án Phần Tự Kiểm Tra

1. **Đáp án câu 1**: Trong bản thiết kế Figma, khung xem trước không được tô màu đặc hoàn toàn mà có độ trong suốt nhẹ 84% (`ColorUtils.setAlphaComponent(config.color, 214)`) để tạo cảm giác kính mờ và ăn nhập với nền tối phía sau của ứng dụng.
2. **Đáp án câu 2**: Ban đầu danh sách gồm **6 màu** chuẩn: Xanh da trời (`#4FC3F7`), Trắng (`#FFFFFF`), Vàng (`#FFD54F`), Xanh lá (`#81C784`), Tím hồng (`#BA68C8`), và Đỏ san hô (`#E57373`). Chúng được khai báo trong `object DefaultPalette` ở dòng 16 file `ColorPaletteAdapter.kt`.
3. **Đáp án câu 3**: **Không bị mất**. Trong `ColorPickerDialog.kt`, hàm `onSaveInstanceState` đã lưu màu hiện tại vào Bundle qua `outState.putInt(KEY_COLOR, currentColor())`. Khi tạo lại Fragment sau khi xoay màn hình, hàm `onViewCreated` sẽ ưu tiên lấy màu từ `savedInstanceState?.getInt(KEY_COLOR)` để khôi phục lại trạng thái chính xác.
4. **Đáp án câu 4**: `itemAnimator = null` dùng để tắt hoạt ảnh hiệu ứng chuyển động mặc định của RecyclerView. Mặc định khi một item thay đổi nội dung (từ không chọn thành chọn), RecyclerView sẽ nhấp nháy mờ dần (fade blinking). Tắt `itemAnimator` giúp viền màu xanh primary nhảy sang ô mới ngay lập tức một cách dứt khoát, không gây cảm giác giật mắt khó chịu.
5. **Đáp án câu 5**: Trên các phiên bản Android cũ (dưới Android 9 - API 28), bộ xử lý đồ họa tăng tốc phần cứng (Hardware Acceleration) gặp lỗi khi hòa trộn 2 `LinearGradient` bằng `ComposeShader`. Kỹ thuật vẽ 2 lượt `drawRoundRect` liên tiếp vừa đơn giản, vừa tương thích tuyệt đối 100% trên mọi dòng máy Android mà mắt người nhìn vào cho kết quả quang học giống hệt nhau.
6. **Đáp án câu 6**: Hàm `onDraw()` được hệ điều hành gọi liên tục mỗi khi màn hình vẽ lại (60 đến 120 lần mỗi giây). Việc gọi `Bitmap.createBitmap` và tạo `Paint` trong `onDraw` sẽ liên tục cấp phát các vùng nhớ lớn vào bộ nhớ Heap, kích hoạt bộ gom rác **Garbage Collector (GC)** chạy liên tục để dọn rác, làm app bị đơ giật nghiêm trọng (Memory Churn). Khối `init` chỉ chạy đúng 1 lần duy nhất khi tạo View, tái sử dụng mãi mãi.
7. **Đáp án câu 7**: Nếu người dùng mở hộp thoại chọn lại một màu mà họ đã từng thêm trước đó, nếu không có câu lệnh `if (color in c.customColors)`, danh sách màu sẽ bị thêm trùng lặp (ví dụ 10 ô màu tím giống hệt nhau). Đoạn code này đảm bảo mỗi màu tự chọn là duy nhất trong danh sách.
8. **Đáp án câu 8**: Các Custom View này nằm bên trong một Dialog hoặc có thể nằm trong một `NestedScrollView`. Khi người dùng đặt ngón tay vào để kéo chỉnh màu, nếu không gọi `parent?.requestDisallowInterceptTouchEvent(true)`, View cha (ScrollView hoặc Dialog) sẽ tưởng người dùng đang muốn cuộn màn hình hoặc vuốt tắt dialog, từ đó "cướp" mất sự kiện cảm ứng (intercept), khiến thanh trượt bị đơ không kéo tiếp được.
