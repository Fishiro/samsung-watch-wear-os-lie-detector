# Wearable Polygraph Research System — Galaxy Watch8 Classic

Hệ thống nghiên cứu ghi **phản ứng sinh lý theo từng câu hỏi** trên Samsung Galaxy Watch8
Classic (Wear OS) và phân tích ngoại tuyến so với baseline của chính người tham gia.

> **Cảnh báo khoa học.** Nhịp tim tăng, HRV thay đổi, EDA tăng hay PPG biến đổi **không**
> phải dấu hiệu đặc hiệu của nói dối. Chúng có thể do lo lắng, vận động, nhiệt độ, caffeine,
> thiếu ngủ, cảm xúc, bệnh lý hoặc chính việc bị kiểm tra. Hệ thống chỉ báo cáo
> "phản ứng sinh lý khác baseline", không bao giờ kết luận "nói dối".

Kế hoạch đầy đủ: [docs/plan.md](docs/plan.md).

## Trạng thái

| Milestone | Nội dung | Trạng thái |
|---|---|---|
| M0 | Kiểm tra SDK trên đồng hồ (màn Diagnostics) | Code xong, **cần chạy trên thiết bị thật** ([checklist](docs/device-validation-checklist.md)) |
| M1 | Recorder: phiên, foreground service, marker, CSV/JSONL, lịch sử | Code xong, cần kiểm chứng trên thiết bị |
| M2 | Phone sync, dashboard | Mới có khung sườn `phone-app` |
| M3–M5 | Hiệu chuẩn, phân tích thống kê, pilot có ground truth | Đã có pipeline phân tích Giai đoạn 1 (`analysis/`) |

## Cấu trúc

```
android/                 Gradle root (Kotlin)
  core/                  Kotlin/JVM thuần: model, state machine, ghi file, FakeSensorSource (có unit test)
  watch-app/             Wear OS app: backend Samsung Health Sensor SDK hoặc fake
  phone-app/             Khung sườn app điện thoại (M2)
analysis/                Python: kiểm tra schema, chất lượng, baseline, đặc trưng, báo cáo
schemas/                 JSON Schema: hợp đồng dữ liệu chung Kotlin ↔ Python + phiên mẫu
datasets/                Dữ liệu thật (gitignore — không commit)
docs/                    Kế hoạch, thiết lập, SDK Samsung, protocol, từ điển dữ liệu, đạo đức
tools/pull_sessions.sh   Lấy dữ liệu từ đồng hồ qua ADB
```

## Bắt đầu nhanh

```bash
# Android (cần Android SDK 36, JDK 17+)
cd android
./gradlew :core:test :watch-app:assembleDebug :phone-app:assembleDebug

# Python
cd analysis && python3 -m venv .venv && .venv/bin/pip install -e ".[dev]"
.venv/bin/python -m pytest
.venv/bin/python -m polygraph_analysis synth /tmp/demo && \
  .venv/bin/python -m polygraph_analysis report /tmp/demo/*
```

Samsung Health Sensor SDK (`.aar`) **không** nằm trong repo vì license không cho phân phối
lại. Xem [docs/samsung-sdk.md](docs/samsung-sdk.md). Khi không có AAR, watch-app build bằng
dữ liệu giả (`backend=fake`, tên APK `watch-app-fake-debug.apk`).

## Tài liệu

- [docs/setup.md](docs/setup.md): cài môi trường, build, kết nối đồng hồ
- [docs/samsung-sdk.md](docs/samsung-sdk.md): tải SDK, Developer Mode, quyền, API
- [docs/device-validation-checklist.md](docs/device-validation-checklist.md): kiểm chứng M0 trên thiết bị
- [docs/protocol.md](docs/protocol.md): quy trình một phiên ghi
- [docs/data-dictionary.md](docs/data-dictionary.md): định dạng dữ liệu
- [docs/ethics-privacy.md](docs/ethics-privacy.md): đồng ý, ẩn danh, lưu trữ
- [analysis/README.md](analysis/README.md): pipeline phân tích

## Giấy phép

Mã nguồn dự án dùng giấy phép **[PolyForm Noncommercial 1.0.0](LICENSE)**:

- Được dùng, sửa và chia sẻ cho mục đích **phi thương mại** (nghiên cứu, học tập, cá nhân).
- **Không** được dùng cho mục đích thương mại hay kinh doanh.
- Khi chia sẻ bất kỳ phần nào phải kèm điều khoản giấy phép và các dòng `Required Notice:`
  trong [NOTICE](NOTICE) (ghi công tác giả).

Muốn dùng thương mại, hãy liên hệ tác giả để có giấy phép riêng.
Thành phần bên thứ ba (Samsung Health Sensor SDK, font, icon, âm thanh, thư viện) giữ giấy phép
riêng của chúng và không thuộc phạm vi giấy phép trên.
