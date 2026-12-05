# Checklist kiểm chứng trên thiết bị thật (M0)

Mục tiêu: xác nhận các giả định về SDK/phần cứng trong [plan.md §2.3](plan.md) trên
**chính** Galaxy Watch8 Classic đang dùng, trước khi thu dữ liệu nghiên cứu.
Ghi kết quả vào bảng cuối trang (hoặc copy ra file riêng trong `datasets/labels/`).

## Chuẩn bị
- [ ] Ghi lại: model (`SM-L…`), phiên bản One UI Watch / Wear OS, build number.
- [ ] Ghi lại: phiên bản Health Sensor Service (Settings → Apps → Health Sensor Service).
- [ ] Developer Mode của Health Sensor Service: **ON**.
- [ ] Cài bản `watch-app-samsung-debug.apk`. Màn hình chính **không** hiện cảnh báo "Dữ liệu GIẢ".

## A. Kết nối, quyền, capability (màn Diagnostics)
- [ ] Cấp đủ quyền; nút "Cấp quyền cảm biến" biến mất.
- [ ] Trạng thái "Đã kết nối (service x.y.z)". Ghi lại version.
- [ ] Danh sách "Hỗ trợ" có đủ: EDA, Nhịp tim, IBI, PPG, Gia tốc, Nhiệt độ da.
- [ ] Không có lỗi `SDK_POLICY_ERROR` hay `PERMISSION_ERROR`. Nếu có, ghi nguyên văn.

## B. Tần số thực tế (Diagnostics → Chạy kiểm tra, màn hình bật, 5 phút)
- [ ] EDA đo được khoảng 1 Hz. Ghi: ___ Hz
- [ ] Nhịp tim khoảng 1 Hz. Ghi: ___ Hz. IBI có giá trị (n > 0).
- [ ] PPG khoảng 25 Hz. Ghi: ___ Hz
- [ ] Gia tốc khoảng 25 Hz. Ghi: ___ Hz
- [ ] Nhiệt độ da: ghi chu kỳ thực tế ___ s
- [ ] Độ trễ (`trễ … ms`) khi màn hình bật: ___ ms
- [ ] Lấy file log `diagnostics_*.jsonl` về bằng `tools/pull_sessions.sh`.

## C. Màn hình tắt / chạy nền (dùng **phiên ghi** thật, 10–20 phút)
- [ ] Bắt đầu phiên, để màn hình tự tắt (tắt "Giữ màn hình sáng").
- [ ] Sau khi dừng phiên, dữ liệu vẫn liên tục (không có khoảng trống lớn) trong `quality.csv` của báo cáo.
- [ ] Ghi kích thước lô khi màn hình tắt (độ trễ giữa `sensor_timestamp_ms` và `timestamp_wall_ms`).
- [ ] Bật chế độ tiết kiệm pin rồi lặp lại; ghi khác biệt.
- [ ] Chuyển sang app khác giữa phiên; phiên vẫn ghi (có notification "Đang ghi phiên").

## D. Lỗi tiếp xúc và chất lượng
- [ ] Tháo đồng hồ khỏi tay 30 s: EDA có `raw_status = -5` (`NO_CONTACT`), HR có `-3`.
- [ ] Vẫy tay mạnh 10 s: HR có `-2`/`-8`/`-10`; báo cáo đánh dấu `movement_confounded`.
- [ ] Ghi lại cách SDK trả giá trị null/thiếu (ô rỗng trong CSV).

## E. Pin và lưu trữ
- [ ] Pin đầu/cuối phiên 20 phút với đủ 5 tracker: ___ % → ___ %. Có sẵn event `SYSTEM/BATTERY` mỗi phút trong `events.jsonl`.
- [ ] Dung lượng một phiên 20 phút: ___ MB (xem màn Lịch sử).

## F. Phục hồi
- [ ] Force-stop app giữa phiên, mở lại: phiên cũ có `end_reason = APP_KILLED_RECOVERED`, dữ liệu trước đó vẫn đọc được.

## Bảng kết quả

| Ngày | Model / firmware | Service version | EDA Hz | HR Hz | PPG Hz | ACC Hz | Màn hình tắt OK? | Pin %/20 phút | Ghi chú |
|---|---|---|---|---|---|---|---|---|---|
| | | | | | | | | | |
