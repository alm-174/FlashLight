# Native Full Paid — FlashLight

Nhánh `feature/ads-lib` được tạo từ `af-ads` theo xác nhận, giữ các thay đổi đang làm trong workspace. Phạm vi triển khai nằm trong `:app`. ID quảng cáo, App ID và token giữ nguyên. Kiểm tra cấu hình `appDebug` cho thấy tất cả ID AdMob khai báo trong flavor này thuộc bộ ID test của Google.

## File thay đổi

| File | Thao tác | Lý do |
|---|---|---|
| [native_full_paid.xml](app/src/main/res/layout/native_full_paid.xml) | Sửa | Bổ sung ID gốc `native_ad_view` để OBD nhận diện quảng cáo đã gắn và thêm padding 1dp cho icon. Giữ bố cục do bạn dựng. |
| [dialog_native_full.xml](app/src/main/res/layout/dialog_native_full.xml) | Sửa | Khung nền đen dùng chung cho dialog và trang OBD, có ad container toàn màn hình và lớp đếm ngược, nút X nằm sau container. |
| [NativeFullDialog.kt](app/src/main/java/com/example/flashlight/ui/ads/NativeFullDialog.kt) | Sửa | Nối nút X và countdown với binding, cộng inset status bar vào margin trên, dùng bộ chặn App Open Resume đang được khởi tạo. |
| [NativeFullPageFragment.kt](app/src/main/java/com/example/flashlight/ui/onboarding/NativeFullPageFragment.kt) | Sửa | Dùng chung XML và inset của dialog, gắn quảng cáo vào `adContainer` và điều khiển X qua binding. |
| [OnboardingActivity.kt](app/src/main/java/com/example/flashlight/ui/onboarding/OnboardingActivity.kt) | Sửa | Dùng bộ chặn App Open Resume đang được khởi tạo khi ViewPager đang ở trang native full. |
| [NativeAdsUtils.kt](app/src/main/java/com/example/flashlight/core/ads/utils/NativeAdsUtils.kt) | Sửa | Sau binder, đăng ký AdChoices, đặt media `CENTER_CROP`, clip icon theo outline và chặn render fullscreen khi chế độ Full tắt. |
| [NativeFullAds.kt](app/src/main/java/com/example/flashlight/core/ads/utils/NativeFullAds.kt) | Sửa | Kiểm tra `isFullAds` ở preload và kiểm tra quảng cáo sẵn sàng. |
| [NativeLayout.kt](app/src/main/java/com/example/flashlight/core/ads/utils/NativeLayout.kt) | Sửa | Map `FULL` sang shimmer Paid mới, tiếp tục dùng `native_full_paid` làm layout quảng cáo. |
| [native_full_paid_shimmer.xml](app/src/main/res/layout/native_full_paid_shimmer.xml) | Tạo | Shimmer có media xám toàn màn hình, icon 56 × 54dp, hai thanh chữ và nút giả cao 48dp ở đáy. |
| [strings.xml](app/src/main/res/values/strings.xml) | Sửa | Thêm alias `close` trỏ tới `common_close` để dùng lại bản dịch. |
| [native-full-splash.png](docs/native-full-splash.png) | Tạo | Ảnh emulator của ca Splash ở FORCE_FULL. |
| NATIVE_FULL_FIX_REPORT.md | Tạo | Ghi kết quả triển khai và kiểm tra. |

## Đối chiếu XML và binder

- XML Paid có các ID `native_ad_view`, `ad_media`, `ad_app_icon`, `tvAdBadge`, `ad_headline`, `ad_choices`, `ad_body` và `ad_call_to_action`. `ad_media` là `MediaView`, icon là `ImageView`, CTA là `AppCompatButton`, headline/body là `TextView` và `ad_choices` là `AdChoicesView`. Headline giới hạn một dòng và body hai dòng, đều dùng ellipsis cuối.
- [AdmobNativeFactoryImpl.kt](ads/src/main/java/com/ads/admob/helper/adnative/factory/admob/AdmobNativeFactoryImpl.kt) tìm đúng các ID asset chính. `ad_price`, `ad_stars`, `ad_advertiser` và `btnDown` là tùy chọn, binder có xử lý khi view vắng mặt. Phần lệch là ID gốc mà tầng app dùng để xác định bind thành công trong OBD. Layout Paid dùng `tvAdBadge` và đã không có `tvAdLabel` hay nút X bên trong.
- Binder thư viện gọi `setNativeAd` và chưa có `adChoicesView` hoặc `setAdChoicesView`. Tầng app gán `ad_choices` ngay sau khi binder trả về và trước khi gắn view vào màn hình. Layout đặt view này ở cuối hàng headline. Việc SDK vẽ AdChoices vào view tùy chỉnh cần được xác nhận trên thiết bị và có thể phụ thuộc vào quyền của tài khoản. [Tài liệu Google về AdChoices tùy chỉnh](https://developers.google.com/admob/android/native/options#adchoices_custom_view)
- Bốn drawable nền do bạn tạo đều được tham chiếu từ XML Paid và giữ nguyên. Workspace thiếu `ic_close_white.xml`, nên nút X dùng `ic_close.xml` với tint trắng.

## Build và kiểm tra thiết bị

**Build thành công** với `:app:assembleAppDebugDebug --max-workers=1 -Dorg.gradle.jvmargs=-Xmx4096m`. Đã cài APK lên `emulator-5554`. `git diff --check` không báo lỗi và `git status --short -- ads` trả về rỗng.

| Ca kiểm tra | Kết quả |
|---|---|
| `FORCE_FULL` · Splash | Splash lên 100%, inter hiện, dùng phím Back đóng inter rồi dialog native full hiện. UI hierarchy xác nhận MediaView phủ 1080 × 2400px. Thẻ nằm ở đáy, headline hiển thị một dòng và body hai dòng với dấu rút gọn. Nút X trắng nằm dưới status bar. Phím Back sau khi X đã hiện đưa app về Home. |
| `FORCE_FULL` · AdChoices | UI hierarchy có `ad_choices` cuối hàng headline. Mẫu Test Ad quan sát được chưa vẽ biểu tượng vào khung này. |
| `FORCE_FULL` · Countdown | Đã xác nhận trạng thái X hiện. Chưa chụp thời điểm trước khi hết đếm, chưa đo chính xác mốc hiện X khi chạy. |
| `FORCE_FULL` · OBD | Chưa có ảnh. Thiết bị đã hoàn tất onboarding và Android từ chối mở trực tiếp Activity OBD nội bộ qua ADB. Dữ liệu app được giữ nguyên. |
| `FORCE_NORMAL` · Splash | Log xác nhận mode Normal. Sau khi đóng inter bằng Back, log ghi bỏ qua `native_full_splash` và màn đang hiển thị là Home. Emulator đang để ở `FORCE_NORMAL`. |

Các lượt xem dùng quảng cáo test và phím Back hệ thống để tiếp tục. CTA, nội dung quảng cáo và AdChoices không được bấm.

![Native Full Paid sau Splash trên emulator](docs/native-full-splash.png)

## Phần giữ lại hoặc chưa hoàn tất

- Giữ timer và cấu hình hiện hành. Với delay từ 0 trở lên, dialog chỉ xử lý Back khi X đã hiện, còn OBD mở Back/vuốt khi hết thời gian đếm. Cấu hình `-1` vẫn giữ hành vi có sẵn theo yêu cầu giữ logic. X ẩn, Back hoặc vuốt được mở tùy màn. OBD vẫn có auto-skip.
- `native_ad_full.xml` vẫn có tham chiếu biên dịch trong `NativeFullActivity.kt` cũ. Giữ file đó cùng `activity_native_full.xml`. `shimmer_full_paid.xml` đã ngừng được map và vẫn nằm trong project, vì công cụ IDE hiện có không hỗ trợ xóa file. Không có file nào bị xóa.
- Dừng ở tích hợp AdChoices phía app. Mẫu test chưa xác minh được biểu tượng ở cuối headline. Phần thay đổi binder hoặc cấu hình request trong thư viện nằm ngoài phạm vi.
- Giữ chính sách chỉ mở dialog Splash sau khi inter thực sự đóng và native full đã preload thành công. Hai màn dùng quảng cáo đã preload để mở nên shimmer mới được khai báo trong bảng layout, không tạo thêm bước chờ trong các luồng hiện tại.
