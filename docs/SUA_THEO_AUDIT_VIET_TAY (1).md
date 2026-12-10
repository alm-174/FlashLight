# Sửa code theo báo cáo ADS_AUDIT – viết tay

Báo cáo của agent có 33 mục chưa đạt. Sau khi lọc còn lại 3 nhóm:

| Nhóm | Số mục | Việc cần làm |
|---|---|---|
| Lỗi thật, cần sửa | 19 | Làm theo Phần A dưới đây, theo thứ tự (A1 → A12) |
| Không bắt buộc | 2 | Làm nếu còn thời gian (cuối Phần A) |
| Cần chốt với lead | 2 | Hỏi trước, chưa sửa (Phần B) |
| Báo nhầm hoặc do luật viết chưa rõ | 10 | Không sửa code (Phần C) |

> Bản này đã đối chiếu lại với kịch bản Kb ads. So với bản trước: Language reload chuyển sang lỗi thật (A12), vì kịch bản ghi rõ chọn ngôn ngữ thì hiện `native_language_select`; Flash Alert `inter_back` và "inter camera" chuyển sang báo nhầm. Tài liệu luật cũng đã được sửa theo.

Chỉ sửa những mục thuộc Phần A. Các mục khác mà sửa luôn thì vừa tốn công vừa dễ làm hỏng những luồng đang chạy đúng.

---

## Phần A – Lỗi thật, sửa theo thứ tự

### A1. [Cao] Edge: tắt ads thì phải ẩn icon AD và cho Apply dùng tự do (G02, G10, R05)

**Tại sao:** slide Canva ghi rõ một case fail của Reward: remote config = false mà vẫn để ad hoặc dấu hiệu AD. Hiện code của bạn:
- quyết định hiện badge chỉ dựa vào "đã mở khóa chưa", không xét config;
- nhãn AD trên nút Apply là cố định trong XML;
- khi tắt ads, Apply cũng không dùng được vì không có ad để xem → người dùng bị chặn hẳn tính năng.

**Cách sửa:**

1. Ở `EdgeLightingActivity`, trong `onCreate`, tính một lần:
   `val rewardOn = AdsManager.canRequest(this, AdPlacement.REWARD_FUNCTION)`
   Nên dùng `canRequest` vì nó đã gộp cả 3 điều kiện: config chung, config placement và consent. Người dùng từ chối consent thì cũng không có ad để xem, nên cũng phải cho dùng tự do.
2. Sửa hàm kiểm tra khóa thành:
   `locked = rewardOn && index >= FREE_COUNT && key !in unlockedSet`
   Khi `rewardOn = false` thì không có mục nào bị khóa, nên badge tự ẩn hết.
3. Truyền `rewardOn` (hoặc hàm `isLocked`) vào adapter. Trong `EdgeAdapters` chỗ set badge (dòng ~64), đổi điều kiện hiện badge sang `isLocked(item)`.
4. Badge AD của nút Apply (`activity_edge_lighting.xml` ~447–452): trong code đặt `binding.applyBadge.isVisible = rewardOn`.
5. Khi bấm Apply:
   - `rewardOn = false` → apply luôn, không gọi ad;
   - `rewardOn = true` → giữ luồng xem reward như hiện tại.
6. `rewardOn = true` mà ad load lỗi: giữ nguyên toast báo "quảng cáo chưa sẵn sàng". **Không** cho dùng miễn phí ở nhánh này, trừ khi lead yêu cầu.

**Test:** trên Firebase, tắt `reward_function` (hoặc `config_ads`), Publish, kill app rồi mở lại (bản debug có fetch interval 0). Kết quả đúng: không còn badge AD nào, Apply và mọi style đều dùng được.

---

### A2. [Cao] App Open bật đè lên trang native full trong OBD (A01)

**Tại sao:** `AppOpenManager` loại trừ theo **Activity** (Splash, NativeFullActivity). Native full của OBD lại là một **Fragment** nằm trong `OnboardingActivity`, nên nó không nhận ra. Người dùng ra nền khi đang ở trang native full OBD, lúc quay lại sẽ bị app open đè lên. Đây đúng là lỗi "2 ad full màn cùng lúc".

**Bẫy cần tránh:** đừng bật/tắt cờ trong `onResume`/`onPause` của Fragment. Khi quay lại từ nền, `ProcessLifecycleOwner` phát ON_START **trước** khi Fragment chạy `onResume`. Lúc đó cờ đã bị `onPause` tắt rồi, nên app open vẫn hiện.

**Cách sửa:**

1. Thêm vào `AppOpenManager`: `var blockedByScreen = false`. Trong hàm kiểm tra trước khi show, đặt điều kiện `if (blockedByScreen) return` (kèm log lý do skip).
2. Trong `OnboardingActivity`, ở callback `onPageSelected(position)` của ViewPager2:
   `AppOpenManager.blockedByScreen = adapter.isNativeFullPage(position)`
   (`isNativeFullPage` dựa vào `List<ObdPage>`: trang nào là loại native full thì trả `true`.)
3. Trong `onDestroy` của `OnboardingActivity`: đặt `AppOpenManager.blockedByScreen = false`. Nếu thiếu bước này, cờ có thể còn kẹt lại sau khi đã sang Home.

Cờ đi theo "trang đang hiện" chứ không theo vòng đời, nên ra nền rồi về vẫn còn đúng giá trị.

**Test (T11):** vào OBD, vuốt tới trang native full, bấm Home, chờ 2–3 giây rồi mở lại. Kết quả đúng: không có app open. Vuốt sang trang thường, làm lại thao tác trên: app open hiện bình thường.

---

### A3. [TB] Native collapse lỗi vẫn để lại khung rỗng ở đáy (F10)

**Tại sao:** khi load lỗi, code chỉ ẩn slot ad bên trong. Wrapper bên ngoài có nền và chừa chỗ cho nút X nên vẫn hiện, thành một dải trống ở đáy màn Edge.

**Cách sửa:**
1. `loadNativeCollapse` nhận thêm tham số `wrapper: View` (khung ngoài trong `activity_edge_lighting.xml` ~460–475).
2. Ở nhánh load lỗi (cả 2 tầng), và khi `canRequest` = false ngay từ đầu: đặt `wrapper.isVisible = false`.
3. Lần reload sau 15s thành công thì mới hiện lại `wrapper`.

---

### A4. [TB] OBD: quay lại trang thì khung native bị bật lại dù đã lỗi hoặc config tắt (N13)

**Tại sao:** khi chọn trang, `OnboardingActivity` (~129–148) đặt `isVisible = true` cho khung, rồi `loadedBottom` chặn không cho load lại. Nếu lần trước khung đã lỗi và bị ẩn, giờ nó hiện lại rỗng hoặc chỉ còn shimmer chạy mãi.

**Cách sửa:** thay `loadedBottom` (kiểu true/false) bằng trạng thái theo từng slot:

```
enum class SlotState { NONE, LOADING, LOADED, FAILED }
```

- Lúc bắt đầu load → `LOADING`; load thành công → `LOADED`; lỗi ở cả 2 tầng hoặc config tắt → `FAILED`.
- Khi chọn trang: chỉ đặt `isVisible = true` nếu trạng thái là `LOADING` hoặc `LOADED`. `FAILED` thì giữ ẩn. `NONE` thì bắt đầu load.

---

### A5. [TB] Rewarded chưa có hạn 1 giờ (K13)

**Tại sao:** ad để quá 1 giờ thì show dễ lỗi hoặc không tính doanh thu. Inter và App Open đã có hạn, chỉ Reward là còn thiếu.

**Cách sửa:** làm giống inter.
1. Lưu thời điểm load theo placement: `rewardLoadTime[placement] = SystemClock.elapsedRealtime()` trong `onAdLoaded`.
2. Ở đầu hàm show reward: nếu ad đã quá 1 giờ thì bỏ ad đó (`= null`), gọi load lại, rồi đi theo nhánh "chưa có ad" (hiện toast).
3. Nếu đã có hàm `isExpired(loadTime, ttl)` cho inter thì dùng lại hàm đó.

---

### A6. [TB] Nút CTA của native full và collapse bị cắt mà không có "…" (G09)

**Tại sao:** đúng luật U2 của bạn: chữ bị cắt thì phải có dấu "…". Nút CTA đang có chiều cao cố định nhưng chưa giới hạn số dòng.

**Cách sửa:** trong `native_ad_full.xml` (~99–104) và `native_ad_collapse.xml` (~64–70), thêm vào nút CTA:
`android:maxLines="1"` và `android:ellipsize="end"`.
Sau đó test với cỡ chữ hệ thống lớn nhất.

---

### A7. [TB] Nhãn "AD" của native full chưa có cỡ chữ và màu (N04, F06)

**Tại sao:** checklist yêu cầu nhãn AD phải nổi bật. Bản Full đang để cỡ và màu mặc định, tùy theme có thể bị mờ.

**Cách sửa:** trong `native_ad_full.xml` (~49–57), cho nhãn AD dùng đúng style của bản medium: cùng `textSize`, màu chữ, nền badge. Tốt nhất tách thành một style chung, ví dụ `NativeAdLabel`, rồi cả 3 layout cùng dùng.
(Việc 11sp có đạt "15px" hay không thì xem câu 3 ở Phần B.)

---

### A8. [TB] Kiểm tra đường mở Cài đặt hệ thống (A03 – chỉ một phần là lỗi)

**Tại sao chỉ một phần:** hộp thoại xin quyền của hệ thống chỉ làm Activity chạy `onPause`, không làm app xuống nền. Vì vậy không có ON_START và app open không bật. Phần này agent báo nhầm. Lỗi thật chỉ xảy ra khi app **mở màn Cài đặt** bằng Intent, ví dụ người dùng đã từ chối quyền hẳn và bạn đưa họ sang `ACTION_APPLICATION_DETAILS_SETTINGS`.

**Cách sửa:**
1. Tìm trong project: `ACTION_APPLICATION_DETAILS_SETTINGS`, `ACTION_MANAGE`, `Settings.ACTION`.
2. Chỗ nào đang gọi `startActivity(intent)` thì đổi sang `startOutsideApp(intent)`.

**Test (T11):** từ chối quyền Camera hẳn, bấm để mở Cài đặt, rồi quay lại app. Kết quả đúng: không có app open. Thử thêm: cho phép quyền qua hộp thoại bình thường → cũng không có app open.

---

### A9. [Thấp] Kiểm tra lại config ngay trước khi show hoặc bind (K05, F05)

**Tại sao:** inter splash và native trả kết quả muộn (vài giây). Native full thì được lấy từ cache. Hiện code chỉ kiểm `canRequest` lúc bắt đầu load. Thực tế config chỉ đổi khi fetch lúc mở app, nên rủi ro thấp. Nhưng sửa thì rất rẻ.

**Cách sửa:** thêm `if (!canRequest(activity, placement)) { destroy ad; đi tiếp; return }` ở 3 chỗ:
- ngay trước `show()` của inter splash;
- trong callback native loaded, trước khi bind;
- lúc lấy native full ra khỏi cache.

---

### A10. [Thấp] Shimmer collapse đặt nền sai lớp (N08)

Đây đúng là luật bạn đã chốt: nền đặt ở khung ngoài, không đặt trên lớp shimmer.

**Cách sửa:** trong `native_loading_collapse.xml` (~3–19), bỏ `background` ở LinearLayout con. Wrapper bên ngoài đã có nền rồi, để 2 lớp nền thì shimmer sẽ bị lệch màu.

---

### A11. [Thấp] Home load native trước khi init SDK (K03)

**Tại sao:** đi đường bình thường (qua Splash) thì SDK đã init xong, nên không sao. Nhưng nếu hệ thống khôi phục thẳng vào Home sau khi kill process, request sẽ chạy trước khi init.

**Cách sửa:** trong `HomeActivity` (~57–63), đưa các lệnh `loadNative` / `loadBanner` / preload vào trong callback của `initOnce { }` mà Home đang gọi. Nếu SDK đã init sẵn thì callback chạy ngay, không bị chậm thêm.

---

### A12. [TB] Language: chọn ngôn ngữ phải đổi sang `native_language_select` (N15, P04, N10, N14)

**Tại sao:** kịch bản ghi rõ: `native_language_select` (tầng 2) / `native_language_select_2f` (tầng 1) đặt **cùng vị trí** với `native_language`, và **khi user chọn ngôn ngữ thì hiện quảng cáo này**. Code hiện chỉ load `native_language` lúc mở màn. Callback chọn ngôn ngữ không làm gì với ad, nên 2 placement select đã khai báo trong `AdIds` nhưng chưa bao giờ được gọi.

Khi nối lại luồng này, hàm `reloadNative` (~607–617) có 2 lỗ hổng mà agent đã chỉ ra:
- **N10:** đặt `container.tag = null` nhưng không vô hiệu callback của request cũ. Nếu request cũ trả về muộn, khung sẽ bị thay ad 2 lần (loading → ad A → ad B), đúng case "bug High" trong checklist.
- **N14:** gỡ view cũ nhưng không `destroy()` NativeAd cũ, nên ad cũ còn giữ bộ nhớ tới khi rời màn.

**Cách sửa:**

1. **Đánh số thế hệ cho mỗi khung:** thay `container.tag = true/null` bằng một số `Int` tăng dần. Lúc bắt đầu request thì đọc `val gen = (container.getTag(R.id.ad_gen) as? Int ?: 0) + 1` rồi ghi `gen` vào tag. Trong `onAdLoaded`: nếu tag hiện tại khác `gen` thì nghĩa là đã có request mới hơn → `ad.destroy()` rồi `return`, không bind.
   (Tạo id bằng `res/values/ids.xml`: `<item name="ad_gen" type="id"/>`.)
2. **Giữ ad đang hiện của từng khung:** lưu NativeAd đang hiện vào `container.setTag(R.id.ad_current, ad)`. Trước khi bind ad mới thì lấy ad cũ ra và `destroy()`. Khi rời màn (observer `onDestroy`) cũng destroy ad trong tag này.
3. **`reloadNative`:** tăng thế hệ (bước 1), gắn lại layout loading shimmer vào khung, rồi load theo 2 tầng: `NATIVE_LANGUAGE_SELECT_2F` trước, fail thì `NATIVE_LANGUAGE_SELECT`, fail cả 2 thì ẩn khung. Ad `native_language` cũ **giữ nguyên trên màn cho tới khi ad mới về**, sau đó mới destroy. Như vậy loading chỉ thay đúng một lần.
4. **`LanguageActivity`:** trong callback chọn ngôn ngữ (~109–114), gọi `reloadNative(...)` **chỉ ở lần chọn đầu tiên** (dùng một biến `selectReloaded`). Lần chọn sau giữ nguyên ad, tránh ad đổi liên tục mỗi lần bấm. Nếu lead muốn đổi ở mọi lần chọn thì chỉ cần bỏ biến này (câu hỏi 1 ở Phần B).

**Test:** mạng chậm (Developer options hoặc emulator để mạng 3G), mở Language, chọn ngôn ngữ thật nhanh 2–3 lần. Kết quả đúng: khung chỉ đổi ad một lần, không nhấp nháy 2 ad liên tiếp. Logcat lọc `tag:Ads` thấy request `native_language_select_2f`.

---

### Không bắt buộc (làm nếu còn thời gian)

- **K09 – log lý do skip:** thêm `Log.d(TAG, "skip <placement>: <lý do>")` ở các nhánh `return` im lặng. Không ảnh hưởng người dùng nhưng debug dễ hơn nhiều.
- **R04 – badge đổi trước khi ad đóng:** phần đổi này xảy ra **phía dưới** ad full màn nên người dùng không nhìn thấy. Có thể bỏ qua.

---

## Phần B – Cần chốt với lead trước khi sửa (B02, P13)

Gửi lead nguyên đoạn dưới đây:

> Em đang rà ads theo checklist, có mấy chỗ sheet Kb ads chưa rõ, anh/chị chốt giúp em:
> 1. **Language:** khi chọn ngôn ngữ thì đổi sang `native_language_select`. Đổi ở **lần chọn đầu tiên** thôi hay **mỗi lần** chọn? (Em đang làm lần đầu, để ad không nhấp nháy liên tục.)
> 2. **Play LED / Play ScreenLight:** 2 màn này chiếu toàn màn hình. Có được miễn `banner_all` không? (Em đề xuất không đặt, vì banner sẽ che nội dung.)
> 3. **Nhãn AD "tối thiểu 15px":** là 15px thật hay 15dp/sp? Bản medium đang dùng 11sp (trên máy thật khoảng 30px trở lên).
> 4. **Reward lỗi load:** khi ad không load được, chỉ báo toast hay cho người dùng dùng miễn phí lần đó?

Chỉ có câu 2 là quyết định xem B02 / P13 có phải lỗi hay không. 3 câu còn lại chỉ để chốt cách làm: A12 và A7 vẫn làm theo đề xuất trong file, lead trả lời khác thì chỉnh lại sau.

---

## Phần C – Báo nhầm hoặc do luật viết chưa rõ, không sửa code

| Mã | Vì sao bỏ qua |
|---|---|
| N05 | Luật gốc ý là tiêu đề **được phép** cắt sau 25 ký tự (phải hiện được ít nhất 25 ký tự), chứ không phải tối đa 25. Code ellipsize theo bề rộng là đúng. Chỉ cần kiểm layout hiện được từ 25 ký tự trở lên. |
| N06 | Icon là asset không bắt buộc (nhiều ad không có icon). Bản medium không có icon vẫn hợp lệ. |
| N07 (collapse) | Collapse là layout nhỏ, không dùng MediaView là bình thường. Luật 120×120dp chỉ áp cho layout có media. Bản Full thì đưa vào test tay trên màn thấp (T04). |
| P15 | Kịch bản ghi: Flash Alert hiện inter khi user **back ở full luồng** (Incoming Calls, SMS, Notification), tức là back từ màn chi tiết của từng luồng. `AlertDetailActivity` có `inter_back` là đúng; màn danh sách không cần. |
| P10, K15 | Kịch bản không có placement "inter camera" riêng. Camera nằm trong danh sách nút của `inter_home`, và code đã gọi đúng. Dòng "Flashlight – inter (camera)" là do tài liệu luật ghi sai; dòng này đã được xóa khỏi tài liệu. |
| K07 | Không retry khi Firebase báo throttle là cố ý: retry lúc đó chỉ bị chặn tiếp. |
| K11 | Splash chỉ chạy lúc cold start, chưa có mốc interval nào trước đó. |
| B01 | Splash dùng ConstraintLayout nhưng banner vẫn neo đáy. Luật "root LinearLayout" chỉ là cách làm gợi ý, không phải yêu cầu. |
| R06 | "Đang khóa thì return im lặng" chỉ xảy ra khi đang có một ad full khác trên màn, nên người dùng không thể bấm được. |

Các mục **CẦN TEST TAY** (T01–T13) trong báo cáo vẫn giữ nguyên. Làm xong Phần A thì chạy hết các bài test đó một lượt.

---

## Nếu muốn giao Phần A cho agent

```
Đọc docs/SUA_THEO_AUDIT_VIET_TAY.md. Chỉ làm các mục A1 → A12 trong Phần A, đúng theo cách sửa đã ghi; không sửa gì thuộc Phần B và C.
Mỗi mục là 1 commit riêng trên branch fix/ads-audit, message dạng "A1: ...". Không merge.
Không đổi logic khóa fullscreen, interval, thứ tự Splash và các luồng không được nhắc tới.
Xong thì liệt kê: mục nào đã làm, file:dòng đã sửa, mục nào không làm được và lý do.
```
