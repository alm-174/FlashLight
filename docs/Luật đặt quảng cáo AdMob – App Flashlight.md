# Luật đặt quảng cáo AdMob – App Flashlight

Dec 10, 2026 · @Lam

## Phạm vi và nguồn

Đây là bộ luật đặt quảng cáo cho app Flashlight: mỗi loại quảng cáo đặt ở đâu, thiết kế thế nào, và những lỗi bị coi là sai. Khi các nguồn khác nhau, ưu tiên theo thứ tự: checklist công ty, rồi kịch bản, rồi tài liệu kỹ thuật.

| Nguồn | Nội dung chính |
| --- | --- |
| Checklist đặt quảng cáo (slide Canva) | Luật hiển thị, thiết kế và các case sai cho từng loại quảng cáo |
| Tutorial\_AdMob\_Android\_Kotlin (Google Doc) | Cách code chuẩn: SDK Legacy, consent, init, load/show, Remote Config, debug |
| Sheet "Kb ads" | Màn nào đặt placement nào, cấu hình Remote Config mặc định |

Giai đoạn hiện tại: chỉ dùng test ID của Google cho mọi Ad Unit. Không trộn API của Next-Gen SDK.

## Nguyên tắc chung

Mọi quảng cáo phải đặt ở điểm người dùng đang chờ hoặc đang chuyển màn, và không bao giờ được chặn tính năng chính.

1. Khi phát triển chỉ dùng test ad. Không bao giờ bấm vào quảng cáo thật.
2. Lỗi quảng cáo không được chặn tính năng chính: không có ad thì đi tiếp ngay.
3. Không giữ Activity hoặc View trong singleton (`object`).
4. Không hiện quảng cáo toàn màn bất ngờ: chỉ hiện sau một hành động của người dùng hoặc sau màn loading.
5. Không bao giờ hiện cùng lúc 2 quảng cáo toàn màn (Inter, Reward, App Open): dùng chung một fullscreen lock.
6. Không có nội dung nào được che hoặc phát đè lên quảng cáo (popup, nhạc nền, App Open).
7. Mỗi quảng cáo toàn màn chỉ hiện một lần: lấy ra khỏi cache trước khi show, show xong thì load cái mới.
8. Bấm vào quảng cáo phải có xử lý: quay lại app không bị chen quảng cáo khác, luồng vẫn đi tiếp đúng.
9. Mọi chỗ cắt chữ (tiêu đề, nút) phải có dấu "…"; không cắt cụt mà không báo.
10. Mỗi placement có cờ bật/tắt từ xa (Remote Config). Tắt thì phải ẩn cả quảng cáo lẫn dấu hiệu nhận biết của nó.

## Kiến trúc và cấu hình

Màn hình chỉ quyết định khi nào hiện quảng cáo; mọi việc load, show, chặn và log nằm trong thư mục `core/ads/`.

| File | Trách nhiệm |
| --- | --- |
| `AdIds.kt` | Enum `AdPlacement`: mỗi dòng sheet là một placement, `key` đúng tên trong sheet, `unitId` trả test ID |
| `AdConfig.kt` | Giá trị mặc định + cờ bật/tắt từng placement, nhận giá trị từ Remote Config |
| `RemoteConfigLoader.kt` | Fetch 1 lần khi mở app, lỗi thì thử lại tối đa 3 lần (chờ 2s, 4s) rồi dùng mặc định |
| `ConsentManager.kt` | UMP: hỏi consent trước khi init SDK; nút Privacy options ở Setting |
| `AdsManager.kt` | Init 1 lần, load/show Banner, Inter, Reward, Native; fullscreen lock chung |
| `AppOpenManager.kt` | App Open khi app quay lại từ nền |
| `NativeAdBinder.kt` | Đổ dữ liệu NativeAd vào layout |
| `AdRevenueTracker.kt` | Log doanh thu từng lượt hiển thị (OnPaidEventListener) |

Luật cấu hình:

- SDK: `play-services-ads:25.5.0` (Legacy), ghi phiên bản cố định, không dùng `+`. Manifest có `INTERNET` và `APPLICATION_ID`.
- Thứ tự khởi động: consent (UMP) xong → `MobileAds.initialize` đúng 1 lần, ở background thread → mới load quảng cáo.
- `canRequest(placement)` = `config_ads` bật **và** cờ của placement bật **và** đã được phép theo consent. Mọi lệnh load/show đều hỏi hàm này.
- Remote Config: không fetch ở mỗi màn hay `onResume`; cache 12 giờ ở bản thật, 0 giây ở bản debug. Mặc định an toàn nằm sẵn trong code, mất mạng app vẫn chạy.
- Fullscreen lock: một cờ chung cho Inter, Reward, App Open; mở khóa ở cả callback dismissed và failed-to-show.
- Log lý do bỏ qua (skip) của mỗi lần không hiện; log `LoadAdError` đầy đủ domain, code, message, responseInfo. Không log dữ liệu nhạy cảm của người dùng.
- Interval giữa 2 lần inter: 30 000 ms (`interval_between_interstitial`), tính từ lúc **đóng** inter trước, áp dụng chung cho mọi inter.
- Inter/Reward hết hạn sau 1 giờ, App Open sau 4 giờ kể từ lúc load.

## Banner

Banner nằm cố định ở đáy màn, ngoài vùng cuộn, và không được nằm sát các nút bấm của app.

**Cách đặt**

- Khung `bannerContainer` ở đáy màn: root `LinearLayout` dọc, vùng nội dung `0dp` + `weight 1`, banner là con cuối. Không để khung `gone` (không đo được chiều rộng).
- Có `banner_all` ở mọi màn, **trừ**: màn Setting, màn có native ở dưới, màn có native collapse.
- Kích thước: anchored adaptive theo tài liệu công ty (`getCurrentOrientationAnchoredAdaptiveBannerAdSize`), chiều rộng lấy từ `container.width` đổi ra dp, load trong `container.post { }`.
- Edge-to-edge: đệm `paddingBottom` bằng chiều cao thanh điều hướng để banner không bị che.
- Vòng đời: pause/resume/destroy theo Activity (tự gắn qua LifecycleObserver). Không load lại ở mỗi `onResume`.
- Load lỗi: ẩn khung, không để khoảng trống.

**Splash**

- `banner_splash` có khung loading shimmer từ khung hình đầu tiên, kích thước gần bằng banner thật.
- Banner phải hiện xong (hoặc lỗi / quá thời gian chờ) rồi mới tới inter splash.

**Case sai**

- Banner đặt sát hoặc đè lên thanh nút của app (nút điều hướng, toolbar): người dùng dễ bấm nhầm.
- Banner bị thanh điều hướng hệ thống hoặc nội dung khác che một phần.
- Banner cùng màn với native phía dưới (2 quảng cáo sát nhau).
- Chiều cao banner vượt quy định công ty.

## Interstitial

Inter chỉ được hiện khi người dùng chủ động làm một hành động chuyển màn. Không bao giờ tự bật lên khi người dùng đang đứng yên ở một màn.

**Thứ tự đúng**

Màn A → bấm nút sang B → hiện loading ads → hiện inter → đóng inter → vào thẳng màn B.

- Loading là layout shimmer full màn, nền đặc, không chữ (`AdLoadingOverlay`, khoảng 800ms). Chỉ hiện loading khi ad đã sẵn sàng; ad phải hiện ngay sau loading để tránh lỗi "ads bật lên bất ngờ".
- Hiện inter sau một progress bar có sẵn của app (ví dụ Splash) cũng được chấp nhận.
- Khi đóng: gọi `next()` ngay, chuyển màn không animation (`overridePendingTransition(0,0)`), rồi mới ẩn overlay (khoảng 300ms) để không lộ lại màn A.

**Case sai**

- Đóng inter xong chỉ hiện một popup trên màn A.
- Đóng inter xong vẫn thấy màn A một lúc rồi mới sang B.
- Không có loading, ad bật lên đột ngột.
- Không xử lý khi người dùng bấm vào ad (bấm ad xong quay về phải vẫn đi tiếp được sang B).
- Nút đóng xuất hiện sau quá 15 giây.

**Kỹ thuật**

- Preload trước; đặt `inter = null` trước khi `show()`, load cái mới sau khi đóng.
- Chống bấm 2 lần: khóa `isFullscreenShowing` (`tryLockFullscreen` / `releaseFullscreenLock`). Đang khóa thì bỏ qua lần bấm, không gọi `next()` hai lần.
- Interval mặc định 30000 ms, tính từ lúc đóng ad gần nhất. Chưa đủ interval thì đi thẳng `next()`.
- Chỉ show khi Activity đang RESUMED. Không show trong `onAdLoaded`, không bắt người dùng chờ ad load (trừ inter\_splash có timeout).
- Ad hết hạn sau 1 giờ: bỏ và load lại.
- Mọi nhánh lỗi (chưa load, load fail, show fail, config tắt) đều phải gọi `next()`.
- `inter_splash`: loading kèm dòng "This action may contain advertising", timeout 25s.

## Rewarded

Người dùng phải biết trước rằng bấm vào sẽ xem quảng cáo và nhận được gì.

**Dấu hiệu nhận biết (bắt buộc một trong hai)**

- Cách 1: icon "AD" (badge `view_ad_badge.xml`) hoặc chữ "Watch an ad" ngay trên nút.
- Cách 2: popup mô tả phần thưởng trước khi xem.

**Cách đặt trong app (Edge – `reward_function`)**

- Nút Apply: xem 1 ad = dùng 1 lần.
- Style thứ 3 trở đi của mỗi nhóm và run style thứ 3 trở đi: xem ad = mở khóa vĩnh viễn (`FREE_COUNT = 2`).
- Lưu trạng thái mở khóa trong `onUserEarnedReward`; đổi giao diện trong `onAdDismissed` (sau khi ad đóng).
- Cấp thưởng chỉ trong callback reward, và cấp một lần (idempotent). Đóng ad sớm thì không cấp.

**Case sai**

- Thiếu dấu hiệu nhận biết.
- Đã mua gói hoặc remote config = false mà vẫn hiện ad / vẫn để icon AD.
- Không xử lý khi bấm vào ad.
- Ad chưa load, vài giây sau tự bật lên. Khi không load được phải báo cho người dùng (toast/thông báo), không im lặng.
- Ad không có tiếng.
- Hai ad full màn liên tiếp, hoặc có thứ hiện / phát đè lên reward (popup, nhạc nền, app open).

## Native

Native phải trông rõ là quảng cáo, đủ kích thước và có loading đúng chỗ ngay từ đầu.

**7 luật thiết kế**

1. Layout rõ ràng, không bị cắt, không chồng lên nhau. Kiểm tra cả tiếng Ả Rập (RTL).
2. Nền ad khác nền app.
3. AdChoices "i" nằm trong khung ad (`ADCHOICES_TOP_RIGHT`). Lệch ra ngoài từ 50% trở lên là fail. Chỉ kiểm được bằng ad thật; ad test không có "i" là bình thường.
4. Nhãn "AD" nổi bật, tối thiểu 15px.
5. Title được cắt sau 25 ký tự, và chữ bị cắt phải có "…".
6. Đăng ký đủ asset với `NativeAdView` (headline, body, icon, CTA, media).
7. MediaView tối thiểu 120×120dp.

**Loading**

- Khung loading shimmer (Facebook Shimmer) hiện ngay từ đầu ở đúng vị trí ad. Nền đặt ở FrameLayout ngoài, không đặt trên ShimmerFrameLayout.
- Kích thước loading gần bằng ad thật, không nhỏ hơn 3/4.
- Loading → ad: chỉ một lần thay. Không được loading → ad → ad khác ngay (bug High).
- Ad hiện quá nhanh sau loading (dưới 1s) vẫn chấp nhận.

**Kỹ thuật**

- Hai tầng: load `_2f` trước, fail thì load bản thường.
- `container.tag` để không load 2 lần cho cùng một khung.
- Load fail ở cả hai tầng: ẩn khung.
- `destroy()` ad cũ khi thay ad hoặc rời màn.
- Màn Language: `reloadNative` khi chọn ngôn ngữ (native\_language → native\_language\_select).

## App Open (resume)

App Open hiện khi người dùng quay lại app từ nền. Quản lý ở cấp Application (`AppOpenManager`).

**Luật**

- Không bao giờ hiện 2 ad full màn cùng lúc: đang có inter / reward / native full thì không hiện app open (dùng chung khóa `isFullscreenShowing`).
- Nền phía sau ad không được trong suốt để lộ dữ liệu app. Dùng một lớp che (cover) đặc trước khi show. Màn không có ads thì chấp nhận.
- Người dùng rời app để làm việc không thuộc app (mở camera hệ thống, cài đặt, chọn ảnh, xin quyền, mở link ngoài) thì lúc quay lại **không** hiện app open: gọi `startOutsideApp` để bật `skipNext`.
- Không hiện ở Splash và ở các màn đang hiện ad full.
- Ad hết hạn sau 4 giờ: bỏ và load lại.
- Cold start dùng inter\_splash, không dùng app open. Warm start (từ nền về) mới dùng `app_open_resume`.
- Config tắt hoặc chưa có consent: không load, không show.

**Case sai**

- Resume ad bật đè lên inter hoặc reward.
- Thấy dữ liệu app qua nền trong suốt.
- Xin quyền xong quay lại bị hiện app open.

## Native full và native collapse

**Native full** (`native_full_splash`, `native_full_after_inter`, `native_obd12_full`, `native_obd34_full`)

- Hiện full màn như một trang riêng (`NativeFullActivity`; trong OBD là `NativeFullPageFragment`).
- Theo kịch bản, `native_full_after_inter` hiện ngay sau khi đóng `inter_home` hoặc `inter_back`. Đây là đúng kịch bản, không phải lỗi.
- Nút X điều khiển bằng config: `-1` = không có X, `0` = có X ngay, `N` = hiện X sau N giây. Giá trị N luôn kẹp tối đa 15 giây (`coerceAtMost(15)`).
- OBD: mặc định 3; trang native full nằm giữa các trang onboarding, vuốt qua được.
- Load fail hoặc config tắt: bỏ qua trang, đi tiếp.
- Vẫn phải tuân theo 7 luật thiết kế của Native.

**Native collapse** (`native_collapse` ở màn Edge)

- Nằm ở đáy màn, có icon X để thu gọn.
- Không được che nút thoát hoặc nút thao tác chính của màn.
- Tự reload sau 15 giây (giá trị lấy từ config).
- Màn có collapse thì không có banner.

## Bảng đặt ads theo màn (kịch bản Kb ads)

| Màn | Placement | Ghi chú |
| --- | --- | --- |
| Splash | banner\_splash, inter\_splash, native\_full\_splash | Banner hiện trước, rồi inter (loading + "This action may contain advertising", timeout 25s) |
| Toàn app | app\_open\_resume | Theo luật App Open |
| Language | native\_language, native\_language\_select, native\_language\_select\_2f | Native medium; reload khi chọn ngôn ngữ |
| OBD | native\_obd1, native\_obd12\_full, native\_obd34\_full, native\_obd3 / \_2f | Native medium + native full (X mặc định 3 / -1 / 0) |
| Permission | native\_permission |  |
| Home | inter\_home | Khi vào Flashlight, Screenlight, LED, Flash Alert, Edge, Camera; theo interval |
| Flashlight | inter (camera) | Khi mở Camera |
| Toàn app | native\_custom | Giữa Flash & Flash Alert và Screenlight; Brightness/Color trong ScreenLight; Font Size/Text trong LED; dưới Flashlight modes |
| Toàn app | banner\_all | Trừ Setting, màn có native ở dưới, màn có collapse |
| Play LED, Play ScreenLight, Flash Alert | inter\_back | Khi bấm back |
| Toàn app | native\_full\_after\_inter | Ngay sau inter\_home / inter\_back |
| Edge | reward\_function | Apply = 1 lần; style/run từ thứ 3 = mở vĩnh viễn; icon AD |
| Edge | native\_collapse | Đáy màn, có X, reload sau 15s |

Remote config mặc định: `config_ads` = TRUE, `interval_between_interstitial` = 30000.

## Checklist kiểm thử và debug

**Trước khi giao bản build**

- [ ] Tất cả ID là test ID; không bấm ad thật trên máy dev.
- [ ] Tắt `config_ads` hoặc từng placement trên Firebase → ad và dấu hiệu AD đều biến mất, luồng màn vẫn đi đúng.
- [ ] Tắt mạng → không có màn kẹt, không có khoảng trống, reward báo không có ad.
- [ ] Bấm nhanh 2 lần vào nút có inter → chỉ một ad, chỉ chuyển màn một lần.
- [ ] Đóng inter → vào thẳng màn đích, không lộ màn cũ.
- [ ] Ra nền rồi quay lại khi đang có inter / reward / native full → không có app open đè.
- [ ] Xin quyền, mở camera, mở link ngoài rồi quay lại → không có app open.
- [ ] Native: loading đúng chỗ, đủ cỡ, chỉ thay một lần; title có "…"; thử RTL.
- [ ] Banner không sát nút, không bị thanh điều hướng che.
- [ ] Xoay màn, khóa màn hình, kill app rồi mở lại.
- [ ] Consent UMP: thử với `DEBUG_GEOGRAPHY_EEA`, kiểm tra dòng Privacy options trong Settings.

**Debug**

- Logcat lọc `package:mine tag:Ads` để bỏ log nhiễu của GMS.
- Ad Inspector để xem từng ad unit và mediation.
- Lỗi Code 0 "Internal error" với latency khoảng 60000 ms thường do emulator / Play Services, không phải code.
- Debug: fetch interval Remote Config = 0. Release: 12 giờ.

**Chỉ số cần hiểu**

| Chỉ số | Công thức |
| --- | --- |
| Match rate | Matched requests / Ad requests |
| Show rate | Impressions / Matched requests |
| Fill rate | Impressions / Ad requests |
| CTR | Clicks / Impressions |
| eCPM | Revenue / Impressions × 1000 |

Ví dụ: 100 request → 90 matched (90%) → 80 impressions (show rate khoảng 88%). Show rate thấp thường do load xong mà không show, hoặc ad hết hạn.

## Nguồn

- [B2. Google ads (Canva)](https://www.canva.com/design/DAHPR55GpOE/CONseK0ewPmYy5d4MVRXnQ/edit)
- [Tài liệu hướng dẫn AdMob của công ty (Google Doc)](https://docs.google.com/document/d/1NghhjbJfz5ohEkPCQdGQ3Ul8jFm3A9XdERrXUtMwucw/edit?tab=t.0)
- Sheet kịch bản "Kb ads" của dự án Flashlight
