# B3 — Chiều cao banner vượt quá quy định

## 1. Hiện tượng

Banner (`banner_all`, `banner_splash`) hiển thị cao hơn quy định mà công ty đưa ra. Các màn đang
dùng banner: `activity_home.xml:718-721`, `activity_screen_light.xml`, `activity_led.xml`,
`activity_alert_detail.xml`, `activity_camera.xml`, `activity_flash_alert.xml`,
`activity_splash.xml` — tất cả đều đi qua **1 hàm duy nhất** `AdsManager.loadBanner`.

## 2. Nguyên nhân

`AdsManager.kt:104-145`, hàm `loadBanner`, dòng quyết định kích thước banner:
```kotlin
adView.setAdSize(AdSize.getLargeAnchoredAdaptiveBannerAdSize(activity, widthDp))
```
(`AdsManager.kt:120`)

Đây **không phải là lỗi gõ nhầm** — mà là 1 quyết định đã được ghi lại trong chính tài liệu công
ty `docs/HUONG_DAN_ADMOB_THEO_CHUAN_CONG_TY.md:462-522` (mục "6.2. Banner (theo mục 04 của tài
liệu)"). Nguyên văn bảng so sánh trong tài liệu đó (dòng "Hàm lấy size"):

> Tài liệu công ty dùng `getCurrentOrientationAnchored...`, nhưng hàm đó **đã deprecated ở SDK
> 25**. Hai hàm cùng mục đích, nên dùng bản mới. Báo lead biết để cập nhật tài liệu.

Tức là: tài liệu gốc công ty (mục 04) quy định dùng
`AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, width)` — hàm này trả về
chiều cao banner theo kiểu "anchored adaptive" **cỡ thường** (gần bằng banner cổ điển, thường
50dp ở hầu hết chiều rộng điện thoại). Nhưng vì hàm đó đã bị đánh dấu `@Deprecated` trong
`play-services-ads:25.5.0` đang dùng, người viết `AdsManager` đã **chủ động đổi sang**
`AdSize.getLargeAnchoredAdaptiveBannerAdSize` — đúng như tên gọi ("Large"), hàm này cho phép
chiều cao banner **lớn hơn** hàm cũ, để tận dụng không gian quảng cáo adaptive mới của Google.
Đây chính là lý do banner hiện giờ cao hơn con số quy định ban đầu của công ty — không phải do
code sai, mà do **2 hàm có mục đích giống nhau nhưng trả về chiều cao khác nhau**, và project
đang dùng hàm mới (không deprecated) nhưng lại cho chiều cao lớn hơn.

**Kiểm tra thêm (đã xác nhận không phải nguyên nhân chính, nhưng có cộng dồn):**
Mọi `bannerContainer` trong layout (vd `activity_home.xml:718-721`) đều khai báo
`android:minHeight="50dp"` — đây chỉ là chiều cao **tối thiểu** để đo `container.width` lúc banner
chưa load xong (tránh container cao 0px không đo được), KHÔNG giới hạn chiều cao tối đa, nên
không phải nguyên nhân chính nhưng cũng không giúp chặn banner cao hơn 50dp.
Riêng `activity_splash.xml`, `SplashActivity.kt` có hàm `applyBottomInsetToBanner()`:
```kotlin
private fun applyBottomInsetToBanner() {
    ViewCompat.setOnApplyWindowInsetsListener(binding.bannerContainer) { view, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        view.updatePadding(bottom = bars.bottom)
        insets
    }
}
```
Hàm này cộng thêm `paddingBottom` = chiều cao thanh điều hướng vào CHÍNH `bannerContainer` (không
phải vào banner con bên trong) để banner không bị thanh điều hướng che mất — đây là cách làm
đúng cho edge-to-edge, không phải lỗi, nhưng nếu lead đo "chiều cao khung banner" bằng cách đo cả
`bannerContainer` (kể cả phần padding dưới) thay vì đo riêng `adView` bên trong, số đo tổng sẽ
lớn hơn chiều cao thật của banner — cần làm rõ với lead đang đo chiều cao của View nào.

## 3. Cách sửa

### Bước 1 — Thêm log để đo chiều cao thật, xác nhận trước khi sửa

Mở `app/src/main/java/com/example/flashlight/core/ads/AdsManager.kt`, tìm trong `loadBanner`
đoạn `adListener` (dòng 123-130):

**Trước:**
```kotlin
            adView.adListener = object : AdListener() {
                override fun onAdLoaded() {
                    container.visibility = View.VISIBLE
                }
```
**Sau:**
```kotlin
            adView.adListener = object : AdListener() {
                override fun onAdLoaded() {
                    container.visibility = View.VISIBLE
                    Log.d(TAG, "${placement.key} adSize height=${adView.adSize?.height}dp " +
                        "heightPx=${adView.adSize?.getHeightInPixels(activity)}px")   // TẠM: xoá sau khi đo xong
                }
```
Giải thích: `adSize.height` là chiều cao banner tính bằng **dp** (đơn vị độc lập mật độ màn hình),
`getHeightInPixels(activity)` là chiều cao thật tính bằng **pixel** trên đúng thiết bị đang chạy —
có số này mới so sánh được với "quy định" của lead (thường lead cho số bằng dp). Chạy app, mở
từng màn có banner, đọc `adb logcat -d -s Ads`, ghi lại số dp thật đang hiện ra để báo lead.

### Bước 2 — Chọn 1 trong 2 phương án sau khi đã có số đo thật và câu trả lời của lead (mục 5)

**Phương án A — Quay lại đúng hàm công ty quy định, chấp nhận cảnh báo deprecated:**

Mở `AdsManager.kt`, dòng 120:

**Trước:**
```kotlin
            adView.setAdSize(AdSize.getLargeAnchoredAdaptiveBannerAdSize(activity, widthDp))
```
**Sau:**
```kotlin
            @Suppress("DEPRECATION")
            adView.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, widthDp))
```
Giải thích: `@Suppress("DEPRECATION")` tắt cảnh báo vàng của Android Studio cho đúng 1 dòng này
(không tắt cảnh báo cho cả file) — chấp nhận dùng hàm cũ vì nó vẫn hoạt động bình thường (chỉ bị
đánh dấu sẽ xoá ở phiên bản SDK sau, chưa bị xoá ngay), đổi lại chiều cao banner khớp đúng số
công ty quy định ban đầu.

**Phương án B — Giữ hàm mới (không deprecated), nhưng tự giới hạn chiều cao tối đa:**

Mở `AdsManager.kt`, vẫn dòng 120, thêm bước ép chiều cao sau khi lấy `AdSize` adaptive:

**Trước:**
```kotlin
            adView.setAdSize(AdSize.getLargeAnchoredAdaptiveBannerAdSize(activity, widthDp))
```
**Sau:**
```kotlin
            val adaptiveSize = AdSize.getLargeAnchoredAdaptiveBannerAdSize(activity, widthDp)
            val maxHeightDp = 60   // TODO: thay bằng số lead quy định
            adView.setAdSize(
                if (adaptiveSize.height > maxHeightDp) AdSize(adaptiveSize.width, maxHeightDp)
                else adaptiveSize
            )
```
Giải thích: vẫn gọi hàm mới không deprecated để lấy kích thước đề xuất, nhưng nếu nó cao hơn mức
`maxHeightDp` quy định thì tự tạo 1 `AdSize` cố định với đúng chiều rộng đó nhưng chiều cao bị
ép về giới hạn — đổi lại: một số banner có thể bị cắt bớt nội dung nếu Google trả về quảng cáo
thiết kế cho chiều cao lớn hơn `maxHeightDp`, cần xem thử trên máy có bị vỡ layout banner không
sau khi ép.

> Chỉ chọn 1 trong 2 phương án, không làm cả hai. Phương án A đơn giản hơn và đúng ý định ban đầu
> của tài liệu công ty, nên ưu tiên nếu lead không phản đối dùng hàm deprecated.

## 4. Điểm kiểm tra

| Làm gì | Kết quả đúng |
|---|---|
| Mở Home, xem log `tag:Ads` dòng `banner_all adSize height=...` | Số dp khớp với quy định lead đưa ra |
| Mở Splash, xem banner dưới đáy | Không bị thanh điều hướng che, chiều cao banner (không tính phần padding dưới) đúng quy định |
| Mở lần lượt Screenlight, LED, Flash Alert Detail, Camera, Flash Alert | Banner ở mọi màn đều cùng 1 chiều cao, không có màn nào cao bất thường |
| `adb logcat -d -s Ads` | Không có log lỗi tải banner, không crash |

## 5. Câu cần hỏi lead

- **Bắt buộc phải hỏi:** số dp chính xác mà "quy định" cho phép banner cao tối đa là bao nhiêu?
  (Tài liệu công ty hiện không ghi con số cụ thể, chỉ ghi tên hàm cần dùng.) Không có số này thì
  không biết Phương án A đã đủ hay còn cần thêm Phương án B.
- Có đồng ý cập nhật `docs/HUONG_DAN_ADMOB_THEO_CHUAN_CONG_TY.md` mục 04 để ghi rõ lý do đổi hàm
  (như chính file đó đã tự nhắc "Báo lead biết để cập nhật tài liệu") hay giữ nguyên tài liệu gốc
  và chỉ sửa code theo Phương án A?
