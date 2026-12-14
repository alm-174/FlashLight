# Chuyển Flashlight sang thư viện ads + kịch bản Normal/Paid – hướng dẫn viết tay đầy đủ

> Tài liệu tự code. Mỗi bước có 4 phần: **Tại sao**, **Làm gì**, **Điểm kiểm tra**, **Commit**.
> Làm đúng thứ tự. Xong điểm kiểm tra của bước này mới sang bước sau.
> Khi tài liệu ghi "mở file X của thư viện", hãy mở thật và đọc chữ ký hàm, vì tên tham số có thể khác một chút so với ở đây.
> Code mẫu trong tài liệu chỉ là **khung**. Chỗ nào ghi `/* ... */` là bạn tự viết.

---

## Mục lục

- Phần A – Bối cảnh và quyết định đã chốt
- Bước 0 – Chuẩn bị an toàn
- Bước 1 – Build được với module `ads`
- Bước 2 – ID quảng cáo, flavor và bảng placement
- Bước 3 – Khởi tạo: UMP → thư viện → Adjust → Facebook
- Bước 4 – Remote Config Normal/Paid + công tắc debug
- Bước 5 – Lớp Utils bọc thư viện và chuyển từng loại quảng cáo
  - 5.1 Khung chung của Utils
  - 5.2 Inter thường
  - 5.3 Splash
  - 5.4 Native thường
  - 5.5 Native full (Splash, sau inter, OBD)
  - 5.6 App Open resume
  - 5.7 Banner collapsible
  - 5.8 Reward + Edge
- Bước 6 – Gắn placement theo từng màn
- Bước 7 – Doanh thu và tracking
- Bước 8 – Xóa code cũ, cập nhật tài liệu
- Bước 9 – Ma trận test cuối
- Phụ lục A – Bảng 29 placement
- Phụ lục B – JSON `ads_config` mẫu

---

## Phần A – Bối cảnh và quyết định đã chốt

### A.1. Ba nguồn

| Nguồn | Vai trò |
|---|---|
| Sheet "Phase 2_Update KB ads" | Quyết định: placement nào, ở màn nào, bật cho Normal hay chỉ cho Full ads |
| Module `ads` (thư viện công ty) | Tầng SDK: load/show, 2 tầng, dialog loading, App Open, UMP, banner collapsible, gửi doanh thu |
| Project Base (app mẫu) | Quy ước: các lớp `XxxAdsUtils`, ID nằm trong BuildConfig theo flavor, preload cho màn kế tiếp. **Khi bí, mở file tương ứng trong `utils/ads/` của Project Base để xem cách gọi thư viện** |

Code Flashlight hiện tại được giữ làm **tầng chính sách**: config, bảng placement, điều hướng, native full, OBD. Phần gọi SDK trực tiếp (`AdsManager`, `AppOpenManager`…) sẽ bị thay.

### A.2. Quyết định

| Chủ đề | Chốt |
|---|---|
| Phiên bản | `play-services-ads` **25.5.0**, Firebase BoM **33.7.0** cho cả project. Sửa module `ads` theo |
| Loading inter | Dùng **dialog của thư viện**. Bỏ `AdLoadingOverlay` |
| Normal / Paid | **Normal** theo checklist/policy. **Paid** theo kịch bản và thiết kế, kể cả khi lệch policy |
| Remote Config | **Một** parameter `ads_config` (JSON) có 2 giá trị: mặc định là Normal, condition là Paid. Trong JSON có `config_ads` true/false |
| Placement OFF ở cột Normal | Bản Normal **không load, không show**, không cần đọc cờ của placement đó |
| Edge | **Bỏ khóa style.** Luồng: Apply cuối màn → `inter_apply` → popup Choose Display Mode → Apply → `reward_function` → Preview |
| Reward không fill | Cho đi tiếp, không chặn |
| ID | Chỉ dùng ID **test của Google** |
| Adjust | Token lấy từ sheet, **luôn SANDBOX** (app học, không đẩy dữ liệu vào số liệu thật) |
| Facebook | App ID và client token lấy từ sheet. Bản debug **tắt tự động gửi sự kiện** |

### A.3. Ba nguyên tắc khi chuyển đổi

1. **Thay từng loại quảng cáo một.** Loại mới chạy được rồi mới xóa đường cũ. Không bao giờ để 2 bộ cùng load/show một loại.
2. **Mỗi bước là một commit** có thể quay lại được.
3. **Cả app chỉ hỏi `AdConfig`** để biết có được load/show không. Không màn nào tự đọc Remote Config hay tự đoán Normal/Full.

---

## Bước 0 – Chuẩn bị an toàn

**Tại sao:** bạn sắp sửa rất nhiều file. Phải có điểm để quay lại khi hỏng.

**Làm gì:**
1. Commit hết thay đổi đang dở trên nhánh hiện tại.
2. Đặt tag cho trạng thái đang chạy tốt: `git tag before-ads-lib`
3. Tạo nhánh mới: `git checkout -b feature/ads-lib`
4. Chạy app một lượt, ghi lại 3 thứ để so sánh về sau:
   - thời gian Splash;
   - inter ở Home có hiện không;
   - native ở Language có hiện không.
5. Trong Logcat, tạo sẵn bộ lọc `package:mine (tag:Ads | tag:AdmobFactory | tag:Adjust)`. Tên tag của thư viện có thể khác; khi chạy lần đầu thì nhìn log rồi sửa bộ lọc cho đúng.

**Điểm kiểm tra:** `git tag` thấy `before-ads-lib`, `git branch` đang ở `feature/ads-lib`.

**Commit:** không cần.

---

## Bước 1 – Build được với module `ads`

**Tại sao:** chưa sync được thì không làm được gì khác. Báo cáo đã chỉ ra 4 chỗ dễ vướng: thiếu plugin cho module library, lệch phiên bản SDK, thiếu kho Maven cho Pangle/Mintegral, và rule R8 không được truyền sang app.

### 1.1. `settings.gradle.kts`

- Kiểm tra đã có `include(":ads")`.
- Mở `settings.gradle.kts` của **Project Base**, chép 2 khai báo kho Maven của **Pangle** và **Mintegral** vào khối `dependencyResolutionManagement { repositories { ... } }` của Flashlight.
- **Lý do:** 2 adapter này không nằm trên Google hay Maven Central. Thiếu kho thì sync báo `Could not find com.pangle...`.

### 1.2. Plugin cho module library

Module `ads` cần plugin `com.android.library`. Trong `gradle/libs.versions.toml` của Flashlight, mục `[plugins]`, thêm alias cho `com.android.library`. Dùng **cùng biến version với plugin `android-application`** để 2 module luôn cùng phiên bản AGP. Sau đó khai báo alias này trong `build.gradle.kts` gốc với `apply false`, giống dòng của android-application.

Trong `ads/build.gradle`, khối `plugins` đổi sang dùng alias vừa tạo.

**Về `kotlin-android`:** project của bạn dùng AGP 9, bản này đã tích hợp sẵn Kotlin. Nếu sync báo lỗi liên quan tới plugin `kotlin-android` hoặc `org.jetbrains.kotlin.android` trong module `ads`, thì **xóa dòng áp plugin đó** khỏi `ads/build.gradle`. Làm theo cách mà `app/build.gradle.kts` của bạn đang làm, vì app của bạn cũng không áp riêng plugin Kotlin. Đồng thời sửa phần cấu hình `jvmTarget` cho giống app.

### 1.3. Phiên bản trong `ads/build.gradle`

| Dòng | Đổi thành |
|---|---|
| `play-services-ads:24.9.0` | `25.5.0` |
| `firebase-bom:34.7.0` | `33.7.0` |
| `compileSdk 36` / `targetSdk 36` | Giữ nguyên cũng được, vì library không bắt buộc bằng app |
| Bản release: `minifyEnabled true` | **`false`**. Library không tự rút gọn code, app sẽ rút gọn khi build release |
| Chưa có | Thêm `consumerProguardFiles 'proguard-rules.pro'` để rule của thư viện được truyền sang app khi build release |

**Tốt hơn nữa:** đưa 2 phiên bản `play-services-ads` và `firebase-bom` vào `libs.versions.toml`, rồi cả `app` lẫn `ads` cùng đọc từ đó. Lần sau đổi phiên bản chỉ phải sửa 1 chỗ.

### 1.4. Dọn dependency trùng ở app

Trong `app/build.gradle.kts`:
- `implementation(project(":ads"))`: giữ.
- **Shimmer, UMP:** thư viện đã kéo vào rồi. Có thể giữ, vì cùng phiên bản thì không sao, nhưng nếu giữ thì phải khớp đúng số.
- **Firebase:** nếu app đang dùng tên có hậu tố `-ktx` (ví dụ `firebase-config-ktx`) thì vẫn giữ được với BoM 33.7.0. Lần sau lên BoM 34 mới phải bỏ `-ktx`.

### 1.5. Kiểm tra Gradle đã chọn đúng phiên bản

Sync xong, chạy trong Terminal của Android Studio:
```
./gradlew :app:dependencyInsight --dependency play-services-ads --configuration debugRuntimeClasspath
```
Sau khi thêm flavor ở Bước 2, đổi tên configuration thành `appDebugDebugRuntimeClasspath`.

Kết quả phải là **25.5.0**. Nếu thấy dòng "by conflict resolution" kèm một bản khác, nghĩa là vẫn còn chỗ khai báo bản cũ. Làm tương tự với `firebase-analytics` và `firebase-config`.

**Điểm kiểm tra:**
- Sync không lỗi.
- **Build → Rebuild Project** không lỗi. Đây là bước quan trọng: module `ads` được biên dịch với 25.5.0, hàm nào đã bị xóa sẽ báo lỗi ngay ở đây. Nếu có lỗi trong code thư viện, đọc thông báo lỗi và sửa đúng chỗ đó (thường là đổi tên hàm hoặc bỏ tham số).
- Chạy app: **mọi thứ vẫn như cũ**. Vì chưa có màn nào gọi thư viện, app vẫn dùng code cũ.

**Commit:** `build: add ads module, align GMA 25.5.0 and Firebase BoM 33.7.0`

---

## Bước 2 – ID quảng cáo, flavor và bảng placement

**Tại sao:**
- **ID nằm trong BuildConfig theo flavor** (quy ước của công ty): khi phát hành chỉ thay ID ở flavor `appProduct`, không phải sửa code.
- **Bảng placement đầy đủ** là xương sống: mọi bước sau đều tra bảng này.

### 2.1. Flavor trong `app/build.gradle.kts` (giống hệt Project Base)

Làm **đúng như file `app/build.gradle.kts` của Project Base**:
- 2 flavor `appDebug` / `appProduct`, `flavorDimensions += "default"`;
- App ID qua `manifestPlaceholders["ad_app_id"]`;
- mỗi ad unit một dòng `buildConfigField`, viết đủ ở cả 2 flavor;
- cờ `build_debug` (`true` ở `appDebug`, `false` ở `appProduct`).

Chỉ khác Project Base ở **danh sách tên ad unit**: thay bằng 45 tên trong sheet Flashlight. ID là ID test của Google, cùng loại với ID mà Project Base đang dùng.

Trong khối `android { }`, bật `buildConfig = true` trong `buildFeatures` (Project Base cũng bật), rồi dán:

```kotlin
    flavorDimensions += "default"
    productFlavors {
        create("appDebug") {
            manifestPlaceholders["ad_app_id"] = "ca-app-pub-3940256099942544~3347511713"
            buildConfigField("String", "native_splash", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_splash_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "inter_splash", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_splash_2f", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "native_full_splash", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_full_splash_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "app_open_resume", "\"ca-app-pub-3940256099942544/9257395921\"")
            buildConfigField("String", "native_language", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_language_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_language_select", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_language_select_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd1", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd1_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd2", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd2_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd3", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd3_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd4", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd4_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd12_full", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd12_full_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd23_full", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd23_full_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd34_full", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd34_full_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "inter_start", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_start_2f", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "native_permission", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_permission_select", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "inter_home", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_home_2f", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "native_custom", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_feature", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_card_select_app", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_all", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "banner_collap_edit", "\"ca-app-pub-3940256099942544/2014213617\"")
            buildConfigField("String", "inter_back", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "native_full_after_inter", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "reward_function", "\"ca-app-pub-3940256099942544/5224354917\"")
            buildConfigField("String", "reward_function_2f", "\"ca-app-pub-3940256099942544/5224354917\"")
            buildConfigField("String", "inter_play", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_apply", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_apply_2f", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_click", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_setting", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("Boolean", "build_debug", "true")
        }
        create("appProduct") {
            manifestPlaceholders["ad_app_id"] = "ca-app-pub-3940256099942544~3347511713"
            buildConfigField("String", "native_splash", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_splash_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "inter_splash", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_splash_2f", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "native_full_splash", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_full_splash_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "app_open_resume", "\"ca-app-pub-3940256099942544/9257395921\"")
            buildConfigField("String", "native_language", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_language_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_language_select", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_language_select_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd1", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd1_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd2", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd2_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd3", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd3_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd4", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd4_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd12_full", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd12_full_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd23_full", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd23_full_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd34_full", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd34_full_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "inter_start", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_start_2f", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "native_permission", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_permission_select", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "inter_home", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_home_2f", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "native_custom", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_feature", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_card_select_app", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_all", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "banner_collap_edit", "\"ca-app-pub-3940256099942544/2014213617\"")
            buildConfigField("String", "inter_back", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "native_full_after_inter", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "reward_function", "\"ca-app-pub-3940256099942544/5224354917\"")
            buildConfigField("String", "reward_function_2f", "\"ca-app-pub-3940256099942544/5224354917\"")
            buildConfigField("String", "inter_play", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_apply", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_apply_2f", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_click", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_setting", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("Boolean", "build_debug", "false")
        }
    }
```

Trong `AndroidManifest.xml`, meta-data `com.google.android.gms.ads.APPLICATION_ID` dùng `android:value="${ad_app_id}"`, giống manifest của Project Base.

Từ giờ bản build có tên kiểu `appDebugDebug`. Chọn bản build trong panel **Build Variants**.

**Điểm kiểm tra:** Find chữ `buildConfigField` trong file phải ra **92**, tức (45 ID + 1 `build_debug`) × 2 flavor.

### 2.2. Bảng placement trong code

Viết lại `AdIds.kt`, giữ tên enum là `AdPlacement` cho quen tay. Mỗi placement **chính** là 1 entry. Bản `_2f` **không** phải entry riêng, mà là ID ưu tiên đi kèm entry chính.

Thông tin mỗi entry cần có:

| Thuộc tính | Ý nghĩa |
|---|---|
| `key` | Đúng tên trong sheet. Dùng làm key placement của thư viện và key cờ trong `ads_config` |
| `format` | INTER / NATIVE / NATIVE_FULL / OPEN / BANNER_COLLAP / REWARD |
| `normalOn` | `true` nếu cột Normal ghi ON |
| `unitId` | `BuildConfig.<key>` |
| `priorityId` | `BuildConfig.<key>_2f` hoặc `null` |

Ví dụ 3 dòng:

```kotlin
enum class AdPlacement(
    val key: String,
    val format: AdFormat,
    val normalOn: Boolean,
    val unitId: String,
    val priorityId: String?,
) {
    INTER_SPLASH("inter_splash", AdFormat.INTER, true, BuildConfig.inter_splash, BuildConfig.inter_splash_2f),
    NATIVE_SPLASH("native_splash", AdFormat.NATIVE, false, BuildConfig.native_splash, BuildConfig.native_splash_2f),
    APP_OPEN_RESUME("app_open_resume", AdFormat.OPEN, true, BuildConfig.app_open_resume, null),
    /* ... đủ 29 dòng theo Phụ lục A ... */
}
```

**Vì sao gom `_2f` vào entry chính?** Thư viện nhận 2 ID trong cùng một config (`idAdsPriority` và `idAds`), và cờ bật/tắt cũng dùng chung. Tách thành 2 entry thì lúc nào cũng phải nhớ ghép lại.

**Tạm thời** các entry cũ không còn trong sheet (`BANNER_ALL`, `BANNER_SPLASH`, `NATIVE_COLLAPSE`, `INTER_BACK` theo kiểu cũ…) vẫn để trong enum, ghi chú `// TODO xóa ở Bước 6`. Mục đích là để code cũ vẫn biên dịch được.

**Điểm kiểm tra:**
- Rebuild, mở file `BuildConfig` được sinh ra (đường dẫn `app/build/generated/source/buildConfig/appDebug/debug/...`), thấy đủ các field.
- Chạy bản `appDebugDebug`: app vẫn như cũ.

**Commit:** `ads: flavors with test ids, AdPlacement table from new sheet`

---

## Bước 3 – Khởi tạo: UMP → thư viện → Adjust → Facebook

**Tại sao:** đây là chỗ app mẫu làm sai (khởi tạo SDK **trước** consent, Adjust ghi cứng PRODUCTION). Bạn làm đúng thứ tự:

```
Splash mở → UMP (consent) → init thư viện ĐÚNG 1 LẦN (thư viện tự init MobileAds, Adjust, Facebook) → mới load quảng cáo
```

### 3.1. Facebook: khai báo trước để thư viện init không lỗi

Trong `strings.xml`, thêm `facebook_app_id` và `facebook_client_token`, giá trị lấy từ sheet.

Trong `AndroidManifest.xml`, trong thẻ `<application>`, thêm meta-data giống Project Base:
- `com.facebook.sdk.ApplicationId` → `@string/facebook_app_id`
- `com.facebook.sdk.ClientToken` → `@string/facebook_client_token`
- `com.facebook.sdk.AutoLogAppEventsEnabled` → `${fb_auto_log}`
- `com.facebook.sdk.AdvertiserIDCollectionEnabled` → `${fb_auto_log}`

Trong `app/build.gradle.kts`, ở khối `buildTypes`, đặt `manifestPlaceholders["fb_auto_log"]`:
- `"false"` cho debug;
- `"true"` cho release.

**Lý do:** bản debug không gửi sự kiện cài app hay mở app vào Meta.

### 3.2. Lớp `AdsInitializer` (của bạn)

Tạo file `core/ads/AdsInitializer.kt`, kiểu `object`. Nhiệm vụ của nó:
1. Có cờ `AtomicBoolean` để **chỉ init 1 lần**. Thư viện không tự chặn init lặp, báo cáo đã nói rõ.
2. Dựng cấu hình Adjust. Mở `ads/.../config/AfAdjustConfig.kt` để xem builder:
   - token và revenue token: ghi thẳng giá trị trong sheet, giống `App.kt` của Project Base;
   - **`environmentProduct(false)`** (SANDBOX). Builder mặc định là `true`, nên không gọi thì sẽ thành PRODUCTION.
3. Dựng `AfAdConfig`. Mở `AfAdConfig.kt` để xem builder:
   - interval = `AdConfig.interInterval` (ms);
   - mediation = AdMob;
   - test device = máy của bạn;
   - cờ "bản production" = `false`. Trong App.kt của Project Base có field tương ứng tên `buildVariantProduce`.
4. Gọi `AdmobFactory.INSTANCE.initAdmob(application, config, callback)`. Trong callback mới đặt trạng thái "đã sẵn sàng" và gọi tiếp `onReady()`.

Khung:

```kotlin
object AdsInitializer {
    private val started = AtomicBoolean(false)
    @Volatile var isReady = false; private set

    fun init(app: Application, onReady: () -> Unit) {
        if (!started.compareAndSet(false, true)) {
            if (isReady) onReady()          // đã init xong thì đi tiếp luôn
            else pending += onReady         // đang init thì xếp hàng chờ
            return
        }
        val adjust = /* AfAdjustConfig.Build(...)...environmentProduct(false)... */
        val config = /* AfAdConfig.Builder(...)...build() */
        AdmobFactory.INSTANCE.initAdmob(app, config, /* callback */ {
            isReady = true
            onReady()
            pending.forEach { it() }; pending.clear()
        })
    }
    private val pending = mutableListOf<() -> Unit>()
}
```

**Lưu ý:** báo cáo ghi callback init của thư viện được gọi **ở cuối coroutine, không phải trong callback `MobileAds.initialize`**. Vậy "đã init" chỉ có nghĩa là factory đã chạy xong, chưa chắc mọi adapter mediation đã sẵn sàng. Request quảng cáo AdMob sau thời điểm này là an toàn.

### 3.3. UMP bằng thư viện

Mở `ads/.../cmp/ConsentManager.kt` và `OnConsentResponse.kt`.

Trong `SplashActivity`, thay đoạn consent cũ:
- `BuildConfig.DEBUG` → `ConsentManager.getInstance(this).initDebugConsent(...)`. Bản này ép vùng EEA và **reset consent mỗi lần mở app**, nên form hiện mọi lần. Như vậy là đúng cho việc test.
- Release → `initReleaseConsent(...)`.
- Trong callback xong consent: gọi `AdsInitializer.init(application) { tiếp tục luồng Splash }`.
- Callback `onPolicyRequired` (cần nút Privacy options): lưu cờ vào **DataStore** của bạn (`PrefsStore`), không dùng SharedPreferences như app mẫu.

**Một nguồn `canRequestAds` duy nhất:** báo cáo nói thư viện có 2 cách đọc consent. Cách thứ hai trả `true` khi chuỗi IAB rỗng. Vì vậy, trong `AdConfig.canRequest()` của bạn, giữ đúng **một** cách: `UserMessagingPlatform.getConsentInformation(context).canRequestAds()`. Mọi Utils ở Bước 5 đều hỏi `AdConfig.canRequest()` trước.

**Settings:** dòng Privacy options hiện hay ẩn theo cờ trong DataStore. Bấm vào thì gọi `ConsentManager.getInstance(activity).launchPrivacyForm(...)`.

### 3.4. Bỏ init cũ

Sau khi init mới chạy được:
- xóa lời gọi `AdsManager.initOnce()` / `MobileAds.initialize` cũ;
- xóa file `core/ads/ConsentManager.kt` của app;
- giữ `RemoteConfigLoader.fetchOnce()` trong `App.onCreate`, vì fetch config không phụ thuộc consent.

**Lưu ý thứ tự:** `AfAdConfig` cần interval lấy từ config. Vậy trước khi gọi `AdsInitializer.init`, Splash phải chờ Remote Config xong (hoặc hết thời gian chờ). Luồng Splash hiện tại của bạn đã chờ config, nên chỉ cần đặt lời gọi init sau đoạn chờ đó.

**Điểm kiểm tra:**
- Logcat: thấy log init của factory **đúng 1 lần** mỗi lần mở app, kể cả khi xoay màn ở Splash.
- Bản debug: form consent EEA hiện. Bấm đồng ý thì Splash đi tiếp.
- Adjust: log có chữ **sandbox** hoặc `environment: sandbox`. Nếu thấy `production` thì phải dừng lại và sửa ngay.
- App không crash khi mở (Facebook đã nhận App ID).
- Settings: có dòng Privacy options, bấm vào mở được form.
- **Quảng cáo cũ có thể chưa chạy** vì `AdsManager` chưa được nối với thư viện. Điều này bình thường; sang Bước 5 sẽ nối lại.

**Commit:** `ads: init via library after UMP, Adjust sandbox, Facebook manifest`

---

## Bước 4 – Remote Config Normal/Paid + công tắc debug

**Tại sao:** đây là lớp quyết định mọi thứ: placement nào được load ở bản nào, interval bao nhiêu, X hiện sau bao lâu.

### 4.1. Schema JSON `ads_config` mới

Các field (ví dụ đầy đủ ở Phụ lục B):

| Field | Kiểu | Mặc định trong code | Ý nghĩa |
|---|---|---|---|
| `config_ads` | Boolean | `false` | `true` thì dùng chế độ Full ads |
| `<key placement>` | Boolean | `true` | Cờ bật/tắt từng placement. `_2f` đi theo cờ của placement chính |
| `interval_between_interstitial` | Long ms | `20000` | Interval giữa 2 inter |
| `time_close_native_full` | Long ms | `3000` | Thời gian chờ nút X ở native full Splash, Language, OBD |
| `time_close_native_full_after_inter` | Long ms | `5000` | Thời gian chờ nút X ở native full sau inter |
| `obd_full_auto_skip` | Long ms | `7000` | Thời gian tự chuyển trang ở OBD full |
| `splash_inter_timeout_ms` | Long ms | `25000` | Giữ như hiện có |

**Thay đổi so với hiện tại:**
- **Bỏ** `native_collapse_reload_sec`, vì native collapse không còn.
- **Đổi** `native_full_close_delay_sec` (giây) thành 2 field **ms** như bảng trên. Sheet ghi đơn vị là millisecond; để nhiều đơn vị lẫn lộn rất dễ nhầm.
- `config_ads` **mặc định là `false`**: mất mạng hoặc chưa fetch được thì coi như Normal, an toàn hơn.
- `interval` mặc định 20000, tức giá trị của Normal.

Tách `time_close` thành 2 field là quyết định của bạn: sheet chỉ có 1 key nhưng ghi 2 giá trị (3000 và 5000).

### 4.2. `AdConfig`

1. Parse các field mới. Giữ nguyên cách parse JSON bạn đang có.
2. Áp dụng file `TEST_FULL_ADS_VIET_TAY.md` đã gửi, **với 1 thay đổi**: không cần tập `NORMAL_ON` riêng nữa, dùng luôn `placement.normalOn` trong enum:
   ```kotlin
   fun isPlacementEnabled(p: AdPlacement): Boolean {
       if (!isFullAds && !p.normalOn) return false
       return flags[p.key] ?: true
   }
   fun canRequest(context: Context, p: AdPlacement): Boolean =
       isPlacementEnabled(p) && /* canRequestAds của UMP */
   ```
3. `isFullAds` = công tắc debug đè lên `remoteFullAds` (field `config_ads`), giống file test.
4. `interInterval`, `closeDelayFull`, `closeDelayAfterInter`, `obdAutoSkip`: đọc thẳng từ config, vì server đã gửi giá trị khác nhau cho mỗi nhóm.

**Lưu ý về interval:** thư viện chỉ nhận interval **một lần lúc init** (Bước 3). Vì vậy công tắc debug và config phải được nạp **trước** khi init. Thứ tự trong Splash là: nạp công tắc debug → chờ config → consent → init. Đổi chế độ thì app khởi động lại, đúng như file test đã làm.

### 4.3. Firebase Console (project của bạn)

1. Mở parameter `ads_config`. Giá trị mặc định là JSON **Normal** ở Phụ lục B.
2. Phần này tùy chọn, dùng để test đường đọc từ server:
   - Tạo condition `Paid users (test)` theo **User property** `test_user` = `paid`.
   - Thêm conditional value là JSON **Paid**.
   - Trong app, ở bản debug, có thêm lựa chọn `SERVER_PAID` trong công tắc. Chọn lựa chọn này thì app đặt user property `test_user = paid` qua Firebase Analytics, ép fetch lại config (`minimumFetchInterval = 0` ở debug), rồi khởi động lại. Chế độ lúc đó là `AUTO`, nên kết quả hoàn toàn do server quyết định.
   - User property có thể mất vài phút mới có hiệu lực với condition. Không thấy ngay thì đợi rồi mở lại app.
3. Publish.

**Điểm kiểm tra:**
- Cài mới: log `ADS MODE = NORMAL`.
- Công tắc `FORCE_FULL`: log `FULL`.
- Viết tạm một dòng log in ra `isPlacementEnabled` cho `INTER_HOME`: ra `false` ở Normal, `true` ở Full.
- Bản release: không có công tắc, log ra theo server.

**Commit:** `ads: ads_config schema v2 (Normal/Full), debug ads mode switch`

---

## Bước 5 – Lớp Utils bọc thư viện và chuyển từng loại quảng cáo

**Tại sao có lớp Utils:** các màn **không gọi thẳng thư viện**. Mọi thứ đi qua các lớp Utils, để:
- kiểm tra `AdConfig.canRequest()` ở **một chỗ**;
- bảo đảm callback điều hướng chạy **đúng 1 lần**;
- sau này đổi thư viện hay đổi cách làm thì chỉ sửa Utils, không sửa 20 màn.

Đây cũng là quy ước của Project Base (`utils/ads/*AdsUtils.kt`). **Trước khi viết mỗi Utils, mở file cùng tên trong Project Base đọc một lượt.** Viết lại theo kiểu của bạn, kèm các điểm sửa lỗi được ghi ở từng mục dưới đây.

Thứ tự chuyển: **5.2 Inter → 5.3 Splash → 5.4 Native → 5.5 Native full → 5.6 App Open → 5.7 Banner → 5.8 Reward.** Mỗi mục xong thì xóa phần tương ứng trong `AdsManager` cũ và commit.

### 5.1. Khung chung

Tạo package `core/ads/utils/`. Mọi Utils dùng 2 tiện ích sau.

**`once`: chặn chạy 2 lần**

```kotlin
fun once(block: () -> Unit): () -> Unit {
    val done = AtomicBoolean(false)
    return { if (done.compareAndSet(false, true)) block() }
}
```

**Vì sao cần:** báo cáo chỉ ra Project Base gọi điều hướng từ **cả** `onNextAction` **lẫn** `onAdClose`. Thư viện cũng gọi `onNextAction` ở một số nhánh skip. Bọc hàm `next` bằng `once` thì gọi bao nhiêu lần cũng chỉ chạy 1 lần.

**Cổng kiểm tra:** đầu mỗi hàm load/show đều có:

```kotlin
if (!AdConfig.canRequest(ctx, placement)) { /* skip: gọi next() hoặc ẩn khung */ ; return }
```

Truyền `canShowAds = AdConfig.isPlacementEnabled(placement)` vào config của thư viện. Thư viện có tham số `canShowAds`/`canReloadAds` trong mỗi config. Kiểm tra 2 lớp như vậy thì không lọt.

**Log lý do skip:** mỗi nhánh `return` đều có `Log.d("Ads", "skip ${p.key}: <lý do>")`. Sửa luôn mục K09 của audit cũ.

### 5.2. Inter thường – `InterAdsUtils`

**Đọc trước:**
- `InterstitialAdsHelper.kt` của thư viện: các hàm `getInstance(key)`, `setInterstitialAdConfig`, `requestInterAds`, `forceShowInterstitial`, callback `onNextAction`;
- `InterstitialAdConfig.kt`;
- `InterAdsUtils.kt` của Project Base.

**API của bạn:**

```kotlin
object InterAdsUtils {
    fun preload(activity: Activity, p: AdPlacement) { /* ... */ }
    fun show(
        activity: Activity, p: AdPlacement,
        nativeFullAfter: Boolean = false,   // true cho inter_home, inter_back
        next: () -> Unit,
    ) { /* ... */ }
}
```

**`preload`:**
1. Chạy cổng kiểm tra.
2. `InterstitialAdsHelper.getInstance(p.key)`.
3. `setInterstitialAdConfig(...)` với `idAds = p.unitId`, `idAdsPriority = p.priorityId`, `canShowAds`… Xem file config để biết đủ tham số.
4. `requestInterAds(...)`.

**`show`:**
1. `val go = once(next)`.
2. Cổng kiểm tra. Không được phép thì gọi `go()` rồi return.
3. Nếu `nativeFullAfter` thì bọc lại:
   ```kotlin
   val after = once {
       if (NativeFullAds.isReady(AdPlacement.NATIVE_FULL_AFTER_INTER))
           NativeFullDialog.show(activity, AdPlacement.NATIVE_FULL_AFTER_INTER, then = go)
       else go()
   }
   ```
4. `forceShowInterstitial(...)`. Nối **mọi** callback kết thúc về `after` (hoặc `go`): đóng ad, show lỗi, skip/`onNextAction`, không có ad.
5. Sau khi đóng: gọi lại `preload` cho lần sau, nếu thư viện không tự reload. Xem `InterAdsUtils.kt` của Project Base: mẫu có reload ở callback đóng.

**Interval:** thư viện tự tính interval từ lúc đóng inter, theo `AfAdConfig.intervalBetweenInterstitial` đã truyền ở Bước 3. **Không** tự viết thêm interval ở Utils, nếu không sẽ thành 2 lớp interval.

**Dialog loading:** thư viện tự hiện dialog (chờ khoảng 1,2s, delay 800ms). Không cần `AdLoadingOverlay` nữa.

**Chống bấm 2 lần:** thư viện có khóa fullscreen riêng (`AdmobManager`). Khi đã chuyển hết sang thư viện, khóa cũ `isFullscreenShowing` sẽ bị xóa. Trong lúc chuyển dở, nếu còn chỗ dùng khóa cũ thì đừng để 2 loại ad cùng hiện.

**Thay ở màn:** tạm thời chỉ thay **`inter_home`** (Home → các tính năng). Các placement inter khác gắn ở Bước 6.

**Điểm kiểm tra:**
- Ở chế độ `FORCE_FULL`, Home → Flashlight: dialog loading → inter → đóng → vào thẳng Flashlight.
- Bấm thật nhanh 2 lần: chỉ một ad, chỉ chuyển màn 1 lần.
- Vào tính năng khác trong vòng 15s: không có inter.
- `FORCE_NORMAL`: Home → Flashlight **không** có inter, vì `inter_home` OFF ở Normal.
- Bật chế độ máy bay: vào thẳng tính năng, không bị kẹt.
- Test 2 tầng: tạm đổi `inter_home_2f` trong flavor `appDebug` thành `ca-app-pub-3940256099942544/0000000000`. Log thấy tầng 1 lỗi, tầng 2 load được. Test xong đổi lại.

**Commit:** `ads: InterAdsUtils on library, migrate inter_home`

### 5.3. Splash – `SplashAdsFlow`

**Kịch bản Splash mới:**

| Placement | Normal | Full |
|---|---|---|
| `inter_splash` (+_2f) | ON | ON |
| `native_splash` (+_2f): native medium **dưới màn Splash** | OFF | ON |
| `native_full_splash` (+_2f): ngay sau `inter_splash` | OFF | ON |
| `banner_splash` | **Không còn** | **Không còn** |

**Đọc trước:**
- `InterstitialAdSplashHelper.kt`, `InterstitialAdSplashConfig.kt` của thư viện;
- `SplashActivity.kt` của Project Base: cách dùng `holdShow` / `releaseHoldShow` để chờ native Splash.

**Luồng:**

```
nạp công tắc debug → chờ config → consent → AdsInitializer.init →
  ├─ (Full) load native_splash vào khung dưới Splash
  ├─ preload native_language (Normal và Full đều ON)
  ├─ (Full) preload native_full_splash
  └─ inter_splash: timeOut = AdConfig.splashInterTimeout (25s)
        → đóng / lỗi / hết giờ → (Full, native full đã sẵn sàng) NativeFullDialog ngay trên Splash → next
                                 → còn lại → next
```

**Chi tiết:**
1. **Giữ dòng chữ** "This action may contain advertising" và biểu tượng loading trong layout Splash của bạn. Dialog của thư viện không có dòng này.
2. **Chờ native Splash trước rồi mới show inter** (chỉ ở Full). Cách làm giống Project Base: đặt `holdShow = true` trước khi request inter, rồi gọi `releaseHoldShow()` khi native Splash load xong (cộng thêm khoảng 2s cho người dùng nhìn thấy) **hoặc** sau tối đa 3s. Không có ý này thì inter sẽ che mất native Splash. Ở Normal không có native Splash, nên không hold.
3. **Điều hướng 1 lần:** `val next = once { navigateNext() }`. Mọi callback của helper Splash (`onNextAction`, đóng, lỗi) đều gọi `next`.
4. **Xóa:** khung banner Splash, `BANNER_WAIT_MS`, `CompletableDeferred bannerResult`, đoạn đệm inset riêng cho banner.
5. **Layout:** thêm `FrameLayout` rỗng id `nativeSplashContainer` ở đáy màn Splash. Shimmer và ad dùng kiểu `MEDIUM_148`, gắn lúc chạy (xem 5.4.1). Mặc định `gone`, chỉ hiện ở Full.
6. **`navigateNext()`:** giữ logic DataStore hiện có (LANGUAGE / INTRO / PERMISSION / DONE), giữ `startActivities` + `overridePendingTransition(0,0)`.

**Điểm kiểm tra:**
- Normal: Splash (dòng chữ + loading) → inter → Language. Không có native, không có native full.
- Full: native hiện ở đáy Splash → khoảng 2s sau mới có inter → đóng → native full Splash (X sau 3s) → Language.
- Chế độ máy bay: Splash chờ tối đa 25s rồi đi tiếp, không treo.
- Xoay màn ở Splash: không init 2 lần, không điều hướng 2 lần.

**Commit:** `ads: Splash on InterstitialAdSplashHelper + native_splash, remove banner_splash`

### 5.4. Native thường – `NativeAdsUtils`

**Đọc trước:**
- `NativeAdHelper.kt`, `NativeAdConfig.kt`, `AdmobNativeFactoryImpl.kt` (phần binder) của thư viện;
- `NativeAdsUtils.kt` của Project Base;
- layout mẫu `layout_native_ad_view_type1.xml` và `loading_native_ad_view_type1.xml` của thư viện.

#### 5.4.1. Layout: chia theo KIỂU thiết kế, không theo vị trí

Đã đối chiếu với Figma (trang "2. Phase 2 – Update Full Ads 17.11"). Thiết kế có **2 kiểu native thường**, cộng với native full và native dạng dòng trong danh sách. Tên kiểu dưới đây **đặt theo tên component trong Figma**, để nói chuyện với designer cho khớp:

| Kiểu | Component Figma | Bố cục | Kích thước media |
|---|---|---|---|
| `MEDIUM_180` | `Ad native_Medium` (bọc `ad_native_medium_bottomright_2`) | CTA **Install** full ngang ở **trên** → hàng icon + nhãn **Ad** + headline + "Sponsored", AdChoices bên phải → **media full ngang** ở dưới | 336 × **180** dp, bo góc 16 |
| `MEDIUM_148` | `ad_native_medium_bottomright_2` | Giống hệt `MEDIUM_180` | 336 × **148** dp, bo góc 16 |
| `SMALL` | `Native_small4_image_bottom` | CTA full ngang ở **trên** → 1 hàng: bên trái AdChoices, nhãn **Ad** + tên nhà quảng cáo, sao, body; bên phải là **media** | 170 × 120 dp, bo góc 12 |
| `ROW` | Dòng ad trong danh sách Select App | Giống một dòng của danh sách: icon, headline, mô tả, nút CTA nhỏ bên phải. **Không có media** | – |
| `FULL` | `Ad native_Full` | Media lớn chiếm phần trên, nút X ở góc, phía dưới là icon + Ad + headline + body, CTA **ở dưới** | Theo màn |

Frame thiết kế rộng **360px**, tức vẽ ở 1x, nên **px trong Figma = dp**. Nội dung ad rộng 336 = màn 360 trừ lề 12 mỗi bên.

**Kiểu nào dùng ở đâu** (đã kiểm tra từng màn):

| Placement | Màn | Kiểu |
|---|---|---|
| `native_splash` | Splash | `MEDIUM_148` |
| `native_language`, `native_language_select` | Language | **`MEDIUM_180`** |
| `native_obd1` … `native_obd4` | OBD | `MEDIUM_148` |
| `native_permission`, `native_permission_select` | Permission | `MEDIUM_148` |
| `native_custom` | Home | **`SMALL`** |
| `native_feature` | Flash Light, SOS, DJ Mode | `MEDIUM_148` |
| `native_feature` | ScreenLight | **Thiết kế chưa vẽ ad ở màn này.** Tạm dùng `MEDIUM_148` như Flash, hỏi lại designer |
| `native_all` | Flash Alert, Settings, Choose Language | `MEDIUM_148` |
| `native_card_select_app` | Select App | `ROW` |
| Mọi native full | Splash, sau inter, OBD | `FULL` |

Như vậy **mỗi placement chỉ có một kiểu**, không có placement nào đổi kiểu theo màn. `native_feature` ở ScreenLight là trường hợp duy nhất còn phải chờ thiết kế.

**Ràng buộc chung cho mọi layout.** Binder của thư viện **bắt buộc**:
- gốc là `NativeAdView`;
- headline là `TextView`;
- CTA là **`AppCompatButton`**;
- icon có id **`ad_app_icon`**;
- các id còn lại (body, media, AD label, rating, advertiser…) phải **đúng tên trong layout mẫu của thư viện**.

Cách làm: chép `layout_native_ad_view_type1.xml` của thư viện (hoặc `layout_native_fullscreen_view.xml` cho FULL), **giữ nguyên toàn bộ id**, rồi sắp xếp lại theo thiết kế. View nào kiểu đó không có (ví dụ `MEDIUM` không có sao đánh giá, `ROW` không có media) thì vẫn giữ id nhưng để `gone`, không xóa, vì binder tìm view theo id.

#### File layout cần làm

**Bản Paid** đúng y thiết kế Figma: nền trùng màu nền màn, không border, CTA ở trên.

**Bản Normal** chỉ cần cho kiểu được dùng bởi placement ON ở Normal, tức Language (`MEDIUM_180`), OBD và Permission (`MEDIUM_148`). Bản Normal **không** theo bố cục Figma, mà theo **bố cục của `layout_native_ad_view_type1.xml` trong thư viện: CTA ở dưới**.

| | Bản Normal | Bản Paid |
|---|---|---|
| Gốc | Chép `layout_native_ad_view_type1.xml` gần như nguyên bản | Chép cùng file đó, rồi sắp xếp lại theo Figma |
| Vị trí CTA | **Ở dưới cùng**, như layout mẫu | **Ở trên cùng**, như Figma |
| Thứ tự từ trên xuống | Hàng icon + nhãn Ad + headline (+ AdChoices) → media → **CTA** | **CTA** → hàng icon + nhãn Ad + headline (+ AdChoices) → media |
| Nền | **Khác** nền màn | Trùng nền màn |
| Border | **Có** | Không |
| Media | 336 × 180 (Language) hoặc 336 × 148 (OBD, Permission) | Như Normal |

**Làm bản Normal:**
1. Chép `layout_native_ad_view_type1.xml` của thư viện thành `native_medium_180_normal.xml` và `native_medium_148_normal.xml`.
2. **Giữ nguyên thứ tự view và toàn bộ id.** Chỉ chỉnh:
   - chiều cao MediaView: 180dp hoặc 148dp;
   - chiều rộng nội dung: lề 12dp hai bên, giống bản Paid, để khung không nhảy chiều rộng khi đổi chế độ;
   - nền và border theo checklist (nền khác màu màn, viền mảnh);
   - nhãn Ad rõ, title có `maxLines` + `ellipsize="end"`, AdChoices nằm trong khung.
3. Shimmer `shimmer_medium_180_normal.xml` / `shimmer_medium_148_normal.xml`: cũng **CTA ở dưới**, cùng chiều cao tổng với layout ad. Có thể chép `loading_native_ad_view_type1.xml` của thư viện rồi chỉnh chiều cao.

Mở layout mẫu của thư viện xem trước: nếu nó đã có nền và border sẵn thì chỉ cần đổi màu cho hợp app. Media 336 × 148 và 336 × 180 đều đạt luật MediaView ≥ 120dp.

| File | Dùng khi |
|---|---|
| `native_medium_180_paid.xml` + `shimmer_medium_180_paid.xml` | Language, Full ads |
| `native_medium_180_normal.xml` + `shimmer_medium_180_normal.xml` | Language, Normal |
| `native_medium_148_paid.xml` + `shimmer_medium_148_paid.xml` | Splash, OBD, Permission, Flash, Flash Alert, Settings, Choose Language, Full ads |
| `native_medium_148_normal.xml` + `shimmer_medium_148_normal.xml` | OBD, Permission, Normal |
| `native_small_paid.xml` + `shimmer_small_paid.xml` | Home (chỉ Full ads) |
| `native_row_paid.xml` + `shimmer_row_paid.xml` | Select App (chỉ Full ads) |
| `native_full_paid.xml` | Native full (chỉ Full ads) |

**Vì sao MEDIUM 180 và 148 là 2 file riêng?** Thư viện nhận layout qua `layoutId` rồi tự inflate, nên không có chỗ để chỉnh chiều cao media cho từng lần dùng. Hai file chỉ khác nhau đúng một dòng `layout_height` của MediaView, cộng thêm shimmer tương ứng. Để không phải sửa 2 nơi khi thiết kế đổi, đưa các kích thước chung (lề 12, bo góc 16, chiều cao CTA, cỡ chữ) vào `dimens.xml` và `styles.xml`, các file cùng dùng.

#### Gắn vào code

```kotlin
enum class NativeLayout(
    @LayoutRes val normal: Int?, @LayoutRes val normalShimmer: Int?,
    @LayoutRes val paid: Int, @LayoutRes val paidShimmer: Int,
) {
    MEDIUM_180(R.layout.native_medium_180_normal, R.layout.shimmer_medium_180_normal,
               R.layout.native_medium_180_paid, R.layout.shimmer_medium_180_paid),
    MEDIUM_148(R.layout.native_medium_148_normal, R.layout.shimmer_medium_148_normal,
               R.layout.native_medium_148_paid, R.layout.shimmer_medium_148_paid),
    SMALL(null, null, R.layout.native_small_paid, R.layout.shimmer_small_paid),
    ROW(null, null, R.layout.native_row_paid, R.layout.shimmer_row_paid),
    FULL(null, null, R.layout.native_full_paid, R.layout.shimmer_full_paid),
}

fun NativeLayout.layout() = if (AdConfig.isFullAds) paid else (normal ?: paid)
fun NativeLayout.shimmer() = if (AdConfig.isFullAds) paidShimmer else (normalShimmer ?: paidShimmer)
```

Trong `AdPlacement` (Bước 2.2), các placement native có thêm thuộc tính `layout: NativeLayout?`. Placement không phải native thì để `null`.

`replace` (Language select, Permission select) luôn dùng **cùng kiểu** với ad cũ, để khung không bị nhảy kích thước khi đổi ad.

Theo thiết kế hiện tại, không placement nào đổi kiểu theo màn. Tham số `layout` của `bind` (5.4.2) chỉ để dự phòng nếu sau này thiết kế đổi.

**Shimmer gắn lúc chạy, không `include` cứng trong XML.** Kích thước shimmer khác nhau giữa các kiểu và giữa Normal/Paid, nên trong layout màn chỉ để một `FrameLayout` rỗng làm khung (id ví dụ `nativeContainer`). `NativeAdsUtils.bind` inflate đúng shimmer vào khung rồi truyền view đó cho `setShimmerLayoutView`. Inflate trong `onCreate` vẫn là hiện ngay từ khung hình đầu tiên.

**Không xóa ngay** `native_ad_medium.xml` cũ. Xóa ở Bước 8, khi không còn chỗ nào dùng.

#### 5.4.2. API của bạn

```kotlin
object NativeAdsUtils {
    // Tải trước, dùng cho màn kế tiếp (Splash tải sẵn cho Language, Language tải sẵn cho OBD)
    fun preload(activity: Activity, p: AdPlacement)
    // Gắn vào khung tại màn đích: có ad đã tải sẵn thì hiện ngay, chưa có thì request
    // kiểu mặc định lấy từ p.layout; truyền kiểu khác khi một placement dùng kiểu khác nhau theo màn
    fun bind(activity: AppCompatActivity, p: AdPlacement, container: FrameLayout, layout: NativeLayout = p.layout!!)
    // Thay ad trong cùng khung: Language select, Permission select (cùng kiểu với ad cũ)
    fun replace(activity: AppCompatActivity, from: AdPlacement, to: AdPlacement, container: FrameLayout)
    fun destroy(p: AdPlacement)
}
```

**Lưu trữ:** dùng `Map<AdPlacement, NativeAdHelper>` để giữ các helper đã preload.

**`preload`:** `NativeAdConfig` cần `layoutId` ngay lúc tạo. Vì vậy preload dùng `p.layout!!.layout()`. Chế độ Normal/Full đã cố định từ Splash (đổi chế độ thì app khởi động lại), nên layout lúc preload luôn khớp lúc bind. Nếu màn đích dùng kiểu khác với `p.layout` thì đừng preload placement đó, cứ để `bind` tự request.

**`bind`:**
1. Cổng kiểm tra. Không được phép thì `container.isVisible = false` rồi return.
2. Lấy helper đã preload, hoặc tạo mới bằng `NativeAdConfig(idAds = p.unitId, idAdsPriority = p.priorityId, layoutId = layout.layout(), adPlacement = p.key, canShowAds = true, canReloadAds = false)`. Tên và thứ tự tham số xem trong `NativeAdConfig.kt`.
3. Inflate `layout.shimmer()` vào `container`, rồi `setNativeContentView(container)`, `setShimmerLayoutView(<view shimmer vừa inflate>)`.
4. Nếu đã Loaded thì `requestAds(NativeAdParam.Ready)`, còn lại thì `requestAds(NativeAdParam.Request)`.
5. Theo dõi state của helper: Fail ở **cả 2 tầng** thì **ẩn khung** (sửa luôn N13 của audit cũ).
6. Helper gắn với lifecycle của Activity. Khi Activity hủy thì gọi `destroy()`, đừng chỉ gán `null` như ví dụ trong Setup Ads.docx.

**`replace` (sửa luôn N10/N14 của audit cũ):**
1. Tạo helper mới cho `to`, **giữ ad cũ trên màn** cho tới khi ad mới Loaded.
2. Ad mới về thì gắn vào khung, **rồi mới** `destroy()` helper cũ.
3. Mới load mà người dùng lại chọn tiếp: helper đang load dở phải bị hủy (`destroy()`), không để nó gắn vào khung sau đó.
4. Chỉ `replace` **ở lần chọn đầu tiên** (biến `replaced` trong màn). Các lần chọn sau giữ nguyên ad.

**Điểm kiểm tra (gắn thử ở Language):**
- Mở Language: native hiện ngay, không có shimmer lâu, vì Splash đã tải sẵn.
- Chọn ngôn ngữ: ad đổi **đúng 1 lần**. Chọn tiếp: ad không đổi nữa.
- Normal: layout normal (CTA ở dưới, nền khác màu, có border). `FORCE_FULL`: layout paid (CTA ở trên, nền trùng màu, không border).
- Cả 2 tầng lỗi (đổi cả 2 ID thành ID sai): khung biến mất, không để trống.

**Commit:** `ads: NativeAdsUtils + normal/paid layouts, migrate Language`

### 5.5. Native full – Splash, sau inter, OBD

Thư viện **không có** host cho native full. Làm theo cách của Project Base: **không dùng Activity riêng**. Native full luôn hiện **ngay trong màn đang mở**:

| Nơi | Host | Cách làm |
|---|---|---|
| OBD (`native_obd12_full`, `obd23`, `obd34`) | **Một trang trong ViewPager** của OBD (`NativeFullPageFragment`) | Giống hệt Project Base: chèn trang khi ad đã Loaded (5.5.3) |
| `native_full_splash` (sau `inter_splash`) | **`NativeFullDialog`** hiện ngay trên Splash | Mới (5.5.4) |
| `native_full_after_inter` (sau `inter_home` / `inter_back`) | **`NativeFullDialog`** hiện ngay trên màn đang mở | Mới (5.5.4) |

**Vì sao vẫn cần `NativeFullDialog`?** Project Base chỉ có native full ở OBD, không có native full sau inter Splash hay sau inter Home. Sheet Flashlight thì có cả hai. Thay vì một Activity riêng, dùng một **DialogFragment toàn màn**, gọi được từ bất kỳ màn nào, cùng cách gắn ad với trang OBD.

**Xóa** `NativeFullActivity` (cả khai báo trong `AndroidManifest.xml`) sau khi `NativeFullDialog` chạy được.

#### 5.5.1. `NativeFullAds` (kho native full)

```kotlin
object NativeFullAds {
    fun preload(activity: Activity, p: AdPlacement)     // NativeAdHelper với layout full
    fun isReady(p: AdPlacement): Boolean                 // đã Loaded và AdConfig vẫn cho phép
    fun bind(activity: AppCompatActivity, p: AdPlacement, container: FrameLayout)
}
```

- `isReady` **kiểm tra lại** `AdConfig.canRequest` (sửa F05/K05 của audit cũ).
- Layout: kiểu `FULL` (5.4.1), file `native_full_paid.xml` chép từ `layout_native_fullscreen_view.xml` của thư viện. Theo sheet, mọi native full đều OFF ở Normal, nên chỉ cần bản Paid.

#### 5.5.2. Thời gian nút X

| Nơi | Giá trị |
|---|---|
| `native_full_splash`, Language, OBD | `AdConfig.closeDelayFull` (3000 ms) |
| `native_full_after_inter` | `AdConfig.closeDelayAfterInter` (5000 ms) |

Truyền giá trị qua argument của Fragment (trang OBD hoặc `NativeFullDialog`), đơn vị **ms**. Giữ `coerceAtMost(15000)`. Cách hiểu `-1` và `0` giữ nguyên như hiện tại.

#### 5.5.3. OBD: 4 trang + 3 trang full + auto skip

Kịch bản OBD mới:

| Trang | Native dưới | Normal | Full |
|---|---|---|---|
| OBD1 | `native_obd1` (+_2f) | ON | ON |
| full 1–2 | `native_obd12_full` (+_2f) | OFF | ON |
| OBD2 | `native_obd2` (+_2f) | OFF | ON |
| full 2–3 | `native_obd23_full` (+_2f) | OFF | ON |
| OBD3 | `native_obd3` (+_2f) | ON | ON |
| full 3–4 | `native_obd34_full` (+_2f) | OFF | ON |
| OBD4 | `native_obd4` (+_2f) | ON | ON |
| Get Started | `inter_start` (+_2f) | OFF | ON |

**Chèn trang full theo cách của Project Base:**
- **Chỉ chèn trang full khi ad đã Loaded** và người dùng chưa đi qua vị trí đó.
- Ở Language, sau khi chọn ngôn ngữ (lúc vào từ Splash), preload `native_obd1` và `native_obd12_full`.
- Ở OBD, mỗi khi sang trang mới thì preload trang full kế tiếp.
- Khi helper báo Loaded, nếu người dùng **chưa** tới vị trí chèn thì thêm trang vào `List<ObdPage>` rồi gọi `notifyItemInserted`.

Cách này tốt hơn việc chèn sẵn trang rồi bỏ qua khi lỗi: không bao giờ có trang trống.

**Auto skip 7s** (trong `NativeFullPageFragment`, chỉ cho OBD):

```kotlin
private var skipJob: Job? = null
override fun onResume() {
    super.onResume()
    skipJob = viewLifecycleOwner.lifecycleScope.launch {
        delay(AdConfig.obdAutoSkip)        // 7000
        (activity as? OnboardingActivity)?.goNextFrom(this@NativeFullPageFragment)
    }
}
override fun onPause() { skipJob?.cancel(); super.onPause() }
```

- Hủy trong `onPause` để khi người dùng vuốt đi, ra nền hay bấm X thì không bị nhảy trang 2 lần.
- `goNextFrom(fragment)`: chỉ chuyển trang nếu fragment đó **vẫn là trang đang hiện**. Kiểm tra để tránh nhảy nhầm.

**Native dưới OBD:** thêm khung cho trang 2 và trang 4 (`native_obd2`, `native_obd4`), đều dùng `NativeAdsUtils.bind`. Trạng thái từng khung theo `SlotState` như A4 của audit cũ, hoặc theo state của helper.

**`inter_start`:** nút Get Started ở OBD4 → `InterAdsUtils.show(this, INTER_START) { completeOnboarding() }`. Preload lúc vào trang 4.

**Điểm kiểm tra:**
- Normal: OBD1 (native) → OBD2 (không native) → OBD3 (native) → OBD4 (native) → Get Started không có inter. Không có trang full nào.
- Full: đủ 7 trang. Trang full có X sau 3s và tự sang trang sau 7s nếu không làm gì. Vuốt tay trước 7s thì không bị nhảy thêm trang.
- Full, chế độ máy bay: không có trang full nào chen vào, không có trang trống.
- Get Started ở Full: inter → Permission.

**Commit:** `ads: native full via library, OBD 4 pages + 3 full + auto skip, inter_start`

#### 5.5.4. `NativeFullDialog` – native full trên màn đang mở

**Dùng cho:** `native_full_splash` (trên Splash, sau `inter_splash`) và `native_full_after_inter` (sau `inter_home` / `inter_back`).

**Cấu trúc:**
- `DialogFragment` với theme **toàn màn**: không có khung dialog, nền đặc, phủ cả status bar và navigation bar. Nền phải đặc để không lộ màn bên dưới.
- Layout `dialog_native_full.xml`: một `FrameLayout` làm khung ad phủ toàn màn, cộng nút X ở góc trên. Nút X để `gone`, hiện sau thời gian chờ theo 5.5.2.
- Argument: `placement` (key) và `closeDelayMs`.

**API:**

```kotlin
object NativeFullDialog {
    fun show(activity: FragmentActivity, p: AdPlacement, then: () -> Unit) {
        if (!NativeFullAds.isReady(p) || activity.isFinishing) { then(); return }
        /* tạo dialog, gắn argument, đăng ký kết quả "closed" rồi show(supportFragmentManager, TAG) */
    }
}
```

**Trong dialog:**
1. `onViewCreated`: `NativeFullAds.bind(requireActivity(), p, binding.adContainer)`. Hẹn giờ hiện nút X theo `closeDelayMs`, đúng cách hiểu -1 / 0 / N như cũ. Nếu dùng coroutine thì hủy trong `onDestroyView`.
2. Bấm X → `dismiss()` → báo kết quả về màn đã mở dialog → màn đó gọi `then()`. Ví dụ: Splash thì `navigateNext()`; Home thì mở màn tính năng; màn tính năng (`inter_back`) thì `finish()`.
3. **Nút Back:** đặt `isCancelable = false`. Back chỉ được xử lý giống X, và **chỉ khi nút X đã hiện**. Như vậy người dùng không thoát sớm hơn thời gian chờ.

**Báo kết quả về màn bằng Fragment Result API**, không truyền thẳng lambda `then` vào dialog. Lý do: khi xoay màn, dialog được Android tạo lại, còn lambda thì mất, dẫn tới bấm X mà không đi tiếp.

Ở màn mở dialog:

```kotlin
supportFragmentManager.setFragmentResultListener(NativeFullDialog.RESULT_KEY, this) { _, _ -> then() }
```

Trong dialog, khi đóng:

```kotlin
parentFragmentManager.setFragmentResult(RESULT_KEY, bundleOf())
```

Nếu app khóa màn hình dọc thì đơn giản hơn, nhưng vẫn nên làm theo cách này cho chắc.

**App Open:** dialog không phải Activity, nên `listClassInValid` không chặn được. Khi dialog hiện thì gọi `setDisableAppResumeOnScreen()`, khi đóng thì gọi `setEnableAppResumeOnScreen()`, giống trang full ở OBD (5.6).

**Điểm kiểm tra:**
- Full: Splash → inter → đóng → native full ngay trên Splash, X sau 3s → bấm X → Language.
- Full: Home → Flashlight → inter → đóng → native full trên Home, X sau 5s → bấm X → vào Flashlight.
- Bấm Back trước khi X hiện: không có tác dụng. Sau khi X hiện: giống bấm X.
- Đang hiện native full, ra nền rồi quay lại: không có App Open.
- Xoay màn khi dialog đang hiện: dialog vẫn còn, bấm X vẫn đi tiếp đúng.
- Native full chưa tải được: đóng inter là đi tiếp luôn, không có màn trống.

**Commit:** `ads: NativeFullDialog for splash/after-inter, remove NativeFullActivity`

### 5.6. App Open resume

**Đọc trước:**
- `AppResumeAdHelper.kt`, `AppResumeAdConfig.kt` của thư viện: các hàm `requestAppOpenResume()`, `listClassInValid`, `setDisableAppResumeByClickAction`, `setDisableAppResumeOnScreen` / `setEnableAppResumeOnScreen`, `destroyAds`;
- `App.kt` của Project Base.

**Làm:**
1. Trong `App.onCreate`, tạo **một** `AppResumeAdHelper(application, ProcessLifecycleOwner.get(), AppResumeAdConfig(...))`. Các tham số chính:
   - ID = `APP_OPEN_RESUME.unitId`;
   - `canShowAds = AdConfig.isPlacementEnabled(APP_OPEN_RESUME)`. **Không** ghi cứng `true` như Project Base;
   - danh sách màn loại trừ (`listClassInValid`): `SplashActivity`, `AdActivity` của Google. Native full không còn là Activity: trang OBD và `NativeFullDialog` tự tắt/bật App Open (xem 5.5.4).
2. Gọi `requestAppOpenResume()` **sau khi** init xong và đã qua Splash, tức ở Home, giống `MainActivity` của Project Base.
3. **Nối 3 cơ chế đã có của bạn vào API của thư viện:**

| Cơ chế cũ | Nối sang thư viện |
|---|---|
| `startOutsideApp` (mở Cài đặt, chọn ảnh, link ngoài) | Gọi `setDisableAppResumeByClickAction()` trước khi `startActivity` |
| `blockedByScreen` khi đang ở trang OBD full | Trong `onPageSelected`: trang full thì `setDisableAppResumeOnScreen()`, trang thường thì `setEnableAppResumeOnScreen()`. `onDestroy` của OBD thì bật lại |
| Đang có inter/reward | Thư viện tự chặn bằng khóa fullscreen của nó |

4. **Xóa** `AppOpenManager.kt` và dòng đăng ký nó trong `App`. Chỉ được còn **một** bộ theo dõi lifecycle.

**Lưu ý:** báo cáo nói thư viện kích hoạt ở `onActivityStarted`, tức có thể chạy cả khi chuyển giữa 2 Activity trong app. Phải test kỹ chuyển màn nội bộ.

**Điểm kiểm tra:**
- Ở Home, bấm Home rồi mở lại: có App Open.
- Đang ở trang OBD full, ra nền rồi về: **không** có App Open.
- Mở Cài đặt từ màn Permission rồi quay lại: không có App Open.
- Chuyển giữa các màn trong app: **không** có App Open chen vào.
- Đang xem inter, bấm Home rồi mở lại: không có App Open đè lên.

**Commit:** `ads: app open resume via AppResumeAdHelper, remove AppOpenManager`

### 5.7. Banner collapsible – LED và Edge

**Đọc trước:**
- `BannerAdHelper.kt`, `BannerAdConfig.kt`, `AdmobExtension.kt` (`BannerCollapsibleGravity`) của thư viện;
- `BannerAdsUtils.kt` của Project Base;
- layout `layout_banner_control` của thư viện, mà Setup Ads.docx bảo `include`.

**Làm:**
1. `BannerAdsUtils.load(activity, BANNER_COLLAP_EDIT, container)`:
   - cổng kiểm tra;
   - `BannerAdConfig(... collapsibleGravity = BannerCollapsibleGravity.BOTTOM ...)`;
   - bind view;
   - `requestAds(BannerAdParam.Request)`;
   - lỗi thì ẩn khung.
2. **Layout LED và Edge:**
   - nội dung cuộn phía trên;
   - `include layout_banner_control` neo ở đáy;
   - đệm `paddingBottom` theo thanh điều hướng (edge-to-edge) như bạn đã làm với banner cũ.
3. **Xóa ở Edge:** `collapseWrapper`, `btnCloseCollapse`, `collapseSlot`, `loadNativeCollapse`, `native_ad_collapse.xml`, `native_loading_collapse.xml`. Ở LED: xóa khung `native_custom`.

**Lưu ý:** banner collapsible là cơ chế của AdMob. Ad có thể mở rộng rồi tự có nút thu gọn, hoặc không, tùy creative và nguồn. Đây **không** phải nút X tự viết như native collapse cũ.

**Điểm kiểm tra:**
- Full: LED và Edge có banner ở đáy. Lần đầu có thể bung to rồi thu gọn được.
- Normal: **không có** banner (OFF).
- Banner không bị thanh điều hướng che.

**Commit:** `ads: banner_collap_edit on LED and Edge, remove native_collapse`

### 5.8. Reward + Edge theo thiết kế mới

**Đọc trước:**
- `RewardAdHelper.kt`, `RewardAdConfig.kt`, `RewardAdShowCallBack.kt` của thư viện;
- `RewardAdsUtils.kt` của Project Base. **Lưu ý:** mẫu gọi action cả khi show lỗi, đây là chỗ cần làm khác.

**Luồng Edge:**

```
Apply cuối màn → InterAdsUtils.show(INTER_APPLY) → mở popup Choose Display Mode
Popup: Apply → RewardAdsUtils.show(REWARD_FUNCTION) → áp dụng chế độ → màn Preview (Set Wallpaper)
         Cancel → đóng popup
```

**`RewardAdsUtils.show(activity, p, onFinish: (rewarded: Boolean) -> Unit)`:**
1. `val done = once { r: Boolean -> onFinish(r) }`. Viết thêm một biến thể của `once` nhận tham số.
2. Cổng kiểm tra không cho phép → `done(false)`.
3. `forceShowRewardAd(...)`:
   - `onUserEarnedReward` → đặt `earned = true`;
   - `onAdClose` → `done(earned)`;
   - `onAdFailedToShow`, không fill → `done(false)`.
4. Theo sheet, không fill thì **đi tiếp**. Vì đã bỏ khóa style, Edge gọi `onFinish` thì **luôn áp dụng**, không phân biệt `rewarded`. Giữ tham số `rewarded` cho các chỗ khác sau này.

**Đổi UI sau khi ad đóng:** áp dụng chế độ và mở Preview **trong `onFinish`**, tức là sau khi ad đã đóng, không làm trong `onUserEarnedReward`.

**Bỏ khóa style:** xóa
- `AdUnlockRepository`, `EdgeUnlock`;
- badge AD trên item border/run style;
- `FREE_COUNT`;
- key DataStore `border:*` / `run:*`;
- hàm `unlockWithReward`.

Badge AD trên **nút Apply của popup** thì **giữ lại**: đó là dấu hiệu nhận biết reward bắt buộc theo checklist. Badge hiện theo `AdConfig.isPlacementEnabled(REWARD_FUNCTION)`.

**Điểm kiểm tra:**
- Normal: Apply cuối màn → **không** có inter → popup → Apply (badge AD) → reward → Preview.
- Full: Apply → inter → popup → Apply → reward → Preview. Đây là 2 ad liền nhau, đúng theo kịch bản cho paid.
- Chế độ máy bay: Apply → popup → Apply → vào Preview luôn, không bị chặn.
- Đóng reward sớm: vẫn vào Preview.

**Commit:** `ads: Edge flow inter_apply + reward_function, remove style lock`

---

## Bước 6 – Gắn placement theo từng màn

**Tại sao:** đến đây đã có đủ Utils. Bước này đi qua từng màn, gắn đúng placement theo sheet và **xóa những gì sheet đã bỏ**.

### 6.1. Bảng việc theo màn

| Màn | Thêm / đổi | Xóa |
|---|---|---|
| **Splash** | Đã xong ở 5.3 | `banner_splash` (xong ở 5.3) |
| **Language** (mở lần đầu) | `native_language` → `replace` sang `native_language_select` khi chọn (5.4) | – |
| **Choose Language** (vào từ Settings) | `native_all` ở cuối nội dung | – |
| **OBD** | Đã xong ở 5.5 | – |
| **Permission** | `native_permission`. Khi người dùng **bật được một quyền** thì `replace` sang `native_permission_select`, chỉ lần đầu | – |
| **Home** | `inter_home` (5.2), `native_custom` giữa hàng Flash/Flash Alert và card Screenlight | `banner_all` |
| **Flash** (Flash Light, SOS Light, DJ Mode) | `native_feature` dưới nút bật/tắt | `native_custom`, `banner_all` |
| **ScreenLight** | `native_feature` dưới khung Color. `inter_play` khi bấm icon phóng to | `native_custom`, `banner_all` |
| **LED** | Banner collapsible (5.7). `inter_play` khi bấm icon phóng to | `native_custom`, `banner_all` |
| **Play LED / Play ScreenLight** | Không có quảng cáo | `inter_back` khi bấm Cancel (kiểu cũ) |
| **Flash Alert** | `native_all` cuối nội dung. `inter_click` khi bấm Incoming Calls / SMS / Notification | `banner_all` |
| **Select App** (của Flash Alert) | `native_card_select_app`: chèn native vào danh sách, sau item thứ 4 | – |
| **Alert Detail** | `inter_back` khi back về (xem 6.2) | `banner_all` |
| **Edge** | Đã xong ở 5.7 và 5.8 | Native collapse, khóa style |
| **Camera** | Không có quảng cáo riêng (vào qua `inter_home`) | `banner_all` |
| **Settings** | `native_all` cuối nội dung. `inter_setting` khi bấm option **Language** | – |
| **Mọi màn tính năng** | `inter_back` khi back **về Home** | – |

**Phân biệt Language và Choose Language:** cùng một class. Dùng extra `fromSplash` (hoặc tên bạn đang dùng): `true` là luồng mở lần đầu (`native_language`), `false` là vào từ Settings (`native_all`).

### 6.2. `inter_back` – back về Home

Sheet ghi: "User back về home → show ads inter, interval". Các màn tính năng mở từ Home: Flashlight, ScreenLight, LED, Flash Alert, Edge, Camera, Settings…

Cách làm gọn: viết một hàm mở rộng dùng chung.

```kotlin
fun AppCompatActivity.backToHomeWithInter() {
    InterAdsUtils.show(this, AdPlacement.INTER_BACK, nativeFullAfter = true) { finish() }
}
```

Trong mỗi màn tính năng, ở `onBackPressedDispatcher` và nút back trên toolbar, gọi `backToHomeWithInter()`.

**Chỉ áp dụng cho màn mà back thì về thẳng Home.** Màn con (Alert Detail → Flash Alert, Select App → Flash Alert) back thì về màn cha, **không** có inter. Nếu không, người dùng sẽ gặp inter 2 lần trên cùng một đường về.

Ở Normal, `inter_back` **ON** (interval 20s) mà không có `native_full_after_inter` (OFF). `InterAdsUtils` đã tự kiểm tra `isReady`, nên không cần xử lý riêng.

### 6.3. `native_card_select_app` – native trong RecyclerView

**Đọc trước:**
- `AdmobNativeAdAdapter.kt`, `NativeAdapterConfig.kt` của thư viện;
- `TestNativeActivity.kt` của Project Base: lưới 2 cột, chèn từ vị trí 0, mỗi 4 item, có lặp lại.

**Làm:**
- Bọc `AppAdapter` hiện có bằng `AdmobNativeAdAdapter` qua `NativeAdapterConfig.Builder`.
- Vị trí chèn = **4**, tức sau 4 item, chỉ số 0–3. **Không lặp lại**, vì sheet chỉ nói "sau item thứ 4".
- Layout dòng ad: kiểu `ROW` (5.4.1), giống một dòng của danh sách, không có media, file `native_row_paid.xml` chép từ layout mẫu của thư viện, cao bằng một dòng app trong thiết kế. Theo sheet thì placement này OFF ở Normal nên chỉ cần bản Paid.
- Danh sách **ít hơn 4 app**: không chèn ad. Phải test trường hợp này.
- Báo cáo có cảnh báo vị trí chèn tính theo **chỉ số của adapter**. Kiểm tra click vào app ở vị trí sau ad vẫn mở đúng app, không bị lệch 1.

### 6.4. Dọn `AdPlacement`

Xóa các entry có ghi chú `// TODO xóa ở Bước 6`: `BANNER_ALL`, `BANNER_SPLASH`, `NATIVE_COLLAPSE`… Dùng **Find in Files** để chắc không còn chỗ nào dùng.

**Điểm kiểm tra:** chạy cả 2 chế độ, đi qua đủ các màn, đối chiếu với **Phụ lục A**. Mỗi ô trong cột Normal/Full phải khớp.

**Commit:** chia thành vài commit theo nhóm màn. Ví dụ `ads: home/flash/screenlight placements`, `ads: flash alert, select app list ad`, `ads: inter_back to home`, `ads: settings, choose language`.

---

## Bước 7 – Doanh thu và tracking

**Tại sao:** thư viện đã gắn `OnPaidEventListener` vào mọi ad và gửi sự kiện `admob_revenue` về Firebase, Adjust, Meta. Nếu `AdRevenueTracker` của bạn vẫn gắn listener lên cùng ad thì sẽ **đè mất listener của thư viện** hoặc **ghi doanh thu 2 lần**.

**Làm:**
1. Xóa `AdRevenueTracker.kt` và mọi chỗ gọi nó.
2. Muốn xem doanh thu khi debug thì đọc log của thư viện, hoặc dùng Firebase **DebugView**:
   ```
   adb shell setprop debug.firebase.analytics.app <applicationId của bạn>
   ```
   Mở Firebase Console → Analytics → DebugView, thấy sự kiện `admob_revenue` kèm placement và giá trị. Ad test có thể báo giá trị bằng 0, điều đó bình thường.
3. Adjust: trong log SANDBOX có dòng gửi ad revenue. Nếu có quyền vào dashboard Adjust thì xem ở **Testing Console**.

**Điểm kiểm tra:** mỗi lần ad hiện thì có **đúng 1** sự kiện `admob_revenue` trong DebugView.

**Commit:** `ads: rely on library revenue tracking, remove AdRevenueTracker`

---

## Bước 8 – Xóa code cũ, cập nhật tài liệu

**Tại sao:** code cũ còn sót lại thì lần sau sẽ có người gọi nhầm, lại thành 2 bộ chạy song song.

### 8.1. Danh sách xóa

Xóa từng file. Sau mỗi file thì Rebuild. Lỗi biên dịch nào hiện ra chính là chỗ còn dùng code cũ, cần chuyển sang Utils.

| File / phần | Đã được thay bởi |
|---|---|
| `AdsManager.kt` | Các lớp `XxxAdsUtils` |
| `AppOpenManager.kt` | `AppResumeAdHelper` (5.6) |
| `ConsentManager.kt` (của app) | `ConsentManager` của thư viện (Bước 3) |
| `NativeAdBinder.kt` | Binder của thư viện |
| `AdLoadingOverlay.kt`, `view_ad_loading.xml` | Dialog của thư viện |
| `AdRevenueTracker.kt` | Tracking của thư viện (Bước 7) |
| `native_ad_medium.xml`, `native_loading_medium.xml` cũ, `native_ad_full.xml` cũ | Layout normal/paid mới |
| Khóa `isFullscreenShowing`, `tryLockFullscreen`, `releaseFullscreenLock` | Khóa của thư viện |
| `AdUnlockRepository`, `EdgeUnlock` | Bỏ hẳn (5.8) |
| `NativeFullActivity` + khai báo trong manifest | `NativeFullDialog` (5.5.4) |
| `view_banner_loading.xml`, khung banner trong layout | Không còn banner thường |
| `SampleActivity.kt` trong module `ads` (nếu không dùng) | Không đăng ký trong manifest, có thể để nguyên |

Cuối cùng, tìm trong toàn project (`Ctrl+Shift+F`):
- `MobileAds.` → chỉ được còn trong module `ads`;
- `InterstitialAd.load`, `AdLoader.Builder`, `AppOpenAd.load` → chỉ còn trong module `ads`;
- `setOnPaidEventListener` → chỉ còn trong module `ads`.

### 8.2. Cập nhật tài liệu

1. **File luật** (doc "Luật đặt quảng cáo AdMob – App Flashlight"):
   - thêm mục **Normal và Paid** cùng nguyên tắc "Normal theo checklist, Paid theo kịch bản";
   - thay bảng placement bằng **Phụ lục A**;
   - đổi Banner thành banner collapsible;
   - bỏ native collapse và khóa style;
   - interval 20s/15s, X 3s/5s, auto skip 7s.
2. **Chạy lại audit:**
   - dùng lại prompt audit trước đây với file luật mới;
   - thêm một dòng vào prompt: "Kiểm tra theo **2 chế độ**: Normal phải đạt checklist; Full chỉ đối chiếu với kịch bản, không đánh fail theo policy những điểm mà kịch bản yêu cầu khác (nền trùng màu, không border, CTA trên, 2 ad liền nhau ở Edge)".

**Commit:** `ads: remove legacy ads code`, `docs: rules v2 Normal/Paid`

---

## Bước 9 – Ma trận test cuối

Chạy **2 lượt**: một lượt `FORCE_NORMAL`, một lượt `FORCE_FULL`. Mỗi lượt đều **gỡ app rồi cài lại**, để luồng Language, OBD, Permission chạy từ đầu.

| # | Kiểm tra | Normal | Full |
|---|---|---|---|
| 1 | Splash | inter, không có native | native → inter → native full (X 3s) |
| 2 | Language | native, đổi 1 lần khi chọn | như Normal, layout paid |
| 3 | OBD | native ở trang 1, 3, 4 | native ở 4 trang + 3 trang full (X 3s, tự sang trang sau 7s) |
| 4 | Get Started | không có inter | `inter_start` |
| 5 | Permission | native, đổi 1 lần khi bật quyền | như Normal, layout paid |
| 6 | Home → tính năng | không có inter | `inter_home` (15s) → native full (X 5s) |
| 7 | Tính năng → back Home | `inter_back` (20s) | `inter_back` (15s) → native full |
| 8 | Home `native_custom`, Flash/ScreenLight `native_feature` | không có | có, layout paid |
| 9 | Flash Alert / Settings / Choose Language `native_all` | không có | có |
| 10 | Select App, native sau item 4 | không có | có, click không bị lệch |
| 11 | LED / Edge banner collapsible | không có | có |
| 12 | ScreenLight / LED bấm phóng to | không có inter | `inter_play` |
| 13 | Flash Alert bấm item | không có inter | `inter_click` |
| 14 | Settings bấm Language | không có inter | `inter_setting` |
| 15 | Edge Apply | popup → reward → Preview | inter → popup → reward → Preview |
| 16 | App Open | có khi quay lại app | có |
| 17 | Chế độ máy bay toàn luồng | không kẹt, không khung trống | như Normal |
| 18 | Bấm nhanh 2 lần mọi nút có inter | 1 ad, chuyển màn 1 lần | như Normal |
| 19 | Ra nền khi đang có ad full | không có App Open đè | như Normal |
| 20 | 2 tầng (đổi `_2f` thành ID sai) | rơi xuống tầng 2 | như Normal |

**Bản release** (`appProductRelease`):
- không có dòng Ads mode;
- chế độ theo server;
- Adjust vẫn là SANDBOX;
- app không crash khi đã bật R8, nhờ `consumerProguardFiles`.

---

## Phụ lục A – Bảng 29 placement

**Ghi chú:**
- **2F** nghĩa là có thêm ID `_2f` làm tầng ưu tiên.
- Loại `NATIVE_ROW` dùng ID test native.
- Placement OFF ở Normal: bản Normal không load, không show.

| # | key | Loại | 2F | Normal | Màn / thời điểm | Kiểu layout (5.4.1) |
|---|---|---|---|---|---|---|
| 1 | `native_splash` | NATIVE | ✓ | OFF | Dưới màn Splash | MEDIUM_148 |
| 2 | `inter_splash` | INTER (Splash) | ✓ | **ON** | Mở app, timeout 25s | – |
| 3 | `native_full_splash` | NATIVE_FULL | ✓ | OFF | Ngay sau `inter_splash`, X 3s | FULL |
| 4 | `app_open_resume` | OPEN | | **ON** | Quay lại app từ nền | – |
| 5 | `native_language` | NATIVE | ✓ | **ON** | Dưới màn Language (mở lần đầu) | MEDIUM_180 |
| 6 | `native_language_select` | NATIVE | ✓ | **ON** | Thay `native_language` khi chọn ngôn ngữ, cùng vị trí | MEDIUM_180 |
| 7 | `native_obd1` | NATIVE | ✓ | **ON** | Dưới OBD1 | MEDIUM_148 |
| 8 | `native_obd2` | NATIVE | ✓ | OFF | Dưới OBD2 | MEDIUM_148 |
| 9 | `native_obd3` | NATIVE | ✓ | **ON** | Dưới OBD3 | MEDIUM_148 |
| 10 | `native_obd4` | NATIVE | ✓ | **ON** | Dưới OBD4 | MEDIUM_148 |
| 11 | `native_obd12_full` | NATIVE_FULL | ✓ | OFF | Giữa OBD1 và OBD2, X 3s, tự chuyển 7s | FULL |
| 12 | `native_obd23_full` | NATIVE_FULL | ✓ | OFF | Giữa OBD2 và OBD3, X 3s, tự chuyển 7s | FULL |
| 13 | `native_obd34_full` | NATIVE_FULL | ✓ | OFF | Giữa OBD3 và OBD4, X 3s, tự chuyển 7s | FULL |
| 14 | `inter_start` | INTER | ✓ | OFF | Bấm Get Started ở OBD4 | – |
| 15 | `native_permission` | NATIVE | | **ON** | Dưới màn Permission | MEDIUM_148 |
| 16 | `native_permission_select` | NATIVE | | **ON** | Thay `native_permission` khi bật quyền | MEDIUM_148 |
| 17 | `inter_home` | INTER | ✓ | OFF | Home → Flashlight, Screenlight, LED, Flash Alert, Edge, Camera | – |
| 18 | `native_custom` | NATIVE | | OFF | Home, giữa hàng Flash/Flash Alert và card Screenlight | SMALL |
| 19 | `native_feature` | NATIVE | | OFF | Flash (dưới nút bật/tắt), ScreenLight (dưới khung Color) | MEDIUM_148 (ScreenLight chưa có thiết kế) |
| 20 | `native_card_select_app` | NATIVE_ROW | | OFF | Danh sách Select App, sau item thứ 4 | ROW |
| 21 | `native_all` | NATIVE | | OFF | Cuối nội dung Flash Alert, Settings, Choose Language | MEDIUM_148 |
| 22 | `banner_collap_edit` | BANNER_COLLAP | | OFF | Đáy màn LED và Edge | – |
| 23 | `inter_back` | INTER | | **ON** | Back từ màn tính năng về Home | – |
| 24 | `native_full_after_inter` | NATIVE_FULL | | OFF | Ngay sau `inter_home` / `inter_back`, X 5s | FULL |
| 25 | `reward_function` | REWARD | ✓ | **ON** | Apply trong popup Choose Display Mode (Edge). Không fill thì đi tiếp | – |
| 26 | `inter_play` | INTER | | OFF | ScreenLight / LED bấm icon phóng to | – |
| 27 | `inter_apply` | INTER | ✓ | OFF | Apply cuối màn Edge | – |
| 28 | `inter_click` | INTER | | OFF | Flash Alert bấm Incoming Calls / SMS / Notification | – |
| 29 | `inter_setting` | INTER | | OFF | Settings bấm option Language | – |

**Số dòng ID trong mỗi flavor ở Bước 2:** 29 key chính + 16 key `_2f` (các dòng 1, 2, 3, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 17, 25, 27) = **45 dòng**, đúng bằng 45 dòng của sheet.

---

## Phụ lục B – JSON `ads_config` mẫu

**Giá trị mặc định (Normal):**

```json
{
  "config_ads": false,
  "inter_splash": true,
  "app_open_resume": true,
  "native_language": true,
  "native_language_select": true,
  "native_obd1": true,
  "native_obd3": true,
  "native_obd4": true,
  "native_permission": true,
  "native_permission_select": true,
  "inter_back": true,
  "reward_function": true,
  "interval_between_interstitial": 20000,
  "splash_inter_timeout_ms": 25000
}
```

**Giá trị theo condition (Paid):**

```json
{
  "config_ads": true,
  "native_splash": true, "inter_splash": true, "native_full_splash": true,
  "app_open_resume": true,
  "native_language": true, "native_language_select": true,
  "native_obd1": true, "native_obd2": true, "native_obd3": true, "native_obd4": true,
  "native_obd12_full": true, "native_obd23_full": true, "native_obd34_full": true,
  "inter_start": true,
  "native_permission": true, "native_permission_select": true,
  "inter_home": true, "native_custom": true, "native_feature": true,
  "native_card_select_app": true, "native_all": true,
  "banner_collap_edit": true,
  "inter_back": true, "native_full_after_inter": true,
  "reward_function": true,
  "inter_play": true, "inter_apply": true, "inter_click": true, "inter_setting": true,
  "interval_between_interstitial": 15000,
  "time_close_native_full": 3000,
  "time_close_native_full_after_inter": 5000,
  "obd_full_auto_skip": 7000,
  "splash_inter_timeout_ms": 25000
}
```

Muốn tắt nhanh một placement (ví dụ khi bị khiếu nại) thì chỉ cần đổi giá trị của nó thành `false` rồi Publish, không phải phát hành bản mới.
