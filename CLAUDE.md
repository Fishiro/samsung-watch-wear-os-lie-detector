# CLAUDE.md: ngữ cảnh dự án cho Claude Code

File này giúp mọi phiên Claude Code (cloud hoặc máy cá nhân) nắm ngay ngữ cảnh dự án.

## Dự án
Hệ thống nghiên cứu ghi **phản ứng sinh lý theo từng câu hỏi** trên Galaxy Watch8 Classic
(SM-L500, Wear OS 6 / API 36), phân tích ngoại tuyến so với baseline cá nhân.
Kế hoạch gốc: `docs/plan.md`.

## Quy tắc bắt buộc
- **Toàn bộ tiếng Việt**: docs, comment, commit message, chuỗi UI. Tên biến/class theo tiếng Anh.
- **Không bao giờ** có nhãn, cột hay chữ "lie score" / "nói dối" làm kết luận. Chỉ báo
  "phản ứng sinh lý khác baseline". Báo cáo luôn kèm cảnh báo giới hạn diễn giải.
- **Không commit** `android/watch-app/libs/*.aar` (license Samsung), dữ liệu thật trong `datasets/`,
  `local.properties`, APK.
- Tên test Kotlin dạng backtick phải **không dấu**: tên có dấu làm tên file `.class` lỗi trên một số máy.
- Không viết `/*` bên trong KDoc (ví dụ `schemas/*.json`): Kotlin hiểu đó là comment lồng.

## Cấu trúc và lệnh
- `android/` (Gradle 8.14.3 wrapper, AGP 8.13.2, Kotlin 2.2.21, compileSdk/targetSdk 36, minSdk 30)
  - `core`: Kotlin/JVM thuần. Gồm model, `SessionStateMachine`, `RecordingSession`,
    `SessionWriter` (CSV/JSONL), `RateMeter`, `FakeSensorSource`.
  - `watch-app`: backend tự chọn. Có `libs/samsung-health-sensor-api-*.aar` thì dùng `src/samsung`,
    không có thì dùng `src/fake`. Ép bằng `-PsensorBackend=fake|samsung`. Tên APK ghi backend.
  - `phone-app`: khung sườn cho M2.
  - Lệnh: `./gradlew :core:test :watch-app:testDebugUnitTest :watch-app:assembleDebug :phone-app:assembleDebug`
    (trên Windows dùng `.\gradlew.bat`).
- `analysis/`: Python, package `polygraph_analysis`.
  - Cài đặt: `python -m venv .venv` rồi `pip install -e ".[dev]"`.
  - Kiểm tra: `ruff check .` và `pytest`.
  - CLI: `python -m polygraph_analysis validate|report|features|synth <dir>`.
- `schemas/`: JSON Schema, là hợp đồng dữ liệu chung Kotlin ↔ Python.
  Có `SchemaContractTest` và `tests/test_kotlin_output.py` kiểm tra chéo.
- `tools/pull_sessions.sh` / `tools/pull_sessions.ps1`: lấy dữ liệu và logcat từ đồng hồ qua ADB
  (chỉ chạy với bản debug).

## Samsung Health Sensor SDK 1.4.1 (đã đối chiếu AAR bằng javap)
- Chi tiết API và bảng mã STATUS sang `quality_flag`: `docs/samsung-sdk.md` §6.
  Ánh xạ nằm ở `watch-app/src/main/.../sensor/StatusMapping.kt`.
- Cần bật Developer Mode của Health Sensor Service trên đồng hồ, nếu không sẽ gặp `SDK_POLICY_ERROR`.
- Quyền trên API 36: `READ_ADDITIONAL_HEALTH_DATA` (EDA, PPG), `health.READ_HEART_RATE`,
  `health.READ_SKIN_TEMPERATURE`, `ACTIVITY_RECOGNITION`.

## Trạng thái (cập nhật 2026-12-05)
- M0 (Diagnostics) và M1 (Recorder) đã code xong và build được với SDK thật.
  **Chưa chạy trên đồng hồ thật.** Bước tiếp theo: làm theo `docs/device-validation-checklist.md`.
- Đồng hồ kết nối ADB qua Wi-Fi từ máy cá nhân (`192.168.1.136:<port>`, đổi port theo mỗi lần pair).
- CI GitHub Actions (`.github/workflows/ci.yml`) chưa chạy được vì tài khoản bị khóa billing.
  Code và workflow không có lỗi.
- Branch làm việc: `ccr-7504451c-393zhh` (chưa merge vào `main`).

## Việc tiếp theo
1. Cài APK lên đồng hồ, chạy Diagnostics, chạy một phiên 5–20 phút có tắt màn hình.
2. Lấy `polygraph-data.tar` và `watch-log.txt`, kiểm tra tần số thật, độ trễ batch, mã STATUS, lỗi.
3. Sửa code theo kết quả, rồi ghi kết quả vào bảng trong checklist.
4. M2: đồng bộ phone-app qua Wear Data Layer, nhập yếu tố gây nhiễu, dashboard.
