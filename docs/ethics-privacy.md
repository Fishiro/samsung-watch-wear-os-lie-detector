# Đạo đức nghiên cứu và quyền riêng tư

Dữ liệu sinh lý là **dữ liệu nhạy cảm**. Các nguyên tắc dưới đây áp dụng cho mọi phiên ghi.

## Đồng ý (consent)
- Người tham gia được giải thích mục đích, loại dữ liệu (EDA, nhịp tim, IBI, PPG, gia tốc,
  nhiệt độ da), nơi lưu, thời hạn lưu và ai được truy cập.
- Đồng ý phải tự nguyện. Người tham gia có quyền dừng bất kỳ lúc nào và yêu cầu xóa dữ liệu.
- App bắt buộc bật **Đã có đồng ý** trước khi bắt đầu. `session.json` luôn có
  `"consent": true` (schema từ chối giá trị khác). Công tắc này không thay thế văn bản đồng ý.
- Thí nghiệm có nói dối theo kịch bản (M5) cần được hội đồng/đơn vị phù hợp xem xét nếu áp dụng.

## Ẩn danh
- Chỉ dùng **mã người tham gia** (`P001`…). App và schema chặn ký tự ngoài `[A-Za-z0-9_-]`,
  nên không nhập được tên có dấu hay khoảng trắng.
- Bảng liên kết mã và danh tính lưu tách riêng, có kiểm soát truy cập, **không** đưa vào repo.
- Không ghi âm/ghi hình trong phiên bản hiện tại.

## Lưu trữ và truyền dữ liệu
- Trên đồng hồ: dữ liệu nằm trong bộ nhớ riêng của app (`files/sessions/`), `allowBackup=false`.
- Không gửi dữ liệu lên mạng. App chỉ dùng INTERNET cho chức năng cài/cập nhật Health Sensor
  Service của Samsung SDK.
- Trên máy tính: `datasets/raw|processed|labels` đã gitignore. **Không commit dữ liệu thật.**
- Nên mã hóa ổ đĩa lưu dữ liệu và đặt thời hạn xóa.

## Diễn giải kết quả
- Hệ thống chỉ báo "phản ứng sinh lý khác baseline", **không** kết luận nói dối/nói thật.
- Không dùng kết quả cho quyết định ảnh hưởng tới người tham gia (tuyển dụng, kỷ luật, pháp lý...).
- Samsung lưu ý dữ liệu SDK chỉ dành cho fitness/wellness, không dùng chẩn đoán y tế.
