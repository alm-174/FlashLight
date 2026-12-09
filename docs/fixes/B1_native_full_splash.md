# B1 — Native full splash hiện ngay sau inter của tất cả các màn

## 1. Hiện tượng

Theo sheet "Kb ads", `native_full_splash` CHỈ được hiện đúng 1 lần, ngay sau `inter_splash`, trên
đường đi tới màn **Language** (người dùng mở app lần đầu). `native_full_after_inter` mới là
placement được phép hiện sau `inter_home` / `inter_back` (ở Home, Play LED, Play ScreenLight,
Flash Alert Detail...). Nhưng thực tế đang thấy một quảng cáo native toàn màn hiện ra sau **mọi**
lần đóng interstitial, ở hầu hết mọi màn — nhìn cứ như `native_full_splash` bị lặp lại khắp nơi.

## 2. Nguyên nhân

Có **2 cơ chế khác nhau** đang chạy song song, và vì cả hai đều dùng chung 1 test Ad Unit ID
(`AdFormat.NATIVE` = `ca-app-pub-3940256099942544/2247696110`, xem `AdIds.kt:9`) nên quảng cáo
test hiện ra giống hệt nhau về hình thức, không thể phân biệt bằng mắt được cái nào là
`native_full_splash`, cái nào là `native_full_after_inter`.

**Cơ chế 1 — ĐÚNG theo sheet, không phải lỗi:**
`AdsManager.kt:72` khai báo `NATIVE_AFTER_INTER = setOf(INTER_HOME, INTER_BACK)`, và trong
`onAdDismissedFullScreenContent` của `showInterThen` (`AdsManager.kt:225-226`):
```kotlin
if (placement in NATIVE_AFTER_INTER) {
    NativeFullActivity.startIfReady(activity, AdPlacement.NATIVE_FULL_AFTER_INTER)
}
```
→ Đây là hành vi **cố ý**, đúng sheet: sau khi đóng `inter_home`/`inter_back` ở bất kỳ màn nào gọi
`showInterThen` (Home 7 nút, `LedPlayActivity.kt:73`, `ScreenLightPlayActivity.kt:67`,
`AlertDetailActivity.kt:158`), `native_full_after_inter` được phép hiện. Không cần sửa gì ở đây.

**Cơ chế 2 — LỖI THẬT, nguyên nhân chính của B1:**
`SplashActivity.kt:102-118`, hàm `navigateNext`:
```kotlin
private fun navigateNext(interShown: Boolean) {
    lifecycleScope.launch {
        val step = settingsRepository.onboardingStep.first()
        ...
        withStarted {
            startActivity(intentFor(step))
            if (interShown) {
                NativeFullActivity.startIfReady(this@SplashActivity, AdPlacement.NATIVE_FULL_SPLASH)
            }
            finish()
        }
    }
}
```
`intentFor(step)` (`SplashActivity.kt:121-128`) trả về **1 trong 4 màn khác nhau** tuỳ
`OnboardingStep` (`LANGUAGE`, `INTRO` → Onboarding, `PERMISSION`, `DONE` → Home). Nhưng dòng
`if (interShown) { NativeFullActivity.startIfReady(...) }` **không kiểm tra `step` là gì** — hễ
`inter_splash` hiện xong (`interShown == true`) là `native_full_splash` được mở ra, bất kể
Splash đang điều hướng tới Language, Onboarding, Permission, hay **thậm chí Home** (người dùng
CŨ, đã hoàn tất onboarding từ trước, mở app lại bình thường).

→ Đây chính là lý do "native full hiện ngay sau inter của tất cả các màn": mỗi lần mở app,
sau `inter_splash`, dù Splash đưa người dùng tới đâu thì `native_full_splash` cũng bám theo,
kể cả khi không hề liên quan tới luồng "Splash → native_full_splash → Language" mà sheet mô tả.

## 3. Cách sửa

### Bước 1 — Thêm log tạm để tự xác nhận trên máy (làm trước, chưa sửa gì)

Mở `app/src/main/java/com/example/flashlight/ui/ads/NativeFullActivity.kt`, tìm đoạn
`onCreate` (dòng 29-57). Ngay sau dòng gán `nativeAd = ad` (dòng ~37, sau khối kiểm tra
`if (placement == null || ad == null)`), thêm 1 dòng log:

**Trước:**
```kotlin
        nativeAd = ad

        // (2) Dựng giao diện
```
**Sau:**
```kotlin
        nativeAd = ad
        android.util.Log.d("Ads", "NativeFull show: ${placement.key}")   // TẠM: xoá sau khi xác nhận xong

        // (2) Dựng giao diện
```
Giải thích: dòng này in ra đúng tên placement thật sự đang hiện (`native_full_splash` hay
`native_full_after_inter`) mỗi lần `NativeFullActivity` mở lên, giúp bạn tự nhìn log mà xác
nhận: mở app lần đầu → tới Language → chỉ nên thấy `native_full_splash` DUY NHẤT 1 lần; mở app
lần sau (đã xong onboarding, step = DONE) → sau `inter_splash` KHÔNG được thấy dòng log nào cả
(vì Bước 2 bên dưới sẽ chặn nó lại); bấm Play LED/Play ScreenLight/Home → thấy
`native_full_after_inter`, đây là đúng, không phải lỗi.

Chạy thử (`adb logcat -d -s Ads`), xác nhận xong thì xoá dòng log tạm này đi.

### Bước 2 — Chặn `native_full_splash` không cho hiện ngoài bước Language

Vẫn mở `SplashActivity.kt`, tìm `navigateNext` (dòng 102-120):

**Trước (dòng 110-116):**
```kotlin
            withStarted {
                startActivity(intentFor(step))
                if (interShown) {
                    NativeFullActivity.startIfReady(this@SplashActivity, AdPlacement.NATIVE_FULL_SPLASH)
                }
                finish()
            }
```
**Sau:**
```kotlin
            withStarted {
                startActivity(intentFor(step))
                if (interShown && step == OnboardingStep.LANGUAGE) {
                    NativeFullActivity.startIfReady(this@SplashActivity, AdPlacement.NATIVE_FULL_SPLASH)
                }
                finish()
            }
```
Giải thích: thêm điều kiện `&& step == OnboardingStep.LANGUAGE` — `native_full_splash` giờ chỉ
mở khi Splash đang đưa người dùng sang đúng màn Language (người dùng mở app lần đầu, đúng luồng
sheet mô tả). Các trường hợp khác (`INTRO`, `PERMISSION`, `DONE`) sẽ không còn bị
"ăn ké" quảng cáo native full không thuộc về chúng. `OnboardingStep` đã được import sẵn ở đầu
file (`import com.example.flashlight.data.settings.OnboardingStep`), không cần thêm import.

### Bước 3 — Xoá dòng log tạm ở Bước 1 sau khi đã xác nhận xong trên máy.

## 4. Điểm kiểm tra

| Làm gì | Kết quả đúng |
|---|---|
| Xoá dữ liệu app (`adb shell pm clear com.example.flashlight`), mở app lần đầu | Splash → `inter_splash` → `native_full_splash` hiện đúng 1 lần → Language |
| Hoàn tất Language → Onboarding → Permission → Home | Không còn `native_full_splash` nào hiện thêm trên các màn này (xem log `tag:Ads`, không còn dòng `NativeFull show: native_full_splash`) |
| Tắt app hẳn, mở lại khi đã `DONE` onboarding (vào thẳng Home) | Sau `inter_splash`, **không** có native full nào chen vào trước khi thấy Home |
| Ở Home bấm 1 nút bất kỳ (vd Explore Modes) đủ lâu cho `inter_home` hiện và đóng | `native_full_after_inter` hiện đúng như cũ (đây là đúng thiết kế, không bị ảnh hưởng bởi Bước 2) |
| `adb logcat -d -s Ads` | Không có log lỗi/crash liên quan `NativeFullActivity` |

## 5. Câu cần hỏi lead

- Xác nhận lại: `native_full_splash` có PHẢI chỉ dành riêng cho người dùng mở app lần đầu
  (step = LANGUAGE) không, hay lead muốn nó cũng hiện cho các bước `INTRO`/`PERMISSION` (ví dụ
  người cài lại app, dữ liệu languages đã chọn nhưng chưa xong onboarding)? Nếu có, điều kiện ở
  Bước 2 cần đổi thành danh sách nhiều `step` thay vì chỉ `LANGUAGE`.
- Có cần phân biệt rõ hơn 2 placement native full bằng hình ảnh test khác nhau trong môi trường
  dev (để không còn nhầm lẫn khi QA bằng mắt) hay chấp nhận dùng chung test ID như hiện tại?
