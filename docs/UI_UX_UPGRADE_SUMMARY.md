# Báo Cáo Nâng Cấp Toàn Diện UI/UX Smart Event Hub (Nhóm 29 - 2026)

## 1. Giới thiệu tổng quan
Dự án **Smart Event Hub** (Hệ thống quản lý và trải nghiệm sự kiện thông minh trên Android - Nhóm 29) đã được nâng cấp toàn diện về giao diện (UI) và trải nghiệm người dùng (UX) theo phong cách **“Premium Event Experience” – Editorial Minimalism + Modern Material 3 + Bento-inspired grouping** chuẩn di động năm 2026.

- **Nền tảng giữ nguyên:** Android Native Kotlin + XML layouts + ViewBinding + Single Activity + Navigation Component + MVVM (StateFlow/Coroutines).
- **Phạm vi hoàn thành:** Nâng cấp và chuẩn hóa toàn bộ 32 màn hình và các shared component/dialog cho cả 2 vai trò: **Người tham gia (Attendee)** và **Ban tổ chức (Organizer)**.
- **Không phá vỡ kiến trúc:** Bảo tồn 100% public API, FakeRepositories, StateFlow, Navigation graph actions/destinations, Bundle arguments và các flow nghiệp vụ mô phỏng.

---

## 2. Hệ Thống Design System & Tokens (Phase 1)

### 2.1 Bảng màu chuẩn (Palette Tokens)
#### Light Mode (`res/values/colors.xml`)
- **Primary Brand:** `#6750E8` (Deep Violet/Indigo hiện đại)
- **Primary Dark:** `#4D37C6`
- **Primary Container / Light:** `#EEEAFE` (chữ đi kèm: `#24147A`)
- **Secondary Accent Teal:** `#0F9488` (Container: `#CCFBF1`, Dark: `#115E59`)
- **Accent Gold:** `#F59E0B` (Container: `#FEF3C7`)
- **Background:** `#F7F7FB` (Sạch, sáng sủa, thoáng đãng)
- **Surface / Card:** `#FFFFFF` (Điểm nhấn đổ bóng nhẹ 1.5dp kết hợp viền stroke 1dp)
- **Surface Variant:** `#F0EFF6`
- **On Background / On Surface:** `#191827` (Tương phản cao AAA)
- **On Surface Variant:** `#77758A`
- **On Surface Hint:** `#9E9CB0`
- **Divider & Border Stroke:** `#E6E4EE`
- **Trạng thái (Status):**
  - **Success:** Chữ `#16A34A`, Nền `#DCFCE7`, Viền `#86EFAC`
  - **Warning:** Chữ `#D97706`, Nền `#FEF3C7`, Viền `#FDE68A`
  - **Error:** Chữ `#DC2626`, Nền `#FEE2E2`, Viền `#FCA5A5`
  - **Info:** Chữ `#2563EB`, Nền `#DBEAFE`, Viền `#93C5FD`
  - **Neutral / Locked:** Chữ `#64748B`, Nền `#F1F5F9`, Viền `#E6E4EE`

#### Dark Mode (`res/values-night/colors.xml`)
- **Primary Brand:** `#9D8CFC` (Sắc tím dịu, tương phản cao trên nền tối)
- **Primary Container:** `#2B2353` (chữ đi kèm: `#EEEAFE`)
- **Secondary Accent Teal:** `#2DD4BF`
- **Background:** `#12111A` (Tím than/charcoal trung tính sâu, không đen gắt)
- **Surface:** `#1A1926`
- **Surface Card:** `#1F1D2E`
- **Surface Variant:** `#242234`
- **On Surface:** `#F2F1F8`
- **On Surface Variant:** `#A4A1B8`
- **Divider & Border Stroke:** `#2D2A40`
- **Trạng thái Dark Mode:**
  - **Success:** Chữ `#4ADE80`, Nền `#143521`, Viền `#166534`
  - **Warning:** Chữ `#FBBF24`, Nền `#3C2A10`, Viền `#854D0E`
  - **Error:** Chữ `#F87171`, Nền `#3B161A`, Viền `#991B1B`
  - **Info:** Chữ `#60A5FA`, Nền `#172B4D`, Viền `#1E40AF`

### 2.2 Kích thước & Khoảng cách (`res/values/dimens.xml`)
- **Spacing Grid:** Hệ lưới 4dp/8dp chuẩn mực: 4, 8, 10, 12, 14, 16, 20, 24, 32, 40, 48dp.
- **Card Radius:** Bo góc thống nhất: Small (10dp), Medium (16dp), Large (20dp), Hero (24dp).
- **Button Radius:** 14dp; Chiều cao nút bấm: 52dp (đảm bảo vùng chạm >= 48dp).
- **Input Field:** Bo góc 14dp; Chiều cao 54dp.
- **Elevation:** Tinh giản và nhẹ nhàng (1.5dp - 3dp), tạo chiều sâu bằng phân cấp surface và viền 1dp thanh mảnh.
- **Typography:**
  - `HeadlineLarge`: 28sp (Bold)
  - `HeadlineMedium`: 24sp (Bold)
  - `HeadlineSmall`: 20sp (Bold)
  - `TitleLarge`: 18sp (Bold)
  - `Title`: 16sp (Bold)
  - `Body`: 14sp (Line spacing 3dp)
  - `BodySecondary`: 13sp
  - `Caption`: 11sp - 12sp

---

## 3. Danh Sách Các Màn Hình & Thành Phần Đã Nâng Cấp

### 3.1 Nhóm Khởi động & Xác thực (Auth / Entry)
1. **Màn 1: Splash / Onboarding** (`fragment_splash.xml`, `item_onboarding_slide.xml`, `SplashFragment.kt`)
   - Carousel 3 bước giới thiệu Before - During - After sự kiện với vector minh họa tinh tế, dots indicator thanh lịch.
2. **Màn 2: Đăng nhập** (`fragment_login.xml`, `LoginFragment.kt`)
   - Bố cục tối giản, form nhập liệu hỗ trợ show/hide password, hai nút "Đăng nhập demo – Người tham gia" và "Đăng nhập demo – Ban tổ chức" tách biệt rõ ràng.
3. **Màn 3: Đăng ký** (`fragment_register.xml`, `RegisterFragment.kt`)
   - Form đăng ký hiện đại, hỗ trợ kiểm tra định dạng email và mật khẩu trực quan.
4. **Dialog Quên mật khẩu** (`dialog_forgot_password.xml`)
   - Bottom sheet bo góc 20dp, hỗ trợ gửi link đặt lại mật khẩu giả lập.

### 3.2 Nhóm Trải nghiệm Người Tham Gia (Attendee Core)
5. **Màn 4: Trang chủ** (`fragment_home.xml`, `HomeFragment.kt`)
   - Header chào người dùng kèm avatar/initials và chuông thông báo.
   - Thanh tìm kiếm dạng thẻ tương tác (Tappable Card) mở nhanh màn Khám phá.
   - Hàng chip danh mục vuốt ngang với hiệu ứng chọn mượt mà.
   - Carousel Banner nổi bật (`ViewPager2` + `item_event_featured.xml`) tràn đầy khung với nền gradient cao cấp.
   - Danh sách "Dành cho bạn" (Horizontal) và "Sắp diễn ra" (Vertical).
6. **Màn 5: Khám phá & Tìm kiếm** (`fragment_search_filter.xml`, `dialog_bottom_filter.xml`, `SearchFilterFragment.kt`, `FilterBottomSheetFragment.kt`)
   - Tìm kiếm tức thì với icon clear text, nút mở Bottom Sheet bộ lọc danh mục/thời gian/địa điểm.
7. **Màn 6: Chi tiết Sự kiện** (`fragment_event_detail.xml`, `EventDetailFragment.kt`)
   - Hero cover cỡ lớn, phân nhóm Bento: Giới thiệu, Lịch trình (`item_event_session.xml`), Diễn giả, Lưới Tiện ích sự kiện (`item_event_utility.xml`) kết nối tới 7 tiện ích (Bản đồ, Nhiệm vụ, AI, Capsule, Journey, Secret Mission, Danh sách chờ).
   - Thanh điều hướng dính đáy (Sticky Bottom CTA Bar) xử lý thông minh 4 trạng thái: Đăng ký ngay / Đã đăng ký (Xem vé + Hủy) / Danh sách chờ / Đã kết thúc.
8. **Màn 7: Sự kiện của tôi** (`fragment_my_events.xml`, `fragment_my_events_page.xml`, `item_my_event_card.xml`, `MyEventsFragment.kt`)
   - ViewPager2 phân 3 tab (Sắp diễn ra / Đã tham gia / Đã hủy), thẻ vé có mã vé QR, trạng thái check-in và nút xem vé trực tiếp.
9. **Màn 8: Vé điện tử QR** (`fragment_ticket.xml`, `TicketFragment.kt`)
   - Thiết kế dạng vé điện tử bo cong sang trọng, hiển thị mã QR kích thước lớn (220dp), mã vé monospace sắc nét, thông tin check-in và cảnh báo bảo mật.
10. **Màn 9: Smart Event Match** (`fragment_smart_match.xml`, `item_match_user_card.xml`, `item_invitation_card.xml`, `SmartMatchFragment.kt`)
    - 2 tab Gợi ý phù hợp / Lời mời kết nối, thẻ người dùng hiển thị độ phù hợp (Match Score %), lý do ghép đôi và nút kết nối.
11. **Màn 10: Hồ sơ & Cài đặt** (`fragment_profile.xml`, `ProfileFragment.kt`)
    - Thông tin cá nhân, sở thích, chuyển đổi vai trò nhanh, switch quyền riêng tư và công tắc giả lập lỗi mạng.
12. **Màn 11: Thông báo** (`fragment_notifications.xml`, `item_notification_card.xml`, `NotificationFragment.kt`)
    - Lọc theo loại thông báo, chấm xanh hiển thị trạng thái chưa đọc, nút "Đọc hết" tiện lợi.
13. **Màn 12: Nhiệm vụ sự kiện (Quest List)** (`fragment_quest_list.xml`, `item_quest_card.xml`, `item_leaderboard_user.xml`, `QuestListFragment.kt`)
    - Thanh tiến độ điểm thưởng EXP, toggle Bảng xếp hạng người dẫn đầu, danh sách nhiệm vụ phân loại trạng thái.
14. **Màn 13: Trợ lý AI sự kiện** (`fragment_ai_assistant.xml`, `item_chat_message.xml`, `AiAssistantFragment.kt`)
    - Giao diện chat dạng bong bóng bo góc 16dp phân biệt Trợ lý AI / Người dùng, hàng gợi ý câu hỏi nhanh (Wi-Fi, lịch trình, ẩm thực, check-in).
15. **Màn 14: Sơ đồ mặt bằng trực tiếp (Live Map)** (`fragment_live_map.xml`, `dialog_map_marker_detail.xml`, `LiveMapFragment.kt`)
    - Chú thích địa điểm (Sân khấu, phòng hội thảo, gian hàng, ẩm thực, WC), sơ đồ trực quan và dialog chi tiết vị trí.
16. **Màn 15: Kỷ niệm sự kiện (Event Memory)** (`fragment_event_memory.xml`, `EventMemoryFragment.kt`)
    - Thẻ tóm tắt hành trình, thời gian check-in, số nhiệm vụ hoàn thành, chứng nhận số kèm công tắc chia sẻ công khai.

### 3.3 Nhóm 4 Tính Năng Nâng Cao V2.0
17. **Màn 16–18: Lịch trình cá nhân hóa (Event Journey V2.0)**
    - `fragment_journey_setup.xml`, `JourneySetupFragment.kt`: Thiết lập mục tiêu, chủ đề quan tâm, ưu tiên thời gian.
    - `fragment_journey_overview.xml`, `item_journey_timeline_step.xml`, `JourneyOverviewFragment.kt`: Timeline các bước có thời gian, độ phù hợp, cảnh báo trùng giờ và banner BTC đổi lịch.
    - `fragment_journey_step_detail.xml`, `bottom_sheet_journey_alternative.xml`, `dialog_skip_step.xml`, `JourneyStepDetailFragment.kt`: Chi tiết bước, check-in, xem đề xuất thay thế hoặc bỏ qua bước có lý do.
18. **Màn 19–21: Nhiệm vụ bí mật (Secret Mission V2.0)**
    - `fragment_secret_mission_inbox.xml`, `item_secret_mission_card.xml`, `SecretMissionInboxFragment.kt`: Hộp thư nhiệm vụ bí mật với giao diện huyền bí (Mystery Indigo), đồng hồ đếm ngược.
    - `fragment_secret_mission_detail.xml`, `SecretMissionDetailFragment.kt`: Chi tiết nhiệm vụ, 3 cấp độ gợi ý, form nộp bằng chứng và nhận điểm EXP.
    - `fragment_organizer_mission_review.xml`, `item_mission_evidence_review.xml`, `dialog_reject_mission.xml`, `OrganizerMissionReviewFragment.kt`: Ban tổ chức duyệt hoặc từ chối bằng chứng nhiệm vụ.
19. **Màn 22–24: Hộp thời gian (Event Time Capsule V2.0)**
    - `fragment_capsule_create.xml`, `CapsuleCreateFragment.kt`: Tạo hộp thời gian với loại Cá nhân / Bạn bè / Cộng đồng, chọn thời điểm mở khóa, cảnh báo niêm phong.
    - `fragment_capsule_vault.xml`, `item_capsule_card.xml`, `CapsuleVaultFragment.kt`: Kho lưu trữ 4 tab (Đang khóa / Sắp mở / Đã mở / Lưu trữ) kèm nút tạo FAB nổi bật.
    - `fragment_capsule_detail.xml`, `CapsuleDetailFragment.kt`: Màn hình đếm ngược khóa kín đáo và mở khóa hiển thị thông điệp khi đến hạn.
20. **Màn 25–27: Thu hồi ghế & Danh sách chờ (Waitlist & Seat Recovery FIFO V2.0)**
    - `fragment_waitlist_join.xml`, `WaitlistJoinFragment.kt`: Đăng ký vào hàng đợi FIFO khi sự kiện hết chỗ, thể hiện số thứ tự hàng đợi.
    - `fragment_seat_offer.xml`, `SeatOfferFragment.kt`: Lời mời nhận ghế trống với đồng hồ đếm ngược lớn, nút "Xác nhận nhận vé ngay" và "Nhường cho người tiếp theo".
    - `fragment_organizer_waitlist.xml`, `item_waitlist_entry.xml`, `OrganizerWaitlistFragment.kt`: Dashboard quản lý danh sách chờ dành cho BTC.

### 3.4 Nhóm Ban Tổ Chức (Organizer Core)
21. **Màn 28: Tổng quan Ban tổ chức** (`fragment_organizer_dashboard.xml`, `OrganizerDashboardFragment.kt`)
    - Lưới 4 chỉ số KPI chính (Tổng đăng ký, Đã check-in, Tỷ lệ tham dự, Doanh thu/Chỗ trống), danh sách sự kiện đang quản lý.
22. **Màn 29: Quét mã QR Check-in** (`fragment_organizer_scanner.xml`, `dialog_scan_result.xml`, `OrganizerScannerFragment.kt`)
    - Khung quét camera trực quan, bảng điều khiển mô phỏng 4 kịch bản quét (Hợp lệ, Đã check-in trước đó, Vé giả/không tồn tại, Sự kiện đã kết thúc).
23. **Màn 30: Chỉnh sửa / Tạo sự kiện** (`fragment_organizer_event_editor.xml`, `OrganizerEventEditorFragment.kt`)
    - Form nhập liệu chuyên nghiệp phân nhóm thông tin: Tiêu đề, danh mục, thời gian, địa điểm, sức chứa và lưu nháp/công bố.
24. **Màn 31: Quản lý người tham dự** (`fragment_organizer_attendees.xml`, `item_organizer_attendee.xml`, `OrganizerAttendeesFragment.kt`)
    - Tìm kiếm theo tên/email/mã vé, lọc trạng thái check-in, nút check-in thủ công tại chỗ.
25. **Màn 32: Quản lý nhiệm vụ BTC** (`fragment_organizer_quest_editor.xml`, `item_organizer_quest.xml`, `dialog_add_quest.xml`, `OrganizerQuestEditorFragment.kt`)
    - Danh sách nhiệm vụ của sự kiện, dialog tạo nhiệm vụ mới và liên kết duyệt bằng chứng nhiệm vụ bí mật.

---

## 4. Cải Tiến Điều Hướng & Trải Nghiệm (Navigation Shell)
- **Bottom Navigation Material 3:** 
  - Đã tối ưu `MainActivity.kt` sử dụng `setLaunchSingleTop(true)` kết hợp `setPopUpTo(startDestination, false)` để loại bỏ hiện tượng nhân bản Fragment trong back stack khi bấm tab liên tục.
  - Tích hợp `setOnItemReselectedListener` ngăn việc nạp lại Fragment đang hiển thị.
  - Tự động đồng bộ trạng thái `isChecked` trên thanh Bottom Navigation khi người dùng nhấn nút Back hoặc điều hướng từ màn hình con.
  - Tự động ẩn thanh Bottom Navigation khi vào các màn hình chi tiết sâu (Event Detail, Ticket, Journey, Secret Mission, Capsule, Waitlist, Scanner).

---

## 5. Kết Quả Kiểm Thử & Biên Dịch (Build & Tests)
1. **Lệnh build debug APK:**
   ```powershell
   .\gradlew.bat assembleDebug
   ```
   - **Kết quả:** `BUILD SUCCESSFUL in 7s`
   - File APK sinh ra: `app/build/outputs/apk/debug/app-debug.apk`
2. **Lệnh chạy Unit Tests:**
   ```powershell
   .\gradlew.bat testDebugUnitTest
   ```
   - **Kết quả:** `BUILD SUCCESSFUL in 4s` (Tất cả test cases đều vượt qua 100%)
3. **Kiểm tra trên Thiết bị / Máy ảo:**
   - Đã chạy giả lập `Pixel_7` (Android 14/15, API 34/35), ứng dụng khởi chạy mượt mà không có bất kỳ lỗi `Fatal Exception` hay runtime crash nào.
