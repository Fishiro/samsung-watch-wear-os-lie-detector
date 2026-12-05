# Changelog

Theo dạng [Keep a Changelog](https://keepachangelog.com/vi/1.1.0/). Phiên bản áp dụng chung cho
app đồng hồ (`versionName`) và app desktop / gói phân tích (`analysis/pyproject.toml`).

## [0.2.0] · 2026-12-06

Đồng hồ thành **máy đo**, mọi thao tác chuyển sang **app desktop**. Đã chạy thật trên Galaxy Watch8 Classic (SM-L500).

### Thêm
- **App desktop** (`Polygraph.exe` hoặc `python -m polygraph_analysis desktop`): ghép nối ADB TLS, bắt đầu phiên
  (chờ đồng ý trên đồng hồ), xong baseline, marker có phím tắt Q / A / Space / F / M / N / D / W, dừng phiên.
- Biểu đồ ngang trực tiếp (nhịp tim, EDA, IBI, chuyển động): khung 1 / 2 / 5 phút, thanh cuộn ngang dùng chung,
  vạch marker theo sự kiện thật của đồng hồ, nạp lại lịch sử khi mở app giữa phiên.
- **Thư viện phiên**: lấy về kèm kiểm tra SHA-256 từng tệp, mở báo cáo, xóa trên đồng hồ (chỉ khi bản trên máy đã khớp).
- **Âm báo** theo mức lệch baseline (robust z ≥ 2 của nhịp tim / EDA), lặp 2 lần; âm thanh MIT từ arach/peal.
- Menu: Điều khoản, Ghi công & giấy phép, Nghe thử âm báo, Ghép nối.
- **Màn đồng ý toàn màn hình** trên đồng hồ: phiên chỉ ghi sau khi người tham gia nhấn Đồng ý;
  lưu `consent_terms_version`. Tab Điều khoản trên cả đồng hồ và desktop ([docs/terms.md](docs/terms.md)).
- Đồng hồ: hai dải sóng sin trang trí (giọng nói, nhịp tim), nền đen AMOLED, màn ambient, giữ màn hình sáng khi đo.
- Giao thức điều khiển an toàn ([docs/desktop-control.md](docs/desktop-control.md)): receiver yêu cầu quyền DUMP,
  whitelist đầu vào, `live.json`, ping 5 s, giữ Wi-Fi khi ghi.
- Icon chung cho APK và EXE (`tools/make_icons.py`); font Be Vietnam Pro; icon Material Symbols Rounded.
- Giấy phép dự án PolyForm Noncommercial 1.0.0 + `NOTICE`; [CREDITS.md](CREDITS.md) cho thành phần bên thứ ba.
- Nguồn event `DESKTOP` trong schema.

### Sửa
- Bật PPG cùng nhịp tim làm HR luôn bằng 0 trên SM-L500: app bỏ PPG khi có HR.
- IBI dồn cả lô chung một timestamp khi màn hình tắt: pipeline phân tích trải lại thời điểm từng nhịp.
- Desktop: nút không đổi trạng thái khi bấm gây gửi trùng marker (thêm trạng thái nhấn, "…", ✓/✗, chống gửi trùng);
  nút Menu bị chèn ép.
- Đồng hồ: mất hai dải sóng khi vào ambient ngoài baseline.

### Bỏ
- Trên đồng hồ: màn Lịch sử, Phiên tại chỗ, Kiểm tra cảm biến (đồng hồ không tự bắt đầu phiên).

## [0.1.0] · 2026-12-05

### Thêm
- App đồng hồ M0 (Diagnostics) và M1 (Recorder): phiên, foreground service, marker, CSV/JSONL, phục hồi khi bị kill.
- Gói phân tích Python: kiểm tra schema, chất lượng, baseline, đặc trưng theo câu hỏi, báo cáo HTML/PNG.
- JSON Schema dùng chung Kotlin ↔ Python, test kiểm tra chéo.
- Kiểm chứng trên SM-L500 (checklist A, B, C, E, F) và UI bento.
