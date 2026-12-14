# WorkLink – Hướng dẫn demo (báo cáo đợt 1)

## Tài khoản mẫu (mật khẩu chung: `123456`)
| Vai trò | Email |
|---|---|
| Quản trị (Admin) | admin@worklink.vn |
| Nhà tuyển dụng | employer@worklink.vn (Công ty ABC) — fpt@worklink.vn (FPT Software) |
| Ứng viên | candidate@worklink.vn (đã có CV Frontend) — linh@, tuan@, nam@worklink.vn |
| Tài khoản bị khóa (thử đăng nhập bị chặn) | locked@worklink.vn |

> Dữ liệu mẫu chỉ chèn khi DB trống. Nếu máy đã cài bản cũ và dữ liệu lạ: Cài đặt > Ứng dụng > Worklink > Xóa dữ liệu.
> Nên chuẩn bị sẵn 1 file CV (PDF có chữ hoặc DOCX) trong thư mục Download của máy ảo để quay bước 3.

## Mở app lần đầu
Màn Giới thiệu 3 bước → "Đăng nhập". Vai trò tự chọn theo tài khoản. Tick "Ghi nhớ" thì lần sau vào thẳng màn chính.
Android 13+: lần đầu vào màn chính app xin quyền thông báo → chọn **Cho phép** (để thấy nhắc lịch).

## Kịch bản demo (5 bước)
1. **Nhà tuyển dụng đăng tin** – đăng nhập `employer@worklink.vn` → Trang chủ → lối tắt "Đăng tin tuyển dụng"
   (hoặc tab Bài đăng → "Đăng tin"). Nhập: Tiêu đề, Ngành nghề = Lập trình, Tỉnh = Hà Nội, Kỹ năng
   `ReactJS, JavaScript, Git`, Mô tả, lương 15–25 → **Đăng tin**. Tab Bài đăng: tin ở trạng thái **Chờ duyệt**.
   Tài khoản → Đăng xuất (Trang chủ → "Cài đặt tài khoản").
2. **Admin duyệt** – đăng nhập `admin@worklink.vn` → tab Thông báo có "Tin mới chờ duyệt" → tab Duyệt tin →
   lọc "Chờ duyệt" → "Xem chi tiết" → **Duyệt tin** (xác nhận). Tổng quan: số "Đang tuyển" tăng. Đăng xuất.
3. **Ứng viên** – đăng nhập `candidate@worklink.vn`:
   - Tài khoản → "Chỉnh sửa CV" → **Tải CV lên (PDF, DOCX)** → chọn file → "Điền vào form" → kiểm tra / sửa → **Lưu CV**.
   - Khám phá: mục "Đề xuất cho bạn" ghi "Xếp theo mức phù hợp với CV", mỗi thẻ có "Phù hợp xx%"; tin vừa duyệt nằm đầu.
   - Bấm dấu trang để **lưu việc** (xem ở tab Đã lưu) → mở tin → **Ứng tuyển bằng CV này** → chọn CV → Ứng tuyển.
   - Tab Ứng tuyển: hồ sơ "Đã gửi". Đăng xuất.
4. **Nhà tuyển dụng xử lý** – đăng nhập `employer@worklink.vn`: Trang chủ "Hồ sơ mới nhất" có ứng viên vừa nộp →
   tab Ứng viên: "Hồ sơ ứng tuyển" (có "Khớp xx%") → chuyển **Tìm ứng viên**, gõ kỹ năng `ReactJS` (hoặc
   "Lấy yêu cầu từ tin") → kết quả xếp theo mức khớp → **Xem hồ sơ** → **Duyệt CV** → **Đặt lịch phỏng vấn**:
   chọn hôm nay, giờ = khoảng **20 phút nữa** (để nhắc 15 phút đến sau ~5 phút), Trực tuyến → Đặt lịch.
   Tab Lịch: buổi phỏng vấn hiện ở ngày hôm nay.
5. **Nhắc lịch** – ngay khi đặt lịch, ứng viên có thông báo "Lịch phỏng vấn mới". Trước giờ hẹn 60 và 15 phút
   (hẹn sát giờ hơn 15 phút thì nhắc ngay sau ~5 giây) thanh thông báo hiện 2 thông báo "Sắp đến giờ phỏng vấn"
   (cho ứng viên và nhà tuyển dụng), đồng thời ghi vào tab Thông báo của cả hai tài khoản.
   Mẹo quay nhanh: đặt giờ hẹn 10 phút nữa → nhắc gần như ngay lập tức.

## Việc chưa làm / giới hạn
- Chat (Hộp thư, nút chat nổi): **đang phát triển**, Hộp thư chỉ hiển thị dữ liệu mẫu, có ghi chú rõ trên màn.
- Lối tắt "Thống kê", nút bộ lọc nâng cao / "Xem tất cả" ở Khám phá, "Quên mật khẩu", "Xem trước"/"Thêm mục" ở Tạo CV:
  chưa có màn (hiện thông báo "đang được xây dựng").
- Màn "Tùy chọn việc làm" (Figma) chưa làm; gợi ý việc dùng CV thay thế.
- Mục "Hoạt động gần đây" ở Tổng quan Admin vẫn là chữ mẫu.
- PDF dạng ảnh scan: báo không hỗ trợ (không có OCR).
- Android 12+ chưa cấp quyền "Báo thức chính xác" thì nhắc lịch có thể trễ vài phút.
- Chưa build thử trong môi trường viết code (xem báo cáo).
