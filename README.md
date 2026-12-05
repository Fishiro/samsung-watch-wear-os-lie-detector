# Wearable Polygraph Research System · Galaxy Watch8 Classic

Hệ thống nghiên cứu ghi **phản ứng sinh lý theo từng câu hỏi** bằng Samsung Galaxy Watch8 Classic
(Wear OS) và so với baseline của chính người tham gia. **Phiên bản 0.2.0** · [Changelog](CHANGELOG.md)

> **Cảnh báo khoa học.** Nhịp tim tăng, HRV thay đổi hay EDA tăng **không** phải dấu hiệu đặc hiệu
> của nói dối. Chúng có thể do lo lắng, vận động, nhiệt độ, caffeine, thiếu ngủ, cảm xúc, bệnh lý
> hoặc chính việc bị kiểm tra. Hệ thống chỉ báo "phản ứng sinh lý khác baseline", không bao giờ
> kết luận "nói dối" hay "nói thật".

## Cách hoạt động

```
 Máy tính (app desktop)                      Galaxy Watch8 Classic (máy đo)
 ┌──────────────────────────┐  ADB TLS       ┌──────────────────────────────┐
 │ Ghép nối · điều khiển    │ ─ lệnh ─────▶ │ Màn đồng ý toàn màn hình      │
 │ Marker (phím tắt)        │               │ Ghi HR, IBI, EDA, gia tốc,   │
 │ Biểu đồ ngang trực tiếp  │ ◀─ live.json ─ │ nhiệt độ da (Samsung SDK)    │
 │ Thư viện phiên · SHA-256 │ ◀─ dữ liệu ─── │ Hai dải sóng · nền AMOLED    │
 │ Âm báo mức lệch baseline │               │                              │
 └──────────────────────────┘               └──────────────────────────────┘
```

- **Đồng hồ chỉ đo**: không tự bắt đầu, không có lịch sử. Lệnh bắt đầu từ máy tính hiện màn đồng ý;
  phiên chỉ ghi khi người tham gia nhấn **Đồng ý**. Người tham gia luôn có thể vuốt lên để dừng.
- **App desktop làm mọi thao tác**: bắt đầu, xong baseline, marker, dừng, lấy dữ liệu, xóa.
- **An toàn**: ghép bằng mã một lần, kết nối TLS, lệnh chỉ ADB gửi được, kiểm tra đầu vào hai phía,
  kiểm tra SHA-256 khi lấy dữ liệu. Chi tiết: [docs/desktop-control.md](docs/desktop-control.md).

## Trạng thái

| Phần | Trạng thái |
|---|---|
| App đồng hồ (máy đo, đồng ý, sóng, ambient) | Chạy thật trên SM-L500 · Android 17 |
| App desktop (điều khiển, biểu đồ, thư viện, âm báo, EXE) | Chạy thật với đồng hồ |
| Pipeline phân tích Python (schema, chất lượng, đặc trưng, báo cáo) | Chạy với dữ liệu thật |
| Kiểm chứng thiết bị ([checklist](docs/device-validation-checklist.md)) | Xong A, B, C, E, F · còn D, tiết kiệm pin |
| App điện thoại (M2) | Khung sườn |

## Bắt đầu nhanh

**1. App đồng hồ** (Android SDK 36, JDK 17+). Đặt `samsung-health-sensor-api-1.4.1.aar` vào
`android/watch-app/libs/` (không có trong repo do giấy phép Samsung, xem [docs/samsung-sdk.md](docs/samsung-sdk.md)).

```bash
cd android
./gradlew :core:test :watch-app:testDebugUnitTest :watch-app:assembleDebug
adb install -r watch-app/build/outputs/apk/debug/watch-app-samsung-debug.apk
```

**2. App desktop** (Python 3.11+, `adb` trong PATH)

```bash
cd analysis
python -m venv .venv && .venv/Scripts/pip install -e ".[desktop,dev]"   # Linux/macOS: .venv/bin/
.venv/Scripts/python -m polygraph_analysis desktop
```

Trên đồng hồ bật **Tùy chọn nhà phát triển → Gỡ lỗi không dây**, rồi trong app chọn **Ghép nối**.

**3. Đóng gói `Polygraph.exe`** (Windows, cùng icon với APK)

```bash
cd analysis
.venv/Scripts/pip install pyinstaller==6.21.0
.venv/Scripts/pyinstaller --noconfirm --windowed --name Polygraph \
  --icon src/polygraph_analysis/desktop/assets/polygraph.ico \
  --add-data "src/polygraph_analysis/desktop/assets;polygraph_analysis/desktop/assets" \
  --add-data "../schemas;schemas" --distpath dist-desktop --workpath build-desktop \
  src/polygraph_analysis/desktop/__main__.py
```

**4. Phân tích ngoại tuyến**

```bash
cd analysis
.venv/Scripts/python -m pytest
.venv/Scripts/python -m polygraph_analysis report ../datasets/raw/sessions/<session_id>
```

## Cấu trúc

```
android/
  core/          Kotlin/JVM: model, state machine, ghi CSV/JSONL (có unit test)
  watch-app/     Wear OS: máy đo, nhận lệnh qua ADB, màn đồng ý, sóng, ambient
  phone-app/     Khung sườn (M2)
analysis/        Python: phân tích + app desktop (polygraph_analysis.desktop)
schemas/         JSON Schema: hợp đồng dữ liệu chung Kotlin ↔ Python
assets/brand/    Icon gốc (SVG), sinh bằng tools/make_icons.py
datasets/        Dữ liệu thật (gitignore, không commit)
docs/            Kế hoạch, SDK, giao thức, điều khoản, đạo đức, checklist
tools/           make_icons.py, pull_sessions.(sh|ps1)
```

## Tài liệu

- [docs/desktop-control.md](docs/desktop-control.md): giao thức điều khiển và mô hình bảo mật
- [docs/terms.md](docs/terms.md): điều khoản tham gia (hiện trên đồng hồ và desktop)
- [docs/samsung-sdk.md](docs/samsung-sdk.md): SDK, Developer Mode, quyền, kết quả đo thực tế
- [docs/device-validation-checklist.md](docs/device-validation-checklist.md): kiểm chứng trên thiết bị
- [docs/protocol.md](docs/protocol.md): quy trình một phiên ghi
- [docs/data-dictionary.md](docs/data-dictionary.md): định dạng dữ liệu
- [docs/ethics-privacy.md](docs/ethics-privacy.md): đồng ý, ẩn danh, lưu trữ
- [docs/plan.md](docs/plan.md): kế hoạch gốc
- Thiết kế UX/UI: [Figma](https://www.figma.com/design/JAl5KmyaPZ2R5LQWiuJX6e/SS-Watch8-Lie-Detector) (vùng an toàn, màn đồng hồ, desktop 16:9, prototype)

## Giấy phép

Mã nguồn dự án dùng giấy phép **[PolyForm Noncommercial 1.0.0](LICENSE)**:

- Được dùng, sửa và chia sẻ cho mục đích **phi thương mại** (nghiên cứu, học tập, cá nhân).
- **Không** được dùng cho mục đích thương mại hay kinh doanh.
- Khi chia sẻ bất kỳ phần nào phải kèm điều khoản giấy phép và các dòng `Required Notice:`
  trong [NOTICE](NOTICE) (ghi công tác giả).

Muốn dùng thương mại, hãy liên hệ tác giả để có giấy phép riêng. Thành phần bên thứ ba (Samsung SDK,
font, icon, âm thanh, thư viện) giữ giấy phép riêng: xem [CREDITS.md](CREDITS.md).
