# Điều khoản tham gia · v1 (05/12/2026)

Hiện trên đồng hồ (màn đồng ý và tab Điều khoản) và trên app desktop (tab Điều khoản).
Khi đổi nội dung: tăng phiên bản ở đây, ở `watch-app/.../ui/Terms.kt` và
`RecordingController.TERMS_VERSION`. Phiên bản người tham gia đã đồng ý được lưu trong
`session.json` (`consent_terms_version`).

1. **Mục đích**: ghi phản ứng sinh lý theo từng câu hỏi để so với baseline của chính bạn, phục vụ nghiên cứu.
2. **Dữ liệu ghi**: nhịp tim, IBI, EDA (độ dẫn da), gia tốc, nhiệt độ da. Micro trên đồng hồ chỉ đo
   độ lớn âm thanh để vẽ sóng trang trí: không ghi âm, không lưu, không gửi đi. Không ghi hình hay vị trí.
3. **Không kết luận nói dối**: kết quả chỉ là mức lệch so với baseline. Căng thẳng, cử động, cà phê,
   thiếu ngủ cũng làm tín hiệu thay đổi. Không dùng cho tuyển dụng, kỷ luật, pháp lý hay chẩn đoán y tế.
4. **Tự nguyện**: bạn có thể dừng bất kỳ lúc nào trên đồng hồ (vuốt lên → Dừng) hoặc báo người điều phối.
5. **Ẩn danh**: chỉ dùng mã người tham gia (ví dụ P007). Bảng liên kết mã và danh tính lưu riêng.
6. **Lưu trữ và truyền**: dữ liệu chỉ nằm trên đồng hồ và máy tính đã ghép; truyền qua kết nối mã hóa
   trong mạng nội bộ, kiểm tra SHA-256; không gửi lên Internet.
7. **Xóa dữ liệu**: bạn có thể yêu cầu xóa bất kỳ lúc nào; phiên trên đồng hồ và trên máy đều xóa được.
