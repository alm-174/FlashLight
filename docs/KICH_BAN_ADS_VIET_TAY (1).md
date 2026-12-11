# Làm theo kịch bản "Kb ads": hướng dẫn viết tay

> Tiếp nối 3 file: `HUONG_DAN_ADMOB_THEO_CHUAN_CONG_TY.md`, `BUOC_6_ADSMANAGER_VIET_TAY.md`, `BUOC_APP_OPEN_VIET_TAY.md`.
> Điều kiện: nền móng đã chạy ổn (nhánh `fix/ads-foundation` đã merge).
> Giai đoạn học: **chỉ test ID**. Cách đọc như các file trước: đọc giải thích, gõ đoạn nhỏ, chạy ✅ điểm kiểm tra rồi mới sang phần sau.

---

## Mục lục

- [Phần 0 — Bản đồ kịch bản và việc chuẩn bị chung](#phần-0--bản-đồ-kịch-bản-và-việc-chuẩn-bị-chung)
- [Phần 1 — `banner_all` cho các màn còn lại](#phần-1--banner_all-cho-các-màn-còn-lại)
- [Phần 2 — `inter_back`: Play ScreenLight và luồng Flash Alert](#phần-2--inter_back-play-screenlight-và-luồng-flash-alert)
- [Phần 3 — `native_custom` ở các vị trí còn lại](#phần-3--native_custom-ở-các-vị-trí-còn-lại)
- [Phần 4 — Edge: khóa style, xem reward mở khóa vĩnh viễn](#phần-4--edge-khóa-style-xem-reward-mở-khóa-vĩnh-viễn)
- [Phần 5 — Edge: `native_collapse` ở chân màn](#phần-5--edge-native_collapse-ở-chân-màn)
- [Phần 6 — `native_full_after_inter`](#phần-6--native_full_after_inter)
- [Phần 7 — Splash: `banner_splash`, `inter_splash`, `native_full_splash`](#phần-7--splash-banner_splash-inter_splash-native_full_splash)
- [Phần 8 — Permission, Language, Onboarding](#phần-8--permission-language-onboarding)
- [Phần 9 — Câu hỏi cần chốt với lead](#phần-9--câu-hỏi-cần-chốt-với-lead)

---

## Phần 0 — Bản đồ kịch bản và việc chuẩn bị chung

### 0.1. Toàn bộ kịch bản và trạng thái

| Sheet: màn | Placement | Trạng thái | Phần |
|---|---|---|---|
| Home | `inter_home` (8 nút tính năng) | ✅ Xong | |
| Home, LED | `banner_all` | ✅ Xong | |
| Các màn khác | `banner_all` | 🔨 Làm | 1 |
| Play LED | `inter_back` | ✅ Xong | |
| Play ScreenLight, Flash Alert | `inter_back` | 🔨 Làm | 2 |
| LED | `native_custom` | ✅ Xong | |
| ScreenLight, Flashlight, Home | `native_custom` | 🔨 Làm | 3 |
| Edge: nút Apply | `reward_function` (dùng 1 lần) | ✅ Xong | |
| Edge: style thứ 3 trở đi | reward (mở khóa vĩnh viễn) | 🔨 Làm | 4 |
| Edge: chân màn | `native_collapse` | 🔨 Làm | 5 |
| Sau `inter_home` / `inter_back` | `native_full_after_inter` | 🔨 Làm | 6 |
| Splash | `banner_splash`, `inter_splash`, `native_full_splash` | 🔨 Làm | 7 |
| Permission | `native_permission` | 🔨 Làm | 8 |
| Language, Onboarding | `native_language*`, `native_obd*` | 🔨 Làm khi đã có màn | 8 |
| All | `app_open_resume` | ✅ Xong | |

### 0.2. Thêm toàn bộ placement còn thiếu vào `AdIds.kt`

Để khỏi quay lại nhiều lần, thêm hết một lần. Trong `enum class AdPlacement`:

```kotlin
    // Splash
    BANNER_SPLASH("banner_splash", AdFormat.BANNER),
    INTER_SPLASH("inter_splash", AdFormat.INTERSTITIAL),
    NATIVE_FULL_SPLASH("native_full_splash", AdFormat.NATIVE),

    // Language
    NATIVE_LANGUAGE("native_language", AdFormat.NATIVE),
    NATIVE_LANGUAGE_SELECT("native_language_select", AdFormat.NATIVE),
    NATIVE_LANGUAGE_SELECT_2F("native_language_select_2f", AdFormat.NATIVE),

    // Onboarding
    NATIVE_OBD1("native_obd1", AdFormat.NATIVE),
    NATIVE_OBD12_FULL("native_obd12_full", AdFormat.NATIVE),
    NATIVE_OBD34_FULL("native_obd34_full", AdFormat.NATIVE),
    NATIVE_OBD3("native_obd3", AdFormat.NATIVE),
    NATIVE_OBD3_2F("native_obd3_2f", AdFormat.NATIVE),

    // Permission
    NATIVE_PERMISSION("native_permission", AdFormat.NATIVE),

    // Sau inter, Edge
    NATIVE_FULL_AFTER_INTER("native_full_after_inter", AdFormat.NATIVE),
    NATIVE_COLLAPSE("native_collapse", AdFormat.NATIVE),
```

### 0.3. Thêm 1 key vào `AdConfig.kt`

Sheet: native full có nút X, *"giá trị default: 3 (3 giây đếm ngược hiển thị X); set = -1 → không có nút X, swipe để chuyển màn; set = 0 → hiển thị luôn nút X"*.

Thêm hằng số:

```kotlin
    const val KEY_NATIVE_FULL_CLOSE_SEC = "native_full_close_delay_sec"
```

Thêm vào `DEFAULTS`:

```kotlin
        KEY_NATIVE_FULL_CLOSE_SEC to 3L,
```

Thêm thuộc tính đọc:

```kotlin
    val nativeFullCloseDelaySec: Long get() = values[KEY_NATIVE_FULL_CLOSE_SEC] as Long
```

### 0.4. Mẫu XML "khung có quảng cáo ở đáy màn"

Phần 1, 5, 7, 8 đều dùng mẫu này: quảng cáo nằm **ngoài vùng cuộn**, luôn ở đáy:

```xml
<LinearLayout
    android:id="@+id/rootXxx"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:orientation="vertical">

    <!-- header nếu có -->

    <androidx.core.widget.NestedScrollView
        android:layout_width="match_parent"
        android:layout_height="0dp"
        android:layout_weight="1">
        <!-- nội dung màn -->
    </androidx.core.widget.NestedScrollView>

    <!-- KHUNG QUẢNG CÁO Ở ĐÁY -->
    <FrameLayout
        android:id="@+id/bannerContainer"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:minHeight="50dp" />
</LinearLayout>
```

→ `height 0dp` + `weight 1` cho vùng cuộn: vùng cuộn chiếm **hết phần còn lại** sau khi trừ chỗ của quảng cáo. Quảng cáo không bao giờ đè lên nội dung.
→ Màn hiện tại có root khác (ConstraintLayout, FrameLayout...)? Bọc lại theo mẫu trên, nhớ chuyển các thuộc tính `layout_...` của view cũ sang đúng chỗ (bài học nút Apply).

---

## Phần 1 — `banner_all` cho các màn còn lại

### 1.1. Quy tắc trong sheet

> Ads banner hiển thị dưới **tất cả** các màn. **Trừ** màn Setting, màn có native **dưới**, màn có collapse.

Áp vào app:

| Màn | Có `banner_all`? | Lý do |
|---|---|---|
| Home, LED | ✅ (đã có) | |
| Flashlight (màn Flash) | ✅ | Không thuộc ngoại lệ |
| ScreenLight | ✅ | Native nằm **giữa**, không phải dưới |
| Flash Alert (danh sách) | ✅ | |
| Flash Alert (chi tiết từng loại) | ✅ | |
| Camera (nếu là màn của app) | ✅ | |
| Setting | ❌ | Ngoại lệ |
| Edge | ❌ | Có `native_collapse` ở dưới (Phần 5) |
| Permission, Language, Onboarding | ❌ | Có native ở dưới (Phần 8) |
| Splash | ❌ `banner_all`, dùng `banner_splash` | Phần 7 |
| Play LED, Play ScreenLight | ❓ | Màn chạy toàn màn hình. **Hỏi lead** (Phần 9). Đề xuất **không** đặt, vì banner sẽ che nội dung LED/ánh sáng |

### 1.2. Làm cho từng màn (lặp lại cho mỗi màn ✅)

**XML:** thêm `bannerContainer` ở đáy theo mẫu 0.4.

**Code**, trong `onCreate` sau `setContentView`:

```kotlin
AdsManager.loadBanner(this, binding.bannerContainer, AdPlacement.BANNER_ALL)
```

Chỉ vậy. Không cần `onPause`/`onResume`/`onDestroy` vì `AdsManager` đã tự gắn vòng đời.

**Vì sao không cần gọi `initOnce` ở các màn này?** Home đã gọi `initOnce` khi mở app. Mà ngay cả khi SDK chưa init xong, `loadAd` vẫn được SDK xếp hàng chờ, không lỗi.

### ✅ Điểm kiểm tra 1

- Mỗi màn trong bảng có ✅ đều có banner "Test Ad" ở đáy, không đè nội dung, cuộn được tới cuối.
- Setting, Edge **không** có banner.
- Logcat: mỗi lần vào màn chỉ có **một** banner được load.

---

## Phần 2 — `inter_back`: Play ScreenLight và luồng Flash Alert

### 2.1. Sheet

> `inter_back`: Ads inter hiển thị khi user click **cancel** từ màn **Play Led** và **Play ScreenLight**.
> Flash alert: Ads hiển thị khi user **back** ở full luồng: Incoming Calls, SMS, Notification.

### 2.2. Play ScreenLight: giống hệt Play LED

```kotlin
// PlayScreenLightActivity.onCreate
AdsManager.preloadInter(this, AdPlacement.INTER_BACK)

binding.btnCancel.setOnClickListener { exitWithAd() }
onBackPressedDispatcher.addCallback(this) { exitWithAd() }
```

```kotlin
private fun exitWithAd() {
    AdsManager.showInterThen(this, AdPlacement.INTER_BACK) { finish() }
}
```

→ `preloadInter` ngay trong `onCreate` của chính màn Play, vì người dùng có thể đi thẳng từ Home vào (giống lần sửa Play LED).
→ Bắt **cả** nút Cancel lẫn nút Back hệ thống. Nếu chỉ bắt Cancel, người dùng vuốt Back sẽ thoát mà không qua quảng cáo.
→ Import: `androidx.activity.addCallback`.

### 2.3. Flash Alert: "back ở full luồng"

Luồng Flash Alert có 3 nhánh (Incoming Calls, SMS, Notification). "Back ở full luồng" nghĩa là: người dùng vào **màn chi tiết** của một nhánh, chỉnh xong rồi **Back ra**, lúc đó hiện inter.

Màn chi tiết là `AlertDetailActivity` (một màn dùng chung cho 3 nhánh). Làm y như Play:

```kotlin
// AlertDetailActivity.onCreate
AdsManager.preloadInter(this, AdPlacement.INTER_BACK)

onBackPressedDispatcher.addCallback(this) { exitWithAd() }
binding.header.btnBack.setOnClickListener { exitWithAd() }
```

```kotlin
private fun exitWithAd() {
    AdsManager.showInterThen(this, AdPlacement.INTER_BACK) { finish() }
}
```

→ `binding.header.btnBack`: nút Back trên thanh tiêu đề (`view_screen_header`). Mở `view_screen_header.xml` xem id thật của nút Back để sửa cho đúng.
→ Nếu project tách 3 màn riêng cho 3 nhánh thì thêm đoạn trên vào **cả 3**.
→ Nút Back ở `view_screen_header` trước đây gọi `finish()` hoặc `onBackPressedDispatcher.onBackPressed()`? Nếu gọi `onBackPressedDispatcher.onBackPressed()` thì nó đã tự đi qua callback ở trên, **không** cần gắn `setOnClickListener` riêng nữa. Gắn cả hai thì `exitWithAd()` chạy 2 lần.

**Interval 30 giây vẫn áp dụng:** người dùng vừa xem `inter_home` để vào Flash Alert, chỉnh nhanh rồi Back trong vòng 30 giây thì `inter_back` sẽ không hiện. Đó là **đúng** theo sheet.

### ✅ Điểm kiểm tra 2

| Làm gì | Kết quả đúng |
|---|---|
| Vào Play ScreenLight, đợi hơn 30 giây, bấm Cancel | Inter hiện, đóng thì về màn trước |
| Như trên nhưng vuốt Back | Như trên |
| Vào chi tiết Incoming Calls, đợi hơn 30 giây, Back | Inter hiện |
| Vào rồi Back ngay | Không có inter, log `skip inter_back: chưa đủ interval` |

---

## Phần 3 — `native_custom` ở các vị trí còn lại

### 3.1. Sheet

> Ads native custom hiển thị xen kẽ giữa:
> - Tính năng **Flash & Flash Alert** và **Screenlight**
> - **Brightness** và **Color** (ScreenLight)
> - **Font Size** và **Text** (LED) ✅ đã có
>
> Ads hiển thị **dưới các mode** của Flashlight

Cách hiểu (cần lead xác nhận, Phần 9):

| Vị trí | Màn | Đặt ở đâu |
|---|---|---|
| A | **Home** | Giữa nhóm thẻ **Flash, Flash Alert** và thẻ **Screenlight** |
| B | **ScreenLight** | Giữa khối **Brightness** và khối **Color** |
| C | **Flashlight** | Ngay **dưới** danh sách mode |

### 3.2. Một màn có nhiều native được không?

Được. Mỗi khung là một `FrameLayout` riêng với id riêng, gọi `loadNative` riêng. Phần chặn "load lần 2" dùng `container.tag` **của từng khung**, nên các khung không ảnh hưởng nhau. Cùng placement `NATIVE_CUSTOM` cho nhiều khung cũng được, mỗi khung nhận một quảng cáo khác.

### 3.3. Làm cho từng vị trí

**XML:** chèn khung vào đúng chỗ, **có sẵn loading** (checklist Native):

```xml
<FrameLayout
    android:id="@+id/nativeContainer"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:layout_marginTop="@dimen/ft_card_gap">

    <include layout="@layout/native_loading_medium" />
</FrameLayout>
```

→ Dùng cùng khoảng cách với các card xung quanh (`@dimen/ft_card_gap`) để khung native trông như một card trong danh sách.
→ Màn có 2 khung thì đặt 2 id khác nhau, ví dụ `nativeTop`, `nativeBottom`.

**Code:**

```kotlin
AdsManager.loadNative(this, binding.nativeContainer, AdPlacement.NATIVE_CUSTOM)
```

### 3.4. Lưu ý về `banner_all`

Vị trí C ("dưới các mode của Flashlight"): nếu native nằm **sát đáy màn** thì theo quy tắc "màn có native dưới", màn Flashlight **không** đặt `banner_all`. Nếu native vẫn nằm trong vùng cuộn, phía dưới còn nội dung khác, thì vẫn có banner. Nhìn Figma để quyết định, hoặc hỏi lead.

### ✅ Điểm kiểm tra 3

- Mỗi vị trí: loading hiện ngay, sau đó là ad thật, bố cục không nhảy.
- Màn có 2 khung: Logcat có 2 lần load `native_custom`, mỗi khung một ad, không ad nào bị thay.
- Ra vào màn nhiều lần: Profiler không tăng RAM mãi.

---

## Phần 4 — Edge: khóa style, xem reward mở khóa vĩnh viễn

### 4.1. Sheet

> - Lock từ **data thứ 3** của **mỗi cate** ở **border style**
> - Lock từ **data thứ 3** ở **run style**
> - Có icon nhận biết ads
> - Xem ads **một lần** mở khóa **vĩnh viễn**

Khác với nút Apply (xem quảng cáo được dùng **1 lần**), ở đây mở khóa **một lần là mãi mãi**. Phải **lưu lại** đã mở khóa những gì, tắt app mở lại vẫn còn. Ta dùng **DataStore**, thứ bạn đã dùng trong project.

### 4.2. Thiết kế "khóa" (đọc kỹ trước khi code)

**Khóa cái nào:** trong mỗi danh sách, 2 cái đầu (vị trí 0 và 1) miễn phí, từ vị trí 2 trở đi bị khóa.

```
Border style, cate "Heart":  [♥0] [♥1] [♥2 🔒AD] [♥3 🔒AD] ...
Run style:                   [None] [Rotation] [Run 🔒AD] [R-Run 🔒AD] [Crawler 🔒AD] ...
```

**Lưu cái gì:** một **tập (Set) các "key"** đã mở khóa, ví dụ `{"border:edge_heart_3", "run:snake"}`.

⚠️ **Không lưu `R.drawable.xxx` (số Int).** Các id resource **có thể thay đổi giữa các lần build** (thêm hoặc xóa một ảnh là các số đổi hết). Lưu số Int thì lần cập nhật app sau, người dùng mất hết style đã mở khóa, hoặc tệ hơn là được mở nhầm style khác. Lưu **tên** resource (`edge_heart_3`) mới bền: tên do bạn đặt, không đổi.

```kotlin
resources.getResourceEntryName(R.drawable.edge_heart_3)   // → "edge_heart_3"
```

**Vì sao dùng `Set`?** Thêm một key đã có vào `Set` thì Set không đổi. Mở khóa 2 lần cùng một style cũng không sao. Đây là yêu cầu **idempotent** của tài liệu công ty (mục 06).

### 4.3. Tạo `core/ads/AdUnlockRepository.kt`

```kotlin
package com.example.flashlight.core.ads

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.adUnlockDataStore by preferencesDataStore(name = "ad_unlock")

@Singleton
class AdUnlockRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val keyUnlocked = stringSetPreferencesKey("unlocked_keys")

    /** Danh sách key đã mở khóa. Tự phát giá trị mới mỗi khi thay đổi */
    val unlockedKeys: Flow<Set<String>> =
        context.adUnlockDataStore.data.map { prefs -> prefs[keyUnlocked] ?: emptySet() }

    /** Mở khóa vĩnh viễn 1 key */
    suspend fun unlock(key: String) {
        context.adUnlockDataStore.edit { prefs ->
            prefs[keyUnlocked] = (prefs[keyUnlocked] ?: emptySet()) + key
        }
    }
}
```

Giải thích:
- **`private val Context.adUnlockDataStore by preferencesDataStore(...)`**: tạo một file DataStore riêng tên `ad_unlock`. Phải khai báo **ở ngoài class, đầu file**, đúng một lần trong cả app. Khai báo 2 lần cùng tên sẽ crash.
- **`stringSetPreferencesKey`**: kiểu dữ liệu là `Set<String>`.
- **`unlockedKeys: Flow<Set<String>>`**: Flow tự phát giá trị mới mỗi khi dữ liệu đổi, nên UI tự cập nhật nhãn AD mà không cần gọi lại.
- **`(cũ ?: emptySet()) + key`**: cộng thêm key vào Set cũ. Lần đầu chưa có gì thì bắt đầu từ Set rỗng.
- **`@Singleton` + `@Inject constructor`**: Hilt tự tạo đúng một bản và đưa vào ViewModel. **`@ApplicationContext`**: lấy Context của cả app, không giữ Activity.

Nếu project chưa có thư viện DataStore Preferences thì thêm `implementation("androidx.datastore:datastore-preferences:...")`, cùng phiên bản DataStore đang dùng.

### 4.4. Tạo `ui/edge/EdgeUnlock.kt`: quy tắc khóa

Tách quy tắc ra một chỗ, để đổi "từ cái thứ 3" thành "thứ 4" chỉ phải sửa một số:

```kotlin
package com.example.flashlight.ui.edge

import android.content.Context
import androidx.annotation.DrawableRes

object EdgeUnlock {

    /** Số mục miễn phí đầu mỗi danh sách. 2 = khóa từ mục thứ 3 */
    const val FREE_COUNT = 2

    fun borderKey(context: Context, @DrawableRes iconRes: Int): String =
        "border:" + context.resources.getResourceEntryName(iconRes)

    fun runKey(name: String): String = "run:$name"

    fun isLocked(indexInList: Int, key: String, unlocked: Set<String>): Boolean =
        indexInList >= FREE_COUNT && key !in unlocked
}
```

→ **`indexInList`**: vị trí **trong danh sách của cate đó**, bắt đầu từ 0. Mỗi cate tính lại từ 0, đúng ý "thứ 3 của mỗi cate".
→ Tiền tố `border:` / `run:` giúp 2 loại không bao giờ trùng key.

### 4.5. ViewModel: đọc và ghi

Trong `EdgeLightingViewModel` (ViewModel màn Edge đang có), inject thêm repository:

```kotlin
@HiltViewModel
class EdgeLightingViewModel @Inject constructor(
    // ... các tham số đang có
    private val adUnlockRepository: AdUnlockRepository,
) : ViewModel() {

    val unlockedKeys: StateFlow<Set<String>> = adUnlockRepository.unlockedKeys
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    fun unlock(key: String) {
        viewModelScope.launch { adUnlockRepository.unlock(key) }
    }
}
```

→ **`stateIn(...)`**: đổi `Flow` thành `StateFlow`, nên đọc được **giá trị hiện tại** bất cứ lúc nào bằng `unlockedKeys.value`. Cần khi người dùng bấm vào một style: kiểm tra ngay "khóa hay chưa".
→ **`SharingStarted.Eagerly`**: bắt đầu đọc DataStore ngay khi ViewModel được tạo, nên lúc người dùng bấm thì dữ liệu đã có.
→ `unlock` chạy trong `viewModelScope`: ghi DataStore là việc bất đồng bộ (`suspend`), phải chạy trong coroutine.

### 4.6. Nhãn AD dùng chung: `res/layout/view_ad_badge.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<TextView xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="wrap_content"
    android:layout_height="wrap_content"
    android:layout_gravity="top|end"
    android:background="@drawable/bg_ad_badge"
    android:paddingHorizontal="5dp"
    android:paddingVertical="1dp"
    android:text="@string/ft_ad"
    android:textColor="#FFFFFF"
    android:textSize="9sp"
    android:textStyle="bold"
    android:visibility="gone" />
```

→ Dùng lại `bg_ad_badge` và string `ft_ad` của nút Apply.
→ Mặc định **`gone`**: code sẽ bật lên cho những mục bị khóa.
→ `layout_gravity="top|end"`: khi đặt trong FrameLayout thì nằm ở góc phải trên.

### 4.7. Border style: thêm nhãn vào item và Adapter

**`item_edge_icon.xml`:** thêm nhãn vào item.
- Root của item là **FrameLayout**: thêm `<include android:id="@+id/badge" layout="@layout/view_ad_badge" />` làm **con cuối cùng**.
- Root là loại khác: bọc nội dung cũ bằng một FrameLayout (chuyển các `layout_...` của root cũ ra ngoài), rồi thêm `include` như trên.

**Adapter của `rvIcons`:** cho Adapter biết đang mở khóa những gì.

```kotlin
// Trong Adapter (đặt tên theo Adapter thật của bạn)
var unlockedKeys: Set<String> = emptySet()
    set(value) {
        field = value
        notifyDataSetChanged()
    }
```

→ Mỗi khi Set thay đổi (vừa mở khóa xong), gán lại thì cả danh sách vẽ lại, nhãn AD của mục vừa mở khóa biến mất.
→ `notifyDataSetChanged()` vẽ lại toàn bộ. Với danh sách nhỏ thế này thì đủ; Android Studio có thể gạch vàng nhắc dùng DiffUtil, bỏ qua được ở giai đoạn học.

Trong `onBindViewHolder`:

```kotlin
val iconRes = items[position]
val key = EdgeUnlock.borderKey(holder.itemView.context, iconRes)
holder.binding.badge.root.isVisible = EdgeUnlock.isLocked(position, key, unlockedKeys)
```

→ `items[position]`: danh sách icon của **cate đang chọn** (`List<Int>` mà bạn đã chuyển sang trước đây). `position` chính là vị trí trong cate.
→ **`badge.root`**: khi `include` có id, ViewBinding tạo ra một **binding con** (`ViewAdBadgeBinding`), không phải TextView. Muốn lấy view thật phải dùng `.root`.

Click item: Adapter **không** tự quyết. Nó chỉ báo lên Activity:

```kotlin
// Tham số của Adapter
private val onIconClick: (iconRes: Int, position: Int) -> Unit
```

```kotlin
holder.itemView.setOnClickListener { onIconClick(iconRes, position) }
```

### 4.8. Activity: nghe trạng thái mở khóa

Trong `EdgeLightingActivity.onCreate`:

```kotlin
lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        viewModel.unlockedKeys.collect { unlocked ->
            iconAdapter.unlockedKeys = unlocked
            updateRunStyleBadges(unlocked)
        }
    }
}
```

→ `repeatOnLifecycle(STARTED)`: chỉ nghe khi màn đang hiển thị, tự dừng khi màn vào nền. Đây là cách chuẩn để `collect` Flow trong Activity.
→ Mỗi lần có thay đổi: cập nhật nhãn cho cả border (Adapter) lẫn run style (4.10).
→ Import: `androidx.lifecycle.lifecycleScope`, `androidx.lifecycle.repeatOnLifecycle`, `kotlinx.coroutines.launch`.

### 4.9. Activity: bấm vào style bị khóa

```kotlin
private fun onBorderIconClick(iconRes: Int, position: Int) {
    val key = EdgeUnlock.borderKey(this, iconRes)
    if (!EdgeUnlock.isLocked(position, key, viewModel.unlockedKeys.value)) {
        selectBorderIcon(iconRes)
        return
    }
    unlockWithReward(key) { selectBorderIcon(iconRes) }
}

private fun unlockWithReward(key: String, afterUnlocked: () -> Unit) {
    var earned = false
    AdsManager.showRewarded(
        activity = this,
        placement = AdPlacement.REWARD_FUNCTION,
        onRewarded = {
            earned = true
            viewModel.unlock(key)          // (1) LƯU ngay khi SDK xác nhận
        },
        onClosed = {
            if (earned) afterUnlocked()    // (2) cập nhật GIAO DIỆN khi quảng cáo đã đóng
        },
        onUnavailable = {
            Toast.makeText(this, R.string.ad_not_ready, Toast.LENGTH_SHORT).show()
        },
    )
}
```

Giải thích:
- **Chưa khóa:** chọn luôn, không có quảng cáo.
- **Bị khóa:** chạy reward qua `unlockWithReward`. Hàm này dùng chung cho cả border và run style.
- **(1) Lưu trong `onRewarded`:** SDK vừa xác nhận xem đủ thì **ghi DataStore ngay**. Ghi DataStore là việc nền, không đụng giao diện, nên an toàn khi quảng cáo còn trên màn. Lỡ app bị tắt trước khi người dùng bấm X, quyền mở khóa vẫn được lưu.
- **(2) Chọn style trong `onClosed`:** đổi giao diện chỉ khi quảng cáo đã đóng (bài học `DisplayModeDialog`).
- **`selectBorderIcon(iconRes)`**: hàm chọn icon **đang có** trong màn của bạn (tên có thể khác). Lấy đoạn code đang chạy khi bấm vào icon, tách thành hàm này.
- Nút Apply và mở khóa style **dùng chung** placement `REWARD_FUNCTION`. `AdsManager` tự load quảng cáo mới sau mỗi lần xem.

Thêm vào `strings.xml`:

```xml
<string name="ad_not_ready">Chưa có quảng cáo, thử lại sau</string>
```

(Sửa luôn Toast ở nút Apply sang dùng string này.)

### 4.10. Run style: 6 nút bị khóa

Run style có 8 nút theo thứ tự: None, Rotation, **Run, R-Run, Crawler, R-Crawler, Snake, R-Snake**. Từ cái thứ 3 trở đi (6 cái in đậm) bị khóa.

**XML:** mỗi nút bị khóa phải bọc FrameLayout để đặt nhãn. Ví dụ `runRun` (làm tương tự cho 5 nút còn lại):

```xml
<!-- TRƯỚC -->
<TextView
    android:id="@+id/runRun"
    style="@style/Ft.RunStyle"
    android:layout_marginEnd="4dp"
    android:text="@string/edge_run_run" />

<!-- SAU -->
<FrameLayout
    android:layout_width="0dp"
    android:layout_height="wrap_content"
    android:layout_weight="1"
    android:layout_marginEnd="4dp">

    <TextView
        android:id="@+id/runRun"
        style="@style/Ft.RunStyle"
        android:layout_width="match_parent"
        android:layout_marginStart="0dp"
        android:layout_marginEnd="0dp"
        android:text="@string/edge_run_run" />

    <include
        android:id="@+id/badgeRunRun"
        layout="@layout/view_ad_badge" />
</FrameLayout>
```

Áp đúng bài học "nút bị biến dạng":
- Các nút nằm trong LinearLayout ngang. Style `Ft.RunStyle` rất có thể có `layout_width="0dp"` + `layout_weight="1"`, nên **FrameLayout nhận `0dp` + `weight 1`** và **margin** cũ.
- **TextView bên trong** phải ghi đè `layout_width="match_parent"` (nếu không, width 0dp từ style sẽ làm nó biến mất) và margin về `0dp`.
- Mở `Ft.RunStyle` (Ctrl + click) kiểm tra. Nếu style dùng `layout_width` khác thì chỉnh theo.

**Code:** bảng ánh xạ nút → key → nhãn. Đặt trong Activity:

```kotlin
private data class RunOption(val name: String, val view: View, val badge: View)

private val lockedRunOptions by lazy {
    listOf(
        RunOption("run", binding.runRun, binding.badgeRunRun.root),
        RunOption("r_run", binding.runRRun, binding.badgeRunRRun.root),
        RunOption("crawler", binding.runCrawler, binding.badgeRunCrawler.root),
        RunOption("r_crawler", binding.runRCrawler, binding.badgeRunRCrawler.root),
        RunOption("snake", binding.runSnake, binding.badgeRunSnake.root),
        RunOption("r_snake", binding.runRSnake, binding.badgeRunRSnake.root),
    )
}
```

→ `data class`: lớp chỉ để chứa dữ liệu, gom 3 thứ đi cùng nhau.
→ **`name`** là tên cố định do mình đặt, dùng làm key. Không dùng id của view vì cùng lý do với resource id.
→ `by lazy`: chỉ tạo danh sách khi dùng lần đầu, lúc đó `binding` đã có.

Cập nhật nhãn (được gọi ở 4.8):

```kotlin
private fun updateRunStyleBadges(unlocked: Set<String>) {
    lockedRunOptions.forEach { option ->
        option.badge.isVisible = EdgeUnlock.runKey(option.name) !in unlocked
    }
}
```

→ Danh sách này **chỉ chứa nút bị khóa**, nên không cần kiểm tra vị trí, chỉ cần xem đã mở khóa chưa.

Bấm nút:

```kotlin
lockedRunOptions.forEach { option ->
    option.view.setOnClickListener {
        val key = EdgeUnlock.runKey(option.name)
        if (key in viewModel.unlockedKeys.value) {
            selectRunStyle(option.view)
        } else {
            unlockWithReward(key) { selectRunStyle(option.view) }
        }
    }
}
```

→ `selectRunStyle(...)`: hàm chọn run style **đang có** của bạn. Nếu code cũ gắn click cho từng nút, thay click của 6 nút này bằng đoạn trên. **Giữ nguyên click của None và Rotation.**

### ✅ Điểm kiểm tra 4

| Làm gì | Kết quả đúng |
|---|---|
| Mở Edge | Mỗi cate: 2 icon đầu không có nhãn, từ icon thứ 3 có nhãn AD. Run style: Run trở đi có nhãn |
| Bấm icon không khóa | Chọn luôn, không có quảng cáo |
| Bấm icon bị khóa, xem hết, đóng | Nhãn AD của icon đó biến mất, icon được chọn |
| Bấm icon bị khóa, tắt quảng cáo sớm | Vẫn khóa, không chọn |
| **Tắt hẳn app** (vuốt khỏi đa nhiệm), mở lại Edge | Icon đã mở khóa **vẫn** không có nhãn |
| Đổi cate | Cate mới vẫn có 2 icon đầu miễn phí |
| Chế độ máy bay, bấm icon khóa | Toast "Chưa có quảng cáo", không crash |

> 💡 Xóa trạng thái mở khóa để test lại: **Settings → Apps → Flashlight → Storage → Clear data**.

---

## Phần 5 — Edge: `native_collapse` ở chân màn

### 5.1. Sheet

> - Ads hiển thị **dưới chân** màn Edge lighting
> - Có **icon tắt** ads
> - Khi tắt ads **không hiển thị ads gì cả**
> - Sau khi tắt, **reload sau 15s** (có config điều chỉnh)

### 5.2. Thiết kế

```
┌──────────────────────────────┐
│  (nội dung Edge, cuộn được)  │
├──────────────────────────────┤
│                          [✕] │ ← nút tắt: NGOÀI khung quảng cáo
│ ┌──────────────────────────┐ │
│ │Ad [icon] Tiêu đề    (i)  │ │ ← native nhỏ, chữ i ở góc phải trên
│ │          [  Install  ]   │ │
│ └──────────────────────────┘ │
└──────────────────────────────┘
   bấm ✕ → ẩn cả khối → 15s sau → load lại và hiện lại
```

- **Nút ✕ nằm ngoài khung quảng cáo** (một hàng riêng phía trên). Đặt bên trong dễ trùng với chữ i (AdChoices) và dễ bị tính là bấm vào quảng cáo.
- **Chỉ hiện ✕ khi đã có quảng cáo.** Đang loading mà có nút tắt thì không có nghĩa.
- Native nhỏ **không có MediaView**. Mẫu nhỏ của Google cũng không có. Quy định MediaView tối thiểu 120dp chỉ áp dụng khi layout **có** MediaView.

### 5.3. Layout native nhỏ: `res/layout/native_ad_collapse.xml`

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
        android:gravity="center_vertical"
        android:orientation="horizontal"
        android:padding="8dp">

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
            android:layout_width="40dp"
            android:layout_height="40dp"
            android:layout_marginStart="8dp" />

        <LinearLayout
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_weight="1"
            android:layout_marginStart="8dp"
            android:layout_marginEnd="20dp"
            android:orientation="vertical">

            <TextView
                android:id="@+id/ad_headline"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:maxLines="1"
                android:ellipsize="end"
                android:textAlignment="viewStart"
                android:textColor="#1A1A1A"
                android:textSize="13sp"
                android:textStyle="bold" />

            <TextView
                android:id="@+id/ad_body"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:maxLines="1"
                android:ellipsize="end"
                android:textAlignment="viewStart"
                android:textColor="#4A4A4A"
                android:textSize="11sp" />
        </LinearLayout>

        <Button
            android:id="@+id/ad_call_to_action"
            android:layout_width="wrap_content"
            android:layout_height="36dp"
            android:minWidth="72dp"
            android:textAllCaps="false"
            android:textSize="12sp" />
    </LinearLayout>
</com.google.android.gms.ads.nativead.NativeAdView>
```

→ Dùng **cùng bộ id** với `native_ad_medium` (`ad_headline`, `ad_body`, `ad_icon`, `ad_call_to_action`), nên `NativeAdBinder` dùng lại được nguyên vẹn. Không có `ad_media` thì binder tự bỏ qua, vì nó tìm bằng `findViewById<MediaView?>`.
→ Vẫn giữ đủ checklist: nền riêng, nhãn Ad ≥ 16dp, tiêu đề 1 dòng, chừa `marginEnd="20dp"` cho chữ i.

### 5.4. Layout loading nhỏ: `res/layout/native_loading_collapse.xml`

Cùng khung và chiều cao với layout trên:

```xml
<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:background="@drawable/bg_native_ad"
    android:gravity="center_vertical"
    android:orientation="horizontal"
    android:padding="8dp">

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
        android:layout_width="40dp"
        android:layout_height="40dp"
        android:layout_marginStart="8dp"
        android:background="@drawable/bg_native_skeleton" />

    <LinearLayout
        android:layout_width="0dp"
        android:layout_height="wrap_content"
        android:layout_weight="1"
        android:layout_marginStart="8dp"
        android:layout_marginEnd="20dp"
        android:orientation="vertical">

        <View
            android:layout_width="match_parent"
            android:layout_height="12dp"
            android:background="@drawable/bg_native_skeleton" />

        <View
            android:layout_width="match_parent"
            android:layout_height="10dp"
            android:layout_marginTop="6dp"
            android:layout_marginEnd="40dp"
            android:background="@drawable/bg_native_skeleton" />
    </LinearLayout>

    <View
        android:layout_width="72dp"
        android:layout_height="36dp"
        android:background="@drawable/bg_native_skeleton" />
</LinearLayout>
```

### 5.5. XML màn Edge: thêm khối ở đáy

Màn Edge (`rootEdge`) đã là LinearLayout dọc với NestedScrollView `0dp`/`weight 1`. Thêm vào **cuối `rootEdge`**, ngay sau NestedScrollView:

```xml
<LinearLayout
    android:id="@+id/collapseWrapper"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:orientation="vertical"
    android:paddingHorizontal="15dp"
    android:paddingBottom="8dp">

    <ImageView
        android:id="@+id/btnCloseCollapse"
        android:layout_width="24dp"
        android:layout_height="24dp"
        android:layout_gravity="end"
        android:layout_marginBottom="4dp"
        android:background="?attr/selectableItemBackgroundBorderless"
        android:contentDescription="@string/ad_close"
        android:padding="4dp"
        android:src="@drawable/ic_close"
        android:visibility="gone" />

    <FrameLayout
        android:id="@+id/collapseSlot"
        android:layout_width="match_parent"
        android:layout_height="wrap_content">

        <include layout="@layout/native_loading_collapse" />
    </FrameLayout>
</LinearLayout>
```

Thêm string:

```xml
<string name="ad_close">Close ad</string>
```

→ **`collapseWrapper`**: cả khối (nút ✕ + quảng cáo). Tắt thì ẩn cả khối này.
→ **`btnCloseCollapse`** mặc định `gone`, có quảng cáo mới hiện.
→ **`collapseSlot`**: chỗ đặt loading và quảng cáo, có sẵn loading từ đầu (checklist).
→ `ic_close`: icon X. Chưa có thì tạo bằng **New → Vector Asset → Clip art → "close"**.
→ `paddingHorizontal="15dp"`: khớp lề nội dung màn Edge.

### 5.6. `AdsManager`: hàm `loadNativeCollapse`

Hàm `loadNative` có phần chặn "chỉ load một lần", không hợp với yêu cầu "tắt rồi 15 giây sau load lại". Viết hàm riêng, **dùng lại `requestNative`** đã có.

Gõ vào `AdsManager`, ngay dưới `requestNative`:

```kotlin
    // ===== Native collapse (tắt được, tự load lại) =====
    fun loadNativeCollapse(
        activity: ComponentActivity,
        wrapper: View,
        slot: FrameLayout,
        closeButton: View,
        placement: AdPlacement,
        @LayoutRes layoutRes: Int = R.layout.native_ad_collapse,
        @LayoutRes loadingRes: Int = R.layout.native_loading_collapse,
    ) {
        if (!canRequest(activity)) {
            wrapper.visibility = View.GONE
            return
        }
        var current: NativeAd? = null

        fun load() {
            slot.removeAllViews()
            activity.layoutInflater.inflate(loadingRes, slot, true)
            slot.visibility = View.VISIBLE
            closeButton.visibility = View.GONE
            wrapper.visibility = View.VISIBLE

            requestNative(activity, slot, placement, layoutRes, null) { ad ->
                current?.destroy()
                current = ad
                closeButton.visibility = View.VISIBLE
            }
        }

        val reloadTask = Runnable {
            if (!activity.isFinishing && !activity.isDestroyed) load()
        }

        closeButton.setOnClickListener {
            current?.destroy()
            current = null
            slot.removeAllViews()
            wrapper.visibility = View.GONE
            wrapper.removeCallbacks(reloadTask)
            wrapper.postDelayed(reloadTask, AdConfig.collapseReloadSec * 1000)
        }

        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                wrapper.removeCallbacks(reloadTask)
                current?.destroy()
                current = null
            }
        })

        load()
    }
```

Giải thích:
- **Hàm cục bộ `fun load()`**: Kotlin cho phép khai báo hàm **bên trong** hàm. Nó dùng được các biến của hàm ngoài (`current`, `slot`...) và gọi được nhiều lần: lần đầu và mỗi lần reload.
- **Trong `load()`:** dựng lại loading, ẩn nút ✕, hiện cả khối, rồi gửi request. Có quảng cáo thì nhớ vào `current` và **hiện nút ✕**.
- **Load lỗi:** `requestNative` tự ẩn `slot`. Nút ✕ đang ẩn, nên khối gần như không chiếm chỗ.
- **`reloadTask`**: việc "load lại" đóng gói thành `Runnable` để hẹn giờ và hủy hẹn được.
- **Bấm ✕:** hủy quảng cáo, gỡ khỏi màn, **ẩn cả khối** ("tắt ads không hiển thị ads gì cả"), rồi hẹn `collapseReloadSec × 1000` ms (mặc định 15 giây) sau load lại.
- **`removeCallbacks` trước `postDelayed`**: bấm ✕ 2 lần (lần sau khi đã reload) thì không bị hẹn 2 lần.
- **`wrapper.postDelayed`**: hẹn giờ gắn với view. View bị ẩn (`GONE`) vẫn hẹn được, vì nó vẫn thuộc màn.
- **`onDestroy`:** hủy hẹn giờ và quảng cáo. Thoát màn trong 15 giây chờ thì không có chuyện load vào màn đã chết.

### 5.7. Gọi trong `EdgeLightingActivity.onCreate`

```kotlin
AdsManager.loadNativeCollapse(
    activity = this,
    wrapper = binding.collapseWrapper,
    slot = binding.collapseSlot,
    closeButton = binding.btnCloseCollapse,
    placement = AdPlacement.NATIVE_COLLAPSE,
)
```

Màn Edge **không** đặt `banner_all` (sheet: trừ màn có collapse).

### ✅ Điểm kiểm tra 5

| Làm gì | Kết quả đúng |
|---|---|
| Mở Edge | Đáy màn: loading nhỏ hiện ngay, sau đó là native nhỏ. Nút ✕ chỉ hiện khi đã có quảng cáo |
| Bấm ✕ | Cả khối biến mất, nội dung Edge dài ra hết đáy màn |
| Đợi 15 giây | Khối hiện lại với loading, sau đó là quảng cáo mới |
| Bấm ✕ rồi thoát màn ngay | Không crash, Logcat không có load sau khi thoát |
| Test nhanh: `AdConfig.overrideForDebug(AdConfig.KEY_COLLAPSE_RELOAD_SEC, 3L)` | Reload sau 3 giây (nhớ xóa dòng này sau khi test) |

---

## Phần 6 — `native_full_after_inter`

### 6.1. Sheet

> Ads native hiển thị **ngay sau** ads `inter_home` hoặc `inter_back`.

Người dùng đóng inter → thấy ngay một **native toàn màn** → bấm ✕ → vào màn đích.

### 6.2. Thiết kế

**Vấn đề 1: phải có sẵn ngay.** Native toàn màn mà phải chờ load thì người dùng nhìn màn trống. Nên phải **load trước và cất vào kho**, giống inter. Cần thêm `preloadNative` và `takeNative` vào `AdsManager`.

**Vấn đề 2: hiện ở đâu.** Tạo một Activity riêng **`NativeFullActivity`**. Mẹo xếp chồng màn hình:

```
inter_home đóng → next() mở LED → ngay sau đó mở NativeFullActivity
Ngăn xếp màn:  Home → LED → NativeFull   (NativeFull nằm TRÊN CÙNG)
Bấm ✕ → NativeFull đóng → người dùng thấy LED
```

Không cần truyền callback giữa 2 màn: màn đích đã nằm sẵn bên dưới.

**Vấn đề 3: quảng cáo nằm trong kho của `object`.** `NativeAd` load bằng `applicationContext` thì giữ trong `AdsManager` an toàn, không giữ Activity.

**Vấn đề 4: chỉ hiện khi inter THẬT SỰ hiện.** Inter bị bỏ qua (interval, chưa load) thì không có "ngay sau inter", nên không hiện native full.

⚠️ **Hỏi lead (Phần 9):** policy công ty ghi "không được show 2 ads full màn liên tiếp". Native full là native (không phải định dạng toàn màn của Google) nên thường được chấp nhận, nhưng nên xác nhận.

### 6.3. `AdsManager`: kho native

Gõ vào `AdsManager`, phần Native:

```kotlin
    // ===== Kho native (dùng cho native full) =====
    private val nativeCache = mutableMapOf<AdPlacement, NativeAd>()
    private val nativeLoading = mutableSetOf<AdPlacement>()

    fun preloadNative(context: Context, placement: AdPlacement) {
        if (!canRequest(context)) return
        if (placement in nativeLoading || nativeCache[placement] != null) return
        nativeLoading += placement

        val options = NativeAdOptions.Builder()
            .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
            .build()

        AdLoader.Builder(context.applicationContext, placement.unitId)
            .forNativeAd { ad ->
                nativeLoading -= placement
                ad.setOnPaidEventListener(AdRevenueTracker.listener(placement) { ad.responseInfo })
                nativeCache[placement]?.destroy()
                nativeCache[placement] = ad
                Log.d(TAG, "${placement.key} loaded")
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    nativeLoading -= placement
                    Log.w(TAG, "${placement.key} lỗi: $error")
                }
                override fun onAdClicked() {
                    AppOpenManager.skipNext()
                }
            })
            .withNativeAdOptions(options)
            .build()
            .loadAd(AdRequest.Builder().build())
    }

    fun hasNative(placement: AdPlacement): Boolean = nativeCache[placement] != null

    /** Lấy ra và XÓA khỏi kho: mỗi native chỉ hiển thị 1 lần */
    fun takeNative(placement: AdPlacement): NativeAd? = nativeCache.remove(placement)
```

→ Cấu trúc giống `preloadInter`: kho `Map` theo placement + `Set` chống load trùng.
→ **`context.applicationContext`**: quan trọng, vì quảng cáo nằm lâu trong `object`.
→ `takeNative` dùng `remove`: lấy ra là mất khỏi kho, giống inter.

### 6.4. Layout native toàn màn: `res/layout/native_ad_full.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<com.google.android.gms.ads.nativead.NativeAdView
    xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="@drawable/bg_native_ad">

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
                android:textColor="#FFFFFF"
                android:textSize="11sp"
                android:textStyle="bold" />

            <ImageView
                android:id="@+id/ad_icon"
                android:layout_width="44dp"
                android:layout_height="44dp"
                android:layout_marginStart="10dp" />

            <TextView
                android:id="@+id/ad_headline"
                android:layout_width="0dp"
                android:layout_height="wrap_content"
                android:layout_weight="1"
                android:layout_marginStart="10dp"
                android:layout_marginEnd="24dp"
                android:maxLines="1"
                android:ellipsize="end"
                android:textAlignment="viewStart"
                android:textColor="#1A1A1A"
                android:textSize="16sp"
                android:textStyle="bold" />
        </LinearLayout>

        <TextView
            android:id="@+id/ad_body"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginTop="10dp"
            android:maxLines="3"
            android:ellipsize="end"
            android:textAlignment="viewStart"
            android:textColor="#4A4A4A"
            android:textSize="13sp" />

        <com.google.android.gms.ads.nativead.MediaView
            android:id="@+id/ad_media"
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_weight="1"
            android:minHeight="120dp"
            android:layout_marginTop="12dp" />

        <Button
            android:id="@+id/ad_call_to_action"
            android:layout_width="match_parent"
            android:layout_height="52dp"
            android:layout_marginTop="12dp"
            android:textAllCaps="false" />
    </LinearLayout>
</com.google.android.gms.ads.nativead.NativeAdView>
```

→ MediaView `height 0dp` + `weight 1`: ảnh/video chiếm **toàn bộ** chỗ còn lại, nên quảng cáo phủ kín màn.
→ Cùng bộ id, nên `NativeAdBinder` dùng lại được.

### 6.5. Layout màn: `res/layout/activity_native_full.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<FrameLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="@color/background">

    <FrameLayout
        android:id="@+id/adSlot"
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:layout_marginTop="44dp" />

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
            android:contentDescription="@string/ad_close"
            android:padding="6dp"
            android:src="@drawable/ic_close"
            android:visibility="gone" />
    </FrameLayout>
</FrameLayout>
```

→ Nền **đặc** (`@color/background`), không lộ màn phía sau.
→ Thanh 44dp phía trên, **ngoài** khung quảng cáo: đếm ngược và nút ✕ ở góc **trái**, vì chữ i nằm ở góc phải trên của quảng cáo.

### 6.6. `ui/ads/NativeFullActivity.kt`

```kotlin
package com.example.flashlight.ui.ads

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AdsManager
import com.example.flashlight.core.ads.NativeAdBinder
import com.example.flashlight.databinding.ActivityNativeFullBinding
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class NativeFullActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNativeFullBinding
    private var nativeAd: NativeAd? = null
    private var canClose = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // (1) Lấy quảng cáo trong kho. Không có thì đóng luôn
        val placement = intent.getStringExtra(EXTRA_PLACEMENT)
            ?.let { name -> AdPlacement.entries.firstOrNull { it.name == name } }
        val ad = placement?.let { AdsManager.takeNative(it) }
        if (placement == null || ad == null) {
            finish()
            return
        }
        nativeAd = ad

        // (2) Dựng giao diện
        binding = ActivityNativeFullBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val adView = layoutInflater.inflate(R.layout.native_ad_full, binding.adSlot, false) as NativeAdView
        NativeAdBinder.bind(ad, adView)
        binding.adSlot.addView(adView)

        // (3) Nút X theo config
        setupClose(AdConfig.nativeFullCloseDelaySec)
        binding.btnClose.setOnClickListener { finish() }
        onBackPressedDispatcher.addCallback(this) {
            if (canClose) finish()
        }

        // (4) Load sẵn cho lần sau
        AdsManager.preloadNative(this, placement)
    }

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

    override fun onDestroy() {
        nativeAd?.destroy()
        nativeAd = null
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_PLACEMENT = "extra_placement"

        /** Mở nếu kho đã có quảng cáo. Không có thì không làm gì */
        fun startIfReady(activity: Activity, placement: AdPlacement) {
            if (!AdsManager.hasNative(placement)) return
            activity.startActivity(
                Intent(activity, NativeFullActivity::class.java)
                    .putExtra(EXTRA_PLACEMENT, placement.name)
            )
        }
    }
}
```

Giải thích:
- **(1) Truyền placement qua Intent bằng `name`:** Intent chỉ mang được kiểu đơn giản (String, Int...). Gửi tên enum (`"NATIVE_FULL_AFTER_INTER"`), bên nhận tìm lại bằng `AdPlacement.entries.firstOrNull { it.name == name }`. Dùng `firstOrNull` thay cho `valueOf` để tên sai thì ra `null`, không crash. (Kotlin cũ hơn 1.9 dùng `AdPlacement.values()` thay cho `.entries`.)
- **Không có quảng cáo thì `finish()` ngay:** trường hợp xoay màn hình (Activity tạo lại, kho đã trống) cũng rơi vào đây. Khóa màn này ở chế độ dọc trong Manifest (6.7) để tránh.
- **(3) Nút X theo `AdConfig`:** `-1` không có X (chỉ cho Back); `0` hiện X ngay; `N` đếm ngược N giây. Đếm ngược bằng **coroutine** `lifecycleScope.launch { delay(1000) }`: thoát màn là coroutine tự hủy, không cần dọn.
- **Back bị chặn khi chưa hết đếm ngược**: đúng ý "đếm ngược xong mới được tắt".
- **`onDestroy` → `destroy()`**: giải phóng quảng cáo.
- **`companion object`**: hàm gọi được mà không cần tạo `NativeFullActivity`, giống `static` trong Java. `startIfReady` kiểm tra kho trước, nên không bao giờ mở một màn trống.

### 6.7. Đăng ký trong `AndroidManifest.xml`

```xml
<activity
    android:name=".ui.ads.NativeFullActivity"
    android:exported="false"
    android:screenOrientation="portrait"
    android:theme="@style/Theme.Flashlight.NoActionBar" />
```

→ `exported="false"`: app khác không mở được màn này.
→ Theme: dùng theme không có ActionBar đang có trong project (tên có thể khác).

### 6.8. Gắn vào `showInterThen`

Trong `AdsManager`, thêm hằng ở đầu object:

```kotlin
    /** Inter nào được theo sau bởi native full (sheet: inter_home, inter_back) */
    private val NATIVE_AFTER_INTER = setOf(AdPlacement.INTER_HOME, AdPlacement.INTER_BACK)
```

Sửa `onAdDismissedFullScreenContent` trong `showInterThen`, thêm 3 dòng **sau `next()`**:

```kotlin
            override fun onAdDismissedFullScreenContent() {
                isFullscreenShowing = false
                lastInterClosedAt = SystemClock.elapsedRealtime()
                next()
                if (placement in NATIVE_AFTER_INTER) {
                    NativeFullActivity.startIfReady(activity, AdPlacement.NATIVE_FULL_AFTER_INTER)
                }
                preloadInter(activity.applicationContext, placement)
            }
```

→ **Sau `next()`**: `next()` mở màn đích trước, native full mở sau thì nằm **trên**. Xem sơ đồ 6.2.
→ Chỉ ở nhánh **Dismissed**. Nhánh lỗi và nhánh skip không có, đúng ý "chỉ khi inter thật sự hiện".
→ Với `inter_back`, `next()` là `finish()`: màn Play đang đóng vẫn mở được màn mới; native full nằm trên màn trước đó.

### 6.9. Load sẵn và loại khỏi App Open

**Load sẵn** trong khối `initOnce` ở Home:

```kotlin
AdsManager.preloadNative(this, AdPlacement.NATIVE_FULL_AFTER_INTER)
```

Sau mỗi lần hiện, `NativeFullActivity` tự load cái mới (bước 4 trong `onCreate`).

**Không cho App Open hiện đè** lên native full (sẽ thành 2 quảng cáo). Trong `AppOpenManager`:

```kotlin
    private val excludedActivities: Set<Class<out Activity>> = setOf(
        NativeFullActivity::class.java,
    )
```

### ✅ Điểm kiểm tra 6

| Làm gì | Kết quả đúng |
|---|---|
| Mở app, đợi vài giây, bấm Play Now | Inter hiện → đóng → **native toàn màn** hiện, góc trái đếm 3, 2, 1 rồi hiện ✕ |
| Bấm Back khi đang đếm | Không thoát |
| Bấm ✕ | Thấy màn LED |
| Bấm Play Now lần 2 trong 30 giây | Không inter, không native full, vào LED luôn |
| `overrideForDebug(KEY_NATIVE_FULL_CLOSE_SEC, 0L)` | ✕ hiện ngay |
| `overrideForDebug(KEY_NATIVE_FULL_CLOSE_SEC, -1L)` | Không có ✕, Back thoát được |
| Đang ở native full, bấm Home, mở lại | **Không** có App Open đè lên |

---

## Phần 7 — Splash: `banner_splash`, `inter_splash`, `native_full_splash`

### 7.1. Sheet

| Placement | Mô tả |
|---|---|
| `banner_splash` | Banner thường **dưới** màn Splash |
| `inter_splash` | Inter khi mở app. Splash phải có câu **"This action may contain advertising"** + **biểu tượng loading**. Mở app → Splash → load thành công thì show. **Timeout 25s** |
| `native_full_splash` | Hiện **ngay sau** `inter_splash` |

### 7.2. Vì sao Splash được "load xong là show ngay"?

Ở mọi chỗ khác, tài liệu **cấm** show trong `onAdLoaded`, vì người dùng có thể đang làm việc khác. Splash là ngoại lệ:
- người dùng **đang chờ** app mở, không thao tác gì;
- màn hình **đã báo trước** "This action may contain advertising".

Nhưng có **timeout**: quá 25 giây chưa load xong thì vào app luôn. Và nếu quảng cáo về **sau** khi đã hết giờ, thì **không** show nữa (lúc đó người dùng đã ở Home, show là bất ngờ).

### 7.3. XML Splash

Thêm vào layout Splash (giữ logo, nội dung đang có):

```xml
<!-- Gần đáy, trên banner -->
<LinearLayout
    android:layout_width="wrap_content"
    android:layout_height="wrap_content"
    android:gravity="center_horizontal"
    android:orientation="vertical">

    <ProgressBar
        android:layout_width="28dp"
        android:layout_height="28dp"
        android:indeterminate="true" />

    <TextView
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_marginTop="8dp"
        android:text="@string/splash_ad_notice"
        android:textColor="@color/text_secondary"
        android:textSize="12sp" />
</LinearLayout>

<!-- Đáy màn -->
<FrameLayout
    android:id="@+id/bannerContainer"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:minHeight="50dp" />
```

```xml
<string name="splash_ad_notice">This action may contain advertising</string>
```

→ Đặt theo bố cục Figma của Splash. Banner ở đáy theo mẫu 0.4.
→ `@color/text_secondary`: màu chữ phụ trong app (tên có thể khác).

### 7.4. `AdsManager`: hàm `showInterOnSplash`

Gõ vào `AdsManager`, phần Interstitial:

```kotlin
    /**
     * Chỉ dùng cho Splash: load rồi SHOW NGAY khi xong, có timeout.
     * next(shown): shown = true nếu inter đã thực sự hiện.
     */
    fun showInterOnSplash(
        activity: ComponentActivity,
        placement: AdPlacement,
        timeoutMs: Long,
        next: (shown: Boolean) -> Unit,
    ) {
        if (!canRequest(activity)) { next(false); return }

        var done = false
        fun finish(shown: Boolean) {
            if (done) return
            done = true
            next(shown)
        }

        val timeout = Runnable {
            Log.d(TAG, "skip ${placement.key}: timeout ${timeoutMs}ms")
            finish(false)
        }
        mainHandler.postDelayed(timeout, timeoutMs)

        InterstitialAd.load(
            activity.applicationContext,
            placement.unitId,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    mainHandler.removeCallbacks(timeout)
                    if (done) return    // đã hết giờ → KHÔNG show bất ngờ

                    val resumed = activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                    if (!resumed || activity.isFinishing || !tryLockFullscreen()) {
                        finish(false)
                        return
                    }
                    ad.onPaidEventListener = AdRevenueTracker.listener(placement) { ad.responseInfo }
                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdDismissedFullScreenContent() {
                            releaseFullscreenLock()
                            lastInterClosedAt = SystemClock.elapsedRealtime()
                            finish(true)
                        }
                        override fun onAdFailedToShowFullScreenContent(error: AdError) {
                            releaseFullscreenLock()
                            Log.w(TAG, "${placement.key} show lỗi: $error")
                            finish(false)
                        }
                        override fun onAdClicked() {
                            AppOpenManager.skipNext()
                        }
                    }
                    ad.show(activity)
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    mainHandler.removeCallbacks(timeout)
                    Log.w(TAG, "${placement.key} lỗi: $error")
                    finish(false)
                }
            }
        )
    }
```

Giải thích:
- **`fun finish(shown)` cục bộ + cờ `done`**: có 4 đường kết thúc (timeout, load lỗi, đóng quảng cáo, show lỗi). Cờ `done` đảm bảo `next()` **chỉ chạy đúng một lần** dù đường nào đến trước. Không có cờ này, timeout và load lỗi cùng xảy ra sẽ mở Home 2 lần.
- **`mainHandler.postDelayed(timeout, ...)`**: hẹn giờ 25 giây (`AdConfig.splashTimeoutMs`). Load xong hoặc lỗi thì **hủy hẹn** bằng `removeCallbacks`.
- **`if (done) return` trong `onAdLoaded`**: quảng cáo về muộn sau timeout thì bỏ.
- **`resumed`**: người dùng bấm Home trong lúc Splash đang chờ thì không show lên một màn không còn nhìn thấy.
- **`lastInterClosedAt`**: tính interval 30 giây. Vào Home bấm ngay Play Now sẽ không bị 2 inter liên tiếp.
- **`next(shown: Boolean)`**: Splash cần biết inter có hiện không, để quyết định có hiện `native_full_splash` không.

### 7.5. Code `SplashActivity`

Thay đoạn "chờ rồi chuyển sang Home" đang có bằng:

```kotlin
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = ActivitySplashBinding.inflate(layoutInflater)
    setContentView(binding.root)

    AdsManager.initOnce(this) {
        AdsManager.loadBanner(this, binding.bannerContainer, AdPlacement.BANNER_SPLASH)
        AdsManager.preloadNative(this, AdPlacement.NATIVE_FULL_SPLASH)

        AdsManager.showInterOnSplash(
            activity = this,
            placement = AdPlacement.INTER_SPLASH,
            timeoutMs = AdConfig.splashTimeoutMs,
        ) { shown ->
            goHome(shown)
        }
    }
}

private fun goHome(interShown: Boolean) {
    if (isFinishing || isDestroyed) return
    startActivity(Intent(this, HomeActivity::class.java))
    if (interShown) {
        NativeFullActivity.startIfReady(this, AdPlacement.NATIVE_FULL_SPLASH)
    }
    finish()
}
```

→ Mở Home **rồi** mới mở native full: native full nằm trên Home (cùng mẹo Phần 6).
→ `native_full_splash` chưa load kịp thì `startIfReady` bỏ qua, vào thẳng Home.
→ **`finish()`** Splash: Back từ Home không quay về Splash.
→ Nếu Splash cũ có hẹn giờ cố định (ví dụ `delay(2000)` rồi sang Home), **xóa** đi. Giờ luồng quảng cáo quyết định lúc nào sang Home.
→ Home vẫn giữ `initOnce { ... }` như cũ. SDK đã init ở Splash thì khối đó chạy ngay, không init lại.

### 7.6. Loại Splash khỏi App Open

```kotlin
    private val excludedActivities: Set<Class<out Activity>> = setOf(
        NativeFullActivity::class.java,
        SplashActivity::class.java,
    )
```

### 7.7. Consent (khi làm thật)

Tài liệu công ty đặt consent ở màn đầu tiên. Khi cần, bọc khối `initOnce` trong `ConsentManager.gather(...)` theo **Phụ lục** của file hướng dẫn chính. Giai đoạn học: bỏ qua.

### ✅ Điểm kiểm tra 7

| Làm gì | Kết quả đúng |
|---|---|
| Mở app | Splash có vòng loading + "This action may contain advertising" + banner dưới |
| Đợi | Inter hiện → đóng → native full splash (nếu đã load) → ✕ → Home |
| Chế độ máy bay, mở app | Load lỗi nhanh, vào Home luôn, không treo |
| Test timeout: tạm `overrideForDebug(KEY_SPLASH_TIMEOUT_MS, 1000L)` | Sau 1 giây vào Home; quảng cáo về muộn **không** hiện ở Home |
| Ở Home bấm Back | Thoát app, không quay về Splash |
| Mở app, bấm Play Now ngay ở Home | Không có inter (interval tính từ inter splash) |

---

## Phần 8 — Permission, Language, Onboarding

### 8.1. Permission: `native_permission` (màn đã có)

> Sheet: Ads native hiển thị **dưới** màn Permission.

Theo mẫu 0.4, nhưng khung ở đáy là **native** chứ không phải banner:

```xml
<FrameLayout
    android:id="@+id/nativeContainer"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:paddingHorizontal="15dp"
    android:paddingBottom="8dp">

    <include layout="@layout/native_loading_medium" />
</FrameLayout>
```

```kotlin
AdsManager.loadNative(this, binding.nativeContainer, AdPlacement.NATIVE_PERMISSION)
```

→ Màn này **không** có `banner_all` (có native ở dưới).
→ Native medium cao khoảng 300dp. Màn Permission có ít nội dung thì vẫn ổn; nếu chật, dùng `layoutRes = R.layout.native_ad_collapse` và `loadingRes = R.layout.native_loading_collapse` cho gọn (hỏi lead/Figma).

### 8.2. Language (khi đã có màn)

> - `native_language`: lần đầu mở app, sau khi đóng quảng cáo thì Language hiện; native **dưới** màn.
> - `native_language_select` (tầng 2) / `native_language_select_2f` (tầng 1): **cùng vị trí** với `native_language`; khi user **chọn ngôn ngữ** thì hiện quảng cáo này.

Đây là trường hợp sheet **cố ý thay quảng cáo** trong cùng một khung. Cần hàm "load lại", bỏ qua phần chặn load lần 2.

**`AdsManager`: hàm `reloadNative`**

```kotlin
    /** Cố ý thay ad mới vào khung đã có ad (theo kịch bản, vd chọn ngôn ngữ) */
    fun reloadNative(
        activity: ComponentActivity,
        container: FrameLayout,
        placement: AdPlacement,
        @LayoutRes layoutRes: Int = R.layout.native_ad_medium,
        @LayoutRes loadingRes: Int = R.layout.native_loading_medium,
        fallback: AdPlacement? = null,
    ) {
        container.tag = null
        container.removeAllViews()
        loadNative(activity, container, placement, layoutRes, loadingRes, fallback)
    }
```

→ Xóa `tag` để `loadNative` không chặn, gỡ ad cũ, rồi `loadNative` dựng loading và load mới.
→ Ad cũ được hủy khi thoát màn (mỗi lần `loadNative` tự đăng ký destroy của nó).

**Màn Language:**

```kotlin
// onCreate
AdsManager.loadNative(this, binding.nativeContainer, AdPlacement.NATIVE_LANGUAGE)

private var hasReloadedAd = false

private fun onLanguageSelected(code: String) {
    // ... code chọn ngôn ngữ đang có
    if (!hasReloadedAd) {
        hasReloadedAd = true
        AdsManager.reloadNative(
            activity = this,
            container = binding.nativeContainer,
            placement = AdPlacement.NATIVE_LANGUAGE_SELECT_2F,
            fallback = AdPlacement.NATIVE_LANGUAGE_SELECT,
        )
    }
}
```

→ **Chỉ đổi ad ở lần chọn đầu tiên** (`hasReloadedAd`). Mỗi lần bấm một ngôn ngữ lại đổi ad thì quá nhiều, và vi phạm tinh thần "không show 2 view ad liên tiếp" của checklist. Hỏi lead nếu muốn khác.
→ Tầng 1 `_2f`, lỗi thì tự sang tầng 2.

### 8.3. Onboarding (khi đã có màn)

> - `native_obd1`: native **dưới** OBD 1.
> - `native_obd12_full`: native **full screen xen giữa** OBD 1 và 2. Nút X theo config (default 3; -1 không có X, swipe; 0 hiện luôn).
> - `native_obd34_full`: như trên, giữa OBD 3 và 4.
> - `native_obd3_2f` (tầng 1) / `native_obd3` (tầng 2): native **dưới** OBD 3.

**Thiết kế:** Onboarding thường là `ViewPager2` với 4 trang. Native full **là một trang chen vào** giữa:

```
[OBD1 + native_obd1] → [NATIVE FULL 12] → [OBD2] → [OBD3 + native_obd3] → [NATIVE FULL 34] → [OBD4]
```

- Trang native full **chỉ được thêm vào** khi quảng cáo đã load sẵn. Không có thì bỏ trang, người dùng đi thẳng OBD1 → OBD2.
- Load sẵn 2 native full từ **màn Language** (màn trước đó), để tới Onboarding là có:

```kotlin
// Language.onCreate
AdsManager.preloadNative(this, AdPlacement.NATIVE_OBD12_FULL)
AdsManager.preloadNative(this, AdPlacement.NATIVE_OBD34_FULL)
```

**Danh sách trang:**

```kotlin
sealed class ObdPage {
    data class Content(val index: Int) : ObdPage()            // OBD 1..4
    data class AdFull(val placement: AdPlacement) : ObdPage() // native full
}

private fun buildPages(): List<ObdPage> = buildList {
    add(ObdPage.Content(1))
    if (AdsManager.hasNative(AdPlacement.NATIVE_OBD12_FULL)) add(ObdPage.AdFull(AdPlacement.NATIVE_OBD12_FULL))
    add(ObdPage.Content(2))
    add(ObdPage.Content(3))
    if (AdsManager.hasNative(AdPlacement.NATIVE_OBD34_FULL)) add(ObdPage.AdFull(AdPlacement.NATIVE_OBD34_FULL))
    add(ObdPage.Content(4))
}
```

→ **`sealed class`**: một kiểu "chỉ có vài loại con cố định". Ở đây trang chỉ có thể là `Content` hoặc `AdFull`. `when (page)` trong Adapter sẽ bắt buộc xử lý đủ cả hai loại, không sót.
→ `buildList { }`: tạo danh sách bằng các lệnh `add`, có thể kèm điều kiện `if`.

**Trang native full (Fragment):** nội dung giống `NativeFullActivity` (Phần 6.6), chuyển sang Fragment:
- `onViewCreated`: `AdsManager.takeNative(placement)` → `NativeAdBinder.bind(...)` vào `native_ad_full`.
- Nút X theo `AdConfig.nativeFullCloseDelaySec`. Bấm X thì **sang trang tiếp**: `(requireActivity() as OnboardingActivity).nextPage()` (hoặc callback), thay vì `finish()`.
- Config **-1**: không có X; người dùng **vuốt** để sang trang (sheet: "Swap để chuyển màn").
- Config **≥ 0**: **khóa vuốt** khi đang ở trang native full cho tới khi X hiện: `viewPager.isUserInputEnabled = false`, hiện X thì bật lại.
- `onDestroyView`: `nativeAd?.destroy()`.

**Native dưới OBD1 và OBD3:** khung native ở đáy Activity Onboarding (ngoài ViewPager2). Đổi quảng cáo theo trang:

```kotlin
viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
    override fun onPageSelected(position: Int) {
        val page = pages[position]
        when {
            page is ObdPage.Content && page.index == 1 -> showBottomNative(AdPlacement.NATIVE_OBD1, null)
            page is ObdPage.Content && page.index == 3 ->
                showBottomNative(AdPlacement.NATIVE_OBD3_2F, AdPlacement.NATIVE_OBD3)
            else -> binding.nativeContainer.isVisible = false
        }
    }
})
```

```kotlin
private val shownBottom = mutableSetOf<AdPlacement>()

private fun showBottomNative(placement: AdPlacement, fallback: AdPlacement?) {
    if (placement in shownBottom) {
        binding.nativeContainer.isVisible = true
        return
    }
    shownBottom += placement
    AdsManager.reloadNative(this, binding.nativeContainer, placement, fallback = fallback)
}
```

→ Mỗi placement đáy **chỉ load một lần** (`shownBottom`). Vuốt qua lại không load mới liên tục.
→ Vuốt từ OBD3 về OBD1: khung giữ quảng cáo OBD3 (đã load sau cùng). Muốn chính xác từng trang thì dùng 2 khung chồng nhau, mỗi khung một placement, bật/tắt theo trang. Chọn theo Figma, hỏi lead.

> Onboarding là phần phức tạp nhất, và **màn chưa có**. Khi dựng xong UI Onboarding (ViewPager2 + 4 trang), báo mình. Mình sẽ viết phần quảng cáo khớp với code thật của bạn.

---

## Phần 9 — Câu hỏi cần chốt với lead

| # | Câu hỏi | Ảnh hưởng |
|---|---|---|
| 1 | Play LED / Play ScreenLight có đặt `banner_all` không? (đề xuất: không, vì che nội dung) | Phần 1 |
| 2 | `native_custom` "giữa Flash & Flash Alert và Screenlight" là ở **Home** đúng không? | Phần 3 |
| 3 | Màn Flashlight: native "dưới các mode" có nằm sát đáy không, tức là có bỏ `banner_all` không? | Phần 3 |
| 4 | Native full ngay sau inter có vi phạm "không show 2 ads full màn liên tiếp" không? | Phần 6, 7 |
| 5 | `native_language_select`: đổi ad ở **mỗi** lần chọn hay chỉ lần đầu? | Phần 8 |
| 6 | Native ở màn Permission dùng cỡ medium hay nhỏ? | Phần 8 |
| 7 | Có màn nào không được hiện App Open không (ví dụ đang chạy LED)? | App Open |
| 8 | Có cooldown giữa App Open và Inter không? | App Open |

---

## Thứ tự làm đề xuất

1. **Phần 0** (placement + config): 5 phút.
2. **Phần 1, 2, 3**: lặp lại mẫu cũ, mỗi màn vài dòng. Commit sau mỗi phần.
3. **Phần 4**: Edge khóa style (DataStore, Adapter). Commit.
4. **Phần 5**: Edge collapse. Commit.
5. **Phần 6**: native full after inter (thêm Activity mới). Commit.
6. **Phần 7**: Splash. Commit.
7. **Phần 8.1**: Permission. Commit.
8. **Phần 8.2, 8.3**: khi đã có màn Language và Onboarding.

Mỗi phần nên **chạy hết ✅ điểm kiểm tra** trước khi sang phần sau. Lỗi phát hiện sớm thì chỉ phải sửa ở một chỗ.
