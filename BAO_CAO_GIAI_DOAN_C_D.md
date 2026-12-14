# Báo cáo giai đoạn C + D (và phần còn thiếu của A/B)

## Trạng thái build
Môi trường viết code không truy cập được Google Maven / Android SDK nên **chưa chạy `./gradlew assembleDebug`**.
Đã tự kiểm tra:
- Script rà tài nguyên: mọi `R.id/string/drawable/layout/color/style/array/dimen` dùng trong Kotlin, XML, manifest đều tồn tại
  (chỉ còn tham chiếu framework/thư viện: `android.R.id.content`, `Widget.Material3.TextInputLayout.OutlinedBox`).
- Script rà import: mọi import `com.example.worklink.*` trỏ tới khai báo có thật; không còn tham chiếu file đã xóa.
- **Unit test chạy thật** (Kotlin 2.0 + JUnit 4): `JobMatcherTest` (11 test) + `CvTextParserTest` (9 test) — 20/20 đạt.
- Khi build lần đầu nếu báo lỗi, gửi log để sửa; khả năng cao chỉ là lỗi nhỏ (import / kiểu).

## Phiên bản thêm mới / thay đổi
| Thư viện | Phiên bản | Nguồn kiểm chứng |
|---|---|---|
| KSP (`com.google.devtools.ksp`) | **2.3.13** (thay 2.2.10-2.0.2) | github.com/google/ksp/releases: từ 2.3.0 KSP không còn gắn số phiên bản Kotlin; 2.3.1 "Added support for AGP 9.0 and built-in Kotlin"; 2.3.10 sửa R-class với built-in Kotlin; 2.3.13 phát hành 30/10/2026. AGP 9 dùng built-in Kotlin (KGP 2.2.10 theo ghi chú AGP 9.0), KSP 2.2.10-2.0.2 cũ thuộc nhánh không hỗ trợ built-in Kotlin. |
| Room | 2.8.5 (giữ nguyên) | developer.android.com/jetpack/androidx/releases/room – bản ổn định mới nhất 09/09/2026 |
| PdfBox-Android `com.tom-roush:pdfbox-android` | 2.0.27.0 (mới, cho D1) | Maven Central / GitHub TomRoush/PdfBox-Android |
Không chắc chắn: chưa build nên chưa xác nhận tổ hợp AGP 9.3.3 + KSP 2.3.13 chạy trơn; nếu lỗi plugin, thử bản KSP 2.3.x mới hơn.

## Phần còn thiếu của A/B đã bổ sung
- A8: ảnh đại diện chép vào `filesDir/avatars`, lưu đường dẫn file; kiểm tra ngày sinh không ở tương lai, kết thúc ≥ bắt đầu (học vấn, kinh nghiệm), website hợp lệ.
- Xóa layout/menu thừa còn dùng `btn_star_big` (`activity_candidate_explore.xml`, `activity_main.xml`, `menu_candidate_bottom_nav.xml`), file mock `CandidateJobMockData.kt`.
- Khám phá + Chi tiết việc làm chuyển hẳn sang Room (bỏ `SavedJobsStore`).

## Database
- Version 1 → **2**, có `Migrations.MIGRATION_1_2` (không dùng destructive): thêm cột vào `jobs` (số lượng, hạn nộp, địa chỉ, kinh nghiệm, học vấn, quyền lợi, liên hệ), `applications.note`, bảng mới `companies`.
- Rủi ro: câu SQL migration viết tay theo schema Room; sau build hãy đối chiếu `app/schemas/.../2.json`. Nếu máy đang cài bản v1 và mở app lỗi migration → xóa dữ liệu app.

## Giai đoạn C – các màn
Ứng viên: Giới thiệu (lần đầu), Khám phá (Room), Chi tiết + Ứng tuyển (chọn CV), Đã lưu, Đã ứng tuyển (kèm lịch PV), Thông báo, Tài khoản (CV của tôi, đổi mật khẩu, đăng xuất).
Nhà tuyển dụng: Đăng tin (PENDING + lưu nháp), Quản lý bài đăng, Ứng viên của một tin, tab Ứng viên, Chi tiết ứng viên (Duyệt/Từ chối/Đặt lịch/ghi chú), Lịch phỏng vấn (tuần), Hồ sơ công ty, Thông báo (chuông).
Admin: tab Thông báo, "Xem chi tiết" tin; duyệt/từ chối gửi thông báo cho nhà tuyển dụng.
Liên kết 3 vai trò bằng bảng `notifications` (`data/notify/AppNotifier`). Chat giữ placeholder, ghi rõ "đang phát triển".

## Giai đoạn D
- D1 `data/cvparse/CvFileReader` (PDF: PdfBox; DOCX: đọc `word/document.xml`) + `CvTextParser` (regex + từ khóa tiêu đề) → đổ vào form Tạo CV, người dùng sửa rồi lưu. PDF scan: báo không hỗ trợ.
- D2 `reminder/InterviewReminderScheduler` (AlarmManager, mốc `OFFSETS_MINUTES = [60, 15]`), `InterviewReminderReceiver`, `BootCompletedReceiver`, kênh thông báo, xin `POST_NOTIFICATIONS` lúc chạy; ghi thêm bảng notifications.
- D3 `data/match/JobMatcher` (kỹ năng 50, vị trí 25, địa điểm 15, lương 10) + unit test; Khám phá xếp "Đề xuất" theo CV, chưa có CV thì dùng chip lọc cũ.
- D4 `CvDao.searchVisible` (cvs + cv_skills, chỉ `allowEmployerView = 1`) + `JobMatcher.rankCandidates` (chiều ngược).

## Cách tự kiểm tra
1. `./gradlew :app:testDebugUnitTest` (20 test thuần Kotlin).
2. `./gradlew assembleDebug`, cài lên máy ảo Android 13+, chạy kịch bản trong `DEMO.md`.
