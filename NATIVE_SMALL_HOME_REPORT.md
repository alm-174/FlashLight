# Native SMALL ở Home — báo cáo

Branch: `af-ads` (không merge, không push). Chỉ dùng ID test Google. Không sửa `:ads`, không sửa `native_small_paid.xml`.

## 1. File tạo / sửa / xóa

| File | Thao tác | Lý do |
|---|---|---|
| `res/layout/native_small_paid_shimmer.xml` | Tạo | Shimmer đúng bố cục bản paid: ô nút 48dp, cột trái (ô tròn 16dp, nhãn, 3 thanh chữ), ô media 170x120 bo 12dp. |
| `res/drawable/bg_native_skeleton_circle.xml` | Tạo | Ô tròn 16dp cho shimmer (`bg_native_skeleton` bo 6dp không thành hình tròn). |
| `core/ads/utils/NativeLayout.kt` | Sửa | `SMALL` dùng `native_small_paid_shimmer`. Layout vẫn là `native_small_paid` (SMALL không có bản normal nên `layout()` luôn ra paid). |
| `core/ads/utils/NativeAdsUtils.kt` | Sửa | Gán `adChoicesView = R.id.ad_choices` cho mọi layout có view này (trước chỉ FULL), rồi `setNativeAd` lại để SDK nhận view. |
| `core/ads/AdIds.kt` | Sửa | `NATIVE_CUSTOM` thêm `layout = NativeLayout.SMALL`. `normalOn` vẫn `false`. |
| `ui/home/HomeActivity.kt` | Sửa | Thay `AdsManager.loadNative` + `AdsManager.loadBanner(BANNER_ALL)` bằng `NativeAdsUtils.bind(this, NATIVE_CUSTOM, nativeContainer)`. |
| `res/layout/activity_home.xml` | Sửa | `nativeContainer` thành FrameLayout trống, mặc định `gone`; xóa `bannerContainer` và include `view_banner_loading`. |

Không file nào bị xóa. Không có tham chiếu tới `native_small_normal` trong project.

## 2. Native cũ ở Home trước đây
- Native: `AdsManager.loadNative(NATIVE_CUSTOM)` với `native_ad_medium` + shimmer `native_loading_medium` (include sẵn trong container).
- Banner: `AdsManager.loadBanner(BANNER_ALL)` + `bannerContainer` + shimmer `view_banner_loading`.
- Đã thay bằng `NativeAdsUtils.bind` (NativeLayout.SMALL). Container ẩn khi placement không bật; helper tự hủy quảng cáo khi Activity `onDestroy` (Home là Activity, không phải Fragment).
- Vẫn còn dùng (giữ lại): `AdsManager.loadNative` (FlashActivity, ScreenLightActivity, PermissionActivity), `native_ad_medium`, `native_loading_medium`, `AdPlacement.BANNER_ALL` và `view_banner_loading` (Camera, LED… các màn khác).
- Mồ côi sau thay đổi: `res/layout/shimmer_small_paid.xml` (không còn tham chiếu). Chưa xóa, bạn tự quyết.

## 3. Kết quả mục 2: AdChoices
- Binder `ads/.../AdmobNativeFactoryImpl.kt` **không** gán `adChoicesView`; chỉ gọi `setNativeAd`.
- ID binder dùng: `ad_media`, `ad_headline`, `ad_body`, `ad_call_to_action`, `ad_app_icon`, `ad_price`, `ad_stars`, `ad_advertiser`, `btnDown`. Layout có đủ, trừ `btnDown` (tùy chọn, binder xử lý khi vắng).
- ID layout mà binder không dùng: `ad_choices`, `textAd`, `ad_unit_content`, `native_ad_view` (không lệch gây lỗi).
- Cách xử lý: gán `ad_choices` trong `NativeAdsUtils` sau khi binder trả về.
- **Chưa xác nhận bằng mắt:** trên quảng cáo test, biểu tượng AdChoices không hiện ở vị trí nào (không ở trên nhãn Ad, cũng không ở góc phải trên). Chỉ thấy khoảng trống 16dp trên nhãn Ad. Chưa rõ do mẫu test không vẽ AdChoices hay do cách đăng ký. Cần thử trên máy thật.

## 4. Build
`./gradlew :app:assembleAppDebugDebug` — **BUILD SUCCESSFUL**. (Lần đầu qua công cụ IDE bị timeout; chạy lại bằng Gradle CLI thành công.)

## 5. Kiểm tra trên emulator (không bấm quảng cáo)
- `FORCE_FULL`: Home hiển thị native đúng vị trí giữa hàng Flash/Flash Alert và card Screenlight. Có nút "Install" ở trên, nhãn Ad, headline một dòng, body hai dòng có "…". Ảnh: `docs/native-small-home-full.png`.
- `FORCE_NORMAL`: Home không có native, không có khoảng trống, không có banner. Ảnh: `docs/native-small-home-normal.png`.
- Quan sát thêm: headline và advertiser trong mẫu test ngắn nên chưa kiểm tra được "…" cho headline/advertiser dài.

## 6. Chưa làm / dừng
- **Xoay màn hình / thoát vào lại Home: chưa kiểm tra.** adb của emulator bị treo nhiều lần, phiên cuối app bị dừng và không mở lại được. Theo code: `NativeAdsUtils.bind` đăng ký observer `onDestroy` để hủy slot và `nativeAd.destroy()`; slot theo container nên không load trùng. Đây chỉ là suy luận từ code, chưa chạy thử.
- Không chụp được shimmer (nạp quá nhanh).
- Flash, ScreenLight vẫn dùng `NATIVE_CUSTOM` qua `AdsManager.loadNative` cũ (ngoài phạm vi Home). Thêm `layout = SMALL` vào enum không ảnh hưởng đường cũ.
- Trạng thái Ads mode của emulator không chắc chắn (có thể đang là FORCE_NORMAL hoặc FORCE_FULL).
- Working tree còn nhiều thay đổi chưa commit từ trước; mình không commit gì.
