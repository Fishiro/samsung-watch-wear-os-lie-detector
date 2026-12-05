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
| 2026-12-05 | SM-L500, Android 17 (API 37), L500XXU2BZJ7 | 1.4.01.00 (app 1.8.00.07) | 0.99 | 1.00 | 25 (chỉ khi không bật HR) | 24.8 | Có | 86→84 % / 11 phút | Xem ghi chú bên dưới |

### Ghi chú lần chạy 2026-12-05 (Claude điều khiển qua ADB)

- **A**: đủ quyền, kết nối được, hỗ trợ đủ 6 loại, không gặp `SDK_POLICY_ERROR`.
- **B** (Diagnostics, màn hình bật): EDA 0.99 Hz, HR 1.0 Hz, IBI khoảng 1.3–1.5 Hz, gia tốc 24.9 Hz,
  PPG 24.9 Hz. Độ trễ khi màn hình bật: EDA/HR 15–40 ms, gia tốc/PPG 70–110 ms (lô 200 mẫu).
  Nhiệt độ da về theo lô khoảng 60 s (mẫu đầu sau khoảng 60–120 s).
- **Lỗi đã sửa**: bật PPG cùng HR làm HR luôn bằng 0 (status −10). Nay app bỏ PPG khi có HR,
  xem [samsung-sdk.md §6.1](samsung-sdk.md).
- **C** (phiên 11 phút, màn hình tự tắt, Samsung Health vẫn chạy): dữ liệu liên tục.
  EDA/HR/gia tốc không có khoảng trống lớn hơn 3.3 s. Khi màn hình tắt, lô đến chậm tối đa
  khoảng 150 s (trung vị khoảng 20 s). App bị đẩy về mặt đồng hồ nhiều lần nhưng service vẫn ghi.
  Chưa thử chế độ tiết kiệm pin.
- **Lỗi đã sửa ở pipeline Python**: khi màn hình tắt, SDK gom toàn bộ IBI của lô (tới 228 nhịp)
  vào một data point có chung timestamp. `ingestion.spread_ibi_batches` dựng lại thời điểm
  từng nhịp. Sau khi sửa, khoảng trống IBI dài nhất là 3.25 s.
- HR có `-10` (14 mẫu) và `0` (8 mẫu, lúc khởi tạo); IBI có status −1 (71/964 nhịp).
- **E**: phiên 11 phút tốn 1.2 MB và 2 % pin.
- **Chưa làm**: D (tháo đồng hồ, vẫy tay), F (force-stop giữa phiên), tiết kiệm pin.
- ADB Wi-Fi rớt sau khoảng 8 phút màn hình tắt (`adb connect` lại được). Cử chỉ hạ cổ tay
  tắt màn hình, có thể làm thao tác ADB bấm trượt.
