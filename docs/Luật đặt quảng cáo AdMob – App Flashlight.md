# Luật đặt quảng cáo AdMob – App Flashlight

Dec 10, 2026 · @Lam

## Phạm vi và nguồn

Bộ luật này đối chiếu checklist công ty ở chế độ Normal và kịch bản placement ở chế độ Paid. Cả hai chế độ áp dụng nguyên tắc an toàn hiển thị và chính sách của mạng quảng cáo.

| Nguồn | Nội dung chính |
| --- | --- |
| Checklist đặt quảng cáo (slide Canva) | Luật hiển thị và thiết kế của Normal |
| Sheet "Kb ads" và Phụ lục A trong hướng dẫn chuyển thư viện | Placement, thứ tự, layout và thời gian trong chế độ Paid |
| Tutorial\_AdMob\_Android\_Kotlin | SDK Legacy, consent, tải và hiển thị, Remote Config, debug |

Dùng ID test của Google trong giai đoạn phát triển. Dự án dùng Google Mobile Ads SDK Legacy.

## Normal và Paid

- **Normal** chỉ dùng placement có `normalOn = true` và cờ placement đang bật. Layout Normal theo checklist của công ty.
- **Paid (Full)** dùng placement đang bật trong cấu hình theo kịch bản. Giao diện Paid có thể dùng màu nền trùng app, bỏ border và đưa CTA lên trên khi thiết kế của placement yêu cầu. Nhãn Ad, AdChoices và yêu cầu tránh nhầm lẫn vẫn áp dụng.
- `config_ads` chọn mode Full khi `true` và Normal khi `false`. Tắt một placement bằng cờ riêng của placement.
- `FORCE_NORMAL` và `FORCE_FULL` là chế độ kiểm thử debug. `AUTO` lấy mode từ Remote Config.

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

Màn hình chọn placement và thời điểm hiển thị. Utility trong `:app` điều phối UI, lifecycle và fallback. Factory trong `:ads` thực hiện request, bind và tracking.

| File hoặc thành phần | Trách nhiệm |
| --- | --- |
| `AdIds.kt`, `NativeLayout.kt` | Placement, ID theo flavor, ID ưu tiên, layout và shimmer |
| `AdConfig.kt`, `RemoteConfigLoader.kt` | Mode, cờ placement, ngưỡng chờ, Remote Config |
| `ConsentManager` của `:ads`, `AdsInitializer.kt` | UMP trước khi khởi tạo SDK, Privacy options trong Settings |
| `SplashAdsFlow.kt`, `InterAdsUtils.kt`, `RewardAdsUtils.kt` | Trình tự màn, cache, kích hoạt fullscreen và kết quả callback |
| `NativeAdsUtils.kt`, `BannerAdsUtils.kt` | Gắn quảng cáo vào khung, shimmer và cleanup |
| `AppOpenResume.kt`, `AppResumeAdHelper` | App Open khi quay lại từ nền |
| `AdmobManager` | Trạng thái chung cho quảng cáo fullscreen |
| `AdmobFactoryImpl`, các tracking manager của `:ads` | Mỗi lượt trả doanh thu dùng listener của thư viện |

- SDK Legacy `play-services-ads:25.5.0`, manifest khai báo `INTERNET` và AdMob App ID.
- Khởi tạo SDK một lần sau khi UMP cho phép request. Khi lỗi consent hoặc mạng, luồng app vẫn tiếp tục.
- Yêu cầu quảng cáo khi SDK sẵn sàng, placement bật trong mode hiện tại và UMP cho phép.
- Remote Config tải một lần khi khởi động, tối đa 3 lần thử. Fetch interval của bản release là 12 giờ, debug là 0 giây.
- Cohort Normal dùng interval inter **20.000 ms**. Cohort Paid dùng **15.000 ms**. Tham số `interval_between_interstitial` trong Remote Config áp dụng trước khi khởi tạo SDK. Giá trị dự phòng trong app hiện là 20.000 ms, nên cấu hình Paid trên server phải gửi 15.000 ms.
- Log lý do skip và lỗi load/show. Giữ ID, token và dữ liệu người dùng ra khỏi báo cáo chia sẻ.

## Banner collapsible

- `banner_collap_edit` chỉ đặt ở đáy màn chỉnh LED và Edge trong Paid, ngoài vùng cuộn và trên thanh điều hướng.
- Dùng anchored adaptive banner với `BannerCollapsibleGravity.BOTTOM`. Khả năng bung rộng và nút thu gọn phụ thuộc mẫu quảng cáo của SDK.
- Bỏ khung khi placement tắt, không fill hoặc load lỗi. Hủy banner theo lifecycle.
- Giữ đủ khoảng cách với nút thao tác, kiểm tra navigation bar, RTL và các chiều rộng màn hình.

## Interstitial

- Hiện bởi hành động chuyển màn, theo placement trong bảng. Preload trước và kiểm tra lifecycle, consent, mode, interval và trạng thái fullscreen.
- Helper thư viện điều khiển loading khi ad sẵn sàng. Splash dùng progress, dòng “This action may contain advertising” và timeout 25 giây.
- Khi ad không sẵn, đang trong interval, placement tắt hoặc show lỗi, chuyển sang bước tiếp theo đúng một lần. Bấm liên tục trong lúc fullscreen đang chạy không tạo lượt thứ hai.
- Chỉ `inter_home` và `inter_back` có thể tiếp nối bằng `native_full_after_inter` trong Paid khi native đã sẵn sàng. `inter_apply` kết thúc ở popup chọn chế độ Edge theo thiết kế.
- `inter_back` dùng khi Back về Home. Back từ màn con hoặc màn Play về đích của nó là điều hướng trực tiếp.
- Sau khi người dùng bấm vào quảng cáo và quay lại, tiếp tục luồng cũ và tránh App Open chen vào.
- Kiểm tra ad không bật bất ngờ sau khi Activity xuống nền, không lộ lại màn trước lúc chuyển màn và nút đóng xuất hiện đúng thời gian cho phép.

## Rewarded

- Luồng Edge là Apply → `inter_apply` nếu placement bật → Choose Display Mode. Nút Apply trong popup chỉ chuyển các chế độ đã chọn sang Set Wallpaper. Cancel chỉ đóng popup.
- Trên Set Wallpaper, nhãn **Ad** xuất hiện theo cờ `reward_function`. Chỉ nút **Set Wallpaper** gọi reward. Preview chỉ hiển thị viền xem trước và Back trở về Edge.
- Chỉ ghi nhận đã kiếm thưởng qua `onUserEarnedReward`. Hoàn tất đúng một lần sau khi đóng hoặc show lỗi. Màn còn hoạt động mới được ghi cấu hình hay khởi động hiệu ứng.
- Không fill, lỗi, đóng sớm hoặc placement tắt vẫn cho áp dụng hiệu ứng. Thao tác áp dụng của Edge và kết quả kiếm thưởng là hai giá trị độc lập.
- Nút Set Wallpaper chống bấm lặp trong lúc chờ. Icon viền và Run style chọn trực tiếp.
- Kiểm tra âm thanh, đóng sớm, bấm vào quảng cáo rồi quay về, và trường hợp không có mạng.

## Native

Native phải trông rõ là quảng cáo, đủ kích thước và có loading đúng chỗ ngay từ đầu.

**7 luật thiết kế**

1. Layout rõ ràng, không bị cắt, không chồng lên nhau. Kiểm tra cả tiếng Ả Rập (RTL).
2. Normal dùng nền phân biệt với app. Paid dùng nền và border theo thiết kế của placement, đồng thời giữ nhãn Ad đủ rõ.
3. AdChoices phải thấy rõ và nằm trong khung ad, không đè nút X hoặc nội dung. Vị trí tùy chỉnh phải được xác nhận trên thiết bị với creative phù hợp.
4. Nhãn "AD" nổi bật, tối thiểu 15px.
5. Title được cắt sau 25 ký tự, và chữ bị cắt phải có "…".
6. Đăng ký asset hiển thị với `NativeAdView` theo layout và dữ liệu được trả về.
7. Khi có MediaView, kiểm tra giới hạn 120×120dp của checklist. Dòng Select App dùng layout ROW không có media.

**Loading**

- Khung loading shimmer (Facebook Shimmer) hiện ngay từ đầu ở đúng vị trí ad. Nền đặt ở FrameLayout ngoài, không đặt trên ShimmerFrameLayout.
- Kích thước loading gần bằng ad thật, không nhỏ hơn 3/4.
- Loading → ad: chỉ một lần thay. Không được loading → ad → ad khác ngay (bug High).
- Ad hiện quá nhanh sau loading (dưới 1s) vẫn chấp nhận.

**Kỹ thuật**

- Hai tầng: load `_2f` trước, fail thì load bản thường.
- Mỗi khung chỉ có một yêu cầu đang được dùng. Khi thay, recycle hoặc hủy màn, dọn ad cũ.
- Load fail ở cả hai tầng: ẩn khung.
- `destroy()` ad cũ khi thay ad hoặc rời màn.
- Language lần đầu và Permission dùng `NativeAdsUtils.replace` sau thao tác chọn hoặc cấp quyền thành công. Choose Language từ Settings dùng `native_all`.

## App Open (resume)

- `AppOpenResume` kết hợp `AppResumeAdHelper` từ `:ads`. Chỉ dùng khi app trở lại từ nền, loại Splash và AdActivity.
- Chặn khi đang chạy inter, reward, Native Full, hoặc quay lại từ thao tác mở app ngoài, xin quyền hay bấm quảng cáo.
- Placement tắt hoặc consent chưa cho phép thì dừng request và hiển thị. Kiểm tra hết hạn theo manager thư viện.
- Kiểm tra thực tế màn nền của App Open để tránh lộ UI nhạy cảm.

## Native full

- Chỉ dùng trong Paid. Splash và sau inter dùng `NativeFullDialog`. OBD dùng trang quảng cáo trong ViewPager.
- Native Full Splash và OBD có X mặc định **3 giây**. Native Full sau `inter_home` hoặc `inter_back` có X mặc định **5 giây**. OBD tự sang trang sau **7 giây**.
- `time_close_native_full`, `time_close_native_full_after_inter` và `obd_full_auto_skip` dùng đơn vị mili giây. Delay X dương kẹp tối đa 15 giây. Giá trị 0 hiện X ngay, -1 giữ hành vi đặc biệt của từng flow.
- Load fail, placement tắt hoặc cache chưa sẵn thì bỏ qua native full. Kiểm tra riêng X, Back, status bar và AdChoices trên cả dialog lẫn OBD.

## Bảng placement Normal và Paid

Mỗi dòng là một placement. Có tầng ưu tiên nghĩa là dùng ID `_2f` trước rồi đến ID thường. Paid chỉ chạy dòng có cờ placement đang bật. Bảng lấy từ Phụ lục A và áp dụng vị trí rewarded Edge mới.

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
| 25 | `reward_function` | REWARD | ✓ | **ON** | Set Wallpaper (Edge), sau bước chọn chế độ. Không fill thì vẫn áp dụng | – |
| 26 | `inter_play` | INTER | | OFF | ScreenLight / LED bấm icon phóng to | – |
| 27 | `inter_apply` | INTER | ✓ | OFF | Apply cuối màn Edge | – |
| 28 | `inter_click` | INTER | | OFF | Flash Alert bấm Incoming Calls / SMS / Notification | – |
| 29 | `inter_setting` | INTER | | OFF | Settings bấm option Language | – |

## Checklist kiểm thử và debug

**Trước khi giao bản build**

- [ ] Tất cả ID là test ID; không bấm ad thật trên máy dev.
- [ ] Kiểm thử riêng `FORCE_NORMAL` và `FORCE_FULL`. Tắt từng cờ placement rồi xác nhận ad và dấu hiệu tương ứng biến mất.
- [ ] Tắt mạng rồi đi qua Splash, các điểm inter và Set Wallpaper. Kiểm tra flow tiếp tục và UI không kẹt.
- [ ] Mỗi paid callback ghi một `admob_revenue` vào Firebase DebugView với `ad_placement` và `ad_format`. Ad test có thể trả doanh thu 0. Kiểm tra thêm Adjust trong môi trường SANDBOX.
- [ ] Bấm nhanh 2 lần vào nút có inter → chỉ một ad, chỉ chuyển màn một lần.
- [ ] Đóng inter → đi tiếp đúng màn hoặc popup Edge, theo placement.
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
