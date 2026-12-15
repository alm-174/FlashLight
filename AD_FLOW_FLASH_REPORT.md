# AD_FLOW_FLASH_REPORT

Branch làm việc: `af-ads` (HEAD hiện tại; `feature/ads-lib` vẫn nằm ở commit cũ `1b17291`, không bị di chuyển). Không merge, không push. Chỉ dùng ID test, không sửa `:ads`.

> Lưu ý commit: cây làm việc còn rất nhiều thay đổi chưa commit từ các việc trước. Mỗi commit chỉ `git add` đúng các file của việc đó, nhưng những file này vốn đã có thay đổi cũ nên diff của chúng chứa cả phần cũ.

## Việc 1 — AdsMode đặt trong code, trả lại Privacy Policy

Commit: `2deea84 debug: AdsMode set in code, restore Privacy Policy row`

**Tạo mới:** `core/ads/AdsModeOverride.kt` (`object AdsModeOverride { val MODE: AdsMode }`).
**Sửa:** `AdConfig.kt` (`debugOverride` giờ là getter chỉ đọc `AdsModeOverride.MODE` ở bản debug, release luôn AUTO; `isFullAds`: FORCE_NORMAL=false, FORCE_FULL=true, AUTO=Remote Config), `SplashActivity.kt` (bỏ inject và đọc store), `SettingsActivity.kt` (bỏ `setupDebugAdsMode`, dialog chọn mode, `restartForAdsMode`, các import liên quan), `activity_settings.xml` (bỏ `rowDebugAdsMode`), `values/strings.xml` (bỏ `settings_debug_ads_mode`).
**Xóa:** `core/ads/AdsModeStore.kt` (DataStore key `debug_ads_mode`). Grep `AdsModeStore|adsModeStore|debug_ads_mode|settings_debug_ads_mode|rowDebugAdsMode` trong `app/src` → không còn tham chiếu.

**Cách đổi mode:** sửa `AdsModeOverride.MODE` (AUTO / FORCE_NORMAL / FORCE_FULL) rồi build lại. Hiện trong cây làm việc giá trị là `FORCE_NORMAL` (do bạn đặt tay); bản đã commit là `AUTO` và file này KHÔNG nằm trong commit 2.

**Privacy Policy:** trong layout, hàng `rowPolicy` ("Policy setting") KHÔNG bị công tắc thay thế, nó nằm riêng và vẫn còn từ trước (đã xác nhận trên màn Settings của emulator: Language, Share, Rate app, Policy setting; không còn hàng debug). Lịch sử git cho thấy hàng này chưa từng có hành vi click (click của "privacy" ban đầu là `//openUrl(getString(R.string.privacy_policy_url))` đã bị comment từ trước), nên không có hành vi gốc nào để khôi phục. `rowPrivacy` ("Privacy options", gọi `ConsentManager.launchPrivacyForm`) vẫn giữ nguyên, chỉ hiện khi cần consent. Không tìm thấy tag `before-ads-lib` (repo không có tag nào) nên dùng `git log`/`git show` để đối chiếu.
**Chưa làm / cần bạn quyết:** có gán `openUrl(privacy_policy_url)` cho `rowPolicy` hay không (`privacy_policy_url` hiện là `https://example.com/privacy`).

## Việc 2 — Nguyên nhân màn cũ chớp

Log tạm `AdFlow` (`core/ads/utils/AdFlowLog.kt`, chỉ chạy khi `BuildConfig.DEBUG`) gắn ở: `forceShowInterstitial`, mọi callback inter, load native full, `NativeFullDialog` (show/onViewCreated/bind/onStart/đóng/onDestroyView), điều hướng, và onCreate/onStart/onResume/onPause/onStop/onDestroy của mọi Activity (qua `ActivityLifecycleCallbacks` trong `App`).

### 2.2 Đọc thư viện (`InterstitialAdsHelper`, `AdmobInterstitialAdFactoryImpl`)
- `onAdClose` được gọi NGAY trong `onAdDismissedFullScreenContent` (không Handler/postDelayed). Callback này sớm nhất khi inter đóng.
- `onNextAction` KHÔNG được gọi khi inter đóng bình thường; nó chỉ được gọi ở các nhánh không hiện được quảng cáo (interval không hợp lệ, quảng cáo chưa sẵn, lỗi show). Trước khi hiện, thư viện đợi tối đa 1200ms cho quảng cáo sẵn rồi hiện dialog loading 800ms (`delay(800)`) rồi mới `show`, dialog loading tắt sau 1000ms.
- Vì vậy mã trước khi sửa dùng `onAdClose` nhưng lại bọc trong `lifecycle.withResumed` → phải đợi host RESUMED.

### Log TRƯỚC khi sửa (FORCE_FULL, ScreenLight → inter_back, emulator chậm)
```
48.325 inter.onAdClose
48.329 AdActivity.onPause
48.421 ScreenLightActivity.onResume        (+96ms)  ← màn cũ hiện ra
48.451 withResumed vào inter_back          (+126ms)
48.458 dialog.show()                       (+133ms)
48.526 dialog.onViewCreated
48.720 dialog.onStart                      (+395ms) ← dialog mới lên
49.138 AdActivity.onStop                   (+813ms)
-- 12 giây sau, bấm X --
00.561 dialog.closeAndReport
00.664 fragmentResult: điều hướng (finishHost=true)   (+103ms)
00.699 dialog.onDestroyView                (+138ms) ← dialog biến mất TRƯỚC
00.763 ScreenLightActivity.onPause         (+202ms)
00.950 HomeActivity.onStart                (+389ms)
00.964 HomeActivity.onResume               (+403ms)
```
Mới chỉ có 1 lượt inter_back ở trạng thái "trước". Lượt inter_home KHÔNG ghi được log "trước" (xem phần chưa làm).

### Kết luận nguyên nhân
- **Chớp 1 (sau inter):** `finishShow` chờ `lifecycle.withResumed` rồi mới `dialog.show()`. Khi `AdActivity` đóng, màn host resume lúc +96ms nhưng dialog chỉ lên lúc +395ms (show lúc +133ms, tạo view/onStart thêm ~260ms). Khoảng ~300ms màn host hiện ra giữa inter và native full. Native đã load sẵn từ trước nên KHÔNG phải do chờ load; nguyên nhân là chờ RESUMED + thời gian dựng dialog.
- **Chớp 2 (sau X):** `closeAndReport` gọi `dismissAllowingStateLoss()` trước rồi mới bắn Fragment Result; listener điều hướng chạy sau (+103ms). Dialog bị hủy lúc +138ms, trước khi host `finish`/màn mới lên (+389ms) → ~250ms màn cũ lộ ra.

## Việc 3 — Sửa

Commit: `ads: fix screen flash around inter + native full after inter` (xem `git log`).

- 3.1 Load trước: giữ nguyên và đã có sẵn (`NativeFullAds.preload` trong `InterAdsUtils.show` khi có native full, và trong `setupInterBackToHome`). Native chưa có/hết hạn → bỏ qua dialog, đi tiếp ngay.
- 3.2 `finishShow` chạy ngay trong `onAdClose`, không `withResumed`; `NativeFullDialog.showIfReady` tự kiểm tra `!isFinishing && !isDestroyed && !isStateSaved` (+ config/consent/native sẵn), nếu không thỏa thì đi tiếp. `withResumed` chỉ còn dùng cho nhánh không mở dialog (`go()`).
- 3.3 Lớp che: `core/ads/utils/ScreenCover.kt` (View đen, clickable, add vào `android.R.id.content`). Hiện ngay trước `forceShowInterstitial` chỉ khi native full đã load sẵn; ẩn ở `NativeFullDialog.onStart`, `closeAndReport`, và mọi nhánh không mở dialog (inter lỗi / interval không hợp lệ / native hết hạn / activity đang đóng).
- 3.4 Bấm X: `closeAndReport` giờ gọi `startActivity` / `finish` TRƯỚC, `overridePendingTransition(0,0)`, rồi đóng dialog sau. Trường hợp finish host (inter_back) dialog đi cùng Activity; trường hợp có destination thì dialog bị dismiss khi host `onStop`; không còn Fragment Result.
- 3.5 `onStart`: `setBackgroundDrawable(ColorDrawable(Color.BLACK))`, `setWindowAnimations(0)`, `MATCH_PARENT`x`MATCH_PARENT`.
- 3.6 Giữ nguyên: X sau `time_close_native_full_after_inter`, Back chỉ có tác dụng khi `canClose`, `AppOpenResume.blockedByScreen`, `once` (`go`, `reported`).
- 3.7 Log `AdFlow` được giữ nhưng chỉ chạy khi `BuildConfig.DEBUG` (`adFlow()`), không ảnh hưởng release.

### Log SAU khi sửa (FORCE_FULL, LedActivity → inter_back, bản trước tweak dismiss)
```
17.140 inter.onAdClose
17.144 dialog.show()                       (+4ms)   ← trước: +133ms
17.179 openedFull=true
17.210 AdActivity.onPause
18.375 dialog.onViewCreated
18.483 dialog.onStart                      (+1343ms, emulator rất chậm) 
18.552 LedActivity.onResume                ← sau khi dialog đã start
-- bấm X --
59.007 dialog.closeAndReport
59.152 điều hướng finishHost=true          (+145ms)
59.310 LedActivity.onPause
59.314 dialog.onDestroyView                ← vẫn sau finish
59.462 HomeActivity.onStart / 59.485 onResume
```
Sau log này mình đổi thêm: khi `finishHost` thì KHÔNG dismiss sớm (dialog đi cùng Activity), vì log cho thấy dialog vẫn biến mất ~150ms trước khi Home start. Bản build cuối này CHƯA có log chạy lại đầy đủ.

### Kết quả các ca kiểm tra
| Ca | Kết quả |
|---|---|
| FORCE_FULL inter_back → native full → X → Home | Chạy được 1 lượt trên bản trước tweak cuối: dialog mở +4ms sau onAdClose, X → Home. Chưa quay `screenrecord` / xem từng frame. |
| FORCE_FULL inter_home → native full → X → màn tiếp theo (nhánh destination) | CHƯA kiểm tra (chưa chạy trọn được; nhánh code đã viết). |
| Native hết hạn cache (60s) lúc inter đóng | Đã gặp 2 lần trên emulator: `skip native_full_after_inter: native chưa load hoặc cache hết hạn`, đi tiếp ngay, lớp che đã ẩn, không kẹt màn đen. |
| Inter không hiện (interval không hợp lệ) | Đã gặp nhiều lần (`Show ads interval InValid` → `onNextAction`): đi tiếp ngay, không màn đen. |
| Chế độ máy bay, Home rồi quay lại khi đang xem native full, xoay màn hình khi dialog hiện, FORCE_NORMAL | CHƯA kiểm tra. |
| `screenrecord` xem từng frame | CHƯA làm. |

## Việc 3 (bản 2) — native full SAU INTER chuyển từ Dialog sang Activity

Thay cho cách Dialog + lớp che ở trên (Splash/OBD vẫn dùng `NativeFullDialog`, không động tới).

- 3.1 `ui/ads/NativeFullAfterInterActivity.kt` (khai báo trong manifest, theme `Theme.App.NativeFullAfterInter`: nền đen, không ActionBar, `windowAnimationStyle` tắt). Tái sử dụng layout `dialog_native_full` + `applyCloseStatusBarInset`, layout `native_full_paid`. X hiện sau `time_close_native_full_after_inter`, Back chỉ có tác dụng sau khi X hiện (`OnBackPressedDispatcher`), App Open tắt khi vào và bật lại khi ra; đã thêm vào `listClassInValid` của `AppResumeAdHelper` (và điều kiện `canShow` trong `AppOpenResume`).
- 3.2 `core/ads/utils/NativeFullHolder.kt` giữ native đã load (không qua Intent, không giữ Context). Holder rỗng (process bị kill) → đi thẳng màn tiếp theo rồi finish. Destroy native + xóa holder trong `onDestroy` (bỏ qua khi đổi cấu hình để xoay màn hình không mất quảng cáo; mốc đếm ngược cũng giữ trong holder).
- 3.3 Màn tiếp theo nhận qua extra `destination` (Intent). Bấm X: `startActivity(đích)` trước, `finish()` sau, tắt hiệu ứng (API 34+: `overrideActivityTransition`, thấp hơn: `overridePendingTransition(0,0)`), có cờ `closed` chống bấm 2 lần. inter_back: màn con `finish()` ngay khi mở Activity native full, X chỉ cần finish để về Home.
- 3.4 Load trước: giữ nguyên `NativeFullAds.preload` trước khi hiện inter. Native chưa có/lỗi → `launchIfReady` trả false và đi tiếp ngay.
- 3.5 `startActivity` gọi trực tiếp trong `onAdClose` (callback sớm nhất; `onNextAction` không được gọi khi inter đóng bình thường) — không post/delay, không đợi RESUMED.
- 3.6 `InterAdsUtils` không còn gọi `NativeFullDialog`. `NativeFullDialog` giữ lại cho Splash.
- 3.7 Đã xóa `ScreenCover` và mọi tham chiếu.
- 3.8 Log `AdFlow` vẫn còn nhưng chỉ chạy khi `BuildConfig.DEBUG`.

### Log đo trên emulator (FORCE_FULL, chạy tự động bằng script bấm X theo log; không bấm quảng cáo)

**inter_home (có màn đích, Home → LedActivity):**
```
36.973 inter.onAdClose
36.985 openedFull=true
37.126 NativeFullAfterInterActivity.onCreate     (+153ms)
37.207 NativeFullAfterInterActivity.onResume     (+234ms)   (Home không resume giữa chừng)
37.964 HomeActivity.onStop
-- bấm X --
43.601 đóng, startActivity(Led)
43.707 NativeFullAfterInterActivity.onPause
44.068 LedActivity.onCreate
45.592 LedActivity.onResume                       (Home không resume)
```
**inter_back (LedActivity → Home):**
```
08.552 inter.onAdClose
08.579 openedFull=true
08.723 NativeFullAfterInterActivity.onCreate     (+171ms)
08.826 NativeFullAfterInterActivity.onResume     (+274ms)   (LedActivity không resume lại)
09.409 LedActivity.onStop / 09.560 onDestroy     (finish ngay khi mở)
-- bấm X --
15.027 đóng
15.141 NativeFullAfterInterActivity.onPause
15.280 HomeActivity.onResume                      (+253ms)
```
Trong cả hai luồng, màn hiện tại (Home / màn con) KHÔNG resume giữa inter và native full, và KHÔNG resume giữa native full và màn tiếp theo (khác bản Dialog: màn cũ resume +96ms sau inter). Chưa quay `screenrecord` nên chưa xem từng frame bằng mắt; độ trễ tuyệt đối trên emulator rất chậm (LedActivity.onCreate mất ~1,2s).

Chưa kiểm tra: chế độ máy bay, native không load được (sau bản Activity), bấm Home khi đang xem, xoay màn hình, process-kill/holder rỗng, FORCE_NORMAL.

## Những chỗ DỪNG / chưa làm và lý do
- Không đo được 3 lượt cho inter_home và inter_back như yêu cầu: emulator và công cụ điều khiển xử lý thao tác trễ nhiều giây (có lần quảng cáo đã mở 17 giây trước khi mình đóng được), preload native hết hạn 60s trước khi bấm X, và nhiều lần thao tác chạm rơi vào màn khác. Chỉ có 1 mẫu "trước" và 1 mẫu "sau" (đều inter_back).
- Không có quay màn hình `screenrecord`; kết luận "không còn chớp" dựa trên log thời gian, chưa kiểm bằng mắt từng frame.
- Phần dismiss theo host `onStop` (nhánh destination) và việc không dismiss khi `finishHost` là thay đổi sau lượt test cuối, chưa chạy lại.
- Nếu bản đầy đủ chưa hết chớp, nguyên nhân còn lại có thể là thời gian dựng dialog trên máy chậm (log cho thấy `onViewCreated` trễ hơn 1 giây trên emulator); lớp che đen vẫn phủ ở khoảng đó.
- Không sửa `:ads`. Không có thay đổi nào cần thư viện.
