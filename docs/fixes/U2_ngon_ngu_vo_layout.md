# U2 — Đổi ngôn ngữ làm vỡ layout (chữ dài cắt/đè/tràn)

> Phạm vi điều tra: chỉ đọc code, không sửa file `.kt`/`.xml` nào. File này là hướng dẫn để dev tự tay sửa.
> Mọi tên id/dimen/string dưới đây lấy **đúng** từ code hiện có trong project (đường dẫn đầy đủ: `C:\Users\Lam\AndroidStudioProjects\FlashLight`).

## 0. Các ngôn ngữ hiện có

`app/src/main/res/` có các thư mục: `values` (mặc định, English), `values-de`, `values-es`, `values-fr`, `values-hi`, `values-in` (Indonesia), `values-it`, `values-ja`, `values-ko`, `values-pt`, `values-vi`. Mỗi ngôn ngữ có 2 file: `strings.xml` và `strings_features.xml`.

So sánh với `values/strings.xml` (English), các chuỗi **dài hơn rõ rệt** tìm được:

| String resource | English (gốc) | Bản dịch dài hơn | Dùng ở layout nào |
|---|---|---|---|
| `home_play_now` | "Play Now!" (9 ký tự) | DE: "Jetzt abspielen!" (16 ký tự, +78%) | `activity_home.xml` → `btnPlayNow` |
| `home_alert_action` | "Set Up Alerts" (13 ký tự) | PT: "Configurar Alertas" (19 ký tự, +46%) | `activity_home.xml` → `btnSetUpAlerts` |
| `home_flash_action` | "Explore Modes" (13 ký tự) | PT: "Explorar Modos" (14), DE: "Modi entdecken" (14) | `activity_home.xml` → `btnExploreModes` |
| `home_edge_title` | "Edge Lighting" (13 ký tự) | PT: "Iluminação de Borda" (20 ký tự, +54%) | `activity_home.xml` → thẻ Edge Lighting |
| `settings_policy` | "Policy setting" (14 ký tự, 2 từ) | DE: "Richtlinieneinstellungen" (24 ký tự, **1 từ liền, không có dấu cách để xuống dòng**) | `activity_settings.xml` → `rowPolicy` (`view_settings_row.xml`) |

Ghi chú: file `values/strings.xml` không có `strings_features.xml` riêng (các chuỗi phụ như `alert_access_title`, `edge_cat_*`... nằm chung trong `values/strings.xml`, còn các file `values-xx/strings_features.xml` chỉ chứa phần dịch bổ sung). Ví dụ thêm (không nằm trong các layout phải sửa ở đây nhưng minh họa rõ kiểu lỗi "từ ghép tiếng Đức không có dấu cách"): `alert_access_title` EN "Allow notification access" (25 ký tự) → DE "Benachrichtigungszugriff erlauben" (33 ký tự, từ đầu dài 24 ký tự liền không ngắt được).

## 1. Hiện tượng

Khi đổi ngôn ngữ app sang tiếng Đức (de) hoặc tiếng Bồ Đào Nha (pt) qua màn Language, các màn Home và Settings bị:
- Chữ trong nút "Play Now!" (`btnPlayNow`) bị cắt/đè vì nút có kích thước cố định cả chiều rộng và chiều cao.
- Chữ trong nút "Explore Modes" / "Set Up Alerts" có thể bị cắt trên dưới khi xuống dòng vì nút có chiều cao cố định.
- Tiêu đề thẻ "Edge Lighting" khi dịch dài ("Iluminação de Borda") có thể xuống dòng làm layout không đều.

## 2. Nguyên nhân

### 2.1. `activity_home.xml` — nút `btnPlayNow` (lỗi chính, mức độ cao)

File: `app/src/main/res/layout/activity_home.xml`, trong hàng "① HÀNG TRÊN: icon | Hero Section / LED | Play Now!":

```xml
<TextView
    android:id="@+id/btnPlayNow"
    android:layout_width="@dimen/home_play_now_width"
    android:layout_height="@dimen/home_small_button_height"
    android:background="@drawable/bg_button_gradient"
    app:fontFamily="@font/pathway_extreme_bold"
    android:foreground="?attr/selectableItemBackground"
    android:gravity="center"
    android:text="@string/home_play_now"
    android:textColor="@color/on_primary"
    android:textSize="14sp" />
```

`home_play_now_width = 100dp` và `home_small_button_height = 36dp` (xem `app/src/main/res/values/dimens.xml`) đều là **số đo cố định** cho CẢ chiều rộng và chiều cao. `TextView` này không có `android:maxLines`, không có `android:ellipsize`, không có `android:singleLine`. Khi text là "Play Now!" (9 ký tự) thì vừa 1 dòng trong 100dp ở 14sp. Nhưng khi đổi ngôn ngữ sang `values-de` thì `home_play_now` = "Jetzt abspielen!" (16 ký tự) — không đủ chỗ trong 100dp, TextView mặc định sẽ tự xuống dòng (word-wrap) vì không có `singleLine`/`maxLines`. Nhưng `android:layout_height` lại bị khoá cứng ở 36dp (không phải `wrap_content`), nên khi chữ xuống 2 dòng, dòng thứ 2 sẽ bị cắt/tràn ra ngoài khung nút (nút không tự cao lên được).

So sánh để thấy rõ đây là bug: toàn bộ các style nút dùng chung trong `app/src/main/res/values/styles.xml` (`Widget.App.Button.Filled`, `Widget.App.Button.Gradient`, `Widget.App.Button.Small`...) đều dùng `android:minHeight` (ví dụ `<item name="android:minHeight">@dimen/button_height_small</item>` trong `Widget.App.Button.Gradient`) — `minHeight` cho phép nút tự cao thêm nếu chữ xuống dòng. Nhưng `btnPlayNow` trong `activity_home.xml` lại là một `TextView` thủ công, không dùng các style trên, và set `android:layout_height` (cố định) thay vì `minHeight`. Đây chính là chỗ không đồng nhất gây lỗi.

### 2.2. `activity_home.xml` — nút `btnExploreModes` / `btnSetUpAlerts` (mức độ trung bình)

Cùng file, trong 2 thẻ nhỏ "Flash" và "Flash Alert":

```xml
<TextView
    android:id="@+id/btnExploreModes"
    android:layout_width="match_parent"
    android:layout_height="@dimen/home_small_button_height"
    android:layout_marginTop="@dimen/home_inner_gap"
    android:background="@drawable/bg_home_button_flash"
    android:foreground="?attr/selectableItemBackground"
    app:fontFamily="@font/pathway_extreme_medium"
    android:gravity="center"
    android:text="@string/home_flash_action"
    android:textColor="@color/text_primary"
    android:textSize="@dimen/home_text_caption" />
```

(và tương tự `btnSetUpAlerts` với `@string/home_alert_action`). Chiều rộng ở đây là `match_parent` nên đỡ hơn `btnPlayNow`, nhưng `android:layout_height="@dimen/home_small_button_height"` (36dp) vẫn là **cố định**, và cũng không có `maxLines`/`ellipsize`/`autoSize`. Mỗi thẻ chỉ chiếm nửa màn hình (`layout_width="0dp"` + `layout_weight="1"` của `cardFlash`/`cardAlert`), nên trên màn hình nhỏ (320dp) với chữ dài như `home_alert_action` bản PT "Configurar Alertas" (19 ký tự) ở cỡ chữ `home_text_caption` (12sp), nguy cơ xuống dòng là có thật → bị cắt bởi chiều cao cố định 36dp.

**Nghi ngờ** (cần tự xác nhận bằng cách đổi app sang PT và xem trên máy ảo màn hình nhỏ ~360dp hoặc nhỏ hơn, hoặc dùng pseudo-locale `en-XA`): Không chắc 100% xuống dòng trên màn hình phổ biến hiện tại (360–412dp), nhưng với font-scale lớn (Cài đặt hệ thống → Cỡ chữ to) thì chắc chắn sẽ xuống dòng và bị cắt.

### 2.3. `activity_home.xml` — tiêu đề thẻ `home_edge_title` / `home_screenlight_title` (mức độ thấp, cosmetic)

```xml
<TextView
    android:layout_width="wrap_content"
    android:layout_height="wrap_content"
    app:fontFamily="@font/pathway_extreme_medium"
    android:text="@string/home_edge_title"
    android:textColor="@color/text_primary"
    android:textSize="@dimen/home_text_card_title" />
```

TextView này `wrap_content` cả 2 chiều, nằm trong `LinearLayout` con `layout_width="0dp" layout_weight="1"` (an toàn về chiều ngang, không tràn). Không có `maxLines`/`ellipsize`. `home_edge_title` bản PT là "Iluminação de Borda" (20 ký tự) dài hơn "Edge Lighting" (13 ký tự) 54%. Vì cột chứa title+desc có `layout_width="0dp"` + `layout_weight="1"` nên khi dịch dài, title có thể tự xuống dòng — không bị cắt (vì height là `wrap_content` và card cha cũng `wrap_content`), nhưng layout sẽ **không đều** so với thiết kế gốc 1 dòng (hàng cao hơn, icon/nút mũi tên bên phải lệch tâm theo chiều cao mới). Đây không phải lỗi "vỡ" nghiêm trọng như 2.1/2.2, nhưng nên thêm `maxLines="1"` + `ellipsize="end"` để giữ đúng ý đồ thiết kế 1 dòng.

### 2.4. `view_settings_row.xml` — đã làm ĐÚNG, dùng để đối chiếu

```xml
<TextView
    android:id="@+id/tvTitle"
    android:layout_width="0dp"
    android:layout_height="wrap_content"
    android:layout_marginStart="4dp"
    android:layout_weight="1"
    android:ellipsize="end"
    app:fontFamily="@font/pathway_extreme_medium"
    android:singleLine="true"
    android:textColor="@color/text_primary"
    android:textSize="16sp"
    tools:text="Language" />
```

Đây là ví dụ **đúng chuẩn**: `0dp` + `layout_weight="1"` + `singleLine="true"` + `ellipsize="end"`. Dù `settings_policy` dịch sang DE dài gấp rưỡi ("Richtlinieneinstellungen"), dòng này không vỡ vì đã được bọc đúng cách. Dùng làm mẫu khi sửa các TextView khác.

Tuy vậy, `tvValue` trong cùng file (hiển thị tên ngôn ngữ đang chọn ở hàng Language) lại **chưa có** `maxLines`/`ellipsize`:

```xml
<TextView
    android:id="@+id/tvValue"
    android:layout_width="wrap_content"
    android:layout_height="wrap_content"
    app:fontFamily="@font/pathway_extreme_medium"
    android:textColor="@color/primary"
    android:textSize="16sp"
    android:visibility="gone"
    tools:text="English"
    tools:visibility="visible" />
```

Toàn bộ hàng `view_settings_row.xml` có chiều cao cố định `@dimen/settings_row_height` (56dp, xem `app/src/main/res/values/dimens.xml`). **Nghi ngờ** (mức độ thấp, vì tên ngôn ngữ như "Indonesia", "Português" đều ngắn và không đổi theo ngôn ngữ app — các chuỗi `language_vi`, `language_pt`, `language_in`... trong `values/strings.xml` đều có `translatable="false"` và không bị override ở `values-de`/`values-pt`): nên thêm `maxLines="1"` phòng hờ cho tương lai (thêm ngôn ngữ mới có tên dài).

### 2.5. `item_selectable_row.xml` (danh sách chọn ngôn ngữ) — mức độ thấp/nghi ngờ

```xml
<TextView
    android:id="@+id/tvName"
    android:layout_width="0dp"
    android:layout_height="wrap_content"
    android:layout_marginStart="@dimen/space_12"
    android:layout_weight="1"
    android:textAppearance="@style/TextAppearance.App.Subhead"
    android:textColor="@color/text_primary"
    tools:text="English" />
```

Chiều rộng đã đúng (`0dp` + `layout_weight="1"`), nhưng **chưa có** `maxLines`/`ellipsize`, trong khi `MaterialCardView` cha có chiều cao cố định `android:layout_height="@dimen/language_item_height"` (60dp, xem `dimens.xml`). **Nghi ngờ thấp**: như đã nói ở 2.4, tên ngôn ngữ hiển thị (`language_vi`, `language_en`...) là tên bản ngữ cố định (`translatable="false"`), không đổi theo locale app, nên hiện tại khó xuống dòng. Nhưng đây vẫn là lỗ hổng nếu sau này thêm ngôn ngữ có tên dài (ví dụ "Bahasa Indonesia" thay cho "Indonesia"), nên vẫn đáng sửa phòng ngừa.

### 2.6. `activity_onboarding.xml`, `fragment_onboarding_page.xml`, `activity_permission.xml` — đã làm ĐÚNG phần lớn

- `fragment_onboarding_page.xml`: `tvTitle` và `tvDescription` đều `layout_width="0dp"` + `app:layout_constraintStart_toStartOf="parent"` + `app:layout_constraintEnd_toEndOf="parent"` + `layout_height="wrap_content"` — tự co giãn 2 chiều, không cần sửa.
- `activity_onboarding.xml`: `btnNext` (style `Widget.App.Button.Pill`) dùng `layout_width="wrap_content"` + `layout_height="wrap_content"` với style có `minHeight="40dp"` — tự giãn theo chữ, không cần sửa.
- `activity_permission.xml`: `tvTitle`, `tvMessage` đều `0dp` + constraint 2 đầu + `wrap_content` height — an toàn. Riêng `btnContinue` (`MaterialButton`, style `Widget.App.Button.Filled`) bị **override** `android:layout_height="48dp"` cố định ngay trong `activity_permission.xml` (đè lên `minHeight` của style). **Nghi ngờ thấp** vì text `common_continue` ("Continue") ngắn ở mọi ngôn ngữ đã kiểm tra (DE "Weiter", PT "Continuar"), nhưng vẫn là một chỗ không nên hard-code `layout_height` đè lên style đã thiết kế `minHeight` — nên đổi sang `wrap_content` để nhất quán, tự kiểm tra lại bằng pseudo-locale.

## 3. Cách sửa

### 3.1. `activity_home.xml` — `btnPlayNow`

**(a) Mở `app/src/main/res/layout/activity_home.xml`, tìm đoạn (trong hàng "① HÀNG TRÊN"):**

```xml
                        <TextView
                            android:id="@+id/btnPlayNow"
                            android:layout_width="@dimen/home_play_now_width"
                            android:layout_height="@dimen/home_small_button_height"
                            android:background="@drawable/bg_button_gradient"
                            app:fontFamily="@font/pathway_extreme_bold"
                            android:foreground="?attr/selectableItemBackground"
                            android:gravity="center"
                            android:text="@string/home_play_now"
                            android:textColor="@color/on_primary"
                            android:textSize="14sp" />
```

**(b) Thay bằng:**

```xml
                        <TextView
                            android:id="@+id/btnPlayNow"
                            android:layout_width="@dimen/home_play_now_width"
                            android:layout_height="@dimen/home_small_button_height"
                            android:background="@drawable/bg_button_gradient"
                            app:fontFamily="@font/pathway_extreme_bold"
                            android:foreground="?attr/selectableItemBackground"
                            android:gravity="center"
                            android:maxLines="1"
                            android:autoSizeTextType="uniform"
                            app:autoSizeMinTextSize="9sp"
                            app:autoSizeMaxTextSize="14sp"
                            app:autoSizeStepGranularity="1sp"
                            android:text="@string/home_play_now"
                            android:textColor="@color/on_primary"
                            android:textSize="14sp" />
```

**(c) Giải thích:** Đây là nút chữ cố định cả chiều rộng (100dp) lẫn chiều cao (36dp) đặt cạnh icon + tiêu đề LED trong một hàng cũng có chiều cao cố định (42dp) — không có chỗ để tự giãn cao, nên **không thể** đổi `layout_height` sang `wrap_content` (sẽ phá vỡ hàng 42dp đã được định sẵn theo Figma — xem comment đầu `activity_home.xml`: "số đo lấy trực tiếp từ Figma"). Giải pháp đúng ở đây là ép chữ luôn nằm **1 dòng** (`maxLines="1"`) và cho chữ **tự co nhỏ cỡ chữ** (`autoSizeTextType="uniform"` với khoảng 9sp–14sp) để câu dài như "Jetzt abspielen!" vẫn hiển thị đủ chữ, không bị cắt, chỉ nhỏ chữ lại thay vì tràn khung. `autoSizeTextType` chỉ hoạt động trên API 26+ (project có `minSdk = 26` trong `app/build.gradle.kts`, nên dùng được thẳng `android:autoSizeTextType` không cần `androidx.appcompat.widget.AppCompatTextView` wrapper).

### 3.2. `activity_home.xml` — `btnExploreModes` và `btnSetUpAlerts`

**(a) Mở `app/src/main/res/layout/activity_home.xml`, tìm (trong thẻ Flash):**

```xml
                    <TextView
                        android:id="@+id/btnExploreModes"
                        android:layout_width="match_parent"
                        android:layout_height="@dimen/home_small_button_height"
                        android:layout_marginTop="@dimen/home_inner_gap"
                        android:background="@drawable/bg_home_button_flash"
                        android:foreground="?attr/selectableItemBackground"
                        app:fontFamily="@font/pathway_extreme_medium"
                        android:gravity="center"
                        android:text="@string/home_flash_action"
                        android:textColor="@color/text_primary"
                        android:textSize="@dimen/home_text_caption" />
```

và tìm đoạn tương tự cho `btnSetUpAlerts` (trong thẻ Flash Alert, cùng cấu trúc, khác id và `@string/home_alert_action`).

**(b) Thay bằng (áp dụng cho CẢ 2 nút, chỉ khác `android:id` và `android:text`):**

```xml
                    <TextView
                        android:id="@+id/btnExploreModes"
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:minHeight="@dimen/home_small_button_height"
                        android:layout_marginTop="@dimen/home_inner_gap"
                        android:background="@drawable/bg_home_button_flash"
                        android:foreground="?attr/selectableItemBackground"
                        app:fontFamily="@font/pathway_extreme_medium"
                        android:gravity="center"
                        android:maxLines="2"
                        android:text="@string/home_flash_action"
                        android:textColor="@color/text_primary"
                        android:textSize="@dimen/home_text_caption" />
```

**(c) Giải thích:** Khác với `btnPlayNow` (bị kẹp trong hàng cao cố định), 2 nút này đứng **riêng một dòng** ở cuối thẻ, phía dưới không còn gì khác — nên có thể an toàn đổi `layout_height` cố định sang `wrap_content` + `minHeight="@dimen/home_small_button_height"` (giữ nguyên 36dp làm chiều cao tối thiểu, giống cách các style `Widget.App.Button.*` trong `styles.xml` đã làm). Nhờ vậy nếu chữ dịch dài phải xuống dòng, nút tự cao thêm thay vì cắt chữ. Thêm `android:maxLines="2"` để chặn trường hợp chữ quá dài xuống 3-4 dòng làm 2 thẻ Flash/Flash Alert lệch chiều cao nhau quá nhiều (2 thẻ nằm cạnh nhau trong 1 `LinearLayout orientation="horizontal"` với `baselineAligned="false"`, nên lệch chiều cao vẫn ổn về kỹ thuật nhưng xấu về thẩm mỹ nếu lệch quá nhiều).

### 3.3. `activity_home.xml` — tiêu đề `home_edge_title` (và tương tự `home_screenlight_title`)

**(a) Tìm (trong "THẺ EDGE LIGHTING"):**

```xml
                        <TextView
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            app:fontFamily="@font/pathway_extreme_medium"
                            android:text="@string/home_edge_title"
                            android:textColor="@color/text_primary"
                            android:textSize="@dimen/home_text_card_title" />
```

**(b) Thay bằng:**

```xml
                        <TextView
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            app:fontFamily="@font/pathway_extreme_medium"
                            android:maxLines="1"
                            android:ellipsize="end"
                            android:text="@string/home_edge_title"
                            android:textColor="@color/text_primary"
                            android:textSize="@dimen/home_text_card_title" />
```

Làm tương tự cho khối tiêu đề `home_screenlight_title` trong "THẺ SCREENLIGHT" (cấu trúc XML giống hệt, chỉ khác `@string`).

**(c) Giải thích:** Tiêu đề thẻ chỉ nên hiển thị 1 dòng theo thiết kế (so với `home_text_card_title` = 16sp và icon cố định bên cạnh). Thêm `maxLines="1"` + `ellipsize="end"` để nếu bản dịch dài ("Iluminação de Borda") vượt quá cột `0dp` + `layout_weight="1"`, chữ sẽ bị cắt gọn bằng "…" thay vì tự xuống dòng làm hàng cao lên không đều. Không đổi màu/size chữ.

### 3.4. `view_settings_row.xml` — `tvValue` (giá trị hiển thị bên phải, ví dụ tên ngôn ngữ)

**(a) Tìm:**

```xml
    <TextView
        android:id="@+id/tvValue"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        app:fontFamily="@font/pathway_extreme_medium"
        android:textColor="@color/primary"
        android:textSize="16sp"
        android:visibility="gone"
        tools:text="English" />
```

**(b) Thay bằng:**

```xml
    <TextView
        android:id="@+id/tvValue"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_marginStart="4dp"
        android:maxWidth="120dp"
        android:maxLines="1"
        android:ellipsize="end"
        app:fontFamily="@font/pathway_extreme_medium"
        android:textColor="@color/primary"
        android:textSize="16sp"
        android:visibility="gone"
        tools:text="English" />
```

**(c) Giải thích:** Hàng cha (`view_settings_row.xml`, root `LinearLayout`) có chiều cao cố định `@dimen/settings_row_height` (56dp). `tvValue` đứng sau `tvTitle` (đã `0dp` + `layout_weight="1"` nên tự co) và trước icon chevron cố định — về lý thuyết `tvTitle` sẽ nhường chỗ nên `tvValue` khó bị cắt, nhưng thêm `maxWidth` + `maxLines="1"` + `ellipsize="end"` là lớp bảo vệ phòng ngừa, không ảnh hưởng hiển thị hiện tại (tên ngôn ngữ vẫn ngắn hơn 120dp ở 16sp). `layout_marginStart="4dp"` thêm để chữ không dính sát `tvTitle` khi `tvTitle` bị ellipsize gần hết chỗ.

### 3.5. `item_selectable_row.xml` — `tvName`

**(a) Tìm:**

```xml
        <TextView
            android:id="@+id/tvName"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_marginStart="@dimen/space_12"
            android:layout_weight="1"
            android:textAppearance="@style/TextAppearance.App.Subhead"
            android:textColor="@color/text_primary"
            tools:text="English" />
```

**(b) Thay bằng:**

```xml
        <TextView
            android:id="@+id/tvName"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_marginStart="@dimen/space_12"
            android:layout_weight="1"
            android:maxLines="1"
            android:ellipsize="end"
            android:textAppearance="@style/TextAppearance.App.Subhead"
            android:textColor="@color/text_primary"
            tools:text="English" />
```

**(c) Giải thích:** `MaterialCardView` cha có `android:layout_height="@dimen/language_item_height"` (60dp, cố định — xem `dimens.xml`), không tự giãn theo nội dung. Hiện tại tên ngôn ngữ (English, Deutsch, Português, Indonesia...) không đổi theo locale app nên ít rủi ro, nhưng thêm `maxLines="1"` + `ellipsize="end"` để nếu sau này đổi tên ngôn ngữ dài hơn, chữ bị cắt gọn bằng "…" thay vì tràn ra khỏi card 60dp cố định.

### 3.6. `activity_permission.xml` — `btnContinue` (khuyến nghị, rủi ro thấp)

**(a) Tìm:**

```xml
    <com.google.android.material.button.MaterialButton
        android:id="@+id/btnContinue"
        style="@style/Widget.App.Button.Filled"
        android:layout_width="0dp"
        android:layout_height="48dp"
        android:enabled="false"
        android:insetTop="0dp"
        android:insetBottom="0dp"
        android:text="@string/common_continue"
        android:textAllCaps="false"
        android:textColor="@color/text_primary"
        app:cornerRadius="12dp"
        app:layout_constraintTop_toBottomOf="@id/rowCamera"
        android:layout_marginTop="24dp"
        app:layout_constraintEnd_toEndOf="parent"
        app:layout_constraintStart_toStartOf="parent" />
```

**(b) Thay bằng (chỉ đổi `android:layout_height`):**

```xml
    <com.google.android.material.button.MaterialButton
        android:id="@+id/btnContinue"
        style="@style/Widget.App.Button.Filled"
        android:layout_width="0dp"
        android:layout_height="wrap_content"
        android:enabled="false"
        android:insetTop="0dp"
        android:insetBottom="0dp"
        android:text="@string/common_continue"
        android:textAllCaps="false"
        android:textColor="@color/text_primary"
        app:cornerRadius="12dp"
        app:layout_constraintTop_toBottomOf="@id/rowCamera"
        android:layout_marginTop="24dp"
        app:layout_constraintEnd_toEndOf="parent"
        app:layout_constraintStart_toStartOf="parent" />
```

**(c) Giải thích:** `style="@style/Widget.App.Button.Filled"` (trong `styles.xml`) đã có sẵn `android:minHeight="@dimen/button_height"` (48dp) để nút tự cao thêm khi chữ xuống dòng. Nhưng `activity_permission.xml` lại ghi đè `android:layout_height="48dp"` (cố định) làm mất tác dụng của `minHeight`. Đổi sang `wrap_content` để nút vẫn cao tối thiểu 48dp (từ style) nhưng tự giãn nếu `common_continue` dịch dài phải xuống 2 dòng ở các ngôn ngữ khác hoặc khi người dùng tăng cỡ chữ hệ thống.

## 4. Điểm kiểm tra

### Bật pseudo-locale để test nhanh không cần dịch thật

Mở `app/build.gradle.kts`. Hiện tại `buildTypes` **chỉ có** block `release`, **chưa có** block `debug`:

```kotlin
    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
```

Thêm block `debug` mới (tạo thêm, không có sẵn để sửa) ngay trong `buildTypes { ... }`:

```kotlin
    buildTypes {
        debug {
            pseudoLocalesEnabled = true
        }
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
```

Sau khi build lại bản debug, vào **Settings (hệ thống) > System > Languages & input > App languages** (hoặc **Languages > + Add a language**) trên thiết bị/máy ảo, chọn:
- `English (XA)` — giả lập chữ dài thêm ~30-35% kèm ký tự có dấu, dùng để phát hiện tràn/cắt chữ.
- `Arabic (XB)` — giả lập chữ phải-sang-trái (RTL), dùng để phát hiện layout không lật đúng chiều (không phải trọng tâm của U2 nhưng tiện kiểm tra luôn).

Hoặc đơn giản hơn, không cần bật cờ gì: mở app, vào màn **Language** (`activity_language.xml`) đổi sang **Deutsch** hoặc **Português** (2 ngôn ngữ có nhiều chuỗi dài nhất tìm được ở mục 0), rồi bấm qua lại các màn dưới đây.

| Làm gì | Kết quả đúng |
|---|---|
| Đổi ngôn ngữ sang Deutsch, mở màn Home | `btnPlayNow` hiển thị đủ chữ "Jetzt abspielen!" trong 1 dòng (chữ tự co nhỏ lại), không bị cắt trên/dưới, không tràn ra khỏi nút gradient |
| Đổi ngôn ngữ sang Português, mở màn Home | `btnExploreModes` ("Explorar Modos") và `btnSetUpAlerts` ("Configurar Alertas") hiển thị đủ chữ, nút tự cao hơn 36dp nếu cần, không bị cắt |
| Đổi ngôn ngữ sang Português, cuộn tới thẻ Edge Lighting | Tiêu đề "Iluminação de Borda" hiển thị 1 dòng, cắt bằng "…" nếu quá dài, không làm hàng tiêu đề lệch cao so với icon bên cạnh |
| Mở màn Settings | Hàng "Policy setting" (dịch DE "Richtlinieneinstellungen") vẫn hiển thị gọn 1 dòng có "…", không đè lên icon chevron bên phải |
| Mở màn Settings, xem hàng Language | Giá trị bên phải (tên ngôn ngữ đang chọn, ví dụ "Português") hiển thị gọn, không tràn ra icon chevron |
| Mở màn Language (chọn ngôn ngữ) | Mỗi dòng ngôn ngữ (card 60dp) hiển thị tên gọn trong 1 dòng, không bị cắt mất chữ |
| Mở Onboarding (4 trang) và màn Permission | Tiêu đề/mô tả/nút vẫn tự xuống dòng gọn gàng (các màn này đã dùng đúng `0dp`+constraint/`minHeight` từ trước, dùng để đối chiếu xem có bị ảnh hưởng ngoài ý muốn không) |
| Tăng cỡ chữ hệ thống (Settings > Display > Font size) lên mức lớn nhất, giữ English | Lặp lại toàn bộ các mục trên — đây là cách gián tiếp tạo chữ "dài hơn" không cần đổi ngôn ngữ, giúp phát hiện sớm các lỗi tương tự |

## 5. Câu cần hỏi lead

1. Với `btnPlayNow`: chọn giải pháp "auto-size chữ nhỏ lại" (giữ đúng khung 100x36dp theo Figma) hay cho phép nới `home_play_now_width` rộng hơn (ví dụ 120dp) để chữ không phải co quá nhỏ ở ngôn ngữ dài? Auto-size có thể làm chữ DE/PT nhỏ hơn hẳn chữ EN, ảnh hưởng tính nhất quán thị giác giữa các ngôn ngữ.
2. Với `btnExploreModes`/`btnSetUpAlerts`: có đồng ý giới hạn tối đa **2 dòng** (`maxLines="2"`) hay bắt buộc 1 dòng kèm "…" (`maxLines="1"` + `ellipsize="end"`) khi chữ quá dài? Mỗi cách cho cảm giác khác nhau (2 dòng giữ đủ nghĩa nhưng 2 thẻ cạnh nhau lệch cao; 1 dòng + "…" luôn đều nhau nhưng mất một phần chữ).
3. Có muốn áp dụng `android:maxLines="1"` mặc định luôn vào các style nút dùng chung trong `styles.xml` (`Ft.Button.Primary`, `Widget.App.Button.Filled`, `Widget.App.Button.Outlined`, `Widget.App.Button.Gradient`, `Widget.App.Button.Small`) để tránh lặp lại lỗi này ở các màn khác (Flash, LED, Edge Lighting, Screenlight...) không nằm trong phạm vi điều tra lần này? Đây là thay đổi ở tầng style nên ảnh hưởng toàn app, cần xác nhận trước khi làm.
4. Tên các ngôn ngữ trong `language_vi`, `language_pt`... hiện đang `translatable="false"` (luôn hiển thị tên bản ngữ cố định dù app đang ở ngôn ngữ nào). Có cần giữ nguyên quy ước này khi thêm ngôn ngữ mới, để tránh phải audit lại `item_selectable_row.xml`/`language_item_height` (60dp cố định) mỗi lần thêm ngôn ngữ có tên dài?
