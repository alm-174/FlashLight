# B4 — Khi bắt đầu vào để đi tới OBD thì sau Splash đã có inter rồi

## 1. Hiện tượng

Luồng đúng theo sheet: `Splash (inter_splash) → native_full_splash → Language (native_language) →
Onboarding → Permission → Home`. Ngoài `inter_splash`, **không được có** interstitial nào khác
trong đoạn Language → Onboarding → Permission → Home. Nhưng khi mở app đi tới Onboarding, cảm giác
là **ngay sau Splash đã có thêm 1 quảng cáo toàn màn nữa**, trước khi kịp thấy nội dung Onboarding.

## 2. Nguyên nhân

**Đã rà toàn bộ project, không có `showInterThen` / `showInterOnSplash` nào khác ngoài danh sách
sau** (tìm bằng cách grep `showInterThen|showInterOnSplash` trong toàn bộ file `.kt`):

| File:dòng | Gọi gì | Có nằm trên luồng Language→Onboarding→Permission→Home không? |
|---|---|---|
| `SplashActivity.kt:74` | `showInterOnSplash(INTER_SPLASH, ...)` | Đây chính là `inter_splash` hợp lệ, duy nhất |
| `HomeActivity.kt:111,119,124,129,134,139,144,149` | `showInterThen(INTER_HOME)` × 7 | KHÔNG — đây là các nút trong màn Home, chỉ chạy khi người dùng đã VÀO Home rồi và tự bấm, không tự động chạy khi mới tới OBD |
| `LedPlayActivity.kt:73` | `showInterThen(INTER_BACK)` | KHÔNG — chỉ chạy khi thoát màn Play LED |
| `ScreenLightPlayActivity.kt:67` | `showInterThen(INTER_BACK)` | KHÔNG — tương tự, chỉ khi thoát Play ScreenLight |
| `AlertDetailActivity.kt:158` | `showInterThen(INTER_BACK)` | KHÔNG — tính năng Flash Alert, ngoài luồng onboarding |

→ `LanguageActivity.kt`, `OnboardingActivity.kt`, `PermissionActivity.kt` **không hề gọi**
`showInterThen` hay `showInterOnSplash` ở bất kỳ đâu (đã đọc toàn bộ 3 file, kể cả nút
Next/Continue/Done — `OnboardingActivity.completeOnboarding()` ở dòng tương ứng chỉ gọi thẳng
`startActivity(Intent(this, PermissionActivity::class.java))`, `PermissionActivity`'s
`btnContinue` chỉ gọi thẳng `startActivity(Intent(this, HomeActivity::class.java))`, không có
quảng cáo xen vào).

**Vậy "quảng cáo thứ 2" đến từ đâu?** Đây **chính là lỗi đã mô tả ở B1**: `native_full_splash`
(xem `SplashActivity.kt:112-116`) đang bị mở ra bất kể Splash đưa người dùng tới Language, Intro
(Onboarding), hay Permission — kể cả khi đi thẳng tới Onboarding (`step == INTRO`). Vì
`NativeFullActivity` hiển thị TOÀN MÀN HÌNH, có nút đóng/đếm ngược y hệt 1 interstitial thật, nên
về mặt cảm nhận người dùng/QA, nó **trông giống hệt "thêm 1 cái inter nữa"** — dù về mặt kỹ thuật
nó là native ad (không phải format INTERSTITIAL) nên không vi phạm quy tắc "không có inter nào
khác" theo đúng nghĩa đen, nhưng vi phạm đúng tinh thần sheet (`native_full_splash` chỉ nên gắn
với bước Language).

**Kiểm tra thêm (đã xác nhận không phải nguyên nhân):**
- `AdsManager.initOnce` (được gọi trong `SplashActivity.kt` khối `AdsManager.initOnce(this) { ... }`)
  có cơ chế `initStarted.compareAndSet(false, true)` (`AdsManager.kt`) đảm bảo khối bên trong —
  bao gồm `showInterOnSplash` — chỉ chạy **đúng 1 lần** dù `initOnce` được gọi nhiều lần. Splash
  cũng chỉ gọi `initOnce` đúng 1 chỗ trong `onCreate`. → Không có chuyện `showInterOnSplash` tự
  chạy 2 lần.
- `AppOpenManager` (`core/ads/AppOpenManager.kt`) chỉ hiện khi `ProcessLifecycleOwner` phát hiện
  **cả app** quay lại foreground sau khi đã ra nền thật sự (bấm Home, chuyển app khác...). Chuyển
  từ Activity này sang Activity khác NGAY TRONG CÙNG 1 lượt mở app (Splash → Language/Onboarding)
  không làm app rời foreground, nên `AppOpenManager.onStart` không bị gọi lại ở giữa — không phải
  nguyên nhân của B4. Cờ `isColdStart` (`AppOpenManager.kt`) cũng đã chặn đúng lần `onStart` đầu
  tiên của cả tiến trình.
- `PermissionActivity.openAppSettings()` (`PermissionActivity.kt`, dùng `startOutsideApp`) có gọi
  `AppOpenManager.skipNext()` đúng cách khi đưa người dùng ra Cài đặt hệ thống xin quyền Camera —
  không thiếu `skipNext`, không phải nguyên nhân.

## 3. Cách sửa

Dùng **đúng fix của B1** (không có fix riêng nào khác cho B4 vì cùng 1 chỗ code) — mở
`SplashActivity.kt`, hàm `navigateNext` (dòng 102-120):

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
Giải thích: thêm `&& step == OnboardingStep.LANGUAGE` để `native_full_splash` chỉ còn mở khi
Splash đưa người dùng sang Language — không còn "ăn ké" khi đi thẳng tới Onboarding (step =
`INTRO`), Permission, hay Home. Sau khi sửa, đi tới OBD sẽ không còn gặp bất kỳ quảng cáo toàn
màn nào ngay sau `inter_splash` nữa.

**Nếu sau khi sửa B1 mà B4 vẫn còn tái hiện** (tức vẫn thấy có gì đó toàn màn hiện thêm ngay sau
Splash dù không phải Language): bật log `adb logcat -d -s Ads`, mở lại app từ đầu, chép lại
TOÀN BỘ chuỗi log xuất hiện giữa lúc `inter_splash` đóng và lúc màn Onboarding hiện ra, rồi đối
chiếu với danh sách placement ở `AdIds.kt` để xác định chính xác dòng log nào tương ứng quảng
cáo lạ đó — báo lại cho người review vì lúc đó cần điều tra thêm, không nên tự đoán tiếp.

## 4. Điểm kiểm tra

| Làm gì | Kết quả đúng |
|---|---|
| Xoá dữ liệu app, mở app lần đầu, đợi tới khi `onboardingStep = INTRO` (sau khi đã chọn ngôn ngữ) | Giữa lúc rời Language và lúc thấy trang đầu Onboarding: không có quảng cáo toàn màn nào chen vào |
| Dựng trạng thái `onboardingStep = INTRO` ngay từ đầu (nếu test được) rồi mở app | Splash → `inter_splash` → Onboarding thẳng, không có native full nào kèm theo |
| `adb logcat -d -s Ads` trong lúc test | Không thấy dòng `NativeFull show: native_full_splash` xuất hiện khi đích đến không phải Language |
| Luồng Language → Onboarding → Permission → Home bình thường (không test riêng từng bước) | Không có interstitial/native full nào khác ngoài đúng 1 lần `inter_splash` lúc đầu |

## 5. Câu cần hỏi lead

- Giống câu hỏi ở B1: có bước nào khác ngoài Language cần giữ `native_full_splash` không?
- Nếu sau khi áp fix B1 vẫn còn hiện tượng lạ ở riêng bước Onboarding, cần lead xác nhận có quảng
  cáo nào khác (ví dụ `NATIVE_OBD12_FULL`/`NATIVE_OBD34_FULL` hiện SỚM hơn dự kiến trong
  ViewPager) được tính là "giống inter" theo cảm nhận người test hay không, để tách rõ đây là lỗi
  khác không thuộc phạm vi B1/B4.
