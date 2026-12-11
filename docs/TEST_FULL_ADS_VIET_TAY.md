# Thêm luồng test Full ads (người dùng paid) – viết tay

## 0. Vì sao cần

App tự biết dùng **Normal** (organic) hay **Full ads** (paid) dựa vào giá trị lấy từ server:
- Bản bạn build rồi cài thẳng lên máy chưa từng đi qua quảng cáo nào, nên luôn bị coi là **organic**.
- Muốn thành paid thật thì phải cài qua tracker link của Adjust. Việc này cần người quản lý tài khoản Adjust và mỗi lần test đều mất công.

Giải pháp là thêm một **công tắc chỉ có ở bản debug** để ép app chạy theo chế độ mình chọn:

| Lựa chọn | Ý nghĩa |
|---|---|
| `AUTO` | Làm như bản thật: nghe theo server (mặc định) |
| `FORCE_NORMAL` | Luôn chạy cột Normal |
| `FORCE_FULL` | Luôn chạy cột Full ads |

**Luật an toàn:** bản release **không bao giờ** đọc công tắc này. Chỉ kiểm tra `BuildConfig.DEBUG` thì không đủ, phải bảo đảm ở cả 2 chỗ:
- giao diện công tắc bị ẩn;
- `AdConfig` bỏ qua giá trị đã lưu.

Như vậy, lỡ có ai bật công tắc rồi build release thì bản release vẫn chạy đúng.

Phần này **không phụ thuộc** vào câu trả lời của lead về `config_ads`. Dù server trả về theo cách nào thì cuối cùng vẫn chỉ ra một giá trị `true/false` là "có phải Full ads không". Công tắc chỉ đè lên giá trị đó.

---

## 1. Thiết kế: 3 lớp

```
remoteFullAds (server)  ─┐
                         ├─►  isFullAds (giá trị cuối cùng, cả app chỉ đọc cái này)
debugOverride (máy test) ┘
```

- **Mọi chỗ** trong app chỉ được hỏi `AdConfig.isFullAds`. Không màn nào tự đọc Remote Config hay đọc công tắc.
- Placement ghi **OFF** ở cột Normal: khi `isFullAds = false` thì luôn tắt, dù config có bật.
- Placement ghi **ON**: điều khiển bằng cờ trong `ads_config` như hiện tại.

---

## 2. Bước 1 – enum chế độ

Tạo `core/ads/AdsMode.kt`:

```kotlin
enum class AdsMode { AUTO, FORCE_NORMAL, FORCE_FULL }
```

## 3. Bước 2 – lưu công tắc trong DataStore

Trong `PrefsStore`, thêm key, hàm đọc và hàm ghi, giống các key bạn đã có:

```kotlin
private val KEY_DEBUG_ADS_MODE = stringPreferencesKey("debug_ads_mode")

suspend fun getDebugAdsMode(): AdsMode =
    dataStore.data.first()[KEY_DEBUG_ADS_MODE]
        ?.let { runCatching { AdsMode.valueOf(it) }.getOrNull() }
        ?: AdsMode.AUTO

suspend fun setDebugAdsMode(mode: AdsMode) {
    dataStore.edit { it[KEY_DEBUG_ADS_MODE] = mode.name }
}
```

`runCatching` dùng để phòng trường hợp sau này đổi tên enum: giá trị cũ không đọc được nữa thì quay về `AUTO`, không crash.

## 4. Bước 3 – `AdConfig` tính `isFullAds`

Thêm vào `AdConfig`:

```kotlin
// giá trị server trả về (Remote Config). Tên field chờ lead chốt; tạm dùng config_ads
@Volatile var remoteFullAds: Boolean = false

// chỉ có tác dụng ở bản debug
@Volatile var debugOverride: AdsMode = AdsMode.AUTO

val isFullAds: Boolean
    get() {
        if (BuildConfig.DEBUG) {
            when (debugOverride) {
                AdsMode.FORCE_FULL -> return true
                AdsMode.FORCE_NORMAL -> return false
                AdsMode.AUTO -> Unit
            }
        }
        return remoteFullAds
    }
```

Mặc định `remoteFullAds = false` nghĩa là mất mạng hay chưa fetch được config thì coi là organic. Đây là lựa chọn an toàn: thà ít quảng cáo còn hơn hiện quảng cáo của paid cho người dùng organic.

**Danh sách placement bật cho organic**, chép từ cột Normal của sheet:

```kotlin
private val NORMAL_ON = setOf(
    AdPlacement.INTER_SPLASH, AdPlacement.INTER_SPLASH_2F,
    AdPlacement.APP_OPEN_RESUME,
    AdPlacement.NATIVE_LANGUAGE, AdPlacement.NATIVE_LANGUAGE_2F,
    AdPlacement.NATIVE_LANGUAGE_SELECT, AdPlacement.NATIVE_LANGUAGE_SELECT_2F,
    AdPlacement.NATIVE_OBD1, AdPlacement.NATIVE_OBD1_2F,
    AdPlacement.NATIVE_OBD3, AdPlacement.NATIVE_OBD3_2F,
    AdPlacement.NATIVE_OBD4, AdPlacement.NATIVE_OBD4_2F,
    AdPlacement.NATIVE_PERMISSION, AdPlacement.NATIVE_PERMISSION_SELECT,
    AdPlacement.INTER_BACK,
    AdPlacement.REWARD_FUNCTION, AdPlacement.REWARD_FUNCTION_2F,
)
```

Enum nào chưa có thì thêm vào `AdIds.kt` trước, đúng tên trong sheet.

Sửa hàm kiểm tra placement. Thêm **một dòng** vào đầu `isPlacementEnabled`, giữ nguyên các điều kiện còn lại:

```kotlin
fun isPlacementEnabled(p: AdPlacement): Boolean {
    if (!isFullAds && p !in NORMAL_ON) return false   // OFF ở cột Normal → organic không bao giờ có
    // ... giữ nguyên phần đọc cờ trong ads_config như hiện tại
}
```

`canRequest()` đã gọi `isPlacementEnabled`, nên **tất cả màn tự đúng theo**, không phải sửa từng màn.

**Interval** cũng phụ thuộc chế độ:

```kotlin
val interInterval: Long
    get() = if (isFullAds) intervalFull else intervalNormal   // 15000 / 20000, lấy từ config
```

## 5. Bước 4 – nạp công tắc trước khi dùng config

Công tắc phải được nạp **trước** khi Splash quyết định load quảng cáo nào. Trong `SplashActivity`, ngay đầu luồng (trước consent và trước khi load ads):

```kotlin
lifecycleScope.launch {
    if (BuildConfig.DEBUG) {
        AdConfig.debugOverride = prefs.getDebugAdsMode()
    }
    Log.d("Ads", "ADS MODE = ${if (AdConfig.isFullAds) "FULL" else "NORMAL"} (override=${AdConfig.debugOverride})")
    // ... luồng Splash cũ
}
```

Nếu luồng Splash của bạn đã nằm sẵn trong một coroutine thì chỉ cần chèn 3 dòng này vào đầu coroutine đó.

**Vì sao không đổi chế độ ngay lúc đang chạy?** Nhiều quảng cáo đã được preload theo chế độ cũ, ví dụ native của màn kế tiếp. Đổi giữa chừng sẽ tạo ra trạng thái lẫn lộn. Vì vậy đổi công tắc thì **khởi động lại app** (Bước 5).

## 6. Bước 5 – giao diện công tắc ở Settings (chỉ bản debug)

**XML** (`activity_settings.xml`): thêm một dòng giống các dòng có sẵn, đặt id là `rowDebugAdsMode`. Phần chữ gồm tiêu đề "Ads mode (debug)" và một TextView `tvDebugAdsMode` hiện giá trị đang chọn. Mặc định để `android:visibility="gone"`.

**Code** trong `SettingsActivity.onCreate`:

```kotlin
binding.rowDebugAdsMode.isVisible = BuildConfig.DEBUG
if (BuildConfig.DEBUG) {
    lifecycleScope.launch { binding.tvDebugAdsMode.text = prefs.getDebugAdsMode().name }
    binding.rowDebugAdsMode.setOnClickListener { showAdsModeDialog() }
}
```

```kotlin
private fun showAdsModeDialog() {
    val modes = AdsMode.values()
    MaterialAlertDialogBuilder(this)
        .setTitle("Ads mode (debug)")
        .setItems(modes.map { it.name }.toTypedArray()) { _, which ->
            lifecycleScope.launch {
                prefs.setDebugAdsMode(modes[which])
                restartApp()
            }
        }
        .show()
}

private fun restartApp() {
    val intent = packageManager.getLaunchIntentForPackage(packageName)!!
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    startActivity(intent)
    Runtime.getRuntime().exit(0)   // chỉ chạy ở bản debug
}
```

`exit(0)` để tắt hẳn process. Nhờ vậy mọi `object` (`AdConfig`, các helper) được tạo lại từ đầu, Splash chạy lại và nạp chế độ mới. Bình thường không nên dùng lệnh này, nhưng ở đây nó chỉ chạy trong bản debug nên chấp nhận được.

**Lưu ý:**
- Bấm vào dòng này có thể bị `inter_setting` chen vào nếu bạn gắn inter cho cả màn Settings. `inter_setting` chỉ gắn cho option **Language**, nên dòng debug không bị ảnh hưởng.
- Chế độ chỉ lưu trên máy đang test. Gỡ app hoặc Clear data thì quay về `AUTO`.

---

## 7. Điểm kiểm tra

Lọc Logcat theo `tag:Ads` để xem dòng `ADS MODE = ...`.

| Thao tác | Kết quả đúng |
|---|---|
| Cài mới, không chỉnh gì | `ADS MODE = NORMAL (override=AUTO)`. Splash chỉ có inter, không có native splash, không có native full |
| Settings → Ads mode → `FORCE_FULL` | App tự khởi động lại, log `FULL`. Thấy: `native_splash`, `native_full_splash`, OBD 2 và trang full, `inter_start`, `inter_home`, `native_custom`, `native_feature`, `native_all`, banner collapsible… |
| Ở `FORCE_FULL`, vào rồi thoát nhiều tính năng liên tục | Inter cách nhau khoảng **15s** |
| Chọn `FORCE_NORMAL` | Home vào tính năng **không có** `inter_home`; back về Home vẫn có `inter_back`, cách nhau khoảng **20s** |
| Chọn lại `AUTO` | Quay về như cài mới |
| Build bản **release** (đã bật `FORCE_FULL` ở bản debug trước đó, trên cùng máy) | Không thấy dòng Ads mode trong Settings, log ra `NORMAL` (nghe theo server) |

Dòng cuối cùng là bài test quan trọng nhất. Nó chứng minh công tắc không lọt vào bản phát hành.

---

## 8. Sau này: test luồng thật từ server

Công tắc ở trên chỉ test được **giao diện và quảng cáo của cột Full**. Nó không test được việc server có trả đúng giá trị cho người dùng paid hay không. Phần đó cần làm cùng lead hoặc người quản lý Firebase:

1. **Firebase Remote Config:** tạo một condition chỉ áp cho máy test của bạn, trả về giá trị Full ads. Chọn `AUTO`, mở app, nếu thấy log `FULL` nghĩa là đường đọc từ server đúng.
2. **Adjust:** cài app qua tracker link test, ở môi trường SANDBOX, để kiểm tra toàn bộ đường đi từ quảng cáo đến khi app nhận diện là paid.
